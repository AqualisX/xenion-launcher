mod common;
use common::{serve_with, Route};
use sha1::{Digest, Sha1};
use std::collections::HashMap;
use xenion_core::fabric;

fn sha1_hex(b: &[u8]) -> String {
    Sha1::digest(b).iter().map(|x| format!("{x:02x}")).collect()
}
fn route(body: &[u8]) -> Route {
    Route { body: body.to_vec(), head_len: None, fail_first: 0 }
}

const LIB: &[u8] = b"asm bytes";
const LOADER: &[u8] = b"loader bytes";

fn server(inherits: &str, loader_sha: Option<String>) -> common::TestServer {
    let inherits = inherits.to_string();
    serve_with(move |base| {
        let mut r = HashMap::new();
        r.insert("/v2/versions/loader/1.21.11".into(),
            route(br#"[{"loader":{"version":"0.21.0-beta","stable":false}},{"loader":{"version":"0.20.1","stable":true}}]"#));
        let profile = format!(r#"{{"id":"fabric-loader-0.20.1-1.21.11","inheritsFrom":"{inherits}","mainClass":"x","libraries":[
            {{"name":"org.ow2.asm:asm:9.10.1","url":"{base}/maven/","sha1":"{}","size":{}}},
            {{"name":"net.fabricmc:fabric-loader:0.20.1","url":"{base}/maven/"}}]}}"#, sha1_hex(LIB), LIB.len());
        r.insert("/v2/versions/loader/1.21.11/0.20.1/profile/json".into(), route(profile.as_bytes()));
        r.insert("/maven/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar".into(), route(LIB));
        r.insert("/maven/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar".into(), route(LOADER));
        let sha = loader_sha.unwrap_or_else(|| format!("{}\n", sha1_hex(LOADER)));
        r.insert("/maven/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar.sha1".into(), route(sha.as_bytes()));
        r
    })
}

#[test]
fn installs_stable_loader_libraries_and_version_json() {
    let srv = server("1.21.11", None);
    let dir = tempfile::tempdir().unwrap();
    let id = fabric::install_fabric_with(&srv.base, "1.21.11", dir.path(), 10_000, &|_| {}).unwrap();
    assert_eq!(id, "fabric-loader-0.20.1-1.21.11");
    let g = dir.path();
    assert_eq!(std::fs::read(g.join("libraries/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar")).unwrap(), LIB);
    assert_eq!(std::fs::read(g.join("libraries/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar")).unwrap(), LOADER);
    let json = std::fs::read_to_string(g.join("versions/fabric-loader-0.20.1-1.21.11/fabric-loader-0.20.1-1.21.11.json")).unwrap();
    assert!(json.contains("\"inheritsFrom\":\"1.21.11\""));
    assert!(g.join("mods").is_dir());
}

#[test]
fn wrong_sha1_from_maven_fails_and_writes_no_version_json() {
    let srv = server("1.21.11", Some("0".repeat(40)));
    let dir = tempfile::tempdir().unwrap();
    assert!(fabric::install_fabric_with(&srv.base, "1.21.11", dir.path(), 10_000, &|_| {}).is_err());
    assert!(!dir.path().join("versions/fabric-loader-0.20.1-1.21.11").join("fabric-loader-0.20.1-1.21.11.json").exists());
}

#[test]
fn profile_for_another_game_version_is_refused() {
    let srv = server("1.20.1", None);
    let dir = tempfile::tempdir().unwrap();
    assert!(fabric::install_fabric_with(&srv.base, "1.21.11", dir.path(), 10_000, &|_| {}).is_err());
}

#[test]
fn refuses_when_disk_too_small() {
    let srv = server("1.21.11", None);
    let dir = tempfile::tempdir().unwrap();
    let e = fabric::install_fabric_with(&srv.base, "1.21.11", dir.path(), 0, &|_| {}).unwrap_err();
    assert!(matches!(e, xenion_core::CoreError::Disk { .. }), "{e:?}");
}

/// ต่อ meta.fabricmc.net จริง รันด้วย: cargo test -- --ignored
#[test]
#[ignore]
fn live_fabric_has_stable_loader_for_1_21_11() {
    let v = fabric::pick_loader(fabric::FABRIC_META_URL, "1.21.11").unwrap();
    assert!(v.starts_with("0."), "{v}");
}
