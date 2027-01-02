use crate::models::{
    AppSettings, FavoriteRecord, HistoryRecord, LiveSource, ParseEndpoint, SourceSite,
    SubscriptionRecord,
};
use anyhow::{Context, Result};
use chrono::Utc;
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use tokio::sync::RwLock;

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(default)]
struct PersistedData {
    pub settings: AppSettings,
    pub sources: Vec<SourceSite>,
    pub lives: Vec<LiveSource>,
    pub parses: Vec<ParseEndpoint>,
    pub history: Vec<HistoryRecord>,
    pub favorites: Vec<FavoriteRecord>,
    #[serde(default)]
    pub subscriptions: Vec<SubscriptionRecord>,
}

/// 本地持久化存储（原子写入 JSON，支持便携模式与系统配置目录）
pub struct LocalStore {
    file_path: PathBuf,
    data: RwLock<PersistedData>,
}
fn is_music_source_site(s: &SourceSite) -> bool {
    let id_l = s.id.to_ascii_lowercase();
    let api_l = s.api.to_ascii_lowercase();
    let grp = s.group_name.as_deref().map(str::trim).unwrap_or("");
    let grp_l = grp.to_ascii_lowercase();
    id_l.starts_with("lx_")
        || id_l.contains("_lx_")
        || id_l.contains("lx_music")
        || id_l.contains("solis_lx")
        || api_l.contains("solis_lx_")
        || grp == "音乐音源"
        || grp_l.starts_with("音乐·")
        || grp_l.starts_with("music·")
}

fn strip_url_query(url: &str) -> &str {
    url.trim().split(['?', '#']).next().unwrap_or(url.trim()).trim_end_matches('/')
}

fn normalize_music_source_base_name(raw: &str) -> String {
    let mut s = raw
        .trim()
        .trim_start_matches(|c: char| matches!(c, '🎵' | '🎶' | '🎧' | '🎼' | '✨' | '🔥' | '💎' | '⭐' | '🌟' | ' '))
        .to_ascii_lowercase();
    for prefix in ["音乐·", "音乐-", "音乐_", "音乐 ", "音源·", "音源-", "落雪·", "洛雪·", "lx·", "lx-", "lx_"] {
        if let Some(rest) = s.strip_prefix(prefix) {
            let trimmed = rest.trim();
            if !trimmed.is_empty() {
                s = trimmed.to_string();
            }
        }
    }
    // 去除括号内包含版本号或日期的片段，如 (v1.2.3) / 【20260101】 / (1.0.7修复版)
    let mut cleaned = String::with_capacity(s.len());
    let chars: Vec<char> = s.chars().collect();
    let mut i = 0usize;
    while i < chars.len() {
        let c = chars[i];
        let close = match c {
            '(' => Some(')'),
            '（' => Some('）'),
            '[' => Some(']'),
            '【' => Some('】'),
            _ => None,
        };
        if let Some(end_ch) = close {
            if let Some(rel_end) = chars[i + 1..].iter().position(|&x| x == end_ch) {
                let inner: String = chars[i + 1..i + 1 + rel_end].iter().collect();
                let inner_t = inner.trim();
                let has_digit = inner_t.chars().any(|ch| ch.is_ascii_digit());
                let is_ver_tag = has_digit
                    || inner_t.contains("修复")
                    || inner_t.contains("更新")
                    || inner_t.contains("最新")
                    || inner_t.contains("测试");
                if is_ver_tag {
                    i += rel_end + 2;
                    cleaned.push(' ');
                    continue;
                }
            }
        }
        cleaned.push(c);
        i += 1;
    }
    s = cleaned;

    let is_version_token = |tok: &str| -> bool {
        let t = tok.trim();
        if t.is_empty() {
            return true;
        }
        if matches!(t, "修复版" | "最新版" | "更新版" | "测试版" | "正式版" | "fix" | "beta" | "alpha" | "latest" | "update") {
            return true;
        }
        let rest = t
            .strip_prefix("ver")
            .or_else(|| t.strip_prefix('v'))
            .or_else(|| t.strip_prefix('r'))
            .unwrap_or(t);
        let starts_digit = rest.chars().next().is_some_and(|ch| ch.is_ascii_digit());
        if !starts_digit {
            return false;
        }
        // 纯版本号（如 v1.2.3 / 1.0.7 / v2 / 20260101 / v1.2-beta）
        rest.chars().all(|ch| ch.is_ascii_alphanumeric() || ch == '.' || ch == '-' || ch == '_')
            && (t.starts_with('v') || t.starts_with("ver") || rest.contains('.') || rest.len() >= 6)
    };

    let mut kept: Vec<String> = Vec::new();
    for raw_tok in s.split(|c: char| c.is_whitespace() || matches!(c, '-' | '_' | '·' | '/' | '|')) {
        let tok = raw_tok.trim();
        if tok.is_empty() || is_version_token(tok) {
            continue;
        }
        // 剥离紧贴在名称末尾的版本号，如 "六音音源v1.2.1" / "ikun音源1.0.7"
        let mut trimmed_tok = tok.to_string();
        for suffix in ["修复版", "最新版", "更新版", "测试版", "正式版"] {
            if trimmed_tok.ends_with(suffix) && trimmed_tok.len() > suffix.len() {
                trimmed_tok.truncate(trimmed_tok.len() - suffix.len());
            }
        }
        // 剥离末尾的 v\d+(.\d+)* 或 \d+.\d+(.\d+)*
        let bytes = trimmed_tok.as_bytes();
        let mut cut = trimmed_tok.len();
        while cut > 0 {
            let ch = bytes[cut - 1] as char;
            if ch.is_ascii_digit() || ch == '.' {
                cut -= 1;
            } else {
                break;
            }
        }
        if cut < trimmed_tok.len() {
            let num_part = &trimmed_tok[cut..];
            let has_v_prefix = cut > 0 && matches!(bytes[cut - 1] as char, 'v' | 'V');
            if (has_v_prefix || num_part.contains('.') || num_part.len() >= 6) && cut > 0 {
                let new_end = if has_v_prefix { cut - 1 } else { cut };
                if new_end > 0 {
                    trimmed_tok.truncate(new_end);
                }
            }
        }
        let t = trimmed_tok.trim();
        if !t.is_empty() {
            kept.push(t.to_string());
        }
    }
    kept.join("")
        .chars()
        .filter(|c| !c.is_whitespace() && !matches!(c, '(' | ')' | '（' | '）' | '[' | ']' | '【' | '】' | '-' | '_' | '·' | '.' | ':' | '：'))
        .collect()
}

impl LocalStore {
    /// 从指定文件路径加载或初始化本地存储
    pub async fn load_or_init(file_path: impl AsRef<Path>) -> Result<Self> {
        let file_path = file_path.as_ref().to_path_buf();
        if let Some(parent) = file_path.parent() {
            tokio::fs::create_dir_all(parent)
                .await
                .with_context(|| format!("创建数据目录失败: {}", parent.display()))?;
        }

        let mut data = if file_path.exists() {
            let raw = tokio::fs::read_to_string(&file_path)
                .await
                .with_context(|| format!("读取数据文件失败: {}", file_path.display()))?;
            if raw.trim().is_empty() {
                PersistedData::default()
            } else {
                serde_json::from_str::<PersistedData>(&raw).unwrap_or_default()
            }
        } else {
            let initial = PersistedData::default();
            Self::write_atomic(&file_path, &initial).await?;
            initial
        };

        if Self::heal_portable_source_apis(&mut data.sources) {
            let _ = Self::write_atomic(&file_path, &data).await;
        }

        Ok(Self {
            file_path,
            data: RwLock::new(data),
        })
    }

    /// 仅修复旧备份中被写成其他设备临时缓存路径（`solis_lx_*.js`）的在线洛雪音源：
    /// 绝不触碰 `csp_*`、`spider_jar`、`spider_catpaw` 或 `.json` 订阅源的 `api`。
    fn heal_portable_source_apis(sources: &mut [SourceSite]) -> bool {
        let mut changed = false;
        for src in sources.iter_mut() {
            if src.source_type != "spider_js" {
                continue;
            }
            let api_trim = src.api.trim();
            if api_trim.is_empty()
                || api_trim.starts_with("http://")
                || api_trim.starts_with("https://")
                || api_trim.starts_with("csp_")
            {
                continue;
            }
            let is_lx_source = src.id.starts_with("lx_") || api_trim.contains("solis_lx_");
            if !is_lx_source {
                continue;
            }
            let Some(base) = src.base_url.as_deref().map(str::trim) else {
                continue;
            };
            if !(base.starts_with("http://") || base.starts_with("https://")) {
                continue;
            }
            let looks_like_local_path = api_trim.starts_with('/')
                || api_trim.starts_with("file://")
                || api_trim.contains("solis_lx_")
                || (api_trim.len() >= 3
                    && api_trim.as_bytes()[0].is_ascii_alphabetic()
                    && api_trim.as_bytes()[1] == b':'
                    && (api_trim.as_bytes()[2] == b'\\' || api_trim.as_bytes()[2] == b'/'));
            if looks_like_local_path {
                src.api = base.to_string();
                changed = true;
            }
        }
        changed
    }

    pub fn file_path(&self) -> &Path {
        &self.file_path
    }

    async fn write_atomic(path: &Path, data: &PersistedData) -> Result<()> {
        if let Some(parent) = path.parent() {
            tokio::fs::create_dir_all(parent).await?;
        }
        let json = serde_json::to_string_pretty(data)?;
        let tmp_path = path.with_extension("json.tmp");
        tokio::fs::write(&tmp_path, json.as_bytes()).await?;
        if path.exists() {
            let _ = tokio::fs::remove_file(path).await;
        }
        tokio::fs::rename(&tmp_path, path).await?;
        Ok(())
    }

    async fn flush_locked(&self, guard: &PersistedData) -> Result<()> {
        Self::write_atomic(&self.file_path, guard).await
    }

    // ---- Settings ----

    pub async fn get_settings(&self) -> AppSettings {
        self.data.read().await.settings.clone()
    }

    pub async fn save_settings(&self, settings: AppSettings) -> Result<AppSettings> {
        let mut guard = self.data.write().await;
        guard.settings = settings.clone();
        self.flush_locked(&guard).await?;
        Ok(settings)
    }

    // ---- Sources ----

    pub async fn list_sources(&self) -> Vec<SourceSite> {
        self.data.read().await.sources.clone()
    }

    pub async fn upsert_sources(&self, incoming: Vec<SourceSite>) -> Result<Vec<SourceSite>> {
        let mut guard = self.data.write().await;
        for src in incoming {
            let normalized_api = src.api.trim().trim_end_matches('/').to_string();
            if normalized_api.is_empty() {
                continue;
            }
            let incoming_group = src
                .group_name
                .as_deref()
                .map(str::trim)
                .unwrap_or("");
            let scoped_id = if incoming_group.is_empty() || src.id.starts_with(&format!("{}::", incoming_group)) {
                src.id.clone()
            } else {
                format!("{}::{}", incoming_group, src.id)
            };
            let is_spider = src.is_spider();
            let is_music = is_music_source_site(&src);
            let incoming_music_key = if is_music {
                normalize_music_source_base_name(&src.name)
            } else {
                String::new()
            };

            // 仅在同一订阅分组内执行更新覆盖；不同订阅分组的同名线路互不覆盖
            let existing_idx = guard.sources.iter().position(|s| {
                if is_music && is_music_source_site(s) {
                    if s.id == src.id || s.id == scoped_id {
                        return true;
                    }
                    let existing_api_base = strip_url_query(&s.api);
                    let incoming_api_base = strip_url_query(&normalized_api);
                    if !existing_api_base.is_empty()
                        && existing_api_base.eq_ignore_ascii_case(incoming_api_base)
                    {
                        return true;
                    }
                    if let (Some(eb), Some(ib)) = (s.base_url.as_deref(), src.base_url.as_deref()) {
                        let eb_clean = strip_url_query(eb);
                        let ib_clean = strip_url_query(ib);
                        if !eb_clean.is_empty() && eb_clean.eq_ignore_ascii_case(ib_clean) {
                            return true;
                        }
                    }
                    if !incoming_music_key.is_empty() {
                        let existing_key = normalize_music_source_base_name(&s.name);
                        if !existing_key.is_empty() && existing_key == incoming_music_key {
                            return true;
                        }
                    }
                    return false;
                }
                let s_group = s.group_name.as_deref().map(str::trim).unwrap_or("");
                if s_group != incoming_group {
                    return false;
                }
                if is_spider {
                    s.id == src.id || s.id == scoped_id
                } else {
                    s.id == src.id
                        || s.id == scoped_id
                        || (!s.is_spider() && s.api.trim_end_matches('/') == normalized_api)
                }
            });

            if let Some(pos) = existing_idx {
                let matched_id = guard.sources[pos].id.clone();
                {
                    let existing = &mut guard.sources[pos];
                    existing.name = src.name;
                    existing.api = normalized_api;
                    if !is_music {
                        existing.enabled = src.enabled;
                    }
                    existing.source_type = src.source_type;
                    existing.ext = src.ext;
                    existing.jar_url = src.jar_url;
                    existing.jar_md5 = src.jar_md5;
                    existing.searchable = src.searchable;
                    existing.quick_search = src.quick_search;
                    existing.base_url = src.base_url;
                    if src.group_name.is_some() {
                        existing.group_name = src.group_name.clone();
                    }
                }
                // 清理历史残留的同音源其他旧版本重复项
                if is_music && !incoming_music_key.is_empty() {
                    guard.sources.retain(|s| {
                        s.id == matched_id
                            || !is_music_source_site(s)
                            || normalize_music_source_base_name(&s.name) != incoming_music_key
                    });
                }
            } else {
                let mut item = src;
                item.api = normalized_api;
                // 若已有其他分组占用了原始 id，则使用带分组前缀的唯一 id，保证所有订阅的每条线路都能共存显示
                if guard.sources.iter().any(|s| s.id == item.id) {
                    let mut candidate = scoped_id;
                    let mut idx = 2usize;
                    while guard.sources.iter().any(|s| s.id == candidate) {
                        candidate = format!("{}#{}", item.id, idx);
                        idx += 1;
                    }
                    item.id = candidate;
                }
                guard.sources.push(item);
            }
        }
        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }

    pub async fn remove_source(&self, id: &str) -> Result<Vec<SourceSite>> {
        let mut guard = self.data.write().await;
        guard.sources.retain(|s| s.id != id);
        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }

    pub async fn remove_sources_batch(&self, ids: &[String]) -> Result<Vec<SourceSite>> {
        if ids.is_empty() {
            return Ok(self.list_sources().await);
        }
        let target: std::collections::HashSet<&str> = ids.iter().map(String::as_str).collect();
        let mut guard = self.data.write().await;
        guard.sources.retain(|s| !target.contains(s.id.as_str()));
        // 若某个订阅分组下的线路已被用户全部删除，则同步移除对应的自动同步记录，避免重启后又被自动拉回
        let remaining_groups: std::collections::HashSet<String> = guard
            .sources
            .iter()
            .filter_map(|s| s.group_name.as_deref().map(|g| g.trim().to_string()))
            .filter(|g| !g.is_empty())
            .collect();
        guard.subscriptions.retain(|sub| {
            if sub.kind == "live" {
                return true;
            }
            let g = sub.group_name.trim();
            g.is_empty() || remaining_groups.contains(g)
        });
        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }

    pub async fn list_subscriptions(&self) -> Vec<SubscriptionRecord> {
        let needs_backfill = {
            let guard = self.data.read().await;
            let known_urls: std::collections::HashSet<String> = guard
                .subscriptions
                .iter()
                .map(|s| s.url.trim().to_ascii_lowercase())
                .collect();
            let has_missing_vod = guard.sources.iter().any(|s| {
                s.base_url
                    .as_deref()
                    .map(str::trim)
                    .filter(|u| u.starts_with("http://") || u.starts_with("https://"))
                    .map(|u| !known_urls.contains(&u.to_ascii_lowercase()))
                    .unwrap_or(false)
            });
            let has_missing_live = guard.lives.iter().any(|l| {
                let u = l.url.trim();
                (u.starts_with("http://") || u.starts_with("https://"))
                    && !known_urls.contains(&u.to_ascii_lowercase())
            });
            has_missing_vod || has_missing_live
        };

        if !needs_backfill {
            return self.data.read().await.subscriptions.clone();
        }

        let mut guard = self.data.write().await;
        let mut known_urls: std::collections::HashSet<String> = guard
            .subscriptions
            .iter()
            .map(|s| s.url.trim().to_ascii_lowercase())
            .collect();
        let mut added = false;

        // 从已导入的旧点播源 base_url 自动补录在线订阅记录（按 URL 去重，优先保留分组名）
        let vod_candidates: Vec<(String, String)> = guard
            .sources
            .iter()
            .filter_map(|s| {
                let u = s.base_url.as_deref()?.trim();
                if !(u.starts_with("http://") || u.starts_with("https://")) {
                    return None;
                }
                let grp = s.group_name.as_deref().unwrap_or("").trim().to_string();
                Some((u.to_string(), grp))
            })
            .collect();
        for (url, grp) in vod_candidates {
            let key = url.to_ascii_lowercase();
            if known_urls.insert(key) {
                guard.subscriptions.push(SubscriptionRecord {
                    url,
                    custom_name: if grp.is_empty() { None } else { Some(grp.clone()) },
                    group_name: grp,
                    kind: "vod".to_string(),
                    last_synced_at: 0,
                    auto_sync: true,
                });
                added = true;
            }
        }

        // 从已导入的旧直播源 url 自动补录在线直播订阅
        let live_candidates: Vec<(String, String)> = guard
            .lives
            .iter()
            .filter_map(|l| {
                let u = l.url.trim();
                if !(u.starts_with("http://") || u.starts_with("https://")) {
                    return None;
                }
                Some((u.to_string(), l.name.trim().to_string()))
            })
            .collect();
        for (url, name) in live_candidates {
            let key = url.to_ascii_lowercase();
            if known_urls.insert(key) {
                guard.subscriptions.push(SubscriptionRecord {
                    url,
                    custom_name: if name.is_empty() { None } else { Some(name.clone()) },
                    group_name: name,
                    kind: "live".to_string(),
                    last_synced_at: 0,
                    auto_sync: true,
                });
                added = true;
            }
        }

        if added {
            let _ = self.flush_locked(&guard).await;
        }
        guard.subscriptions.clone()
    }

    pub async fn upsert_subscription(&self, rec: SubscriptionRecord) -> Result<Vec<SubscriptionRecord>> {
        let url_norm = rec.url.trim().to_string();
        if !(url_norm.starts_with("http://") || url_norm.starts_with("https://")) {
            return Ok(self.list_subscriptions().await);
        }
        let mut guard = self.data.write().await;
        if let Some(existing) = guard
            .subscriptions
            .iter_mut()
            .find(|s| s.url.trim().eq_ignore_ascii_case(&url_norm))
        {
            if rec.custom_name.is_some() {
                existing.custom_name = rec.custom_name;
            }
            if !rec.group_name.trim().is_empty() {
                existing.group_name = rec.group_name;
            }
            existing.kind = rec.kind;
            existing.last_synced_at = rec.last_synced_at;
            existing.auto_sync = rec.auto_sync;
        } else {
            let mut item = rec;
            item.url = url_norm;
            guard.subscriptions.push(item);
        }
        self.flush_locked(&guard).await?;
        Ok(guard.subscriptions.clone())
    }

    pub async fn remove_subscription(&self, url_or_group: &str) -> Result<Vec<SubscriptionRecord>> {
        let key = url_or_group.trim();
        let mut guard = self.data.write().await;
        guard
            .subscriptions
            .retain(|s| !s.url.trim().eq_ignore_ascii_case(key) && s.group_name.trim() != key);
        self.flush_locked(&guard).await?;
        Ok(guard.subscriptions.clone())
    }

    /// 针对同一订阅分组执行安全差量同步：
    /// 1) incoming 为空时绝不清空原本地数据；
    /// 2) 保留用户对该分组内已有站点的手动禁用状态与历史测速；
    /// 3) 更新作者最新发布的 jar_url / jar_md5 / ext / api / name，并自动清理作者已下架的僵尸线路。
    pub async fn sync_group_sources(
        &self,
        group_name: &str,
        incoming: Vec<SourceSite>,
    ) -> Result<Vec<SourceSite>> {
        let target_group = group_name.trim();
        if incoming.is_empty() {
            return Ok(self.list_sources().await);
        }
        let gl = target_group.to_ascii_lowercase();
        let is_shared_additive_group = target_group.is_empty()
            || target_group == "音乐音源"
            || target_group == "Python 源"
            || target_group == "默认分组"
            || gl.starts_with("音乐·")
            || gl.starts_with("music·")
            || incoming.iter().all(|s| {
                let id_l = s.id.to_ascii_lowercase();
                id_l.starts_with("lx_")
                    || id_l.contains("_lx_")
               || id_l.contains("solis_lx")
               || s.api.to_ascii_lowercase().contains("solis_lx_")
               });
        if is_shared_additive_group {
            return self.upsert_sources(incoming).await;
        }
        let mut guard = self.data.write().await;

        let mut old_by_id: std::collections::HashMap<String, (bool, u64, u32, Option<i64>)> =
            std::collections::HashMap::new();
        let mut old_by_api: std::collections::HashMap<String, (bool, u64, u32, Option<i64>)> =
            std::collections::HashMap::new();
        let mut first_pos: Option<usize> = None;

        for (idx, s) in guard.sources.iter().enumerate() {
            let sg = s.group_name.as_deref().map(str::trim).unwrap_or("");
            if sg == target_group {
                if first_pos.is_none() {
                    first_pos = Some(idx);
                }
                let meta = (s.enabled, s.avg_latency_ms, s.failure_count, s.last_ok_at);
                old_by_id.insert(s.id.clone(), meta);
                old_by_api.insert(s.api.trim().trim_end_matches('/').to_string(), meta);
            }
        }

        // 移除该分组的旧站点（作者已下架的自动清除），其他分组完全保留
        guard.sources.retain(|s| {
            s.group_name.as_deref().map(str::trim).unwrap_or("") != target_group
        });

        let mut occupied_ids: std::collections::HashSet<String> =
            guard.sources.iter().map(|s| s.id.clone()).collect();
        let mut rebuilt: Vec<SourceSite> = Vec::with_capacity(incoming.len());

        for mut src in incoming {
            let normalized_api = src.api.trim().trim_end_matches('/').to_string();
            if normalized_api.is_empty() {
                continue;
            }
            src.api = normalized_api.clone();
            if src.group_name.as_deref().map(str::trim).unwrap_or("").is_empty() {
                src.group_name = Some(target_group.to_string());
            }
            let scoped_id = if src.id.starts_with(&format!("{}::", target_group)) {
                src.id.clone()
            } else {
                format!("{}::{}", target_group, src.id)
            };

            if let Some(&(enabled, lat, fail, ok_at)) = old_by_id
                .get(&src.id)
                .or_else(|| old_by_id.get(&scoped_id))
                .or_else(|| if !src.is_spider() { old_by_api.get(&normalized_api) } else { None })
            {
                src.enabled = enabled;
                src.avg_latency_ms = lat;
                src.failure_count = fail;
                src.last_ok_at = ok_at;
            }

            if occupied_ids.contains(&src.id) {
                let mut candidate = scoped_id;
                let mut n = 2usize;
                while occupied_ids.contains(&candidate) {
                    candidate = format!("{}#{}", src.id, n);
                    n += 1;
                }
                src.id = candidate;
            }
            occupied_ids.insert(src.id.clone());
            rebuilt.push(src);
        }

        let insert_at = first_pos.unwrap_or(guard.sources.len()).min(guard.sources.len());
        guard.sources.splice(insert_at..insert_at, rebuilt);

        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }

    pub async fn reorder_source_groups(&self, group_order: Vec<String>) -> Result<Vec<SourceSite>> {
           let mut guard = self.data.write().await;
            let normalize_group = |s: &SourceSite| -> String { s.group_name.as_deref().unwrap_or("").trim().to_string() };
            let mut reordered: Vec<SourceSite> = Vec::with_capacity(guard.sources.len());
            let mut seen: std::collections::HashSet<String> = std::collections::HashSet::new();
            for group in group_order {
                let key = group.trim().to_string();
                if seen.insert(key.clone()) {
                    for src in &guard.sources {
                        if normalize_group(src) == key {
                            reordered.push(src.clone());
                        }
                    }
                }
            }
        for src in &guard.sources {
            if !seen.contains(&normalize_group(src)) {
                reordered.push(src.clone());
            }
        }
            guard.sources = reordered;
            self.flush_locked(&guard).await?;
            Ok(guard.sources.clone())
    }

    pub async fn reorder_sources(&self, ordered_ids: Vec<String>) -> Result<Vec<SourceSite>> {
        let mut guard = self.data.write().await;
        if ordered_ids.len() < 2 {
            return Ok(guard.sources.clone());
        }
        let mut wanted_unique: Vec<String> = Vec::with_capacity(ordered_ids.len());
        let mut wanted_set: std::collections::HashSet<String> = std::collections::HashSet::new();
        for id in ordered_ids {
            if wanted_set.insert(id.clone()) {
                wanted_unique.push(id);
            }
        }
        let mut slots: Vec<usize> = Vec::new();
        let mut by_id: std::collections::HashMap<String, SourceSite> = std::collections::HashMap::new();
        for (idx, src) in guard.sources.iter().enumerate() {
            if wanted_set.contains(&src.id) {
                slots.push(idx);
                by_id.insert(src.id.clone(), src.clone());
            }
        }
        let mut ordered_items: Vec<SourceSite> = Vec::with_capacity(slots.len());
        for id in wanted_unique {
            if let Some(item) = by_id.remove(&id) {
                ordered_items.push(item);
            }
        }
        if slots.len() == ordered_items.len() {
            for (slot, item) in slots.into_iter().zip(ordered_items.into_iter()) {
                guard.sources[slot] = item;
            }
            self.flush_locked(&guard).await?;
        }
        Ok(guard.sources.clone())
    }

    pub async fn reorder_lives(&self, ordered_ids: Vec<String>) -> Result<Vec<LiveSource>> {
        let mut guard = self.data.write().await;
        if ordered_ids.len() < 2 {
            return Ok(guard.lives.clone());
        }
        let mut wanted_unique: Vec<String> = Vec::with_capacity(ordered_ids.len());
        let mut wanted_set: std::collections::HashSet<String> = std::collections::HashSet::new();
        for id in ordered_ids {
            if wanted_set.insert(id.clone()) {
                wanted_unique.push(id);
            }
        }
        let mut slots: Vec<usize> = Vec::new();
        let mut by_id: std::collections::HashMap<String, LiveSource> = std::collections::HashMap::new();
        for (idx, lv) in guard.lives.iter().enumerate() {
            if wanted_set.contains(&lv.id) {
                slots.push(idx);
                by_id.insert(lv.id.clone(), lv.clone());
            }
        }
        let mut ordered_items: Vec<LiveSource> = Vec::with_capacity(slots.len());
        for id in wanted_unique {
            if let Some(item) = by_id.remove(&id) {
                ordered_items.push(item);
            }
        }
        if slots.len() == ordered_items.len() {
            for (slot, item) in slots.into_iter().zip(ordered_items.into_iter()) {
                guard.lives[slot] = item;
            }
            self.flush_locked(&guard).await?;
        }
        Ok(guard.lives.clone())
    }
    pub async fn toggle_source(&self, id: &str, enabled: bool) -> Result<Vec<SourceSite>> {
        let mut guard = self.data.write().await;
        if let Some(s) = guard.sources.iter_mut().find(|s| s.id == id) {
            s.enabled = enabled;
        }
        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }
    pub async fn rename_source_group(&self, old_group: &str, new_group: &str) -> Result<Vec<SourceSite>> {
        let mut guard = self.data.write().await;
        let next_group = new_group.trim().to_string();
        for s in guard.sources.iter_mut() {
            if s.group_name.as_deref().unwrap_or("默认分组") == old_group {
              s.group_name = Some(next_group.clone());
            }
        }
        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }
    pub async fn remove_source_group(&self, group_name: &str) -> Result<Vec<SourceSite>> {
        let mut guard = self.data.write().await;
        guard.sources.retain(|s| s.group_name.as_deref().unwrap_or("默认分组") != group_name);
        self.flush_locked(&guard).await?;
        Ok(guard.sources.clone())
    }
    pub async fn set_source_enabled(&self, id: &str, enabled: bool) -> Result<Vec<SourceSite>> {
        self.toggle_source(id, enabled).await
    }
    pub async fn record_source_results(&self, results: &[(String, u64, bool)]) -> Result<()> {
        let mut guard = self.data.write().await;
        let now = Utc::now().timestamp();
        for (source_id, latency_ms, ok) in results {
            if let Some(s) = guard.sources.iter_mut().find(|s| &s.id == source_id) {
                if *ok {
                    s.failure_count = 0;
                    s.last_ok_at = Some(now);
                    s.avg_latency_ms = if s.avg_latency_ms == 800 && s.last_ok_at.is_none() {
                        *latency_ms
                    } else {
                        ((s.avg_latency_ms * 2) + *latency_ms) / 3
                    };
                } else {
                    s.failure_count = s.failure_count.saturating_add(1);
                    s.avg_latency_ms = s.avg_latency_ms.saturating_add(1500).min(15_000);
                }
            }
        }
        self.flush_locked(&guard).await
    }

    // ---- History ----

    pub async fn list_history(&self) -> Vec<HistoryRecord> {
        let mut list = self.data.read().await.history.clone();
        list.sort_by(|a, b| b.updated_at.cmp(&a.updated_at));
        list
    }

    pub async fn upsert_history(&self, mut record: HistoryRecord) -> Result<HistoryRecord> {
        if record.updated_at == 0 {
            record.updated_at = Utc::now().timestamp();
        }
        let mut guard = self.data.write().await;
        guard.history.retain(|h| h.key != record.key);
        guard.history.insert(0, record.clone());
        if guard.history.len() > 200 {
            guard.history.truncate(200);
        }
        self.flush_locked(&guard).await?;
        Ok(record)
    }

    pub async fn remove_history(&self, key: &str) -> Result<Vec<HistoryRecord>> {
        let mut guard = self.data.write().await;
        guard.history.retain(|h| h.key != key);
        self.flush_locked(&guard).await?;
        let mut list = guard.history.clone();
        list.sort_by(|a, b| b.updated_at.cmp(&a.updated_at));
        Ok(list)
    }

    pub async fn clear_history(&self) -> Result<()> {
        let mut guard = self.data.write().await;
        guard.history.clear();
        self.flush_locked(&guard).await
    }

    // ---- Favorites ----

    pub async fn list_favorites(&self) -> Vec<FavoriteRecord> {
        let mut list = self.data.read().await.favorites.clone();
        list.sort_by(|a, b| b.added_at.cmp(&a.added_at));
        list
    }

    pub async fn toggle_favorite(&self, mut fav: FavoriteRecord) -> Result<(bool, Vec<FavoriteRecord>)> {
        let mut guard = self.data.write().await;
        let existed = guard.favorites.iter().any(|f| f.key == fav.key);
        if existed {
            guard.favorites.retain(|f| f.key != fav.key);
        } else {
            if fav.added_at == 0 {
                fav.added_at = Utc::now().timestamp();
            }
            guard.favorites.insert(0, fav);
        }
        self.flush_locked(&guard).await?;
        let mut list = guard.favorites.clone();
        list.sort_by(|a, b| b.added_at.cmp(&a.added_at));
        Ok((!existed, list))
    }

    pub async fn is_favorite(&self, key: &str) -> bool {
        self.data.read().await.favorites.iter().any(|f| f.key == key)
    }

    // ---- Lives (IPTV 直播源) ----

    pub async fn list_lives(&self) -> Vec<LiveSource> {
        self.data.read().await.lives.clone()
    }

    pub async fn upsert_lives(&self, incoming: Vec<LiveSource>) -> Result<Vec<LiveSource>> {
        let mut guard = self.data.write().await;
        for live in incoming {
            let norm_url = live.url.trim().to_string();
            if norm_url.is_empty() {
                continue;
            }
            if let Some(existing) = guard
                .lives
                .iter_mut()
                .find(|l| l.id == live.id || l.url.trim() == norm_url)
            {
                existing.name = live.name;
                existing.url = norm_url;
                existing.ua = live.ua;
                existing.enabled = live.enabled;
            } else {
                let mut item = live;
                item.url = norm_url;
                guard.lives.push(item);
            }
        }
        self.flush_locked(&guard).await?;
        Ok(guard.lives.clone())
    }

    pub async fn remove_live(&self, id: &str) -> Result<Vec<LiveSource>> {
        let mut guard = self.data.write().await;
        guard.lives.retain(|l| l.id != id);
        self.flush_locked(&guard).await?;
        Ok(guard.lives.clone())
    }

    pub async fn remove_lives_batch(&self, ids: &[String]) -> Result<Vec<LiveSource>> {
        if ids.is_empty() {
            return Ok(self.list_lives().await);
        }
        let target: std::collections::HashSet<&str> = ids.iter().map(String::as_str).collect();
        let mut guard = self.data.write().await;
        guard.lives.retain(|l| !target.contains(l.id.as_str()));
        self.flush_locked(&guard).await?;
        Ok(guard.lives.clone())
    }

    // ---- Parses (官采解析接口) ----

    pub async fn list_parses(&self) -> Vec<ParseEndpoint> {
        self.data.read().await.parses.clone()
    }

    pub async fn upsert_parses(&self, incoming: Vec<ParseEndpoint>) -> Result<Vec<ParseEndpoint>> {
        let mut guard = self.data.write().await;
        for p in incoming {
            let norm_url = p.url.trim().to_string();
            if norm_url.is_empty() {
                continue;
            }
            if let Some(existing) = guard.parses.iter_mut().find(|x| x.url.trim() == norm_url) {
                existing.name = p.name;
                existing.parse_type = p.parse_type;
            } else {
                let mut item = p;
                item.url = norm_url;
                guard.parses.push(item);
            }
        }
        self.flush_locked(&guard).await?;
        Ok(guard.parses.clone())
    }
    fn local_file_path_from_api(api: &str) -> Option<PathBuf> {
        let trimmed = api.trim();
        if trimmed.is_empty()
            || trimmed.starts_with("http://")
            || trimmed.starts_with("https://")
            || trimmed.starts_with("assets://")
            || trimmed.starts_with("csp_")
        {
            return None;
        }
        let raw_path = trimmed.strip_prefix("file://").unwrap_or(trimmed);
        let p = Path::new(raw_path);
        if p.is_file() {
            Some(p.to_path_buf())
        } else {
            None
        }
    }

    fn sanitize_embed_segment(input: &str, fallback: &str) -> String {
        let cleaned: String = input
            .chars()
            .map(|c| {
                if c.is_ascii_alphanumeric() || c == '.' || c == '_' || c == '-' {
                    c
                } else {
                    '_'
                }
            })
            .collect();
        let trimmed = cleaned.trim_matches(|c| c == '.' || c == '_');
        if trimmed.is_empty() {
            fallback.to_string()
        } else {
            trimmed.chars().take(80).collect()
        }
    }

    /// 导出完整配置与数据备份 JSON（含设置、订阅源、直播源、解析接口、历史、收藏、网盘 Cookie，以及本地导入的源脚本文件内容）
    pub async fn export_backup_json(&self) -> Result<String> {
        let guard = self.data.read().await;
        let mut embedded_files = serde_json::Map::new();
        const MAX_EMBED_BYTES: u64 = 512 * 1024;
        const MAX_TOTAL_EMBED_BYTES: u64 = 2560 * 1024;
        let mut total_embedded: u64 = 0;
        let mut seen_paths = std::collections::HashSet::new();
        for src in &guard.sources {
            if total_embedded >= MAX_TOTAL_EMBED_BYTES {
                break;
            }
            let Some(path) = Self::local_file_path_from_api(&src.api) else {
                continue;
            };
            let canon = path.to_string_lossy().to_lowercase();
            if !seen_paths.insert(canon) {
                continue;
            }
            let Ok(meta) = tokio::fs::metadata(&path).await else {
                continue;
            };
            if meta.len() == 0 || meta.len() > MAX_EMBED_BYTES || total_embedded + meta.len() > MAX_TOTAL_EMBED_BYTES {
                continue;
            }
            if let Ok(content) = tokio::fs::read_to_string(&path).await {
                if content.trim().is_empty() {
                    continue;
                }
                total_embedded += meta.len();
                let filename = path
                    .file_name()
                    .and_then(|n| n.to_str())
                    .unwrap_or("source.js")
                    .to_string();
                embedded_files.insert(
                    src.id.clone(),
                    serde_json::json!({
                        "filename": filename,
                        "content": content,
                    }),
                );
            }
        }
        let wrapper = serde_json::json!({
            "schema": "solisreel-backup-v1",
            "exported_at": Utc::now().timestamp(),
            "data": &*guard,
            "embedded_files": embedded_files,
        });
        Ok(serde_json::to_string(&wrapper)?)
    }

    /// 从备份 JSON 恢复全部配置与数据（兼容带 `data` 包装与裸 PersistedData；自动还原内嵌的本地源脚本文件并自愈在线源链接）
    pub async fn import_backup_json(&self, raw: &str) -> Result<String> {
        let val: serde_json::Value = serde_json::from_str(raw.trim())
            .with_context(|| "备份 JSON 格式无效")?;
        let embedded_files = val.get("embedded_files").and_then(|v| v.as_object()).cloned();
        let payload = val.get("data").cloned().unwrap_or(val);
        let mut restored: PersistedData = serde_json::from_value(payload)
            .with_context(|| "备份数据结构不兼容")?;

        let mut restored_local_files = 0usize;
        if let Some(files_map) = embedded_files {
            if !files_map.is_empty() {
                let embed_dir = self
                    .file_path
                    .parent()
                    .unwrap_or_else(|| Path::new("."))
                    .join("imported_sources");
                let _ = tokio::fs::create_dir_all(&embed_dir).await;
                for src in restored.sources.iter_mut() {
                    let Some(entry) = files_map.get(&src.id) else {
                        continue;
                    };
                    let Some(content) = entry.get("content").and_then(|v| v.as_str()) else {
                        continue;
                    };
                    let raw_filename = entry
                        .get("filename")
                        .and_then(|v| v.as_str())
                        .unwrap_or("source.js");
                    let safe_id = Self::sanitize_embed_segment(&src.id, "src");
                    let safe_name = Self::sanitize_embed_segment(raw_filename, "source.js");
                    let target_path = embed_dir.join(format!("{}_{}", safe_id, safe_name));
                    if tokio::fs::write(&target_path, content.as_bytes()).await.is_ok() {
                        src.api = target_path.display().to_string();
                        restored_local_files += 1;
                    }
                }
            }
        }

        Self::heal_portable_source_apis(&mut restored.sources);
        let summary = if restored_local_files > 0 {
            format!(
                "恢复成功：点播/音源 {} 个（含内嵌本地脚本 {} 个）、直播源 {} 个、解析接口 {} 个、观看历史 {} 条、收藏 {} 条。",
                restored.sources.len(),
                restored_local_files,
                restored.lives.len(),
                restored.parses.len(),
                restored.history.len(),
                restored.favorites.len()
            )
        } else {
            format!(
                "恢复成功：点播源 {} 个、直播源 {} 个、解析接口 {} 个、观看历史 {} 条、收藏 {} 条。",
                restored.sources.len(),
                restored.lives.len(),
                restored.parses.len(),
                restored.history.len(),
                restored.favorites.len()
            )
        };
        let mut guard = self.data.write().await;
        *guard = restored;
        self.flush_locked(&guard).await?;
        Ok(summary)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_store_path(name: &str) -> PathBuf {
        let mut p = std::env::temp_dir();
        p.push(format!("solis_test_{}_{}.json", name, uuid::Uuid::new_v4()));
        p
    }

    #[tokio::test]
    async fn test_settings_and_history_roundtrip() {
        let path = temp_store_path("roundtrip");
        let store = LocalStore::load_or_init(&path).await.unwrap();

        let mut settings = store.get_settings().await;
        settings.theme = "light".to_string();
        settings.default_volume = 150.0;
        settings.auto_start_runtimes = vec!["jvm".to_string(), "js".to_string()];
        store.save_settings(settings).await.unwrap();

        let h1 = HistoryRecord {
            key: "s1:100".into(),
            vod_id: "100".into(),
            source_id: "s1".into(),
            source_name: "测试源".into(),
            vod_name: "繁花".into(),
            vod_pic: "".into(),
            route_name: "蓝光".into(),
            episode_index: 0,
            episode_name: "第1集".into(),
            play_url: "https://example.com/1.mp4".into(),
            position_secs: 120.0,
            duration_secs: 2700.0,
            skip_intro_secs: 80.0,
            skip_outro_secs: 100.0,
            updated_at: 1000,
            is_quark: false,
            quark_fid: None,
            custom_headers: Default::default(),
        };
        store.upsert_history(h1.clone()).await.unwrap();

        let mut h2 = h1.clone();
        h2.position_secs = 420.0;
        h2.updated_at = 2000;
        store.upsert_history(h2).await.unwrap();

        let reloaded = LocalStore::load_or_init(&path).await.unwrap();
        let reloaded_settings = reloaded.get_settings().await;
        assert_eq!(reloaded_settings.theme, "light");
        assert_eq!(reloaded_settings.default_volume, 150.0);
        assert_eq!(
            reloaded_settings.auto_start_runtimes,
            vec!["jvm".to_string(), "js".to_string()]
        );
        let hist = reloaded.list_history().await;
        assert_eq!(hist.len(), 1);
        assert_eq!(hist[0].position_secs, 420.0);

        let _ = tokio::fs::remove_file(&path).await;
    }

    #[tokio::test]
    async fn test_favorites_toggle() {
        let path = temp_store_path("fav");
        let store = LocalStore::load_or_init(&path).await.unwrap();

        let fav = FavoriteRecord {
            key: "s1:200".into(),
            vod_id: "200".into(),
            source_id: "s1".into(),
            source_name: "测试源".into(),
            vod_name: "漫长的季节".into(),
            vod_pic: "".into(),
            vod_remarks: "全12集".into(),
            added_at: 100,
        };

        let (added, list) = store.toggle_favorite(fav.clone()).await.unwrap();
        assert!(added);
        assert_eq!(list.len(), 1);
        assert!(store.is_favorite("s1:200").await);

        let (added2, list2) = store.toggle_favorite(fav).await.unwrap();
        assert!(!added2);
        assert!(list2.is_empty());

        let _ = tokio::fs::remove_file(&path).await;
    }

    #[tokio::test]
    async fn test_backup_export_and_import_roundtrip() {
        let path1 = temp_store_path("backup_src");
        let path2 = temp_store_path("backup_dst");
        let store1 = LocalStore::load_or_init(&path1).await.unwrap();

        let mut settings = store1.get_settings().await;
        settings.theme = "light".to_string();
        settings.drive_cookies.insert("quark".into(), "q_cookie=123".into());
        settings.drive_cookies.insert("aliyun".into(), "a_token=456".into());
        store1.save_settings(settings).await.unwrap();

        let fav = FavoriteRecord {
            key: "s1:300".into(),
            vod_id: "300".into(),
            source_id: "s1".into(),
            source_name: "测试源".into(),
            vod_name: "测试剧集".into(),
            vod_pic: "".into(),
            vod_remarks: "全集".into(),
            added_at: 200,
        };
        store1.toggle_favorite(fav).await.unwrap();

        let backup_json = store1.export_backup_json().await.unwrap();
        assert!(backup_json.contains("solisreel-backup-v1"));

        let store2 = LocalStore::load_or_init(&path2).await.unwrap();
        let summary = store2.import_backup_json(&backup_json).await.unwrap();
        assert!(summary.contains("收藏 1 条"));

        let restored_settings = store2.get_settings().await;
        assert_eq!(restored_settings.theme, "light");
        assert_eq!(
            restored_settings.drive_cookies.get("quark").map(String::as_str),
            Some("q_cookie=123")
        );
        assert_eq!(
            restored_settings.drive_cookies.get("aliyun").map(String::as_str),
            Some("a_token=456")
        );
        assert!(store2.is_favorite("s1:300").await);

        let _ = tokio::fs::remove_file(&path1).await;
        let _ = tokio::fs::remove_file(&path2).await;
    }

    #[tokio::test]
    async fn test_remove_sources_and_lives_batch() {
        let path = temp_store_path("batch_remove");
        let store = LocalStore::load_or_init(&path).await.unwrap();

        let mk_src = |id: &str| SourceSite {
            id: id.into(),
            name: id.into(),
            api: format!("https://example.com/{id}"),
            enabled: true,
            avg_latency_ms: 100,
            failure_count: 0,
            last_ok_at: None,
            source_type: "maccms_v10".into(),
            ext: None,
            jar_url: None,
            jar_md5: None,
            searchable: true,
            quick_search: true,
            base_url: None,
            group_name: None,
        };
        let mk_live = |id: &str| LiveSource {
            id: id.into(),
            name: id.into(),
            url: format!("https://example.com/{id}.m3u"),
            ua: None,
            enabled: true,
        };

        store
            .upsert_sources(vec![mk_src("s1"), mk_src("s2"), mk_src("s3")])
            .await
            .unwrap();
        store
            .upsert_lives(vec![mk_live("l1"), mk_live("l2"), mk_live("l3")])
            .await
            .unwrap();

        let rem_src = store
            .remove_sources_batch(&["s1".into(), "s3".into()])
            .await
            .unwrap();
        assert_eq!(rem_src.len(), 1);
        assert_eq!(rem_src[0].id, "s2");

        let rem_live = store
            .remove_lives_batch(&["l2".into(), "l3".into()])
            .await
            .unwrap();
        assert_eq!(rem_live.len(), 1);
        assert_eq!(rem_live[0].id, "l1");

        let _ = tokio::fs::remove_file(&path).await;
    }
}
