use anyhow::{anyhow, Context, Result};
use reqwest::Client;
use serde::{Deserialize, Serialize};
use std::collections::HashSet;
use std::net::{IpAddr, Ipv4Addr, SocketAddr};
use std::path::PathBuf;
use std::time::Duration;
use tokio::net::UdpSocket;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DanmakuComment {
    pub time_secs: f64,
    pub mode: u8,
    pub color: u32,
    pub text: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DanmakuResult {
    pub source: String,
    pub count: usize,
    pub ass_path: Option<String>,
    pub comments: Vec<DanmakuComment>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct OnlineSubtitleItem {
    pub title: String,
    pub lang: String,
    pub format: String,
    pub source: String,
    pub download_url: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DlnaDevice {
    pub id: String,
    pub name: String,
    pub host: String,
    pub location: String,
    pub control_url: String,
}

fn xml_unescape(s: &str) -> String {
    s.replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
}

fn xml_escape(s: &str) -> String {
    s.replace('&', "&amp;")
        .replace('<', "&lt;")
        .replace('>', "&gt;")
        .replace('"', "&quot;")
        .replace('\'', "&apos;")
}

fn extract_tag_text(xml: &str, tag: &str) -> Option<String> {
    let open = format!("<{tag}>");
    let close = format!("</{tag}>");
    if let Some(start) = xml.find(&open) {
        let rest = &xml[start + open.len()..];
        if let Some(end) = rest.find(&close) {
            return Some(xml_unescape(rest[..end].trim()));
        }
    }
    // 兼容带命名空间或属性的标签 <ns:tag ...>
    let lower = xml.to_ascii_lowercase();
    let tag_l = tag.to_ascii_lowercase();
    let needle = format!(":{tag_l}>");
    if let Some(pos) = lower.find(&needle) {
        let after = &xml[pos + needle.len()..];
        let close_needle = format!(":{tag_l}>");
        if let Some(end_rel) = after.to_ascii_lowercase().find(&close_needle) {
            if let Some(lt) = after[..end_rel].rfind("</") {
                return Some(xml_unescape(after[..lt].trim()));
            }
        }
    }
    None
}

// ============================================================
// 1. 弹幕拉取（爬虫自带 XML / 弹弹play 公开 API）+ ASS 转换
// ============================================================

pub fn parse_danmaku_xml(xml: &str) -> Vec<DanmakuComment> {
    let mut out = Vec::new();
    let mut rest = xml;
    while let Some(d_start) = rest.find("<d ") {
        rest = &rest[d_start + 3..];
        let Some(gt) = rest.find('>') else { break };
        let attrs = &rest[..gt];
        rest = &rest[gt + 1..];
        let Some(end) = rest.find("</d>") else { break };
        let text = xml_unescape(rest[..end].trim());
        rest = &rest[end + 4..];
        if text.is_empty() {
            continue;
        }
        let p_val = if let Some(p_idx) = attrs.find("p=\"") {
            let sub = &attrs[p_idx + 3..];
            sub.find('"').map(|q| &sub[..q]).unwrap_or("")
        } else if let Some(p_idx) = attrs.find("p='") {
            let sub = &attrs[p_idx + 3..];
            sub.find('\'').map(|q| &sub[..q]).unwrap_or("")
        } else {
            ""
        };
        let parts: Vec<&str> = p_val.split(',').collect();
        let time_secs = parts.first().and_then(|v| v.parse::<f64>().ok()).unwrap_or(0.0);
        let mode = parts.get(1).and_then(|v| v.parse::<u8>().ok()).unwrap_or(1);
        let color = parts.get(3).and_then(|v| v.parse::<u32>().ok()).unwrap_or(0xFFFFFF);
        out.push(DanmakuComment {
            time_secs,
            mode,
            color,
            text,
        });
    }
    out.sort_by(|a, b| a.time_secs.partial_cmp(&b.time_secs).unwrap_or(std::cmp::Ordering::Equal));
    out
}

pub fn parse_dandan_json(body: &str) -> Vec<DanmakuComment> {
    let Ok(val) = serde_json::from_str::<serde_json::Value>(body) else {
        return Vec::new();
    };
    let mut out = Vec::new();
    if let Some(arr) = val.get("comments").and_then(|v| v.as_array()) {
        for item in arr {
            let text = item.get("m").and_then(|v| v.as_str()).unwrap_or("").trim();
            if text.is_empty() {
                continue;
            }
            let p = item.get("p").and_then(|v| v.as_str()).unwrap_or("");
            let parts: Vec<&str> = p.split(',').collect();
            let time_secs = parts.first().and_then(|v| v.parse::<f64>().ok()).unwrap_or(0.0);
            let mode = parts.get(1).and_then(|v| v.parse::<u8>().ok()).unwrap_or(1);
            let color = parts.get(2).and_then(|v| v.parse::<u32>().ok()).unwrap_or(0xFFFFFF);
            out.push(DanmakuComment {
                time_secs,
                mode,
                color,
                text: text.to_string(),
            });
        }
    }
    out.sort_by(|a, b| a.time_secs.partial_cmp(&b.time_secs).unwrap_or(std::cmp::Ordering::Equal));
    out
}

fn format_ass_time(secs: f64) -> String {
    let total_cs = (secs.max(0.0) * 100.0).round() as u64;
    let cs = total_cs % 100;
    let s = (total_cs / 100) % 60;
    let m = (total_cs / 6000) % 60;
    let h = total_cs / 360000;
    format!("{h}:{m:02}:{s:02}.{cs:02}")
}

/// 将弹幕列表转换为 1920x1080 滚动 ASS 字幕（供 libmpv 原生 240Hz 硬件叠加渲染）
pub fn danmaku_to_ass(comments: &[DanmakuComment]) -> String {
    let mut ass = String::with_capacity(comments.len() * 120 + 1024);
    ass.push_str(
        "[Script Info]\n\
         ScriptType: v4.00+\n\
         PlayResX: 1920\n\
         PlayResY: 1080\n\
         WrapStyle: 2\n\
         ScaledBorderAndShadow: yes\n\n\
         [V4+ Styles]\n\
         Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n\
         Style: R2L,Microsoft YaHei,42,&H28FFFFFF,&H28FFFFFF,&H40000000,&H60000000,1,0,0,0,100,100,0,0,1,2,1,2,0,0,0,1\n\
         Style: TOP,Microsoft YaHei,42,&H28FFFFFF,&H28FFFFFF,&H40000000,&H60000000,1,0,0,0,100,100,0,0,1,2,1,8,0,0,0,1\n\n\
         [Events]\n\
         Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n",
    );

    const TRACKS: usize = 12;
    let mut track_free_at = [0.0f64; TRACKS];
    let duration = 10.5f64;

    for c in comments.iter().take(4000) {
        let clean = c.text.replace('\n', " ").replace('\r', "").replace('{', "(").replace('}', ")");
        if clean.is_empty() {
            continue;
        }
        let r = (c.color >> 16) & 0xFF;
        let g = (c.color >> 8) & 0xFF;
        let b = c.color & 0xFF;
        let color_tag = if c.color != 0xFFFFFF && c.color != 0 {
            format!("\\c&H{b:02X}{g:02X}{r:02X}&")
        } else {
            String::new()
        };

        let start = c.time_secs.max(0.0);
        if c.mode == 5 {
            // 顶部居中弹幕
            let end = start + 4.5;
            ass.push_str(&format!(
                "Dialogue: 1,{},{},TOP,,0,0,0,,{{{color_tag}}}{clean}\n",
                format_ass_time(start),
                format_ass_time(end)
            ));
        } else {
            // 滚动弹幕：挑一条最空闲的弹道
            let mut chosen = 0usize;
            for i in 0..TRACKS {
                if track_free_at[i] <= start {
                    chosen = i;
                    break;
                }
                if track_free_at[i] < track_free_at[chosen] {
                    chosen = i;
                }
            }
            let est_width = (clean.chars().count() as i32 * 40).clamp(160, 1200);
            let y = 58 + (chosen as i32) * 52;
            track_free_at[chosen] = start + 2.4;
            let end = start + duration;
            ass.push_str(&format!(
                "Dialogue: 0,{},{},R2L,,0,0,0,,{{\\move({},{},{},{}){color_tag}}}{clean}\n",
                format_ass_time(start),
                format_ass_time(end),
                1920 + est_width / 2,
                y,
                -est_width / 2,
                y
            ));
        }
    }
    ass
}

fn extract_episode_number(episode_name: &str) -> Option<usize> {
    let mut digits = String::new();
    for ch in episode_name.chars() {
        if ch.is_ascii_digit() {
            digits.push(ch);
        } else if !digits.is_empty() {
            if let Ok(n) = digits.parse::<usize>() {
                if (1..=2000).contains(&n) {
                    return Some(n);
                }
            }
            digits.clear();
        }
    }
    if !digits.is_empty() {
        if let Ok(n) = digits.parse::<usize>() {
            if (1..=2000).contains(&n) {
                return Some(n);
            }
        }
    }
    None
}

pub async fn fetch_danmaku(
    client: &Client,
    danmaku_url: Option<&str>,
    title: &str,
    episode_name: &str,
    output_dir: Option<PathBuf>,
) -> Result<DanmakuResult> {
    let mut comments = Vec::new();
    let mut source_name = String::new();

    // 1. 优先拉取爬虫自带 danmaku URL
    if let Some(u) = danmaku_url.map(str::trim).filter(|s| s.starts_with("http")) {
        if let Ok(resp) = client.get(u).timeout(Duration::from_secs(8)).send().await {
            if let Ok(body) = resp.text().await {
                let parsed = if body.trim_start().starts_with('{') {
                    parse_dandan_json(&body)
                } else {
                    parse_danmaku_xml(&body)
                };
                if !parsed.is_empty() {
                    comments = parsed;
                    source_name = "线路自带弹幕".to_string();
                }
            }
        }
    }

    // 2. 自动通过弹弹play公开 API 匹配片名 + 集数弹幕
    if comments.is_empty() && !title.trim().is_empty() {
        let clean_title = title
            .split(&[' ', '·', '-', '（', '(', '【', '['][..])
            .next()
            .unwrap_or(title)
            .trim();
        if !clean_title.is_empty() {
            let encoded = url::form_urlencoded::byte_serialize(clean_title.as_bytes()).collect::<String>();
            let search_url = format!("https://api.dandanplay.net/api/v2/search/episodes?anime={encoded}");
            if let Ok(resp) = client
                .get(&search_url)
                .header("Accept", "application/json")
                .timeout(Duration::from_secs(8))
                .send()
                .await
            {
                if let Ok(val) = resp.json::<serde_json::Value>().await {
                    let ep_num = extract_episode_number(episode_name).unwrap_or(1);
                    let mut chosen_ep_id: Option<i64> = None;
                    if let Some(animes) = val.get("animes").and_then(|v| v.as_array()) {
                        'outer: for anime in animes {
                            if let Some(eps) = anime.get("episodes").and_then(|v| v.as_array()) {
                                // 先按集数精准匹配，否则取第 ep_num-1 个或第一个
                                for ep in eps {
                                    let ep_title = ep.get("episodeTitle").and_then(|v| v.as_str()).unwrap_or("");
                                    if extract_episode_number(ep_title) == Some(ep_num) {
                                        chosen_ep_id = ep.get("episodeId").and_then(|v| v.as_i64());
                                        break 'outer;
                                    }
                                }
                                if let Some(ep) = eps.get(ep_num.saturating_sub(1)).or_else(|| eps.first()) {
                                    chosen_ep_id = ep.get("episodeId").and_then(|v| v.as_i64());
                                    break 'outer;
                                }
                            }
                        }
                    }
                    if let Some(ep_id) = chosen_ep_id {
                        let c_url = format!("https://api.dandanplay.net/api/v2/comment/{ep_id}?withRelated=true");
                        if let Ok(c_resp) = client
                            .get(&c_url)
                            .header("Accept", "application/json")
                            .timeout(Duration::from_secs(10))
                            .send()
                            .await
                        {
                            if let Ok(body) = c_resp.text().await {
                                let parsed = parse_dandan_json(&body);
                                if !parsed.is_empty() {
                                    comments = parsed;
                                    source_name = format!("弹弹play (ID:{ep_id})");
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    let ass_path = if !comments.is_empty() {
        let dir = output_dir.unwrap_or_else(|| std::env::temp_dir().join("solisreel-danmaku"));
        let _ = std::fs::create_dir_all(&dir);
        let file = dir.join(format!("danmaku_{}.ass", uuid::Uuid::new_v4().simple()));
        let ass_content = danmaku_to_ass(&comments);
        std::fs::write(&file, ass_content).ok().map(|_| file.to_string_lossy().to_string())
    } else {
        None
    };

    Ok(DanmakuResult {
        source: if source_name.is_empty() { "未匹配到弹幕".into() } else { source_name },
        count: comments.len(),
        ass_path,
        comments,
    })
}

// ============================================================
// 2. 在线网络字幕搜索与下载
// ============================================================

pub async fn search_online_subtitles(client: &Client, keyword: &str) -> Result<Vec<OnlineSubtitleItem>> {
    let q = keyword.trim();
    if q.is_empty() {
        return Ok(Vec::new());
    }
    let encoded = url::form_urlencoded::byte_serialize(q.as_bytes()).collect::<String>();
    let mut results = Vec::new();

    // 源 1: OpenSubtitles REST 公共查询（免登录直出下载链接）
    let os_url = format!("https://rest.opensubtitles.org/search/query-{encoded}/sublanguageid-chi,zht,zhe,eng");
    if let Ok(resp) = client
        .get(&os_url)
        .header("User-Agent", "TemporaryUserAgent")
        .timeout(Duration::from_secs(8))
        .send()
        .await
    {
        if let Ok(arr) = resp.json::<Vec<serde_json::Value>>().await {
            for item in arr.into_iter().take(20) {
                let title = item
                    .get("SubFileName")
                    .and_then(|v| v.as_str())
                    .or_else(|| item.get("MovieReleaseName").and_then(|v| v.as_str()))
                    .unwrap_or("")
                    .trim()
                    .to_string();
                let dl = item
                    .get("SubDownloadLink")
                    .and_then(|v| v.as_str())
                    .unwrap_or("")
                    .trim()
                    .replace(".gz", "");
                let lang = item
                    .get("LanguageName")
                    .and_then(|v| v.as_str())
                    .unwrap_or("中文字幕")
                    .to_string();
                let fmt = item
                    .get("SubFormat")
                    .and_then(|v| v.as_str())
                    .unwrap_or("srt")
                    .to_string();
                if !title.is_empty() && dl.starts_with("http") {
                    results.push(OnlineSubtitleItem {
                        title,
                        lang,
                        format: fmt,
                        source: "OpenSubtitles".into(),
                        download_url: dl,
                    });
                }
            }
        }
    }

    // 源 2: 字幕库 (zimuku.org) 公开搜索页解析
    let zmk_url = format!("https://zimuku.org/search?q={encoded}");
    if let Ok(resp) = client
        .get(&zmk_url)
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0 Safari/537.36")
        .timeout(Duration::from_secs(8))
        .send()
        .await
    {
        if let Ok(html) = resp.text().await {
            let mut rest = html.as_str();
            let mut added = 0usize;
            while added < 12 {
                let Some(idx) = rest.find("/detail/") else { break };
                rest = &rest[idx..];
                let Some(end_href) = rest.find('"') else { break };
                let href = &rest[..end_href];
                rest = &rest[end_href + 1..];
                let title = if let Some(t_idx) = rest.find("title=\"") {
                    let sub = &rest[t_idx + 7..];
                    sub.find('"').map(|q| xml_unescape(&sub[..q])).unwrap_or_default()
                } else {
                    String::new()
                };
                if !title.is_empty() && href.ends_with(".html") {
                    results.push(OnlineSubtitleItem {
                        title,
                        lang: "中文字幕".into(),
                        format: "srt/ass".into(),
                        source: "字幕库".into(),
                        download_url: format!("https://zimuku.org{href}"),
                    });
                    added += 1;
                }
            }
        }
    }

    Ok(results)
}

pub async fn download_online_subtitle(
    client: &Client,
    url: &str,
    output_dir: Option<PathBuf>,
) -> Result<String> {
    let dir = output_dir.unwrap_or_else(|| std::env::temp_dir().join("solisreel-subs"));
    std::fs::create_dir_all(&dir)?;

    let mut target_url = url.trim().to_string();
    // 如果是字幕库详情页，自动提取真实下载链接
    if target_url.contains("zimuku.org/detail/") {
        if let Ok(resp) = client
            .get(&target_url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/126.0 Safari/537.36")
            .timeout(Duration::from_secs(10))
            .send()
            .await
        {
            if let Ok(html) = resp.text().await {
                if let Some(pos) = html.find("/dld/") {
                    let sub = &html[pos..];
                    if let Some(end) = sub.find('"') {
                        target_url = format!("https://zimuku.org{}", &sub[..end]);
                    }
                }
            }
        }
    }

    let resp = client
        .get(&target_url)
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/126.0 Safari/537.36")
        .header("Referer", "https://zimuku.org/")
        .timeout(Duration::from_secs(15))
        .send()
        .await
        .context("下载在线字幕失败")?;

    let ext = if target_url.to_ascii_lowercase().contains(".ass") {
        "ass"
    } else if target_url.to_ascii_lowercase().contains(".vtt") {
        "vtt"
    } else {
        "srt"
    };
    let bytes = resp.bytes().await?;
    if bytes.is_empty() {
        return Err(anyhow!("下载到的字幕文件为空"));
    }
    let path = dir.join(format!("online_{}.{ext}", uuid::Uuid::new_v4().simple()));
    std::fs::write(&path, &bytes)?;
    Ok(path.to_string_lossy().to_string())
}

// ============================================================
// 3. 局域网 DLNA / UPnP 自动发现电视设备 + 一键投屏
// ============================================================

pub fn detect_local_lan_ip(target_host: Option<&str>) -> Option<String> {
    let probe_addr = match target_host {
        Some(h) if !h.is_empty() => format!("{h}:80"),
        _ => "223.5.5.5:80".to_string(),
    };
    let sock = std::net::UdpSocket::bind("0.0.0.0:0").ok()?;
    sock.connect(&probe_addr).or_else(|_| sock.connect("8.8.8.8:80")).ok()?;
    match sock.local_addr().ok()?.ip() {
        IpAddr::V4(v4) if !v4.is_loopback() => Some(v4.to_string()),
        _ => None,
    }
}

pub async fn dlna_discover(client: &Client, timeout_ms: u64) -> Result<Vec<DlnaDevice>> {
    let socket = UdpSocket::bind(SocketAddr::from((Ipv4Addr::UNSPECIFIED, 0)))
        .await
        .context("绑定 UDP 端口失败")?;
    let _ = socket.set_broadcast(true);
    let mcast = SocketAddr::from((Ipv4Addr::new(239, 255, 255, 250), 1900));

    let targets = [
        "urn:schemas-upnp-org:service:AVTransport:1",
        "urn:schemas-upnp-org:device:MediaRenderer:1",
    ];
    for st in targets {
        let msg = format!(
            "M-SEARCH * HTTP/1.1\r\n\
             HOST: 239.255.255.250:1900\r\n\
             MAN: \"ssdp:discover\"\r\n\
             MX: 2\r\n\
             ST: {st}\r\n\r\n"
        );
        let _ = socket.send_to(msg.as_bytes(), mcast).await;
    }

    let mut locations: HashSet<String> = HashSet::new();
    let deadline = tokio::time::Instant::now() + Duration::from_millis(timeout_ms.clamp(800, 4000));
    let mut buf = [0u8; 4096];

    loop {
        let now = tokio::time::Instant::now();
        if now >= deadline {
            break;
        }
        match tokio::time::timeout(deadline - now, socket.recv_from(&mut buf)).await {
            Ok(Ok((n, _peer))) => {
                let text = String::from_utf8_lossy(&buf[..n]);
                for line in text.lines() {
                    if let Some((k, v)) = line.split_once(':') {
                        if k.trim().eq_ignore_ascii_case("LOCATION") {
                            let loc = v.trim();
                            if loc.starts_with("http://") || loc.starts_with("https://") {
                                locations.insert(loc.to_string());
                            }
                        }
                    }
                }
            }
            _ => break,
        }
    }

    let mut devices = Vec::new();
    let mut seen_controls: HashSet<String> = HashSet::new();
    for loc in locations {
        if let Ok(resp) = client.get(&loc).timeout(Duration::from_secs(3)).send().await {
            if let Ok(xml) = resp.text().await {
                if let Some(dev) = parse_dlna_device_xml(&loc, &xml) {
                    if seen_controls.insert(dev.control_url.clone()) {
                        devices.push(dev);
                    }
                }
            }
        }
    }
    devices.sort_by(|a, b| a.name.cmp(&b.name));
    Ok(devices)
}

fn parse_dlna_device_xml(location: &str, xml: &str) -> Option<DlnaDevice> {
    let base = url::Url::parse(location).ok()?;
    let host = base.host_str().unwrap_or("").to_string();
    let name = extract_tag_text(xml, "friendlyName")
        .filter(|s| !s.is_empty())
        .unwrap_or_else(|| format!("DLNA 设备 ({host})"));

    // 查找 AVTransport:1 服务对应的 controlURL
    let mut control_url = None;
    let mut rest = xml;
    while let Some(s_start) = rest.find("<service>") {
        rest = &rest[s_start + 9..];
        let Some(s_end) = rest.find("</service>") else { break };
        let block = &rest[..s_end];
        rest = &rest[s_end + 10..];
        if block.contains("AVTransport") {
            if let Some(ctrl) = extract_tag_text(block, "controlURL") {
                if let Ok(joined) = base.join(&ctrl) {
                    control_url = Some(joined.to_string());
                    break;
                }
            }
        }
    }
    let control_url = control_url?;
    Some(DlnaDevice {
        id: format!("{host}:{}", base.port_or_known_default().unwrap_or(80)),
        name,
        host,
        location: location.to_string(),
        control_url,
    })
}

pub async fn dlna_cast(
    client: &Client,
    control_url: &str,
    media_url: &str,
    title: &str,
) -> Result<()> {
    let ctrl = url::Url::parse(control_url).context("无效的 DLNA control_url")?;
    let mut cast_url = media_url.trim().to_string();
    // 若当前播放地址是 127.0.0.1 本地 Relay，自动替换为与电视同网段的本机局域网 IP
    if cast_url.contains("://127.0.0.1:") || cast_url.contains("://localhost:") {
        if let Some(lan_ip) = detect_local_lan_ip(ctrl.host_str()) {
            cast_url = cast_url
                .replace("://127.0.0.1:", &format!("://{lan_ip}:"))
                .replace("://localhost:", &format!("://{lan_ip}:"));
        }
    }

    let safe_url = xml_escape(&cast_url);
    let safe_title = xml_escape(if title.trim().is_empty() { "SolisReel 视频" } else { title.trim() });
    let didl = format!(
        "&lt;DIDL-Lite xmlns=&quot;urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/&quot; \
         xmlns:dc=&quot;http://purl.org/dc/elements/1.1/&quot; \
         xmlns:upnp=&quot;urn:schemas-upnp-org:metadata-1-0/upnp/&quot;&gt;\
         &lt;item id=&quot;0&quot; parentID=&quot;-1&quot; restricted=&quot;1&quot;&gt;\
         &lt;dc:title&gt;{safe_title}&lt;/dc:title&gt;\
         &lt;upnp:class&gt;object.item.videoItem&lt;/upnp:class&gt;\
         &lt;res protocolInfo=&quot;http-get:*:video/mp4:*&quot;&gt;{safe_url}&lt;/res&gt;\
         &lt;/item&gt;&lt;/DIDL-Lite&gt;"
    );

    let set_uri_body = format!(
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\
         <s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">\
         <s:Body>\
         <u:SetAVTransportURI xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">\
         <InstanceID>0</InstanceID>\
         <CurrentURI>{safe_url}</CurrentURI>\
         <CurrentURIMetaData>{didl}</CurrentURIMetaData>\
         </u:SetAVTransportURI>\
         </s:Body></s:Envelope>"
    );

    let r1 = client
        .post(control_url)
        .header("Content-Type", "text/xml; charset=\"utf-8\"")
        .header("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI\"")
        .body(set_uri_body)
        .timeout(Duration::from_secs(8))
        .send()
        .await
        .context("发送 SetAVTransportURI 失败")?;
    if !r1.status().is_success() {
        return Err(anyhow!("电视拒绝投屏地址 (HTTP {})", r1.status()));
    }

    let play_body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\
        <s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\">\
        <s:Body>\
        <u:Play xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">\
        <InstanceID>0</InstanceID>\
        <Speed>1</Speed>\
        </u:Play>\
        </s:Body></s:Envelope>";

    let r2 = client
        .post(control_url)
        .header("Content-Type", "text/xml; charset=\"utf-8\"")
        .header("SOAPACTION", "\"urn:schemas-upnp-org:service:AVTransport:1#Play\"")
        .body(play_body)
        .timeout(Duration::from_secs(8))
        .send()
        .await
        .context("发送 Play 指令失败")?;
    if !r2.status().is_success() {
        return Err(anyhow!("电视起播指令失败 (HTTP {})", r2.status()));
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parse_danmaku_xml_and_ass_generation() {
        let xml = r#"<i><d p="12.5,1,25,16711680,1700000,0,abc,1">前方高能！</d><d p="5.0,5,25,16777215,1700001,0,def,2">顶部测试</d></i>"#;
        let list = parse_danmaku_xml(xml);
        assert_eq!(list.len(), 2);
        assert_eq!(list[0].text, "顶部测试");
        assert_eq!(list[1].text, "前方高能！");
        let ass = danmaku_to_ass(&list);
        assert!(ass.contains("[Events]"));
        assert!(ass.contains("前方高能！"));
        assert!(ass.contains("\\c&H0000FF&")); // RGB FF0000 -> ASS BGR 0000FF
    }

    #[test]
    fn test_parse_dlna_device_xml() {
        let xml = r#"<root><device><friendlyName>客厅小米电视</friendlyName><serviceList><service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType><controlURL>/upnp/control/AVTransport1</controlURL></service></serviceList></device></root>"#;
        let dev = parse_dlna_device_xml("http://192.168.1.88:49152/description.xml", xml).unwrap();
        assert_eq!(dev.name, "客厅小米电视");
        assert_eq!(dev.control_url, "http://192.168.1.88:49152/upnp/control/AVTransport1");
    }
}
