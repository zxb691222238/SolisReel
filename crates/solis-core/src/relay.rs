use anyhow::Result;
use axum::{
    body::Body,
    extract::{Path, Query, State},
    http::{header, HeaderMap, HeaderValue, Method, StatusCode},
    response::{IntoResponse, Response},
    routing::get,
    Router,
};
use bytes::Bytes;
use futures_util::StreamExt;
use reqwest::Client;
use std::collections::{HashMap, HashSet, VecDeque};
use std::sync::{
    atomic::{AtomicU64, Ordering},
    Arc,
};
use std::time::{Duration, Instant};
use tokio::sync::{Mutex, Notify, RwLock};
use uuid::Uuid;

/// 首段 2MB：边下边吐，覆盖 4K MP4 moov 头与首帧关键帧，避免首帧被后台整片预读阻塞
pub const FIRST_CHUNK_SIZE: u64 = 2 * 1024 * 1024;
/// 后续分段 2MB：降低单片完整下载等待时间，减少首帧与切段停顿
pub const SUBSEQUENT_CHUNK_SIZE: u64 = 2 * 1024 * 1024;
/// 最多 24 片（24 × 2MB = 48MB）LRU 内存预读缓存
pub const MAX_PREFETCH_CHUNKS: usize = 24;
pub const PARALLEL_PREFETCH_COUNT: usize = 4;
/// Range 分段夹取算法：start == 0 时限制首段最大 8MB；start > 0 时限制最大 32MB
pub fn clamp_range(start: u64, req_end: Option<u64>, total_size: Option<u64>) -> (u64, u64) {
    let chunk_limit = if start == 0 {
        FIRST_CHUNK_SIZE
    } else {
        SUBSEQUENT_CHUNK_SIZE
    };
    let mut end = start.saturating_add(chunk_limit - 1);
    if let Some(re) = req_end {
        if re >= start {
            end = end.min(re);
        }
    }
    if let Some(total) = total_size {
        if total > 0 {
            end = end.min(total - 1);
        }
    }
    (start, end.max(start))
}

fn parse_range_header(header_val: Option<&str>) -> Option<(u64, Option<u64>)> {
    let val = header_val?.trim();
    let spec = val.strip_prefix("bytes=")?;
    let first = spec.split(',').next()?.trim();
    let (start_s, end_s) = first.split_once('-')?;
    if start_s.is_empty() {
        return None;
    }
    let start: u64 = start_s.parse().ok()?;
    let end = if end_s.trim().is_empty() {
        None
    } else {
        end_s.trim().parse::<u64>().ok()
    };
    Some((start, end))
}

fn parse_content_range_total(header_val: Option<&str>) -> Option<u64> {
    let val = header_val?.trim();
    let (_, total_part) = val.rsplit_once('/')?;
    if total_part == "*" {
        return None;
    }
    total_part.parse::<u64>().ok()
}

#[derive(Clone)]
pub struct CachedChunk {
    pub token: String,
    pub start: u64,
    pub end: u64,
    pub total_size: Option<u64>,
    pub content_type: String,
    pub data: Bytes,
}

/// 最多 2 片（最高 64MB）的 LRU 内存预读缓存，切集时自动清零释放
#[derive(Default)]
pub struct PrefetchCache {
    slots: VecDeque<CachedChunk>,
}

impl PrefetchCache {
    pub fn get_covering(&mut self, token: &str, offset: u64) -> Option<CachedChunk> {
        let pos = self
            .slots
            .iter()
            .position(|c| c.token == token && offset >= c.start && offset <= c.end)?;
        let chunk = self.slots.remove(pos)?;
        self.slots.push_back(chunk.clone());
        Some(chunk)
    }

    pub fn has_offset(&self, token: &str, offset: u64) -> bool {
        self.slots
            .iter()
            .any(|c| c.token == token && offset >= c.start && offset <= c.end)
    }

    pub fn insert(&mut self, chunk: CachedChunk) {
        self.slots
            .retain(|c| !(c.token == chunk.token && c.start == chunk.start));
        while self.slots.len() >= MAX_PREFETCH_CHUNKS {
            self.slots.pop_front();
        }
        self.slots.push_back(chunk);
    }

    pub fn clear_all(&mut self) {
        self.slots.clear();
    }

    pub fn len(&self) -> usize {
        self.slots.len()
    }

    pub fn total_bytes(&self) -> usize {
        self.slots.iter().map(|c| c.data.len()).sum()
    }
}

/// 3 秒滑动窗口网速统计与预读命中计数器
#[derive(Default)]
pub struct SpeedMeter {
    samples: Mutex<VecDeque<(Instant, u64)>>,
    prefetch_hits: AtomicU64,
}

impl SpeedMeter {
    pub async fn record_bytes(&self, bytes: usize) {
        if bytes == 0 {
            return;
        }
        let now = Instant::now();
        let mut guard = self.samples.lock().await;
        guard.push_back((now, bytes as u64));
        let cutoff = now - Duration::from_secs(3);
        while let Some((ts, _)) = guard.front() {
            if *ts < cutoff {
                guard.pop_front();
            } else {
                break;
            }
        }
    }

    pub async fn speed_mbps(&self) -> f64 {
        let now = Instant::now();
        let cutoff = now - Duration::from_secs(3);
        let mut guard = self.samples.lock().await;
        while let Some((ts, _)) = guard.front() {
            if *ts < cutoff {
                guard.pop_front();
            } else {
                break;
            }
        }
        if guard.is_empty() {
            return 0.0;
        }
        let total_bytes: u64 = guard.iter().map(|(_, b)| *b).sum();
        let earliest = guard.front().map(|(ts, _)| *ts).unwrap_or(now);
        let elapsed = now.duration_since(earliest).as_secs_f64().max(0.5).min(3.0);
        (total_bytes as f64) / (1024.0 * 1024.0) / elapsed
    }

    pub fn record_prefetch_hit(&self) {
        self.prefetch_hits.fetch_add(1, Ordering::Relaxed);
    }

    pub fn prefetch_hits(&self) -> u64 {
        self.prefetch_hits.load(Ordering::Relaxed)
    }

    pub async fn reset(&self) {
        self.samples.lock().await.clear();
        self.prefetch_hits.store(0, Ordering::Relaxed);
    }
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct StreamExtent {
    pub virtual_start: u64,
    pub physical_start: u64,
    pub len: u64,
}

#[derive(Clone)]
struct StreamTarget {
    url: String,
    headers: HashMap<String, String>,
    total_size: Option<u64>,
    content_type: String,
    virtual_extents: Option<Arc<Vec<StreamExtent>>>,
}

impl StreamTarget {
    fn map_virtual_range(&self, v_start: u64, v_end: u64) -> Option<(u64, u64, u64)> {
        let Some(exts) = &self.virtual_extents else {
            return Some((v_start, v_end, v_end));
        };
        for ext in exts.iter() {
            let ext_v_end = ext.virtual_start.saturating_add(ext.len);
            if v_start >= ext.virtual_start && v_start < ext_v_end {
                let clamped_v_end = v_end.min(ext_v_end - 1);
                let phys_start = ext.physical_start + (v_start - ext.virtual_start);
                let phys_end = ext.physical_start + (clamped_v_end - ext.virtual_start);
                return Some((phys_start, phys_end, clamped_v_end));
            }
        }
        None
    }
}

const UDF_SECTOR_SIZE: usize = 2048;

#[inline]
fn u16_le(b: &[u8], off: usize) -> u16 {
    u16::from_le_bytes([b[off], b[off + 1]])
}

#[inline]
fn u32_le(b: &[u8], off: usize) -> u32 {
    u32::from_le_bytes([b[off], b[off + 1], b[off + 2], b[off + 3]])
}

#[inline]
fn u64_le(b: &[u8], off: usize) -> u64 {
    u64::from_le_bytes([
        b[off],
        b[off + 1],
        b[off + 2],
        b[off + 3],
        b[off + 4],
        b[off + 5],
        b[off + 6],
        b[off + 7],
    ])
}

#[inline]
fn valid_udf_tag(sec: &[u8]) -> Option<(u16, u16)> {
    if sec.len() < 36 {
        return None;
    }
    let tag_id = u16_le(sec, 0);
    let desc_ver = u16_le(sec, 2);
    if desc_ver != 2 && desc_ver != 3 {
        return None;
    }
    let chk = sec[4];
    let calc = (sec[0..4]
        .iter()
        .chain(sec[5..16].iter())
        .map(|&x| x as u32)
        .sum::<u32>()
        & 0xff) as u8;
    if chk != calc {
        return None;
    }
    Some((tag_id, desc_ver))
}

pub fn is_iso_or_udf_signature(head: &[u8]) -> bool {
    let mut off = 0x8000usize;
    while off + 6 <= head.len() && off <= 0x10000 {
        let id = &head[off + 1..off + 6];
        if id == b"CD001" || id == b"BEA01" || id == b"NSR02" || id == b"NSR03" || id == b"BOOT2" {
            return true;
        }
        off += UDF_SECTOR_SIZE;
    }
    false
}

pub fn detect_ts_or_ps_content_type(sample: &[u8]) -> &'static str {
    if sample.len() >= 4 + 4 * 192 && (0..4).all(|k| sample[4 + k * 192] == 0x47) {
        return "video/mp2t";
    }
    if sample.len() >= 4 * 188 && (0..4).all(|k| sample[k * 188] == 0x47) {
        return "video/mp2t";
    }
    if sample.len() >= 4 && &sample[0..4] == b"\x00\x00\x01\xba" {
        return "video/mpeg";
    }
    "application/octet-stream"
}

fn parse_udf_metadata_file_location(head: &[u8]) -> Option<(u64, u64)> {
    let mut partitions: HashMap<u16, u64> = HashMap::new();
    let mut candidates: Vec<(u16, u32, u64, u64)> = Vec::new();
    for off in (0..head.len()).step_by(UDF_SECTOR_SIZE) {
        let sec = &head[off..];
        if sec.len() < 256 {
            break;
        }
        let Some((tag_id, _)) = valid_udf_tag(sec) else {
            continue;
        };
        if tag_id == 5 {
            let pnum = u16_le(sec, 22);
            let pstart = u32_le(sec, 188) as u64;
            partitions.insert(pnum, pstart);
        } else if tag_id == 266 && sec[27] == 250 {
            let flags = u16_le(sec, 34);
            let ad_type = flags & 0x07;
            let info_len = u64_le(sec, 56);
            let l_ea = u32_le(sec, 208) as usize;
            let l_ad = u32_le(sec, 212) as usize;
            let ad_base = 216usize.saturating_add(l_ea);
            if ad_type == 0 && l_ad >= 8 && ad_base + 8 <= sec.len() {
                let raw_len = u32_le(sec, ad_base);
                let pos = u32_le(sec, ad_base + 4);
                if (raw_len >> 30) == 0 && info_len > 0 {
                    candidates.push((0, pos, info_len, (raw_len & 0x3FFF_FFFF) as u64));
                }
            } else if ad_type == 1 && l_ad >= 16 && ad_base + 16 <= sec.len() {
                let raw_len = u32_le(sec, ad_base);
                let lbn = u32_le(sec, ad_base + 4);
                let pnum = u16_le(sec, ad_base + 8);
                if (raw_len >> 30) == 0 && info_len > 0 {
                    candidates.push((pnum, lbn, info_len, (raw_len & 0x3FFF_FFFF) as u64));
                }
            }
        }
    }
    let default_pstart = partitions.get(&0).or_else(|| partitions.values().next()).copied()?;
    candidates.into_iter().next().map(|(pnum, pos, info_len, _)| {
        let pstart = partitions.get(&pnum).copied().unwrap_or(default_pstart);
        ((pstart + pos as u64) * UDF_SECTOR_SIZE as u64, info_len)
    })
}

/// 从已抓取的 UDF/ISO 扇区片段中解析体积最大的真实视频文件 extent 列表
pub fn parse_udf_main_stream_extents(
    buffers: &[(u64, &[u8])],
    iso_total_size: u64,
) -> Option<Vec<StreamExtent>> {
    if iso_total_size == 0 || buffers.is_empty() {
        return None;
    }
    let mut partitions: HashMap<u16, (u64, u64)> = HashMap::new();
    for (_, buf) in buffers {
        for off in (0..buf.len()).step_by(UDF_SECTOR_SIZE) {
            let sec = &buf[off..];
            if sec.len() < 256 {
                break;
            }
            if let Some((5, _)) = valid_udf_tag(sec) {
                let pnum = u16_le(sec, 22);
                let pstart = u32_le(sec, 188) as u64;
                let plen = u32_le(sec, 192) as u64;
                partitions.insert(pnum, (pstart, plen));
            }
        }
    }
    let default_part = partitions.get(&0).or_else(|| partitions.values().next()).copied()?;
    let min_threshold = if iso_total_size >= 32 * 1024 * 1024 {
        16 * 1024 * 1024
    } else {
        (iso_total_size / 2).max(1)
    };

    let mut best_info_len: u64 = 0;
    let mut best_extents: Option<Vec<StreamExtent>> = None;

    for (_, buf) in buffers {
        for off in (0..buf.len()).step_by(UDF_SECTOR_SIZE) {
            let sec = &buf[off..];
            if sec.len() < 256 {
                break;
            }
            let Some((tag_id, _)) = valid_udf_tag(sec) else {
                continue;
            };
            if tag_id != 261 && tag_id != 266 {
                continue;
            }
            let ftype = sec[27];
            // 5 = Regular File, 249 = UDF 2.50 Real-Time File (Blu-ray .m2ts)
            if ftype != 5 && ftype != 249 {
                continue;
            }
            let info_len = u64_le(sec, 56);
            if info_len < min_threshold || info_len > iso_total_size {
                continue;
            }
            let flags = u16_le(sec, 34);
            let ad_type = flags & 0x07;
            if ad_type > 2 {
                continue;
            }
            let (l_ea_off, l_ad_off, ad_header_base) = if tag_id == 261 {
                (168usize, 172usize, 176usize)
            } else {
                (208usize, 212usize, 216usize)
            };
            let l_ea = u32_le(sec, l_ea_off) as usize;
            let l_ad = u32_le(sec, l_ad_off) as usize;
            let ad_base = ad_header_base.saturating_add(l_ea);
            if ad_base >= UDF_SECTOR_SIZE || l_ad == 0 || ad_base >= sec.len() {
                continue;
            }
            let ad_end = ad_base.saturating_add(l_ad).min(UDF_SECTOR_SIZE).min(sec.len());
            let step = match ad_type {
                0 => 8usize,
                1 => 16usize,
                _ => 20usize,
            };

            let mut exts = Vec::new();
            let mut cur_virtual = 0u64;
            let mut valid = true;
            let mut pos = ad_base;
            while pos + step <= ad_end && cur_virtual < info_len {
                let raw_len = u32_le(sec, pos);
                let ext_type = (raw_len >> 30) & 0x03;
                let ext_len = (raw_len & 0x3FFF_FFFF) as u64;
                if ext_type != 0 || ext_len == 0 {
                    pos += step;
                    continue;
                }
                let (part_num, lbn) = match ad_type {
                    0 => (0u16, u32_le(sec, pos + 4) as u64),
                    1 => (u16_le(sec, pos + 8), u32_le(sec, pos + 4) as u64),
                    _ => (u16_le(sec, pos + 16), u32_le(sec, pos + 12) as u64),
                };
                let (pstart, _) = partitions.get(&part_num).copied().unwrap_or(default_part);
                let phys_start = (pstart.saturating_add(lbn)).saturating_mul(UDF_SECTOR_SIZE as u64);
                let eff_len = ext_len.min(info_len - cur_virtual);
                if phys_start.saturating_add(eff_len) > iso_total_size {
                    valid = false;
                    break;
                }
                exts.push(StreamExtent {
                    virtual_start: cur_virtual,
                    physical_start: phys_start,
                    len: eff_len,
                });
                cur_virtual = cur_virtual.saturating_add(eff_len);
                pos += step;
            }

            if valid && cur_virtual == info_len && !exts.is_empty() && info_len > best_info_len {
                best_info_len = info_len;
                best_extents = Some(exts);
            }
        }
    }

    best_extents
}

fn scan_bdav_sync_fallback(head: &[u8], iso_total_size: u64) -> Option<Vec<StreamExtent>> {
    if !is_iso_or_udf_signature(head) {
        return None;
    }
    let min_bytes = 8 * 192 + 8;
    for off in (0x10000..head.len()).step_by(UDF_SECTOR_SIZE) {
        if off + min_bytes > head.len() {
            break;
        }
        let s = &head[off..];
        if (0..8).all(|k| s[4 + k * 192] == 0x47) {
            return Some(vec![StreamExtent {
                virtual_start: 0,
                physical_start: off as u64,
                len: iso_total_size.saturating_sub(off as u64),
            }]);
        }
    }
    None
}

async fn fetch_range_slice(
    client: &Client,
    url: &str,
    headers: &HashMap<String, String>,
    start: u64,
    end: u64,
) -> Option<(Bytes, Option<u64>)> {
    let resp = apply_custom_headers(
        client
            .get(url)
            .header(header::RANGE, format!("bytes={start}-{end}"))
            .timeout(Duration::from_secs(10)),
        headers,
    )
    .send()
    .await
    .ok()?;
    if !resp.status().is_success() && resp.status() != StatusCode::PARTIAL_CONTENT {
        return None;
    }
    let total = parse_content_range_total(
        resp.headers()
            .get(header::CONTENT_RANGE)
            .and_then(|v| v.to_str().ok()),
    );
    let data = resp.bytes().await.ok()?;
    Some((data, total))
}

async fn probe_iso_main_stream(
    client: &Client,
    url: &str,
    headers: &HashMap<String, String>,
) -> Option<(Vec<StreamExtent>, u64, String)> {
    // 拉取前 1.5 MiB 头部扇区用于解析 UDF Partition + Metadata + 首个 File Entry
    let (head_bytes, total_opt) = fetch_range_slice(client, url, headers, 0, 1_572_863).await?;
    let iso_total_size = total_opt?;
    if !is_iso_or_udf_signature(&head_bytes) {
        return None;
    }

    let mut extents = parse_udf_main_stream_extents(&[(0, &head_bytes)], iso_total_size);
    if extents.is_none() {
        if let Some((meta_off, meta_len)) = parse_udf_metadata_file_location(&head_bytes) {
            let fetch_len = meta_len.min(1_048_576).saturating_sub(1);
            if meta_off < iso_total_size && fetch_len > 256 {
                if let Some((meta_bytes, _)) = fetch_range_slice(
                    client,
                    url,
                    headers,
                    meta_off,
                    meta_off.saturating_add(fetch_len).min(iso_total_size - 1),
                )
                .await
                {
                    extents = parse_udf_main_stream_extents(
                        &[(0, &head_bytes), (meta_off, &meta_bytes)],
                        iso_total_size,
                    );
                }
            }
        }
    }
    if extents.is_none() {
        extents = scan_bdav_sync_fallback(&head_bytes, iso_total_size);
    }

    let exts = extents?;
    let virtual_total: u64 = exts.iter().map(|e| e.len).sum();
    if virtual_total == 0 {
        return None;
    }

    let first_phys = exts[0].physical_start;
    let sample: Vec<u8> = if first_phys + 4096 <= head_bytes.len() as u64 {
        let s = first_phys as usize;
        head_bytes[s..s + 4096].to_vec()
    } else if let Some((b, _)) =
        fetch_range_slice(client, url, headers, first_phys, first_phys + 4095).await
    {
        b.to_vec()
    } else {
        Vec::new()
    };

    let ct = detect_ts_or_ps_content_type(&sample).to_string();
    Some((exts, virtual_total, ct))
}

#[derive(Clone)]
pub struct RelayStats {
    pub active: bool,
    pub speed_mbps: f64,
    pub prefetch_hits: u64,
    pub cached_chunks: usize,
    pub cached_bytes: usize,
}

#[derive(Clone)]
struct RelayState {
    client: Client,
    targets: Arc<RwLock<HashMap<String, StreamTarget>>>,
    cache: Arc<Mutex<PrefetchCache>>,
    inflight_prefetch: Arc<Mutex<HashSet<(String, u64)>>>,
    prefetch_notify: Arc<Notify>,
    meter: Arc<SpeedMeter>,
}

/// 本机 Axum HTTP Range 中继服务器
/// 实现：首段 8MB + 后续 32MB 分段限速拉取 + 最多 2 片 64MB LRU 后台预读 + 切集释放 + 实时网速统计
pub struct RelayServer {
    port: u16,
    state: RelayState,
    _shutdown_tx: tokio::sync::oneshot::Sender<()>,
}

impl RelayServer {
    pub async fn start(client: Client) -> Result<Self> {
        let listener = tokio::net::TcpListener::bind("0.0.0.0:0").await?;
        let port = listener.local_addr()?.port();

        let state = RelayState {
            client,
            targets: Arc::new(RwLock::new(HashMap::new())),
            cache: Arc::new(Mutex::new(PrefetchCache::default())),
            inflight_prefetch: Arc::new(Mutex::new(HashSet::new())),
            prefetch_notify: Arc::new(Notify::new()),
            meter: Arc::new(SpeedMeter::default()),
        };

        let app = Router::new()
            .route("/health", get(|| async { "ok" }))
            .route("/img", get(handle_image_proxy))
            .route("/stream/:token", get(handle_stream).head(handle_head))
            .with_state(state.clone());

        let (tx, rx) = tokio::sync::oneshot::channel::<()>();
        tokio::spawn(async move {
            let _ = axum::serve(listener, app)
                .with_graceful_shutdown(async {
                    let _ = rx.await;
                })
                .await;
        });

        Ok(Self {
            port,
            state,
            _shutdown_tx: tx,
        })
    }

    pub fn port(&self) -> u16 {
        self.port
    }

    pub fn base_url(&self) -> String {
        format!("http://127.0.0.1:{}", self.port)
    }

    /// 注册新的播放目标（切集时自动清空旧集缓存并重置统计，释放 64MB 内存）
    pub async fn register_stream(
        &self,
        url: String,
        headers: HashMap<String, String>,
    ) -> String {
        let is_iso_hint = url.to_ascii_lowercase().contains(".iso");
        self.register_stream_with_hint(url, headers, is_iso_hint).await
    }

    /// 注册新的播放目标，支持显式指定是否为 ISO 蓝光原盘流并映射主视频 extent
    pub async fn register_stream_with_hint(
        &self,
        url: String,
        headers: HashMap<String, String>,
        is_iso_hint: bool,
    ) -> String {
        self.clear_session().await;
        let token = Uuid::new_v4().simple().to_string();
        let mut target = StreamTarget {
            url: url.clone(),
            headers: headers.clone(),
            total_size: None,
            content_type: "video/mp4".to_string(),
            virtual_extents: None,
        };
        if is_iso_hint || url.to_ascii_lowercase().contains(".iso") {
            if let Ok(Some((exts, virtual_total, ct))) = tokio::time::timeout(
                Duration::from_secs(12),
                probe_iso_main_stream(&self.state.client, &url, &headers),
            )
            .await
            {
                let first_phys = exts.first().map(|e| e.physical_start).unwrap_or(0);
                tracing::info!(
                    "ISO UDF 主流识别成功: extents={} first_phys=0x{:x} virtual_size={} content_type={}",
                    exts.len(),
                    first_phys,
                    virtual_total,
                    ct
                );
                target.total_size = Some(virtual_total);
                target.content_type = ct;
                target.virtual_extents = Some(Arc::new(exts));
            }
        }
        self.state.targets.write().await.insert(token.clone(), target);
        format!("http://127.0.0.1:{}/stream/{}", self.port, token)
    }

    /// 停止或切集时立即释放所有预读内存与目标
    pub async fn clear_session(&self) {
        self.state.targets.write().await.clear();
        self.state.cache.lock().await.clear_all();
        self.state.inflight_prefetch.lock().await.clear();
        self.state.prefetch_notify.notify_waiters();
        self.state.meter.reset().await;
    }

    pub async fn stats(&self) -> RelayStats {
        let active = !self.state.targets.read().await.is_empty();
        let speed_mbps = self.state.meter.speed_mbps().await;
        let prefetch_hits = self.state.meter.prefetch_hits();
        let (cached_chunks, cached_bytes) = {
            let cache = self.state.cache.lock().await;
            (cache.len(), cache.total_bytes())
        };
        RelayStats {
            active,
            speed_mbps,
            prefetch_hits,
            cached_chunks,
            cached_bytes,
        }
    }
}

#[derive(serde::Deserialize)]
struct ImgProxyQuery {
    url: String,
}

const DEFAULT_IMG_UA: &str =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

pub fn parse_image_proxy_target(raw: &str) -> Option<(String, HashMap<String, String>)> {
    let mut parts = raw.trim().split('@');
    let clean_url = parts.next()?.trim();
    if !(clean_url.starts_with("http://") || clean_url.starts_with("https://")) {
        return None;
    }
    let mut headers = HashMap::new();
    for seg in parts {
        if let Some((k, v)) = seg.split_once('=') {
            let key = k.trim();
            let val = v.trim();
            if !key.is_empty() && !val.is_empty() {
                headers.insert(key.to_ascii_lowercase(), val.to_string());
            }
        }
    }
    let lower_url = clean_url.to_ascii_lowercase();
    if !headers.contains_key("referer") && (lower_url.contains("doubanio.com") || lower_url.contains("douban.com")) {
        headers.insert("referer".to_string(), "https://movie.douban.com/".to_string());
    }
    if !headers.contains_key("user-agent") {
        headers.insert("user-agent".to_string(), DEFAULT_IMG_UA.to_string());
    }
    Some((clean_url.to_string(), headers))
}

async fn handle_image_proxy(
    Query(query): Query<ImgProxyQuery>,
    State(state): State<RelayState>,
) -> Response {
    let Some((target_url, hdrs)) = parse_image_proxy_target(&query.url) else {
        return StatusCode::BAD_REQUEST.into_response();
    };
    let mut req = state.client.get(&target_url).timeout(Duration::from_secs(12));
    for (k, v) in hdrs {
        req = req.header(k.as_str(), v.as_str());
    }
    let Ok(upstream) = req.send().await else {
        return StatusCode::BAD_GATEWAY.into_response();
    };
    if !upstream.status().is_success() {
        return StatusCode::from_u16(upstream.status().as_u16())
            .unwrap_or(StatusCode::BAD_GATEWAY)
            .into_response();
    }
    let content_type = upstream
        .headers()
        .get(header::CONTENT_TYPE)
        .and_then(|v| v.to_str().ok())
        .unwrap_or("image/jpeg")
        .to_string();
    let Ok(bytes) = upstream.bytes().await else {
        return StatusCode::BAD_GATEWAY.into_response();
    };

    let mut resp = Response::new(Body::from(bytes));
    *resp.status_mut() = StatusCode::OK;
    if let Ok(hv) = HeaderValue::from_str(&content_type) {
        resp.headers_mut().insert(header::CONTENT_TYPE, hv);
    }
    resp.headers_mut().insert(
        header::CACHE_CONTROL,
        HeaderValue::from_static("public, max-age=86400"),
    );
    resp.headers_mut().insert(
        header::ACCESS_CONTROL_ALLOW_ORIGIN,
        HeaderValue::from_static("*"),
    );
    resp
}

fn apply_custom_headers(
    mut builder: reqwest::RequestBuilder,
    headers: &HashMap<String, String>,
) -> reqwest::RequestBuilder {
    for (k, v) in headers {
        builder = builder.header(k.as_str(), v.as_str());
    }
    builder
}

async fn handle_head(
    Path(token): Path<String>,
    State(state): State<RelayState>,
) -> Response {
    let Some(target) = state.targets.read().await.get(&token).cloned() else {
        return StatusCode::NOT_FOUND.into_response();
    };

    if let Some(total) = target.total_size {
        let mut resp = Response::new(Body::empty());
        *resp.status_mut() = StatusCode::OK;
        resp.headers_mut().insert(
            header::ACCEPT_RANGES,
            HeaderValue::from_static("bytes"),
        );
        if let Ok(len_v) = HeaderValue::from_str(&total.to_string()) {
            resp.headers_mut().insert(header::CONTENT_LENGTH, len_v);
        }
        if let Ok(ct) = HeaderValue::from_str(&target.content_type) {
            resp.headers_mut().insert(header::CONTENT_TYPE, ct);
        }
        return resp;
    }

    // 使用 1 字节 Range Probe 获取上游总长度，避免部分网盘不支持 HEAD
    let req = apply_custom_headers(
        state
            .client
            .get(&target.url)
            .header(header::RANGE, "bytes=0-0"),
        &target.headers,
    );
    match req.send().await {
        Ok(up) => {
            let total = parse_content_range_total(
                up.headers()
                    .get(header::CONTENT_RANGE)
                    .and_then(|v| v.to_str().ok()),
            )
            .or_else(|| {
                up.headers()
                    .get(header::CONTENT_LENGTH)
                    .and_then(|v| v.to_str().ok())
                    .and_then(|s| s.parse::<u64>().ok())
            });
            let ct = up
                .headers()
                .get(header::CONTENT_TYPE)
                .and_then(|v| v.to_str().ok())
                .unwrap_or("video/mp4")
                .to_string();

            if let Some(entry) = state.targets.write().await.get_mut(&token) {
                entry.total_size = total;
                entry.content_type = ct.clone();
            }

            let mut resp = Response::new(Body::empty());
            *resp.status_mut() = StatusCode::OK;
            resp.headers_mut()
                .insert(header::ACCEPT_RANGES, HeaderValue::from_static("bytes"));
            if let Some(t) = total {
                if let Ok(v) = HeaderValue::from_str(&t.to_string()) {
                    resp.headers_mut().insert(header::CONTENT_LENGTH, v);
                }
            }
            if let Ok(v) = HeaderValue::from_str(&ct) {
                resp.headers_mut().insert(header::CONTENT_TYPE, v);
            }
            resp
        }
        Err(_) => StatusCode::BAD_GATEWAY.into_response(),
    }
}

async fn handle_stream(
    method: Method,
    Path(token): Path<String>,
    req_headers: HeaderMap,
    State(state): State<RelayState>,
) -> Response {
    if method == Method::HEAD {
        return handle_head(Path(token), State(state)).await;
    }

    let Some(target) = state.targets.read().await.get(&token).cloned() else {
        return StatusCode::NOT_FOUND.into_response();
    };

    let req_range = parse_range_header(
        req_headers
            .get(header::RANGE)
            .and_then(|v| v.to_str().ok()),
    );

    let (start, req_end) = req_range.unwrap_or((0, None));
    let is_open_range = req_end.is_none();

    // 1. 先检查是否命中后台 32MB 内存预读缓存
    let cached_hit = {
        let mut cache = state.cache.lock().await;
        cache.get_covering(&token, start)
    };

    if let Some(chunk) = cached_hit {
        state.meter.record_prefetch_hit();
        let slice_start = (start - chunk.start) as usize;
        let max_end = req_end.map(|e| e.min(chunk.end)).unwrap_or(chunk.end);
        let slice_end = (max_end - chunk.start) as usize + 1;
        let payload = chunk.data.slice(slice_start..slice_end.min(chunk.data.len()));
        let actual_end = start + payload.len() as u64 - 1;
        let known_total = chunk.total_size.or(target.total_size);

        let next_offset = actual_end + 1;
        if let Some(total) = known_total {
            if next_offset < total {
                spawn_prefetch_window(state.clone(), token.clone(), target.clone(), next_offset, total);
            }
        }

        // 开区间请求且后面还有数据：无缝拼接后续分段，避免 mpv 读完单片后误判 EOF 重复前 3 秒
        if is_open_range {
            if let Some(total) = known_total {
                if next_offset < total {
                    return build_continuous_stream_response(
                        state,
                        token,
                        target,
                        start,
                        total,
                        &chunk.content_type,
                        req_range.is_some(),
                        FirstSegment::Bytes(payload),
                        next_offset,
                    );
                }
            }
        }

        return build_partial_response(
            payload,
            start,
            actual_end,
            known_total,
            &chunk.content_type,
        );
    }

    // 2. 未命中缓存：按首段 8MB / 后续 32MB 夹取并映射物理偏移后向上游请求
    let (clamped_start, mut clamped_end) = clamp_range(start, req_end, target.total_size);
    let Some((phys_start, phys_end, mapped_v_end)) = target.map_virtual_range(clamped_start, clamped_end) else {
        return StatusCode::RANGE_NOT_SATISFIABLE.into_response();
    };
    clamped_end = mapped_v_end;
    let range_str = format!("bytes={}-{}", phys_start, phys_end);

    let mut up_resp_opt = None;
    for attempt in 0..2 {
        let up_req = apply_custom_headers(
            state
                .client
                .get(&target.url)
                .header(header::RANGE, &range_str),
            &target.headers,
        );
        match tokio::time::timeout(Duration::from_secs(10), up_req.send()).await {
            Ok(Ok(r)) => {
                up_resp_opt = Some(r);
                break;
            }
            Ok(Err(e)) => {
                tracing::warn!("Relay 上游请求失败 (attempt {}): {}", attempt + 1, e);
            }
            Err(_) => {
                tracing::warn!("Relay 上游请求超时 (attempt {})", attempt + 1);
            }
        }
        if attempt == 0 {
            tokio::time::sleep(Duration::from_millis(250)).await;
        }
    }
    let Some(up_resp) = up_resp_opt else {
        return StatusCode::BAD_GATEWAY.into_response();
    };

    let up_status = up_resp.status();
    if !up_status.is_success() && up_status != StatusCode::PARTIAL_CONTENT {
        return StatusCode::from_u16(up_status.as_u16())
            .unwrap_or(StatusCode::BAD_GATEWAY)
            .into_response();
    }

    let is_virtual = target.virtual_extents.is_some();
    let ct = if is_virtual {
        target.content_type.clone()
    } else {
        let raw_ct = up_resp
            .headers()
            .get(header::CONTENT_TYPE)
            .and_then(|v| v.to_str().ok())
            .unwrap_or(&target.content_type);
        if raw_ct.to_ascii_lowercase().contains("iso") {
            "application/octet-stream".to_string()
        } else {
            raw_ct.to_string()
        }
    };

    let total_size = if is_virtual {
        target.total_size
    } else {
        parse_content_range_total(
            up_resp
                .headers()
                .get(header::CONTENT_RANGE)
                .and_then(|v| v.to_str().ok()),
        )
        .or(target.total_size)
    };

    let content_length = up_resp
        .headers()
        .get(header::CONTENT_LENGTH)
        .and_then(|v| v.to_str().ok())
        .and_then(|s| s.parse::<u64>().ok());

    if !is_virtual && total_size.is_some() {
        if let Some(entry) = state.targets.write().await.get_mut(&token) {
            entry.total_size = total_size;
            entry.content_type = ct.clone();
        }
    }

    let first_end = content_length
        .map(|l| clamped_start + l.saturating_sub(1))
        .unwrap_or(clamped_end)
        .min(clamped_end);
    let next_offset = first_end + 1;

    // 触发下一片 32MB 后台预读（当已获知 total_size 或上游返回 206）
    if up_status == StatusCode::PARTIAL_CONTENT {
        if let Some(total) = total_size {
            if next_offset < total {
                spawn_prefetch_window(state.clone(), token.clone(), target.clone(), next_offset, total);
            }
        }
    }

    // 开区间请求且上游只返回了首段分片：在同一个 HTTP 流内无缝续接后续 32MB 分片直到文件末尾
    if is_open_range && up_status == StatusCode::PARTIAL_CONTENT {
        if let Some(total) = total_size {
            if next_offset < total {
                return build_continuous_stream_response(
                    state,
                    token,
                    target,
                    clamped_start,
                    total,
                    &ct,
                    req_range.is_some(),
                    FirstSegment::Upstream(up_resp),
                    next_offset,
                );
            }
        }
    }

    let meter = state.meter.clone();
    let stream = up_resp.bytes_stream().map(move |chunk_res| {
        let meter = meter.clone();
        match chunk_res {
            Ok(bytes) => {
                let len = bytes.len();
                tokio::spawn(async move {
                    meter.record_bytes(len).await;
                });
                Ok::<Bytes, std::io::Error>(bytes)
            }
            Err(e) => Err(std::io::Error::new(std::io::ErrorKind::Other, e)),
        }
    });

    let mut resp = Response::new(Body::from_stream(stream));
    *resp.status_mut() = if up_status == StatusCode::PARTIAL_CONTENT || req_range.is_some() {
        StatusCode::PARTIAL_CONTENT
    } else {
        StatusCode::OK
    };

    resp.headers_mut()
        .insert(header::ACCEPT_RANGES, HeaderValue::from_static("bytes"));
    if let Ok(v) = HeaderValue::from_str(&ct) {
        resp.headers_mut().insert(header::CONTENT_TYPE, v);
    }

    if up_status == StatusCode::PARTIAL_CONTENT {
        let end_pos = content_length
            .map(|l| clamped_start + l.saturating_sub(1))
            .unwrap_or(clamped_end);
        let total_str = total_size
            .map(|t| t.to_string())
            .unwrap_or_else(|| "*".to_string());
        let cr = format!("bytes {}-{}/{}", clamped_start, end_pos, total_str);
        if let Ok(v) = HeaderValue::from_str(&cr) {
            resp.headers_mut().insert(header::CONTENT_RANGE, v);
        }
    }

    if let Some(cl) = content_length {
        if let Ok(v) = HeaderValue::from_str(&cl.to_string()) {
            resp.headers_mut().insert(header::CONTENT_LENGTH, v);
        }
    }

    resp
}

enum FirstSegment {
    Bytes(Bytes),
    Upstream(reqwest::Response),
}

fn build_continuous_stream_response(
    state: RelayState,
    token: String,
    target: StreamTarget,
    start: u64,
    total_size: u64,
    content_type: &str,
    client_requested_range: bool,
    first: FirstSegment,
    initial_next_offset: u64,
) -> Response {
    let (tx, rx) = tokio::sync::mpsc::channel::<Result<Bytes, std::io::Error>>(16);

    tokio::spawn(async move {
        let meter = state.meter.clone();
        let mut cur_offset = initial_next_offset;

        // 1. 吐出首片
        match first {
            FirstSegment::Bytes(b) => {
                if !b.is_empty() {
                    let len = b.len();
                    meter.record_bytes(len).await;
                    if tx.send(Ok(b)).await.is_err() {
                        return;
                    }
                }
            }
            FirstSegment::Upstream(resp) => {
                let mut first_sent: u64 = 0;
                let mut first_interrupted = false;
                let mut s = resp.bytes_stream();
                loop {
                    match tokio::time::timeout(Duration::from_secs(8), s.next()).await {
                        Ok(Some(Ok(b))) => {
                            let len = b.len();
                            first_sent += len as u64;
                            meter.record_bytes(len).await;
                            if tx.send(Ok(b)).await.is_err() {
                                return;
                            }
                        }
                        Ok(Some(Err(e))) => {
                            tracing::warn!("Relay 首片流中断，切换断点续传: {}", e);
                            first_interrupted = true;
                            break;
                        }
                        Err(_) => {
                            tracing::warn!("Relay 首片读取超时 8s，切换断点续传");
                            first_interrupted = true;
                            break;
                        }
                        Ok(None) => break,
                    }
                }
                if first_interrupted || start.saturating_add(first_sent) < initial_next_offset {
                    cur_offset = start.saturating_add(first_sent);
                }
            }
        }

        // 2. 无缝续接后续 32MB 分片直到文件末尾
        let mut consecutive_failures: u32 = 0;
        while cur_offset < total_size {
            let mut cached = {
                let mut cache = state.cache.lock().await;
                cache.get_covering(&token, cur_offset)
            };
            if cached.is_none() {
                let wait_deadline = Instant::now() + Duration::from_millis(2500);
                while Instant::now() < wait_deadline {
                    let notified = state.prefetch_notify.notified();
                    let is_inflight = {
                        let inflight = state.inflight_prefetch.lock().await;
                        inflight.contains(&(token.clone(), cur_offset))
                    };
                    if !is_inflight {
                        cached = {
                            let mut cache = state.cache.lock().await;
                            cache.get_covering(&token, cur_offset)
                        };
                        break;
                    }
                    let remain = wait_deadline.saturating_duration_since(Instant::now());
                    let _ = tokio::time::timeout(remain.min(Duration::from_millis(300)), notified).await;
                    cached = {
                        let mut cache = state.cache.lock().await;
                        cache.get_covering(&token, cur_offset)
                    };
                    if cached.is_some() || !state.targets.read().await.contains_key(&token) {
                        break;
                    }
                }
            }
            if let Some(chunk) = cached {
                consecutive_failures = 0;
                state.meter.record_prefetch_hit();
                let slice_start = (cur_offset - chunk.start) as usize;
                let payload = chunk.data.slice(slice_start..);
                if payload.is_empty() {
                    break;
                }
                let advance = payload.len() as u64;
                cur_offset += advance;
                if cur_offset < total_size {
                    spawn_prefetch_window(state.clone(), token.clone(), target.clone(), cur_offset, total_size);
                }
                meter.record_bytes(payload.len()).await;
                if tx.send(Ok(payload)).await.is_err() {
                    return;
                }
                continue;
            }

            let (seg_start, seg_end) = clamp_range(cur_offset, None, Some(total_size));
            let Some((phys_start, phys_end, mapped_v_end)) = target.map_virtual_range(seg_start, seg_end) else {
                break;
            };
            let range_str = format!("bytes={}-{}", phys_start, phys_end);
            let mut up_resp_opt = None;
            let mut last_err = String::new();
            for attempt in 0..3 {
                let up_req = apply_custom_headers(
                    state
                        .client
                        .get(&target.url)
                        .header(header::RANGE, &range_str),
                    &target.headers,
                );
                match tokio::time::timeout(Duration::from_secs(8), up_req.send()).await {
                    Ok(Ok(r)) if r.status().is_success() || r.status() == StatusCode::PARTIAL_CONTENT => {
                        up_resp_opt = Some(r);
                        break;
                    }
                    Ok(Ok(r)) => {
                        last_err = format!("upstream status {}", r.status());
                    }
                    Ok(Err(e)) => {
                        last_err = e.to_string();
                    }
                    Err(_) => {
                        last_err = "upstream connect/header timeout".to_string();
                    }
                }
                if attempt < 2 {
                    tokio::time::sleep(Duration::from_millis(250 * (attempt as u64 + 1))).await;
                }
            }
            let Some(up_resp) = up_resp_opt else {
                let _ = tx
                    .send(Err(std::io::Error::new(std::io::ErrorKind::Other, last_err)))
                    .await;
                return;
            };

            let next_prefetch = mapped_v_end + 1;
            if next_prefetch < total_size {
                spawn_prefetch_window(state.clone(), token.clone(), target.clone(), next_prefetch, total_size);
            }

            let mut received: u64 = 0;
            let mut chunk_interrupted = false;
            let mut s = up_resp.bytes_stream();
            loop {
                match tokio::time::timeout(Duration::from_secs(8), s.next()).await {
                    Ok(Some(Ok(b))) => {
                        received += b.len() as u64;
                        meter.record_bytes(b.len()).await;
                        if tx.send(Ok(b)).await.is_err() {
                            return;
                        }
                    }
                    Ok(Some(Err(e))) => {
                        tracing::warn!("Relay 分段流中断 (offset={}+{}): {}", cur_offset, received, e);
                        chunk_interrupted = true;
                        break;
                    }
                    Err(_) => {
                        tracing::warn!("Relay 分段读取超时 8s (offset={}+{})，重连续传", cur_offset, received);
                        chunk_interrupted = true;
                        break;
                    }
                    Ok(None) => break,
                }
            }
            if received > 0 {
                cur_offset += received;
                consecutive_failures = 0;
            } else if chunk_interrupted {
                consecutive_failures += 1;
                if consecutive_failures >= 3 {
                    let _ = tx
                        .send(Err(std::io::Error::new(
                            std::io::ErrorKind::TimedOut,
                            "relay upstream stalled repeatedly",
                        )))
                        .await;
                    return;
                }
                tokio::time::sleep(Duration::from_millis(250)).await;
            } else {
                break;
            }
        }
    });

    let stream = futures_util::stream::unfold(rx, |mut rx| async move {
        rx.recv().await.map(|item| (item, rx))
    });

    let remaining = total_size.saturating_sub(start);
    let mut resp = Response::new(Body::from_stream(stream));
    *resp.status_mut() = if client_requested_range {
        StatusCode::PARTIAL_CONTENT
    } else {
        StatusCode::OK
    };
    resp.headers_mut()
        .insert(header::ACCEPT_RANGES, HeaderValue::from_static("bytes"));
    if let Ok(v) = HeaderValue::from_str(content_type) {
        resp.headers_mut().insert(header::CONTENT_TYPE, v);
    }
    if let Ok(v) = HeaderValue::from_str(&remaining.to_string()) {
        resp.headers_mut().insert(header::CONTENT_LENGTH, v);
    }
    if client_requested_range {
        let cr = format!("bytes {}-{}/{}", start, total_size.saturating_sub(1), total_size);
        if let Ok(v) = HeaderValue::from_str(&cr) {
            resp.headers_mut().insert(header::CONTENT_RANGE, v);
        }
    }
    resp
}

fn build_partial_response(
    payload: Bytes,
    start: u64,
    end: u64,
    total_size: Option<u64>,
    content_type: &str,
) -> Response {
    let len = payload.len();
    let mut resp = Response::new(Body::from(payload));
    *resp.status_mut() = StatusCode::PARTIAL_CONTENT;
    resp.headers_mut()
        .insert(header::ACCEPT_RANGES, HeaderValue::from_static("bytes"));
    if let Ok(v) = HeaderValue::from_str(content_type) {
        resp.headers_mut().insert(header::CONTENT_TYPE, v);
    }
    if let Ok(v) = HeaderValue::from_str(&len.to_string()) {
        resp.headers_mut().insert(header::CONTENT_LENGTH, v);
    }
    let total_str = total_size
        .map(|t| t.to_string())
        .unwrap_or_else(|| "*".to_string());
    if let Ok(v) = HeaderValue::from_str(&format!("bytes {}-{}/{}", start, end, total_str)) {
        resp.headers_mut().insert(header::CONTENT_RANGE, v);
    }
    resp
}
fn spawn_prefetch_window(state: RelayState, token: String, target: StreamTarget, start_offset: u64, total_size: u64) {
    for i in 0..PARALLEL_PREFETCH_COUNT { let off = start_offset + (i as u64) * SUBSEQUENT_CHUNK_SIZE; if off < total_size { spawn_prefetch(state.clone(), token.clone(), target.clone(), off, total_size); } } }

fn spawn_prefetch(
    state: RelayState,
    token: String,
    target: StreamTarget,
    offset: u64,
    total_size: u64,
) {
    if offset >= total_size {
        return;
    }

    tokio::spawn(async move {
        {
            let cache = state.cache.lock().await;
            if cache.has_offset(&token, offset) {
                return;
            }
        }
        {
            let mut inflight = state.inflight_prefetch.lock().await;
            if !inflight.insert((token.clone(), offset)) {
                return;
            }
        }

        let (start, end) = clamp_range(offset, None, Some(total_size));
        let Some((phys_start, phys_end, _)) = target.map_virtual_range(start, end) else {
            state.inflight_prefetch.lock().await.remove(&(token, offset));
            return;
        };
        let range_str = format!("bytes={}-{}", phys_start, phys_end);
        let is_virtual = target.virtual_extents.is_some();
        let mut fetched = None;
        for attempt in 0..2 {
            let req = apply_custom_headers(state.client.get(&target.url).header(header::RANGE, &range_str), &target.headers);
            let attempt_res: anyhow::Result<_> = async {
                let resp = tokio::time::timeout(Duration::from_secs(8), req.send()).await.map_err(|_| anyhow::anyhow!("prefetch send timeout"))??;
                if resp.status() != StatusCode::PARTIAL_CONTENT && !resp.status().is_success() {
                    anyhow::bail!("status {}", resp.status());
                }
                let ct = if is_virtual {
                    target.content_type.clone()
                } else {
                    resp.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()).unwrap_or(&target.content_type).to_string()
                };
                let bytes = tokio::time::timeout(Duration::from_secs(12), resp.bytes()).await.map_err(|_| anyhow::anyhow!("prefetch read timeout"))??;
                Ok((ct, bytes))
            }.await;
            match attempt_res {
                Ok(pair) => { fetched = Some(pair); break; }
                Err(_) if attempt == 0 => { tokio::time::sleep(Duration::from_millis(300)).await; }
                Err(_) => {}
            }
        }
        let result = async {
            let Some((ct, bytes)) = fetched else { return Ok::<(), anyhow::Error>(()); };
            state.meter.record_bytes(bytes.len()).await;

            // 若在下载期间已经切集（token 失效），则直接丢弃
            if !state.targets.read().await.contains_key(&token) {
                return Ok(());
            }
            let actual_end = start + bytes.len().saturating_sub(1) as u64;
            let mut cache = state.cache.lock().await;
            cache.insert(CachedChunk {
                token: token.clone(),
                start,
                end: actual_end,
                total_size: Some(total_size),
                content_type: ct,
                data: bytes,
            });
            Ok(())
        }
        .await;

        if let Err(e) = result {
            tracing::debug!("后台预读忽略错误: {}", e);
        }

        state.inflight_prefetch.lock().await.remove(&(token, offset));
        state.prefetch_notify.notify_waiters();
    });
}

#[cfg(test)]
mod tests {
    use super::*;
    use axum::routing::get as axum_get;

    #[test]
    fn test_clamp_range_8mb_first_and_32mb_subsequent() {
        // 首段从 0 开始，无论请求多大都夹取为 8MB
        assert_eq!(clamp_range(0, None, None), (0, FIRST_CHUNK_SIZE - 1));
        assert_eq!(
            clamp_range(0, Some(100 * 1024 * 1024), Some(200 * 1024 * 1024)),
            (0, FIRST_CHUNK_SIZE - 1)
        );
        // 后续段从 8MB 开始，夹取为 32MB
        assert_eq!(
            clamp_range(FIRST_CHUNK_SIZE, None, Some(200 * 1024 * 1024)),
            (
                FIRST_CHUNK_SIZE,
                FIRST_CHUNK_SIZE + SUBSEQUENT_CHUNK_SIZE - 1
            )
        );
        // 接近文件末尾时自动截断到 total_size - 1
        assert_eq!(
            clamp_range(FIRST_CHUNK_SIZE, None, Some(FIRST_CHUNK_SIZE + 1024)),
            (FIRST_CHUNK_SIZE, FIRST_CHUNK_SIZE + 1023)
        );
    }

    #[test]
    fn test_prefetch_cache_lru_eviction_and_clear() {
        let mut cache = PrefetchCache::default();
        cache.insert(CachedChunk {
            token: "t1".into(),
            start: 0,
            end: 99,
            total_size: Some(1000),
            content_type: "video/mp4".into(),
            data: Bytes::from(vec![1u8; 100]),
        });
        cache.insert(CachedChunk {
            token: "t1".into(),
            start: 100,
            end: 199,
            total_size: Some(1000),
            content_type: "video/mp4".into(),
            data: Bytes::from(vec![2u8; 100]),
        });
        assert_eq!(cache.len(), 2);

        // 访问第一片使其变成最新（LRU 保留第一片，淘汰第二片）
        assert!(cache.get_covering("t1", 50).is_some());
        for i in 2..=MAX_PREFETCH_CHUNKS as u64 { cache.insert(CachedChunk { token: "t1".into(), start: i * 100, end: i * 100 + 99, total_size: Some(2000), content_type: "video/mp4".into(), data: Bytes::from(vec![(i + 1) as u8; 100]), }); } assert_eq!(cache.len(), MAX_PREFETCH_CHUNKS);
        assert!(cache.has_offset("t1", 50));
        assert!(!cache.has_offset("t1", 150));

        // 切集清零
        cache.clear_all();
        assert_eq!(cache.len(), 0);
        assert_eq!(cache.total_bytes(), 0);
    }

    #[tokio::test]
    async fn test_relay_end_to_end_8mb_32mb_prefetch_and_headers() {
        // 构造 20MB 模拟上游视频文件（首段 8MB，后续 12MB 会被预读）
        let total_len: usize = 20 * 1024 * 1024;
        let payload: Arc<Vec<u8>> = Arc::new((0..total_len).map(|i| (i % 251) as u8).collect());
        let seen_ua = Arc::new(Mutex::new(String::new()));

        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let up_port = listener.local_addr().unwrap().port();
        let payload_c = payload.clone();
        let seen_ua_c = seen_ua.clone();

        let mock_app = Router::new().route(
            "/video.mp4",
            axum_get(move |headers: HeaderMap| {
                let data = payload_c.clone();
                let ua_slot = seen_ua_c.clone();
                async move {
                    if let Some(ua) = headers.get(header::USER_AGENT).and_then(|v| v.to_str().ok()) {
                        *ua_slot.lock().await = ua.to_string();
                    }
                    let range = parse_range_header(
                        headers.get(header::RANGE).and_then(|v| v.to_str().ok()),
                    );
                    let (s, e) = match range {
                        Some((start, end)) => (
                            start as usize,
                            end.unwrap_or(data.len() as u64 - 1)
                                .min(data.len() as u64 - 1) as usize,
                        ),
                        None => (0, data.len() - 1),
                    };
                    let slice = Bytes::copy_from_slice(&data[s..=e]);
                    build_partial_response(
                        slice,
                        s as u64,
                        e as u64,
                        Some(data.len() as u64),
                        "video/mp4",
                    )
                }
            }),
        );
        tokio::spawn(async move {
            let _ = axum::serve(listener, mock_app).await;
        });

        let client = Client::new();
        let relay = RelayServer::start(client.clone()).await.unwrap();

        let mut custom_headers = HashMap::new();
        custom_headers.insert("User-Agent".to_string(), "SolisQuarkTest/1.0".to_string());
        let relay_url = relay
            .register_stream(format!("http://127.0.0.1:{}/video.mp4", up_port), custom_headers)
            .await;

        // 1. 闭区间请求 0-(8MB-1)：验证首段 8MB 夹取与自定义 Header 透传
        let r1 = client
            .get(&relay_url)
            .header(header::RANGE, format!("bytes=0-{}", FIRST_CHUNK_SIZE - 1))
            .send()
            .await
            .unwrap();
        assert_eq!(r1.status(), StatusCode::PARTIAL_CONTENT);
        let b1 = r1.bytes().await.unwrap();
        assert_eq!(b1.len() as u64, FIRST_CHUNK_SIZE);
        assert_eq!(&b1[..16], &payload[..16]);
        assert_eq!(*seen_ua.lock().await, "SolisQuarkTest/1.0");

        // 等待后台预读完成（最多等 2 秒）
        for _ in 0..40 {
            if relay.stats().await.cached_chunks > 0 {
                break;
            }
            tokio::time::sleep(Duration::from_millis(50)).await;
        }
        assert!(relay.stats().await.cached_chunks >= 1);

        // 2. 开区间请求 8MB 起始位置，应该命中预读缓存并无缝续传到文件末尾
        let r2 = client
            .get(&relay_url)
            .header(header::RANGE, format!("bytes={}-", FIRST_CHUNK_SIZE))
            .send()
            .await
            .unwrap();
        assert_eq!(r2.status(), StatusCode::PARTIAL_CONTENT);
        let b2 = r2.bytes().await.unwrap();
        assert_eq!(b2.len(), total_len - FIRST_CHUNK_SIZE as usize);
        assert_eq!(&b2[..16], &payload[FIRST_CHUNK_SIZE as usize..FIRST_CHUNK_SIZE as usize + 16]);
        assert!(relay.stats().await.prefetch_hits >= 1);

        // 3. 开区间从 0 开始应无缝拼完全部字节（避免 mpv 播完前 8MB 误判 EOF 循环前 3 秒）
        let r3 = client
            .get(&relay_url)
            .header(header::RANGE, "bytes=0-")
            .send()
            .await
            .unwrap();
        assert_eq!(r3.status(), StatusCode::PARTIAL_CONTENT);
        let b3 = r3.bytes().await.unwrap();
        assert_eq!(b3.len(), total_len);
        assert_eq!(&b3[total_len - 16..], &payload[total_len - 16..]);

        // 3. 切集自动释放全部预读缓存
        relay.clear_session().await;
        let stats_after = relay.stats().await;
        assert_eq!(stats_after.cached_chunks, 0);
        assert_eq!(stats_after.cached_bytes, 0);
        assert_eq!(stats_after.prefetch_hits, 0);
    }

    #[test]
    fn test_parse_image_proxy_target_strips_tvbox_headers() {
        let (u1, h1) = parse_image_proxy_target(
            "https://img.example.com/a.webp@Referer=https://site.test/@User-Agent=CustomUA",
        )
        .unwrap();
        assert_eq!(u1, "https://img.example.com/a.webp");
        assert_eq!(h1.get("referer").map(String::as_str), Some("https://site.test/"));
        assert_eq!(h1.get("user-agent").map(String::as_str), Some("CustomUA"));

        let (u2, h2) = parse_image_proxy_target("https://img9.doubanio.com/view/photo/s_ratio_poster/public/p123.jpg").unwrap();
        assert_eq!(u2, "https://img9.doubanio.com/view/photo/s_ratio_poster/public/p123.jpg");
        assert_eq!(h2.get("referer").map(String::as_str), Some("https://movie.douban.com/"));
    }

    fn write_udf_tag(sec: &mut [u8], tag_id: u16, desc_ver: u16) {
        sec[0..2].copy_from_slice(&tag_id.to_le_bytes());
        sec[2..4].copy_from_slice(&desc_ver.to_le_bytes());
        let sum: u32 = sec[0..4].iter().chain(sec[5..16].iter()).map(|&b| b as u32).sum();
        sec[4] = (sum & 0xff) as u8;
    }

    #[test]
    fn test_parse_udf_main_stream_extents_single_and_multi_extent() {
        let mut img = vec![0u8; 0x30000];
        img[0x8001..0x8006].copy_from_slice(b"BEA01");

        // Partition Descriptor Tag 5 at sector 34 (0x11000): part 0 starts at sector 288
        {
            let sec = &mut img[0x11000..0x11800];
            sec[22..24].copy_from_slice(&0u16.to_le_bytes());
            sec[188..192].copy_from_slice(&288u32.to_le_bytes());
            sec[192..196].copy_from_slice(&2_000_000u32.to_le_bytes());
            write_udf_tag(sec, 5, 3);
        }

        // Tag 266 Extended File Entry at 0x20000: ftype=249, LongAD (ad_type=1) with 2 extents
        let info_len: u64 = 1_200_000_000;
        {
            let sec = &mut img[0x20000..0x20800];
            sec[27] = 249;
            sec[34..36].copy_from_slice(&1u16.to_le_bytes());
            sec[56..64].copy_from_slice(&info_len.to_le_bytes());
            sec[208..212].copy_from_slice(&0u32.to_le_bytes()); // l_ea
            sec[212..216].copy_from_slice(&32u32.to_le_bytes()); // l_ad = 2 * 16
            // Extent 0: 800_000_000 bytes at lbn 160 -> abs (288+160)*2048 = 0xe0000
            sec[216..220].copy_from_slice(&800_000_000u32.to_le_bytes());
            sec[220..224].copy_from_slice(&160u32.to_le_bytes());
            sec[224..226].copy_from_slice(&0u16.to_le_bytes());
            // Extent 1: 400_000_000 bytes at lbn 500_000
            sec[232..236].copy_from_slice(&400_000_000u32.to_le_bytes());
            sec[236..240].copy_from_slice(&500_000u32.to_le_bytes());
            sec[240..242].copy_from_slice(&0u16.to_le_bytes());
            write_udf_tag(sec, 266, 3);
        }

        let total_iso = 2_000_000_000u64;
        let exts = parse_udf_main_stream_extents(&[(0, &img)], total_iso).expect("should parse UDF extents");
        assert_eq!(exts.len(), 2);
        assert_eq!(
            exts[0],
            StreamExtent {
                virtual_start: 0,
                physical_start: 0xe0000,
                len: 800_000_000,
            }
        );
        assert_eq!(
            exts[1],
            StreamExtent {
                virtual_start: 800_000_000,
                physical_start: (288 + 500_000) * 2048,
                len: 400_000_000,
            }
        );
    }

    #[tokio::test]
    async fn test_relay_iso_virtual_extent_streaming() {
        let mut iso = vec![0u8; 0x300000]; // 3 MiB simulated BD-ISO
        iso[0x8001..0x8006].copy_from_slice(b"BEA01");
        {
            let sec = &mut iso[0x11000..0x11800];
            sec[22..24].copy_from_slice(&0u16.to_le_bytes());
            sec[188..192].copy_from_slice(&288u32.to_le_bytes());
            sec[192..196].copy_from_slice(&2000u32.to_le_bytes());
            write_udf_tag(sec, 5, 3);
        }
        // Main .m2ts at abs (288 + 160)*2048 = 0xe0000, len = 2_000_000 bytes
        let m2ts_len = 2_000_000u64;
        {
            let sec = &mut iso[0x20000..0x20800];
            sec[27] = 249;
            sec[34..36].copy_from_slice(&1u16.to_le_bytes());
            sec[56..64].copy_from_slice(&m2ts_len.to_le_bytes());
            sec[208..212].copy_from_slice(&0u32.to_le_bytes());
            sec[212..216].copy_from_slice(&16u32.to_le_bytes());
            sec[216..220].copy_from_slice(&(m2ts_len as u32).to_le_bytes());
            sec[220..224].copy_from_slice(&160u32.to_le_bytes());
            sec[224..226].copy_from_slice(&0u16.to_le_bytes());
            write_udf_tag(sec, 266, 3);
        }
        // Fill 0xe0000.. with BDAV 192-byte TS packets (0x47 at +4)
        for p in 0..(m2ts_len as usize / 192) {
            let base = 0xe0000 + p * 192;
            iso[base] = (p & 0xff) as u8;
            iso[base + 4] = 0x47;
            iso[base + 5] = ((p >> 8) & 0xff) as u8;
        }

        let payload = Arc::new(iso);
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let up_port = listener.local_addr().unwrap().port();
        let data_c = payload.clone();
        let app = Router::new().route(
            "/movie.iso",
            axum_get(move |headers: HeaderMap| {
                let data = data_c.clone();
                async move {
                    let range = parse_range_header(
                        headers.get(header::RANGE).and_then(|v| v.to_str().ok()),
                    );
                    let (s, e) = match range {
                        Some((start, end)) => (
                            start as usize,
                            end.unwrap_or(data.len() as u64 - 1)
                                .min(data.len() as u64 - 1) as usize,
                        ),
                        None => (0, data.len() - 1),
                    };
                    build_partial_response(
                        Bytes::copy_from_slice(&data[s..=e]),
                        s as u64,
                        e as u64,
                        Some(data.len() as u64),
                        "application/x-iso9660-image",
                    )
                }
            }),
        );
        tokio::spawn(async move {
            let _ = axum::serve(listener, app).await;
        });

        let client = Client::new();
        let relay = RelayServer::start(client.clone()).await.unwrap();
        let relay_url = relay
            .register_stream_with_hint(
                format!("http://127.0.0.1:{}/movie.iso", up_port),
                HashMap::new(),
                true,
            )
            .await;

        let head = client.head(&relay_url).send().await.unwrap();
        assert_eq!(head.status(), StatusCode::OK);
        assert_eq!(
            head.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
            Some("video/mp2t")
        );
        assert_eq!(
            head.headers().get(header::CONTENT_LENGTH).and_then(|v| v.to_str().ok()),
            Some("2000000")
        );

        let full = client
            .get(&relay_url)
            .header(header::RANGE, "bytes=0-")
            .send()
            .await
            .unwrap();
        assert_eq!(
            full.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()),
            Some("video/mp2t")
        );
        let bytes = full.bytes().await.unwrap();
        assert_eq!(bytes.len(), m2ts_len as usize);
        assert_eq!(bytes[4], 0x47);
        assert_eq!(&bytes[..], &payload[0xe0000..0xe0000 + m2ts_len as usize]);

        let mid = client
            .get(&relay_url)
            .header(header::RANGE, "bytes=192-383")
            .send()
            .await
            .unwrap();
        assert_eq!(mid.status(), StatusCode::PARTIAL_CONTENT);
        let mid_bytes = mid.bytes().await.unwrap();
        assert_eq!(mid_bytes.len(), 192);
        assert_eq!(mid_bytes[4], 0x47);
        assert_eq!(&mid_bytes[..], &payload[0xe0000 + 192..0xe0000 + 384]);
    }
}
