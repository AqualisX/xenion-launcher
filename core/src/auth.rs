//! ล็อกอินบัญชี Microsoft แบบ device code (เหมาะกับมือถือ) → Xbox Live → XSTS → Minecraft
//! ทุก URL ส่งเข้ามาทาง AuthEndpoints เพื่อทดสอบกับเซิร์ฟเวอร์จำลองได้

use crate::CoreError;
use serde::Deserialize;
use serde_json::{json, Value};

#[derive(Debug, Clone)]
pub struct AuthEndpoints {
    pub device_code: String,
    pub token: String,
    pub xbl: String,
    pub xsts: String,
    pub mc_login: String,
    pub entitlements: String,
    pub profile: String,
}

impl AuthEndpoints {
    pub fn microsoft() -> Self {
        AuthEndpoints {
            device_code: "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode".into(),
            token: "https://login.microsoftonline.com/consumers/oauth2/v2.0/token".into(),
            xbl: "https://user.auth.xboxlive.com/user/authenticate".into(),
            xsts: "https://xsts.auth.xboxlive.com/xsts/authorize".into(),
            mc_login: "https://api.minecraftservices.com/authentication/login_with_xbox".into(),
            entitlements: "https://api.minecraftservices.com/entitlements/mcstore".into(),
            profile: "https://api.minecraftservices.com/minecraft/profile".into(),
        }
    }
}

const SCOPE: &str = "XboxLive.signin offline_access";

#[derive(Debug, Clone, Deserialize)]
pub struct DeviceCode {
    pub device_code: String,
    pub user_code: String,
    pub verification_uri: String,
    #[serde(rename = "expires_in")]
    pub expires_secs: u64,
    #[serde(rename = "interval", default = "five")]
    pub interval_secs: u64,
}
fn five() -> u64 { 5 }

#[derive(Debug, Clone)]
pub struct MsToken {
    pub access_token: String,
    pub refresh_token: String,
}

#[derive(Debug)]
pub enum Poll {
    Pending,
    SlowDown,
    Expired,
    Declined,
    Done(MsToken),
}

#[derive(Debug, Clone)]
pub struct McAccount {
    pub uuid: String,
    pub name: String,
    pub mc_token: String,
    pub owns_game: bool,
    pub skin_url: Option<String>,
}

fn net<E: std::error::Error>(e: E) -> CoreError { CoreError::Network(crate::mojang::describe(&e)) }

fn client() -> Result<reqwest::blocking::Client, CoreError> {
    reqwest::blocking::Client::builder()
        .connect_timeout(std::time::Duration::from_secs(20))
        .timeout(std::time::Duration::from_secs(60))
        .build()
        .map_err(net)
}

fn json_of(resp: reqwest::blocking::Response) -> Result<Value, CoreError> {
    let text = resp.text().map_err(net)?;
    serde_json::from_str(&text).map_err(|e| CoreError::Corrupt(format!("คำตอบจากเซิร์ฟเวอร์อ่านไม่ได้: {e}")))
}

fn s(v: &Value, k: &str) -> Option<String> { v.get(k).and_then(|x| x.as_str()).map(String::from) }

pub fn start_device_login(ep: &AuthEndpoints, client_id: &str) -> Result<DeviceCode, CoreError> {
    let resp = client()?.post(&ep.device_code).form(&[("client_id", client_id), ("scope", SCOPE)]).send().map_err(net)?;
    let v = json_of(resp)?;
    if let Some(e) = s(&v, "error") {
        return Err(CoreError::Unsupported(format!("Microsoft refused the sign-in request: {e}")));
    }
    serde_json::from_value(v).map_err(|e| CoreError::Corrupt(format!("device code: {e}")))
}

pub fn poll_token(ep: &AuthEndpoints, client_id: &str, device_code: &str) -> Result<Poll, CoreError> {
    let resp = client()?
        .post(&ep.token)
        .form(&[("grant_type", "urn:ietf:params:oauth:grant-type:device_code"), ("client_id", client_id), ("device_code", device_code)])
        .send()
        .map_err(net)?;
    let v = json_of(resp)?;
    Ok(match s(&v, "error").as_deref() {
        Some("authorization_pending") => Poll::Pending,
        Some("slow_down") => Poll::SlowDown,
        Some("expired_token") => Poll::Expired,
        Some("authorization_declined") | Some("access_denied") => Poll::Declined,
        Some(other) => return Err(CoreError::Unsupported(format!("Microsoft sign-in failed: {other}"))),
        None => Poll::Done(MsToken {
            access_token: s(&v, "access_token").ok_or_else(|| CoreError::Corrupt("missing access_token".into()))?,
            refresh_token: s(&v, "refresh_token").unwrap_or_default(),
        }),
    })
}

pub fn refresh(ep: &AuthEndpoints, client_id: &str, refresh_token: &str) -> Result<MsToken, CoreError> {
    let resp = client()?
        .post(&ep.token)
        .form(&[("grant_type", "refresh_token"), ("client_id", client_id), ("refresh_token", refresh_token), ("scope", SCOPE)])
        .send()
        .map_err(net)?;
    let v = json_of(resp)?;
    if let Some(e) = s(&v, "error") {
        return Err(CoreError::Unsupported(format!("Please sign in again ({e})")));
    }
    Ok(MsToken {
        access_token: s(&v, "access_token").ok_or_else(|| CoreError::Corrupt("missing access_token".into()))?,
        refresh_token: s(&v, "refresh_token").unwrap_or_else(|| refresh_token.to_string()),
    })
}

fn xsts_error(code: i64) -> CoreError {
    CoreError::Unsupported(match code {
        2148916233 => "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com to create one, then try again.".into(),
        2148916235 => "Xbox Live is not available in this account's country or region.".into(),
        2148916236 | 2148916237 => "This account needs adult verification on xbox.com first.".into(),
        2148916238 => "This is a child account; an adult must add it to a Microsoft family first.".into(),
        other => format!("Xbox sign-in failed (XErr {other})."),
    })
}

/// ใช้ access token ของ Microsoft แลกเป็นบัญชี Minecraft (ตรวจว่าซื้อเกม + ดึงชื่อและสกิน)
pub fn minecraft_login(ep: &AuthEndpoints, ms_access_token: &str) -> Result<McAccount, CoreError> {
    let c = client()?;
    let xbl = json_of(
        c.post(&ep.xbl)
            .json(&json!({"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":format!("d={ms_access_token}")},
                          "RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}))
            .send().map_err(net)?,
    )?;
    let xbl_token = s(&xbl, "Token").ok_or_else(|| CoreError::Unsupported("Xbox Live sign-in failed.".into()))?;
    let xsts = json_of(
        c.post(&ep.xsts)
            .json(&json!({"Properties":{"SandboxId":"RETAIL","UserTokens":[xbl_token]},"RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}))
            .send().map_err(net)?,
    )?;
    if let Some(code) = xsts.get("XErr").and_then(|x| x.as_i64()) {
        return Err(xsts_error(code));
    }
    let xsts_token = s(&xsts, "Token").ok_or_else(|| CoreError::Unsupported("Xbox security sign-in failed.".into()))?;
    let uhs = xsts.pointer("/DisplayClaims/xui/0/uhs").and_then(|x| x.as_str()).unwrap_or_default().to_string();

    let mc = c.post(&ep.mc_login).json(&json!({"identityToken": format!("XBL3.0 x={uhs};{xsts_token}")})).send().map_err(net)?;
    if mc.status().as_u16() == 403 {
        return Err(CoreError::Unsupported(
            "Minecraft refused this app (403). The Azure app needs Mojang's approval first.".into(),
        ));
    }
    let mc = json_of(mc)?;
    let mc_token = s(&mc, "access_token").ok_or_else(|| CoreError::Unsupported("Minecraft sign-in failed.".into()))?;

    let ent = json_of(c.get(&ep.entitlements).bearer_auth(&mc_token).send().map_err(net)?)?;
    let owns = ent.get("items").and_then(|i| i.as_array()).is_some_and(|a| !a.is_empty());
    let prof = json_of(c.get(&ep.profile).bearer_auth(&mc_token).send().map_err(net)?)?;
    let (uuid, name) = match (s(&prof, "id"), s(&prof, "name")) {
        (Some(i), Some(n)) => (i, n),
        _ => {
            return Err(CoreError::Unsupported(if owns {
                "This account owns Minecraft but has no player name yet. Set one at minecraft.net first.".into()
            } else {
                "This account doesn't own Minecraft: Java Edition.".into()
            }))
        }
    };
    let skin_url = prof
        .get("skins")
        .and_then(|a| a.as_array())
        .and_then(|a| a.iter().find(|x| x.get("state").and_then(|v| v.as_str()) == Some("ACTIVE")))
        .and_then(|x| s(x, "url"));
    Ok(McAccount { uuid, name, mc_token, owns_game: true, skin_url })
}
