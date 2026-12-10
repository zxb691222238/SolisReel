//! 网盘扫码登录（夸克 / UC 网页 Cookie 扫码 + UC TV 授权扫码）与网页登录窗口 Cookie 自动抓取。

use anyhow::{anyhow, Context, Result};
use qrcode::render::svg;
use qrcode::QrCode;
use serde::Serialize;
use serde_json::Value;
use sha2::{Digest, Sha256};
use std::collections::{BTreeMap, HashMap};
use std::sync::OnceLock;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use tokio::sync::Mutex;

const WEB_UA: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
const TV_UA: &str = "Mozilla/5.0 (Linux; U; Android 13; zh-cn; M2004J7AC Build/UKQ1.231108.001) AppleWebKit/533.1 (KHTML, like Gecko) Mobile Safari/533.1";
const UCTV_API: &str = "https://open-api-drive.uc.cn";
const UCTV_CLIENT_ID: &str = "5acf882d27b74502b7040b0c65519aa7";
const UCTV_SIGN_KEY: &str = "l3srvtd7p42l0d0x1u8d7yc8ye9kki4d";
const QR_BIZ: &str = "S%3Acustom%7COPT%3ASAREA%400%7COPT%3AIMMERSIVE%401%7COPT%3ABACK_BTN_STYLE%400";
const SESSION_TTL: Duration = Duration::from_secs(300);

#[derive(Debug, Clone, Serialize)]
pub struct QrStartResult {
    pub session_id: String,
    pub provider: String,
    /// `data:` URL，可直接用于 `<img src>`
    pub qr_image: String,
    pub hint: String,
}

#[derive(Debug, Clone, Serialize)]
pub struct QrPollResult {
    /// pending | done | expired | error
    pub status: String,
    pub message: String,
    /// 登录成功后需写入的存储键（quark / uc / uc_tv）
    pub save_key: Option<String>,
    pub value: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub extra_save_key: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    pub extra_value: Option<String>,
}    

#[derive(Clone)]
enum QrKind {
    /// 夸克 / UC 网页扫码（CAS service ticket -> Cookie）
    Cas {
        cas_host: &'static str,
        client_id: &'static str,
        account_url: &'static str,
        config_url: &'static str,
        save_key: &'static str,
    },
    /// UC TV 授权扫码（query_token -> code -> refresh_token）
    UcTv,
}

#[derive(Clone)]
struct QrSession {
    kind: QrKind,
    token: String,
    request_id: String,
    device_id: String,
    created: Instant,
}

fn sessions() -> &'static Mutex<HashMap<String, QrSession>> {
    static S: OnceLock<Mutex<HashMap<String, QrSession>>> = OnceLock::new();
    S.get_or_init(|| Mutex::new(HashMap::new()))
}

fn now_millis() -> u128 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(0)
}

fn rand_hex(len: usize) -> String {
    let mut out = String::new();
    let mut seed = now_millis() ^ (std::process::id() as u128) << 17;
    while out.len() < len {
        let mut h = Sha256::new();
        h.update(seed.to_le_bytes());
        h.update(out.as_bytes());
        let digest = h.finalize();
        for b in digest.iter() {
            out.push_str(&format!("{:02x}", b));
        }
        seed = seed.wrapping_mul(6364136223846793005).wrapping_add(1442695040888963407);
    }
    out.truncate(len);
    out
}

fn uuid_like() -> String {
    let h = rand_hex(32);
    format!("{}-{}-{}-{}-{}", &h[0..8], &h[8..12], &h[12..16], &h[16..20], &h[20..32])
}

fn qr_svg_data_url(content: &str) -> Result<String> {
    let code = QrCode::new(content.as_bytes()).context("生成二维码失败")?;
    let svg_str = code
        .render::<svg::Color>()
        .min_dimensions(260, 260)
        .quiet_zone(true)
        .dark_color(svg::Color("#000000"))
        .light_color(svg::Color("#ffffff"))
        .build();
    let encoded: String = svg_str
        .chars()
        .map(|c| match c {
            '#' => "%23".to_string(),
            '"' => "'".to_string(),
            '\n' | '\r' => String::new(),
            '<' => "%3C".to_string(),
            '>' => "%3E".to_string(),
            _ => c.to_string(),
        })
        .collect();
    Ok(format!("data:image/svg+xml;charset=utf-8,{encoded}"))
}

fn plain_client() -> Result<reqwest::Client> {
    reqwest::Client::builder()
        .redirect(reqwest::redirect::Policy::none())
        .timeout(Duration::from_secs(15))
        .build()
        .context("创建 HTTP 客户端失败")
}

fn merge_set_cookies(jar: &mut BTreeMap<String, String>, headers: &reqwest::header::HeaderMap) {
    for v in headers.get_all(reqwest::header::SET_COOKIE).iter() {
        if let Ok(s) = v.to_str() {
            let first = s.split(';').next().unwrap_or("").trim();
            if let Some((k, val)) = first.split_once('=') {
                let k = k.trim();
                let val = val.trim();
                if k.is_empty() {
                    continue;
                }
                if val.is_empty() || val.eq_ignore_ascii_case("deleted") {
                    jar.remove(k);
                } else {
                    jar.insert(k.to_string(), val.to_string());
                }
            }
        }
    }
}

fn jar_to_string(jar: &BTreeMap<String, String>) -> String {
    jar.iter()
        .map(|(k, v)| format!("{k}={v}"))
        .collect::<Vec<_>>()
        .join("; ")
}

fn uctv_common_query(device_id: &str) -> String {
    format!(
        "access_token=&app_ver=1.6.5&device_id={device_id}&device_brand=Xiaomi&platform=tv&device_name=M2004J7AC&device_model=M2004J7AC&build_device=M2004J7AC&build_product=M2004J7AC&device_gpu=Adreno%20(TM)%20550&activity_rect=%7B%7D&channel=UCTVOFFICIALWEB"
    )
}

fn uctv_headers(method: &str, path: &str) -> Vec<(&'static str, String)> {
    let tm = now_millis().to_string();
    let mut h = Sha256::new();
    h.update(format!("{method}&{path}&{tm}&{UCTV_SIGN_KEY}").as_bytes());
    let token: String = h.finalize().iter().map(|b| format!("{:02x}", b)).collect();
    vec![
        ("User-Agent", TV_UA.to_string()),
        ("x-pan-tm", tm),
        ("x-pan-token", token),
        ("x-pan-client-id", UCTV_CLIENT_ID.to_string()),
    ]
}

pub async fn start(provider: &str) -> Result<QrStartResult> {
    let client = plain_client()?;
    let key = provider.trim().to_ascii_lowercase();
    let session_id = rand_hex(24);
    let request_id = uuid_like();
    {
        let mut guard = sessions().lock().await;
        guard.retain(|_, s| s.created.elapsed() < SESSION_TTL);
    }

    let (session, qr_image, hint) = match key.as_str() {
        "quark" | "uc" => {
            let (cas_host, client_id, short_url, account_url, config_url, save_key, app_name) = if key == "quark" {
                (
                    "https://uop.quark.cn",
                    "532",
                    "https://su.quark.cn/4_eMHBJ",
                    "https://pan.quark.cn/account/info",
                    "https://drive-pc.quark.cn/1/clouddrive/config?pr=ucpro&fr=pc&uc_param_str=",
                    "quark",
                    "夸克 App",
                )
            } else {
                (
                    "https://api.open.uc.cn",
                    "381",
                    "https://su.uc.cn/1_n0ZCv",
                    "https://drive.uc.cn/account/info",
                    "https://pc-api.uc.cn/1/clouddrive/config?pr=UCBrowser&fr=pc",
                    "uc",
                    "UC 浏览器 App",
                )
            };
            let url = format!(
                "{cas_host}/cas/ajax/getTokenForQrcodeLogin?client_id={client_id}&v=1.2&request_id={request_id}"
            );
            let resp: Value = client
                .get(&url)
                .header("User-Agent", WEB_UA)
                .send()
                .await
                .context("请求扫码令牌失败")?
                .json()
                .await
                .context("解析扫码令牌失败")?;
            let token = resp
                .pointer("/data/members/token")
                .and_then(Value::as_str)
                .ok_or_else(|| anyhow!("获取扫码令牌失败: {resp}"))?
                .to_string();
            let qr_content = format!(
                "{short_url}?token={token}&client_id={client_id}&ssb=weblogin&uc_param_str=&uc_biz_str={QR_BIZ}"
            );
            (
                QrSession {
                    kind: QrKind::Cas {
                        cas_host,
                        client_id,
                        account_url,
                        config_url,
                        save_key,
                    },
                    token,
                    request_id: request_id.clone(),
                    device_id: String::new(),
                    created: Instant::now(),
                },
                qr_svg_data_url(&qr_content)?,
                format!("请使用{app_name}扫描二维码并在手机上确认登录"),
            )
        }
        "uc_tv" => {
            let device_id = rand_hex(32);
            let path = "/oauth/authorize";
            let url = format!(
                "{UCTV_API}{path}?req_id={}&{}&auth_type=code&client_id={UCTV_CLIENT_ID}&scope=netdisk&qrcode=1&qr_width=460&qr_height=460",
                uuid_like(),
                uctv_common_query(&device_id)
            );
            let mut req = client.get(&url);
            for (k, v) in uctv_headers("GET", path) {
                req = req.header(k, v);
            }
            let resp: Value = req
                .send()
                .await
                .context("请求 UC TV 授权二维码失败")?
                .json()
                .await
                .context("解析 UC TV 授权二维码失败")?;
            let qr_data = resp
                .get("qr_data")
                .and_then(Value::as_str)
                .ok_or_else(|| anyhow!("UC TV 未返回二维码: {resp}"))?;
            let query_token = resp
                .get("query_token")
                .and_then(Value::as_str)
                .ok_or_else(|| anyhow!("UC TV 未返回 query_token: {resp}"))?
                .to_string();
            (
                QrSession {
                    kind: QrKind::UcTv,
                    token: query_token,
                    request_id: request_id.clone(),
                    device_id,
                    created: Instant::now(),
                },
                format!("data:image/png;base64,{qr_data}"),
                "请使用 UC 浏览器 App 扫码，并在手机上确认 TV 授权".to_string(),
            )
        }
        other => return Err(anyhow!("{other} 暂不支持扫码登录，请使用网页登录或手动 Cookie")),
    };

    sessions().lock().await.insert(session_id.clone(), session);
    Ok(QrStartResult {
        session_id,
        provider: key,
        qr_image,
        hint,
    })
}

fn pending(msg: &str) -> QrPollResult {
    QrPollResult {
        status: "pending".into(),
        message: msg.into(),
        save_key: None,
        value: None, extra_save_key: None, extra_value: None,
    }
}

pub async fn poll(session_id: &str) -> Result<QrPollResult> {
    let Some(sess) = sessions().lock().await.get(session_id).cloned() else {
        return Ok(QrPollResult {
            status: "expired".into(),
            message: "二维码已失效，请刷新".into(),
            save_key: None,
            value: None, extra_save_key: None, extra_value: None,
        });
    };
    if sess.created.elapsed() >= SESSION_TTL {
        sessions().lock().await.remove(session_id);
        return Ok(QrPollResult {
            status: "expired".into(),
            message: "二维码已过期，请刷新".into(),
            save_key: None,
            value: None, extra_save_key: None, extra_value: None,
        });
    }
    let client = plain_client()?;

    let result = match &sess.kind {
        QrKind::Cas {
            cas_host,
            client_id,
            account_url,
            config_url,
            save_key,
        } => {
            let url = format!(
                "{cas_host}/cas/ajax/getServiceTicketByQrcodeToken?client_id={client_id}&v=1.2&token={}&request_id={}",
                sess.token, sess.request_id
            );
            let resp: Value = client
                .get(&url)
                .header("User-Agent", WEB_UA)
                .send()
                .await?
                .json()
                .await?;
            let status = resp.get("status").and_then(Value::as_i64).unwrap_or(0);
            if status != 2000000 {
                let msg = resp.get("message").and_then(Value::as_str).unwrap_or("");
                if status == 50004002 || msg.to_ascii_lowercase().contains("expire") {
                    QrPollResult {
                        status: "expired".into(),
                        message: "二维码已过期，请刷新".into(),
                        save_key: None,
                        value: None, extra_save_key: None, extra_value: None,
                    }
                } else {
                    pending("等待扫码确认...")
                }
            } else {
                let st = resp
                    .pointer("/data/members/service_ticket")
                    .and_then(Value::as_str)
                    .ok_or_else(|| anyhow!("登录票据缺失: {resp}"))?;
                let mut jar = BTreeMap::new();
                let r1 = client
                    .get(format!("{account_url}?st={st}&lw=scan"))
                    .header("User-Agent", WEB_UA)
                    .send()
                    .await
                    .context("兑换登录 Cookie 失败")?;
                merge_set_cookies(&mut jar, r1.headers());
                if !jar.is_empty() {
                    if let Ok(r2) = client
                        .get(*config_url)
                        .header("User-Agent", WEB_UA)
                        .header("Cookie", jar_to_string(&jar))
                        .send()
                        .await
                    {
                        merge_set_cookies(&mut jar, r2.headers());
                    }
                }
                if !jar.contains_key("__pus") {
                    QrPollResult {
                        status: "error".into(),
                        message: "扫码成功但未获取到登录 Cookie（__pus），请重试或使用网页登录".into(),
                        save_key: None,
                        value: None, extra_save_key: None, extra_value: None,
                    }
                } else {
                    QrPollResult {
                        status: "done".into(),
                        message: "登录成功，Cookie 已保存".into(),
                        save_key: Some((*save_key).to_string()),
                        value: Some(jar_to_string(&jar)), extra_save_key: None, extra_value: None,
                    }
                }
            }
        }
        QrKind::UcTv => {
            let path = "/oauth/code";
            let url = format!(
                "{UCTV_API}{path}?req_id={}&{}&client_id={UCTV_CLIENT_ID}&scope=netdisk&query_token={}",
                uuid_like(),
                uctv_common_query(&sess.device_id),
                sess.token
            );
            let mut req = client.get(&url);
            for (k, v) in uctv_headers("GET", path) {
                req = req.header(k, v);
            }
            let resp = req.send().await?;
            let body: Value = resp.json().await.unwrap_or(Value::Null);
            let code = body
                .get("code")
                .and_then(Value::as_str)
                .or_else(|| body.pointer("/data/code").and_then(Value::as_str))
                .map(str::to_string);
            match code {
                None => {
                    let errno = body.get("errno").and_then(Value::as_i64).unwrap_or(0);
                    if errno == 11003 || errno == 0 {
                        pending("等待手机确认授权...")
                    } else {
                        let info = body.get("error_info").and_then(Value::as_str).unwrap_or("");
                        if info.contains("过期") || info.contains("失效") {
                            QrPollResult {
                                status: "expired".into(),
                                message: "二维码已过期，请刷新".into(),
                                save_key: None,
                                value: None, extra_save_key: None, extra_value: None,
                            }
                        } else {
                            pending(&format!("等待手机确认授权...{info}"))
                        }
                    }
                }
                Some(code) => match exchange_uctv_token(&client, &sess.device_id, &code).await {
                    Ok(token_val) => QrPollResult {
                        status: "done".into(),
                        message: "UC TV 授权成功".into(),
                        save_key: Some("uc_tv".into()),
                        value: Some(token_val), extra_save_key: Some("uc_tv_device_id".into()), extra_value: Some(sess.device_id.clone()),
                    },
                    Err(e) => QrPollResult {
                        status: "error".into(),
                        message: format!("已确认授权，但兑换 Token 失败: {e}"),
                        save_key: None,
                        value: None, extra_save_key: None, extra_value: None,
                    },
                },
            }
        }
    };

    if result.status != "pending" {
        sessions().lock().await.remove(session_id);
    }
    Ok(result)
}

async fn exchange_uctv_token(client: &reqwest::Client, device_id: &str, code: &str) -> Result<String> {
    let body = serde_json::json!({
        "req_id": uuid_like(),
        "app_ver": "1.6.5",
        "device_id": device_id,
        "device_brand": "Xiaomi",
        "platform": "tv",
        "device_name": "M2004J7AC",
        "device_model": "M2004J7AC",
        "build_device": "M2004J7AC",
        "build_product": "M2004J7AC",
        "device_gpu": "Adreno (TM) 550",
        "activity_rect": "{}",
        "channel": "UCTVOFFICIALWEB",
        "client_id": UCTV_CLIENT_ID,
        "code": code,
        "grant_type": "authorization_code",
    });
    let resp = client
        .post("https://api.extscreen.com/ucdrive/token")
        .header("User-Agent", TV_UA)
        .json(&body)
        .send()
        .await?;
    let text = resp.text().await.unwrap_or_default();
    let val: Value = serde_json::from_str(&text).unwrap_or(Value::Null);
    if let Some(rt) = val
        .pointer("/data/refresh_token")
        .or_else(|| val.get("refresh_token"))
        .and_then(Value::as_str)
        .map(str::trim)
        .filter(|s| !s.is_empty())
    {
        return Ok(text);
    }
    let err_msg = val
        .pointer("/data/error_info")
        .or_else(|| val.get("error_info"))
        .or_else(|| val.get("message"))
        .and_then(Value::as_str)
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_string)
        .unwrap_or_else(|| val.to_string());
    Err(anyhow!(err_msg))
}

/// 网页登录窗口中判定“已登录”的关键 Cookie 名
pub fn login_cookie_keys(provider: &str) -> &'static [&'static str] {
    match provider {
        "quark" | "uc" => &["__pus"],
        "baidu" => &["BDUSS"],
        "pan115" => &["UID", "CID"],
        "bilibili" => &["SESSDATA"],
        _ => &[],
    }
}
