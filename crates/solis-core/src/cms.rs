use crate::models::{Episode, PlayRoute, SearchResponse, SourceHealth, SourceSite, VodDetail, VodItem};
use anyhow::{anyhow, Result};
use reqwest::Client;
use serde_json::Value;
use std::sync::Arc;
use std::time::{Duration, Instant};
use tokio::sync::Semaphore;

/// 解析标准 MacCMS v10 播放线路与选集 (`$$$` 分线路，`#` 分集，`$` 分集名与链接)
pub fn parse_play_routes(vod_play_from: &str, vod_play_url: &str) -> Vec<PlayRoute> {
    let from_parts: Vec<&str> = vod_play_from.split("$$$").collect();
    let url_parts: Vec<&str> = vod_play_url.split("$$$").collect();

    let mut routes = Vec::new();
    for (idx, raw_route_urls) in url_parts.iter().enumerate() {
        let route_name = from_parts
            .get(idx)
            .map(|s| s.trim())
            .filter(|s| !s.is_empty())
            .map(|s| s.to_string())
            .unwrap_or_else(|| format!("线路{}", idx + 1));

        let mut episodes = Vec::new();
        for (ep_idx, raw_ep) in raw_route_urls.split('#').enumerate() {
            let trimmed = raw_ep.trim();
            if trimmed.is_empty() {
                continue;
            }
            let (name, url) = if let Some((left, right)) = trimmed.split_once('$') {
                let ep_name = left.trim();
                let ep_url = right.trim();
                if ep_url.is_empty() {
                    continue;
                }
                (
                    if ep_name.is_empty() {
                        format!("第{}集", ep_idx + 1)
                    } else {
                        ep_name.to_string()
                    },
                    ep_url.to_string(),
                )
            } else {
                (format!("第{}集", ep_idx + 1), trimmed.to_string())
            };

            if url.starts_with("http://") || url.starts_with("https://") || url.contains(".m3u8") || url.contains(".mp4") {
                episodes.push(Episode { name, url });
            }
        }

        if !episodes.is_empty() {
            routes.push(PlayRoute {
                name: route_name,
                episodes,
            });
        }
    }
    routes
}

/// 从 JSON 字符串解析订阅源（兼容 TVBox `sites` 格式、SolisReel 源数组及单条对象）
pub fn parse_subscription_json(raw: &str) -> Result<Vec<SourceSite>> {
    let cleaned = raw.trim();
    if cleaned.is_empty() {
        return Err(anyhow!("订阅内容为空"));
    }

    let val: Value = serde_json::from_str(cleaned)
        .map_err(|e| anyhow!("订阅 JSON 解析失败: {}", e))?;

    let mut out = Vec::new();

    if let Some(sites) = val.get("sites").and_then(|v| v.as_array()) {
        for site in sites {
            let api = site
                .get("api")
                .and_then(|v| v.as_str())
                .unwrap_or("")
                .trim()
                .to_string();
            if !api.starts_with("http://") && !api.starts_with("https://") {
                continue;
            }
            // TVBox 中 type == 0/1 为标准 XML/JSON CMS 接口；跳过纯爬虫 jar 标识
            let site_type = site.get("type").and_then(|v| v.as_i64()).unwrap_or(1);
            if site_type == 3 && !api.contains("provide/vod") {
                continue;
            }
            let name = site
                .get("name")
                .and_then(|v| v.as_str())
                .unwrap_or("未命名源")
                .trim()
                .to_string();
            let id = site
                .get("key")
                .and_then(|v| v.as_str())
                .filter(|s| !s.trim().is_empty())
                .map(|s| s.trim().to_string())
                .unwrap_or_else(|| stable_source_id(&api));

            out.push(SourceSite {
                id,
                name,
                api: api.trim_end_matches('/').to_string(),
                enabled: true,
                avg_latency_ms: 800,
                failure_count: 0,
                last_ok_at: None,
                source_type: "maccms_v10".to_string(),
            });
        }
        return Ok(out);
    }

    if let Some(arr) = val.as_array() {
        for item in arr {
            if let Some(api) = item.get("api").and_then(|v| v.as_str()) {
                let api = api.trim();
                if !api.starts_with("http://") && !api.starts_with("https://") {
                    continue;
                }
                let name = item
                    .get("name")
                    .and_then(|v| v.as_str())
                    .unwrap_or("自定义源")
                    .trim()
                    .to_string();
                let id = item
                    .get("id")
                    .and_then(|v| v.as_str())
                    .filter(|s| !s.is_empty())
                    .map(|s| s.to_string())
                    .unwrap_or_else(|| stable_source_id(api));
                out.push(SourceSite {
                    id,
                    name,
                    api: api.trim_end_matches('/').to_string(),
                    enabled: item.get("enabled").and_then(|v| v.as_bool()).unwrap_or(true),
                    avg_latency_ms: 800,
                    failure_count: 0,
                    last_ok_at: None,
                    source_type: "maccms_v10".to_string(),
                });
            }
        }
        return Ok(out);
    }

    if let Some(api) = val.get("api").and_then(|v| v.as_str()) {
        let name = val
            .get("name")
            .and_then(|v| v.as_str())
            .unwrap_or("自定义源")
            .trim()
            .to_string();
        out.push(SourceSite {
            id: stable_source_id(api),
            name,
            api: api.trim().trim_end_matches('/').to_string(),
            enabled: true,
            avg_latency_ms: 800,
            failure_count: 0,
            last_ok_at: None,
            source_type: "maccms_v10".to_string(),
        });
        return Ok(out);
    }

    Err(anyhow!("未识别的订阅 JSON 格式，需包含 sites 数组或 api 字段"))
}

fn stable_source_id(api: &str) -> String {
    let mut hash: u64 = 0xcbf29ce484222325;
    for b in api.trim().trim_end_matches('/').as_bytes() {
        hash ^= *b as u64;
        hash = hash.wrapping_mul(0x100000001b3);
    }
    format!("src_{:012x}", hash & 0xffffffffffff)
}

/// 智能导入订阅：支持直接粘贴 JSON、TVBox 订阅 URL、或单个 MacCMS v10 接口 URL
pub async fn import_subscription(
    client: &Client,
    input: &str,
    custom_name: Option<&str>,
) -> Result<Vec<SourceSite>> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Err(anyhow!("请输入订阅 URL 或 JSON 内容"));
    }

    if trimmed.starts_with('{') || trimmed.starts_with('[') {
        return parse_subscription_json(trimmed);
    }

    if !trimmed.starts_with("http://") && !trimmed.starts_with("https://") {
        return Err(anyhow!("订阅地址必须以 http:// 或 https:// 开头"));
    }

    // 请求 URL 判断是 TVBox 批量订阅还是单个 MacCMS v10 API
    let resp = client
        .get(trimmed)
        .timeout(Duration::from_secs(10))
        .send()
        .await
        .map_err(|e| anyhow!("请求订阅地址失败: {}", e))?;

    let text = resp.text().await.unwrap_or_default();
    if let Ok(val) = serde_json::from_str::<Value>(&text) {
        if val.get("sites").is_some() || val.is_array() {
            let parsed = parse_subscription_json(&text)?;
            if !parsed.is_empty() {
                return Ok(parsed);
            }
        }
    }

    // 单个 MacCMS v10 源：直接验证或导入
    let host_label = url::Url::parse(trimmed)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_string()))
        .unwrap_or_else(|| "MacCMS 源".to_string());
    let name = custom_name
        .map(|s| s.trim())
        .filter(|s| !s.is_empty())
        .unwrap_or(&host_label)
        .to_string();

    Ok(vec![SourceSite {
        id: stable_source_id(trimmed),
        name,
        api: trimmed.trim_end_matches('/').to_string(),
        enabled: true,
        avg_latency_ms: 800,
        failure_count: 0,
        last_ok_at: None,
        source_type: "maccms_v10".to_string(),
    }])
}

fn value_to_string(v: Option<&Value>) -> String {
    match v {
        Some(Value::String(s)) => s.trim().to_string(),
        Some(Value::Number(n)) => n.to_string(),
        _ => String::new(),
    }
}

fn parse_vod_list(val: &Value, source: &SourceSite, latency_ms: u64) -> Vec<VodItem> {
    let Some(list) = val.get("list").and_then(|v| v.as_array()) else {
        return Vec::new();
    };
    list.iter()
        .filter_map(|item| {
            let vod_id = value_to_string(item.get("vod_id"));
            let vod_name = value_to_string(item.get("vod_name"));
            if vod_id.is_empty() || vod_name.is_empty() {
                return None;
            }
            Some(VodItem {
                vod_id,
                vod_name,
                vod_pic: value_to_string(item.get("vod_pic")),
                vod_remarks: value_to_string(item.get("vod_remarks")),
                type_name: value_to_string(item.get("type_name")),
                vod_year: value_to_string(item.get("vod_year")),
                vod_area: value_to_string(item.get("vod_area")),
                source_id: source.id.clone(),
                source_name: source.name.clone(),
                latency_ms,
            })
        })
        .collect()
}

fn build_cms_url(api: &str, query: &[(&str, &str)]) -> Result<String> {
    let mut parsed = url::Url::parse(api).map_err(|e| anyhow!("无效源 URL {}: {}", api, e))?;
    {
        let mut pairs = parsed.query_pairs_mut();
        for (k, v) in query {
            pairs.append_pair(k, v);
        }
    }
    Ok(parsed.to_string())
}

/// 获取单个源首页推荐/最新列表
pub async fn fetch_home(client: &Client, source: &SourceSite, page: u32) -> Result<Vec<VodItem>> {
    let page_str = page.max(1).to_string();
    let req_url = build_cms_url(&source.api, &[("ac", "videolist"), ("pg", &page_str)])?;
    let start = Instant::now();
    let val: Value = client
        .get(&req_url)
        .timeout(Duration::from_secs(8))
        .send()
        .await?
        .json()
        .await?;
    let latency = start.elapsed().as_millis() as u64;
    Ok(parse_vod_list(&val, source, latency))
}

/// 获取单个影视详情及多线路选集
pub async fn fetch_detail(client: &Client, source: &SourceSite, vod_id: &str) -> Result<VodDetail> {
    let req_url = build_cms_url(&source.api, &[("ac", "detail"), ("ids", vod_id)])?;
    let val: Value = client
        .get(&req_url)
        .timeout(Duration::from_secs(8))
        .send()
        .await?
        .json()
        .await?;
    let item = val
        .get("list")
        .and_then(|v| v.as_array())
        .and_then(|arr| arr.first())
        .ok_or_else(|| anyhow!("源 {} 未返回影视 ID={} 的详情", source.name, vod_id))?;

    let play_from = value_to_string(item.get("vod_play_from"));
    let play_url = value_to_string(item.get("vod_play_url"));
    let routes = parse_play_routes(&play_from, &play_url);

    let raw_content = value_to_string(item.get("vod_content"))
        .replace("<p>", "")
        .replace("</p>", "\n")
        .replace("<br>", "\n")
        .replace("<br/>", "\n")
        .replace("<br />", "\n");

    Ok(VodDetail {
        vod_id: value_to_string(item.get("vod_id")),
        vod_name: value_to_string(item.get("vod_name")),
        vod_pic: value_to_string(item.get("vod_pic")),
        vod_remarks: value_to_string(item.get("vod_remarks")),
        vod_year: value_to_string(item.get("vod_year")),
        vod_area: value_to_string(item.get("vod_area")),
        vod_actor: value_to_string(item.get("vod_actor")),
        vod_director: value_to_string(item.get("vod_director")),
        vod_content: raw_content.trim().to_string(),
        source_id: source.id.clone(),
        source_name: source.name.clone(),
        routes,
    })
}

/// 按健康度排序：失败次数少优先、平均延迟低优先（快源优先 + 失败源降权）
pub fn sort_sources_by_health(sources: &[SourceSite]) -> Vec<SourceSite> {
    let mut active: Vec<SourceSite> = sources.iter().filter(|s| s.enabled).cloned().collect();
    active.sort_by(|a, b| {
        a.failure_count
            .cmp(&b.failure_count)
            .then_with(|| a.avg_latency_ms.cmp(&b.avg_latency_ms))
    });
    active
}

/// 多源并发搜索（快源优先 + 单源超时 + 失败源降权）
pub async fn search_concurrent(
    client: &Client,
    sources: &[SourceSite],
    keyword: &str,
    timeout_secs: u64,
) -> SearchResponse {
    let ordered = sort_sources_by_health(sources);
    let sem = Arc::new(Semaphore::new(6));
    let timeout_dur = Duration::from_secs(timeout_secs.clamp(2, 20));
    let kw = keyword.trim().to_string();

    let mut handles = Vec::with_capacity(ordered.len());
    for source in ordered {
        let client = client.clone();
        let sem = sem.clone();
        let kw = kw.clone();
        handles.push(tokio::spawn(async move {
            let _permit = sem.acquire_owned().await.ok();
            let started = Instant::now();
            let url = match build_cms_url(&source.api, &[("ac", "videolist"), ("wd", &kw)]) {
                Ok(u) => u,
                Err(e) => {
                    return (
                        Vec::new(),
                        SourceHealth {
                            source_id: source.id,
                            source_name: source.name,
                            ok: false,
                            latency_ms: 0,
                            count: 0,
                            error: Some(e.to_string()),
                        },
                    );
                }
            };

            let fut = async {
                let resp = client.get(&url).send().await?;
                let val: Value = resp.json().await?;
                Ok::<Value, anyhow::Error>(val)
            };

            match tokio::time::timeout(timeout_dur, fut).await {
                Ok(Ok(val)) => {
                    let ms = started.elapsed().as_millis() as u64;
                    let items = parse_vod_list(&val, &source, ms);
                    let count = items.len();
                    (
                        items,
                        SourceHealth {
                            source_id: source.id,
                            source_name: source.name,
                            ok: true,
                            latency_ms: ms,
                            count,
                            error: None,
                        },
                    )
                }
                Ok(Err(e)) => {
                    let ms = started.elapsed().as_millis() as u64;
                    (
                        Vec::new(),
                        SourceHealth {
                            source_id: source.id,
                            source_name: source.name,
                            ok: false,
                            latency_ms: ms,
                            count: 0,
                            error: Some(e.to_string()),
                        },
                    )
                }
                Err(_) => {
                    let ms = timeout_dur.as_millis() as u64;
                    (
                        Vec::new(),
                        SourceHealth {
                            source_id: source.id,
                            source_name: source.name,
                            ok: false,
                            latency_ms: ms,
                            count: 0,
                            error: Some("请求超时".to_string()),
                        },
                    )
                }
            }
        }));
    }

    let mut all_items = Vec::new();
    let mut healths = Vec::new();
    for handle in handles {
        if let Ok((items, health)) = handle.await {
            all_items.extend(items);
            healths.push(health);
        }
    }

    // 结果也按源响应延迟排序，快源结果排在前面
    all_items.sort_by_key(|item| item.latency_ms);
    SearchResponse {
        items: all_items,
        sources: healths,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parse_play_routes_multi_route_and_edge_cases() {
        let from = "蓝光线路$$$备用M3U8$$$空线路";
        let urls = "第1集$https://cdn.example.com/01.mp4#第2集$https://cdn.example.com/02.mp4#无效$\
            $$$https://cdn.example.com/alt1.m3u8#HD$https://cdn.example.com/alt2.m3u8$$$";
        let routes = parse_play_routes(from, urls);
        assert_eq!(routes.len(), 2);
        assert_eq!(routes[0].name, "蓝光线路");
        assert_eq!(routes[0].episodes.len(), 2);
        assert_eq!(routes[0].episodes[0].name, "第1集");
        assert_eq!(routes[0].episodes[1].url, "https://cdn.example.com/02.mp4");

        assert_eq!(routes[1].name, "备用M3U8");
        assert_eq!(routes[1].episodes.len(), 2);
        assert_eq!(routes[1].episodes[0].name, "第1集");
        assert_eq!(routes[1].episodes[1].name, "HD");
    }

    #[test]
    fn test_parse_tvbox_subscription_json() {
        let json = r#"{
            "sites": [
                { "key": "fast_src", "name": "极速资源", "type": 1, "api": "https://api.fast.test/api.php/provide/vod/" },
                { "key": "jar_only", "name": "爬虫源", "type": 3, "api": "csp_Douban" },
                { "key": "http_src", "name": "备用资源", "type": 0, "api": "http://api.bak.test/provide/vod" }
            ]
        }"#;
        let sites = parse_subscription_json(json).unwrap();
        assert_eq!(sites.len(), 2);
        assert_eq!(sites[0].id, "fast_src");
        assert_eq!(sites[0].api, "https://api.fast.test/api.php/provide/vod");
        assert_eq!(sites[1].name, "备用资源");
    }

    #[test]
    fn test_sort_sources_by_health_fast_first_failed_demoted() {
        let s_slow = SourceSite {
            id: "slow".into(),
            name: "慢源".into(),
            api: "https://a.test".into(),
            enabled: true,
            avg_latency_ms: 1400,
            failure_count: 0,
            last_ok_at: None,
            source_type: "maccms_v10".into(),
        };
        let s_fast = SourceSite {
            id: "fast".into(),
            name: "快源".into(),
            api: "https://b.test".into(),
            enabled: true,
            avg_latency_ms: 180,
            failure_count: 0,
            last_ok_at: None,
            source_type: "maccms_v10".into(),
        };
        let s_fail = SourceSite {
            id: "fail".into(),
            name: "失败源".into(),
            api: "https://c.test".into(),
            enabled: true,
            avg_latency_ms: 90,
            failure_count: 2,
            last_ok_at: None,
            source_type: "maccms_v10".into(),
        };
        let ordered = sort_sources_by_health(&[s_fail, s_slow, s_fast]);
        assert_eq!(ordered[0].id, "fast");
        assert_eq!(ordered[1].id, "slow");
        assert_eq!(ordered[2].id, "fail");
    }
}
