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
use tokio::sync::{Mutex, RwLock};
use uuid::Uuid;

/// 首段 8MB：极速起播，避免单连接限速卡死首帧
pub const FIRST_CHUNK_SIZE: u64 = 2 * 1024 * 1024;
/// 后续分段 32MB：单连接限速分段拉取与后台预读块大小
pub const SUBSEQUENT_CHUNK_SIZE: u64 = 4 * 1024 * 1024;
/// 最多 2 片（2 × 32MB = 64MB）LRU 内存预读缓存
pub const MAX_PREFETCH_CHUNKS: usize = 12;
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

#[derive(Clone)]
struct StreamTarget {
    url: String,
    headers: HashMap<String, String>,
    total_size: Option<u64>,
    content_type: String,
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
        self.clear_session().await;
        let token = Uuid::new_v4().simple().to_string();
        let target = StreamTarget {
            url,
            headers,
            total_size: None,
            content_type: "video/mp4".to_string(),
        };
        self.state.targets.write().await.insert(token.clone(), target);
        format!("http://127.0.0.1:{}/stream/{}", self.port, token)
    }

    /// 停止或切集时立即释放所有预读内存与目标
    pub async fn clear_session(&self) {
        self.state.targets.write().await.clear();
        self.state.cache.lock().await.clear_all();
        self.state.inflight_prefetch.lock().await.clear();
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

    // 2. 未命中缓存：按首段 8MB / 后续 32MB 夹取向上游请求
    let (clamped_start, clamped_end) = clamp_range(start, req_end, target.total_size);
    let range_str = format!("bytes={}-{}", clamped_start, clamped_end);

    let up_req = apply_custom_headers(
        state
            .client
            .get(&target.url)
            .header(header::RANGE, &range_str),
        &target.headers,
    );

    let up_resp = match up_req.send().await {
        Ok(r) => r,
        Err(e) => {
            tracing::warn!("Relay 上游请求失败: {}", e);
            return StatusCode::BAD_GATEWAY.into_response();
        }
    };

    let up_status = up_resp.status();
    if !up_status.is_success() && up_status != StatusCode::PARTIAL_CONTENT {
        return StatusCode::from_u16(up_status.as_u16())
            .unwrap_or(StatusCode::BAD_GATEWAY)
            .into_response();
    }

    let raw_ct = up_resp
        .headers()
        .get(header::CONTENT_TYPE)
        .and_then(|v| v.to_str().ok())
        .unwrap_or(&target.content_type);
    let ct = if raw_ct.to_ascii_lowercase().contains("iso") {
        "application/octet-stream".to_string()
    } else {
        raw_ct.to_string()
    };

    let total_size = parse_content_range_total(
        up_resp
            .headers()
            .get(header::CONTENT_RANGE)
            .and_then(|v| v.to_str().ok()),
    )
    .or(target.total_size);

    let content_length = up_resp
        .headers()
        .get(header::CONTENT_LENGTH)
        .and_then(|v| v.to_str().ok())
        .and_then(|s| s.parse::<u64>().ok());

    if total_size.is_some() {
        if let Some(entry) = state.targets.write().await.get_mut(&token) {
            entry.total_size = total_size;
            entry.content_type = ct.clone();
        }
    }

    let first_end = content_length
        .map(|l| clamped_start + l.saturating_sub(1))
        .unwrap_or(clamped_end);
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
                let mut s = resp.bytes_stream();
                while let Some(item) = s.next().await {
                    match item {
                        Ok(b) => {
                            let len = b.len();
                            meter.record_bytes(len).await;
                            if tx.send(Ok(b)).await.is_err() {
                                return;
                            }
                        }
                        Err(e) => {
                            let _ = tx
                                .send(Err(std::io::Error::new(std::io::ErrorKind::Other, e)))
                                .await;
                            return;
                        }
                    }
                }
            }
        }

        // 2. 无缝续接后续 32MB 分片直到文件末尾
        while cur_offset < total_size {
            let cached = {
                let mut cache = state.cache.lock().await;
                cache.get_covering(&token, cur_offset)
            };
            if let Some(chunk) = cached {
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
            let range_str = format!("bytes={}-{}", seg_start, seg_end);
            let up_req = apply_custom_headers(
                state
                    .client
                    .get(&target.url)
                    .header(header::RANGE, &range_str),
                &target.headers,
            );
            let up_resp = match up_req.send().await {
                Ok(r) if r.status().is_success() || r.status() == StatusCode::PARTIAL_CONTENT => r,
                Ok(r) => {
                    let _ = tx
                        .send(Err(std::io::Error::new(
                            std::io::ErrorKind::Other,
                            format!("upstream status {}", r.status()),
                        )))
                        .await;
                    return;
                }
                Err(e) => {
                    let _ = tx
                        .send(Err(std::io::Error::new(std::io::ErrorKind::Other, e)))
                        .await;
                    return;
                }
            };

            let next_prefetch = seg_end + 1;
            if next_prefetch < total_size {
                spawn_prefetch_window(state.clone(), token.clone(), target.clone(), next_prefetch, total_size);
            }

            let mut received: u64 = 0;
            let mut s = up_resp.bytes_stream();
            while let Some(item) = s.next().await {
                match item {
                    Ok(b) => {
                        received += b.len() as u64;
                        meter.record_bytes(b.len()).await;
                        if tx.send(Ok(b)).await.is_err() {
                            return;
                        }
                    }
                    Err(e) => {
                        let _ = tx
                            .send(Err(std::io::Error::new(std::io::ErrorKind::Other, e)))
                            .await;
                        return;
                    }
                }
            }
            if received == 0 {
                break;
            }
            cur_offset += received;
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
        let range_str = format!("bytes={}-{}", start, end);
    let mut fetched = None; for attempt in 0..2 { let req = apply_custom_headers(state.client.get(&target.url).header(header::RANGE, &range_str), &target.headers); let attempt_res: anyhow::Result<_> = async { let resp = req.send().await?; if resp.status() != StatusCode::PARTIAL_CONTENT && !resp.status().is_success() { anyhow::bail!("status {}", resp.status()); } let ct = resp.headers().get(header::CONTENT_TYPE).and_then(|v| v.to_str().ok()).unwrap_or(&target.content_type).to_string(); let bytes = resp.bytes().await?; Ok((ct, bytes)) }.await; match attempt_res { Ok(pair) => { fetched = Some(pair); break; } Err(_) if attempt == 0 => { tokio::time::sleep(Duration::from_millis(300)).await; } Err(_) => {} } } let result = async { let Some((ct, bytes)) = fetched else { return Ok::<(), anyhow::Error>(()); };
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
}
