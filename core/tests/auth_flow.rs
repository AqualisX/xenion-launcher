mod common;

use common::{serve, Route};
use std::collections::HashMap;
use xenion_core::auth::{minecraft_login, poll_token, start_device_login, AuthEndpoints, Poll};
use xenion_core::CoreError;

fn r(body: &str) -> Route {
    Route { body: body.as_bytes().to_vec(), head_len: None, fail_first: 0 }
}
fn ep(base: &str) -> AuthEndpoints {
    AuthEndpoints {
        device_code: format!("{base}/devicecode"),
        token: format!("{base}/token"),
        xbl: format!("{base}/xbl"),
        xsts: format!("{base}/xsts"),
        mc_login: format!("{base}/mclogin"),
        entitlements: format!("{base}/ent"),
        profile: format!("{base}/profile"),
    }
}

#[test]
fn device_login_returns_code_for_the_user() {
    let mut m = HashMap::new();
    m.insert("/devicecode".into(), r(r#"{"device_code":"DC","user_code":"ABCD-EFGH","verification_uri":"https://www.microsoft.com/link","expires_in":900,"interval":5,"message":"m"}"#));
    let s = serve(m);
    let d = start_device_login(&ep(&s.base), "client").unwrap();
    assert_eq!(d.user_code, "ABCD-EFGH");
    assert_eq!(d.verification_uri, "https://www.microsoft.com/link");
    assert_eq!(d.interval_secs, 5);
}

#[test]
fn poll_reports_pending_until_user_finishes() {
    let mut m = HashMap::new();
    m.insert("/token".into(), r(r#"{"error":"authorization_pending"}"#));
    let s = serve(m);
    assert!(matches!(poll_token(&ep(&s.base), "client", "DC").unwrap(), Poll::Pending));
}

#[test]
fn poll_reports_expired_and_declined() {
    let mut m = HashMap::new();
    m.insert("/token".into(), r(r#"{"error":"expired_token"}"#));
    let s = serve(m);
    assert!(matches!(poll_token(&ep(&s.base), "client", "DC").unwrap(), Poll::Expired));
    let mut m = HashMap::new();
    m.insert("/token".into(), r(r#"{"error":"authorization_declined"}"#));
    let s = serve(m);
    assert!(matches!(poll_token(&ep(&s.base), "client", "DC").unwrap(), Poll::Declined));
}

#[test]
fn poll_returns_tokens_when_done() {
    let mut m = HashMap::new();
    m.insert("/token".into(), r(r#"{"access_token":"AT","refresh_token":"RT","expires_in":3600}"#));
    let s = serve(m);
    match poll_token(&ep(&s.base), "client", "DC").unwrap() {
        Poll::Done(t) => { assert_eq!(t.access_token, "AT"); assert_eq!(t.refresh_token, "RT"); }
        other => panic!("{other:?}"),
    }
}

fn full_chain(xsts: &str, ent: &str, profile: &str) -> AuthEndpoints {
    let mut m = HashMap::new();
    m.insert("/xbl".into(), r(r#"{"Token":"XBL","DisplayClaims":{"xui":[{"uhs":"UHS"}]}}"#));
    m.insert("/xsts".into(), r(xsts));
    m.insert("/mclogin".into(), r(r#"{"access_token":"MC","expires_in":86400}"#));
    m.insert("/ent".into(), r(ent));
    m.insert("/profile".into(), r(profile));
    let s = serve(m);
    let e = ep(&s.base);
    std::mem::forget(s); // เซิร์ฟเวอร์ทำงานต่อจนจบเทสต์
    e
}

#[test]
fn minecraft_login_returns_profile_and_skin_for_an_owner() {
    let e = full_chain(
        r#"{"Token":"XSTS","DisplayClaims":{"xui":[{"uhs":"UHS"}]}}"#,
        r#"{"items":[{"name":"product_minecraft"},{"name":"game_minecraft"}]}"#,
        r#"{"id":"0123456789abcdef0123456789abcdef","name":"Steve123","skins":[{"state":"ACTIVE","url":"https://textures.minecraft.net/texture/abc","variant":"CLASSIC"}]}"#,
    );
    let a = minecraft_login(&e, "AT").unwrap();
    assert_eq!(a.name, "Steve123");
    assert_eq!(a.uuid, "0123456789abcdef0123456789abcdef");
    assert_eq!(a.mc_token, "MC");
    assert!(a.owns_game);
    assert_eq!(a.skin_url.as_deref(), Some("https://textures.minecraft.net/texture/abc"));
}

#[test]
fn account_without_xbox_profile_gets_a_clear_error() {
    let e = full_chain(r#"{"XErr":2148916233,"Message":""}"#, r#"{"items":[]}"#, "{}");
    let err = minecraft_login(&e, "AT").unwrap_err();
    assert!(matches!(err, CoreError::Unsupported(ref m) if m.contains("Xbox")), "got {err:?}");
}

#[test]
fn account_that_does_not_own_the_game_is_flagged() {
    let e = full_chain(
        r#"{"Token":"XSTS","DisplayClaims":{"xui":[{"uhs":"UHS"}]}}"#,
        r#"{"items":[]}"#,
        r#"{"error":"NOT_FOUND"}"#,
    );
    let err = minecraft_login(&e, "AT").unwrap_err();
    assert!(matches!(err, CoreError::Unsupported(ref m) if m.contains("own")), "got {err:?}");
}
