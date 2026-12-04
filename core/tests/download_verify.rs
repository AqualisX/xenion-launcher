mod common;

use common::{serve, Route};
use sha1::{Digest, Sha1};
use std::collections::HashMap;
use std::sync::atomic::Ordering;
use xenion_core::mojang::{
    download_game_with, fetch_latest_release, fetch_manifest, fetch_version_list, fetch_version, required_java_major, VersionJson,
    VersionRef,
};
use xenion_core::CoreError;

fn sha1_hex(b: &[u8]) -> String {
    Sha1::digest(b).iter().map(|x| format!("{x:02x}")).collect()
}
fn route(body: &[u8]) -> Route {
    Route { body: body.to_vec(), head_len: None, fail_first: 0 }
}

struct Fixture {
    base: String,
    gets: std::sync::Arc<std::sync::atomic::AtomicUsize>,
    version: VersionJson,
}

/// เซิร์ฟเวอร์จำลองที่มี client jar, library 1 ตัว, assetIndex + asset 2 ชิ้น
fn fixture(lib_served: &[u8]) -> Fixture {
    fixture_full(lib_served, 0, "com/example/lib/1/lib-1.jar", None)
}

/// extra_asset = (ชื่อ, hash) ที่ใส่ใน index โดยไม่มี route (ต้องไม่ถูกโหลด)
fn fixture_full(lib_served: &[u8], lib_fail_first: usize, lib_path: &str, extra_asset: Option<(&str, &str)>) -> Fixture {
    let client = b"client-jar-bytes".to_vec();
    let lib = b"library-bytes".to_vec();
    let (a1, a2) = (b"asset-one".to_vec(), b"asset-two".to_vec());
    let (h1, h2) = (sha1_hex(&a1), sha1_hex(&a2));
    let extra = extra_asset
        .map(|(n, h)| format!(r#","{n}":{{"hash":"{h}","size":5}}"#))
        .unwrap_or_default();
    let index = format!(
        r#"{{"objects":{{"a/one.png":{{"hash":"{h1}","size":{}}},"b/two.ogg":{{"hash":"{h2}","size":{}}}{extra}}}}}"#,
        a1.len(), a2.len()
    );
    let mut routes: HashMap<String, Route> = HashMap::new();
    routes.insert("/client.jar".into(), route(&client));
    routes.insert("/lib.jar".into(), Route { body: lib_served.to_vec(), head_len: None, fail_first: lib_fail_first });
    routes.insert("/index.json".into(), route(index.as_bytes()));
    routes.insert(format!("/res/{}/{}", &h1[..2], h1), route(&a1));
    routes.insert(format!("/res/{}/{}", &h2[..2], h2), route(&a2));
    let srv = serve(routes);
    let b = &srv.base;
    let total = client.len() + lib.len() + index.len() + a1.len() + a2.len();
    let json = format!(
        r#"{{"id":"9.9","mainClass":"net.minecraft.client.main.Main",
        "javaVersion":{{"majorVersion":21}},
        "assetIndex":{{"id":"9","url":"{b}/index.json","sha1":"{}","size":{},"totalSize":{}}},
        "downloads":{{"client":{{"url":"{b}/client.jar","sha1":"{}","size":{}}}}},
        "libraries":[
          {{"name":"com.example:lib:1","downloads":{{"artifact":{{"path":{lib_path:?},"url":"{b}/lib.jar","sha1":"{}","size":{}}}}}}}
        ]}}"#,
        sha1_hex(index.as_bytes()), index.len(), total,
        sha1_hex(&client), client.len(),
        sha1_hex(&lib), lib.len()
    );
    Fixture { base: srv.base.clone(), gets: srv.gets.clone(), version: serde_json::from_str(&json).unwrap() }
}

#[test]
fn download_game_verifies_sha1() {
    let f = fixture(b"library-bytes");
    let tmp = tempfile::tempdir().unwrap();
    download_game_with(&f.version, tmp.path(), 10_000, &format!("{}/res", f.base), &|_| {}).unwrap();
    assert!(tmp.path().join("versions/9.9/9.9.jar").exists());
    assert!(tmp.path().join("libraries/com/example/lib/1/lib-1.jar").exists());
    assert!(tmp.path().join("assets/indexes/9.json").exists());
    let h = sha1_hex(b"asset-one");
    assert!(tmp.path().join(format!("assets/objects/{}/{}", &h[..2], h)).exists());
}

#[test]
fn download_game_deletes_and_errors_on_sha1_mismatch() {
    // เซิร์ฟเวอร์ส่ง library คนละเนื้อหากับที่ sha1 ระบุ
    let f = fixture(b"TAMPERED-library");
    let tmp = tempfile::tempdir().unwrap();
    let err = download_game_with(&f.version, tmp.path(), 10_000, &format!("{}/res", f.base), &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
    assert!(!tmp.path().join("libraries/com/example/lib/1/lib-1.jar").exists());
}

#[test]
fn download_game_skips_files_already_valid() {
    let f = fixture(b"library-bytes");
    let tmp = tempfile::tempdir().unwrap();
    let res = format!("{}/res", f.base);
    download_game_with(&f.version, tmp.path(), 10_000, &res, &|_| {}).unwrap();
    let after_first = f.gets.load(Ordering::SeqCst);
    download_game_with(&f.version, tmp.path(), 10_000, &res, &|_| {}).unwrap();
    assert_eq!(f.gets.load(Ordering::SeqCst), after_first, "รอบสองต้องไม่โหลดซ้ำ");
}

#[test]
fn download_game_refuses_when_disk_too_small() {
    let mut f = fixture(b"library-bytes");
    f.version.downloads.client.size = 900_000_000; // client jar 900 MB
    let tmp = tempfile::tempdir().unwrap();
    let before = f.gets.load(Ordering::SeqCst);
    let err = download_game_with(&f.version, tmp.path(), 100, &format!("{}/res", f.base), &|_| {}).unwrap_err();
    match err {
        CoreError::Disk { needed_mb, free_mb } => {
            assert_eq!(free_mb, 100);
            assert!(needed_mb >= 900);
        }
        other => panic!("got {other:?}"),
    }
    // อนุญาตให้โหลดแค่ asset index (ไฟล์เล็ก) เพื่อรู้ขนาด — ห้ามแตะไฟล์ใหญ่
    assert!(f.gets.load(Ordering::SeqCst) <= before + 1, "ต้องไม่เริ่มโหลดไฟล์ใหญ่");
    assert!(!tmp.path().join("versions/9.9/9.9.jar").exists());
}

#[test]
fn required_java_major_reads_mojang_field() {
    let v: VersionJson = serde_json::from_str(
        r#"{"id":"x","mainClass":"M","javaVersion":{"majorVersion":21},
        "assetIndex":{"id":"1","url":"u","sha1":"s","size":1,"totalSize":1},
        "downloads":{"client":{"url":"u","sha1":"s","size":1}},"libraries":[]}"#,
    )
    .unwrap();
    assert_eq!(required_java_major(&v), 21);
}

#[test]
fn required_java_major_defaults_to_8_when_missing() {
    let v: VersionJson = serde_json::from_str(
        r#"{"id":"old","mainClass":"M",
        "assetIndex":{"id":"1","url":"u","sha1":"s","size":1,"totalSize":1},
        "downloads":{"client":{"url":"u","sha1":"s","size":1}},"libraries":[]}"#,
    )
    .unwrap();
    assert_eq!(required_java_major(&v), 8);
}

#[test]
fn fetch_manifest_parses_versions() {
    let body = br#"{"latest":{"release":"2","snapshot":"3"},"versions":[
        {"id":"2","type":"release","url":"http://x/2.json","sha1":"aa","releaseTime":"t"},
        {"id":"1","type":"release","url":"http://x/1.json","sha1":"bb","releaseTime":"t"}]}"#;
    let mut routes = HashMap::new();
    routes.insert("/manifest.json".to_string(), route(body));
    let srv = serve(routes);
    let list = fetch_manifest(&format!("{}/manifest.json", srv.base)).unwrap();
    assert_eq!(list.len(), 2);
    assert_eq!(list[0].id, "2");
    assert_eq!(list[0].sha1, "aa");
}

#[test]
fn fetch_latest_release_reads_manifest() {
    let body = br#"{"latest":{"release":"2","snapshot":"3"},"versions":[]}"#;
    let mut routes = HashMap::new();
    routes.insert("/manifest.json".to_string(), route(body));
    let srv = serve(routes);
    assert_eq!(fetch_latest_release(&format!("{}/manifest.json", srv.base)).unwrap(), "2");
}

#[test]
fn fetch_version_rejects_sha1_mismatch() {
    let mut routes = HashMap::new();
    routes.insert("/v.json".to_string(), route(b"{\"id\":\"x\"}"));
    let srv = serve(routes);
    let r = VersionRef { id: "x".into(), url: format!("{}/v.json", srv.base), sha1: "00".repeat(20) };
    let err = fetch_version(&r).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
}

/// ต่อเซิร์ฟเวอร์ Mojang จริง รันด้วย: cargo test -- --ignored
#[test]
#[ignore]
fn live_manifest_has_latest_release() {
    let list = fetch_manifest(xenion_core::mojang::MOJANG_MANIFEST_URL).unwrap();
    assert!(list.len() > 900, "got {}", list.len());
}

#[test]
fn download_game_disk_check_counts_only_missing_files() {
    let f = fixture(b"library-bytes");
    let tmp = tempfile::tempdir().unwrap();
    let res = format!("{}/res", f.base);
    download_game_with(&f.version, tmp.path(), 10_000, &res, &|_| {}).unwrap();
    // มีครบแล้ว → ไม่ต้องใช้พื้นที่เพิ่ม ต่อให้เหลือ 0 MB ก็ผ่าน
    download_game_with(&f.version, tmp.path(), 0, &res, &|_| {}).unwrap();
    // asset หายไปหนึ่งชิ้น (9 ไบต์ → ปัดขึ้น 1 MB): เหลือ 0 ต้องปฏิเสธ, เหลือ 1 ต้องผ่าน
    let h = sha1_hex(b"asset-one");
    std::fs::remove_file(tmp.path().join(format!("assets/objects/{}/{}", &h[..2], h))).unwrap();
    let err = download_game_with(&f.version, tmp.path(), 0, &res, &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Disk { .. }), "got {err:?}");
    download_game_with(&f.version, tmp.path(), 1, &res, &|_| {}).unwrap();
}

#[test]
fn download_game_retries_transient_failures() {
    let f = fixture_full(b"library-bytes", 2, "com/example/lib/1/lib-1.jar", None);
    let tmp = tempfile::tempdir().unwrap();
    download_game_with(&f.version, tmp.path(), 10_000, &format!("{}/res", f.base), &|_| {}).unwrap();
    assert!(tmp.path().join("libraries/com/example/lib/1/lib-1.jar").exists());
}

#[test]
fn download_game_rejects_traversal_in_asset_hash_without_touching_outside_files() {
    let f = fixture_full(b"library-bytes", 0, "com/example/lib/1/lib-1.jar", Some(("evil.bin", "../../victim.txt")));
    let tmp = tempfile::tempdir().unwrap();
    let game = tmp.path().join("game");
    let victim = tmp.path().join("victim.txt");
    std::fs::write(&victim, "keep").unwrap();
    let err = download_game_with(&f.version, &game, 10_000, &format!("{}/res", f.base), &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
    assert_eq!(std::fs::read_to_string(&victim).unwrap(), "keep");
}

#[test]
fn download_game_rejects_non_ascii_hash_without_panicking() {
    let hash = format!("a\u{e9}{}", "a".repeat(38)); // ตัดที่ [..2] จะผ่ากลางตัวอักษร
    let f = fixture_full(b"library-bytes", 0, "com/example/lib/1/lib-1.jar", Some(("x.bin", &hash)));
    let tmp = tempfile::tempdir().unwrap();
    let err = download_game_with(&f.version, tmp.path(), 10_000, &format!("{}/res", f.base), &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
}

#[test]
fn download_game_rejects_absolute_library_path() {
    let tmp = tempfile::tempdir().unwrap();
    let escaped = tmp.path().join("escaped.jar");
    let f = fixture_full(b"library-bytes", 0, escaped.to_str().unwrap(), None);
    let game = tmp.path().join("game");
    let err = download_game_with(&f.version, &game, 10_000, &format!("{}/res", f.base), &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
    assert!(!escaped.exists());
}

#[test]
fn download_game_rejects_traversal_in_version_id() {
    let mut f = fixture(b"library-bytes");
    f.version.id = "../escape".into();
    let tmp = tempfile::tempdir().unwrap();
    let game = tmp.path().join("game");
    let err = download_game_with(&f.version, &game, 10_000, &format!("{}/res", f.base), &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
    assert!(!tmp.path().join("escape").exists());
}

#[test]
fn fetch_version_list_keeps_kind_and_order() {
    let body = br#"{"latest":{"release":"2","snapshot":"3"},"versions":[
        {"id":"3","type":"snapshot","url":"u","sha1":"a"},
        {"id":"2","type":"release","url":"u","sha1":"b"},
        {"id":"b1.7","type":"old_beta","url":"u","sha1":"c"}]}"#;
    let mut routes = HashMap::new();
    routes.insert("/m.json".to_string(), route(body));
    let srv = serve(routes);
    let list = fetch_version_list(&format!("{}/m.json", srv.base)).unwrap();
    assert_eq!(list, vec![("3".to_string(), "snapshot".to_string()), ("2".to_string(), "release".to_string()), ("b1.7".to_string(), "old_beta".to_string())]);
}

#[test]
fn save_version_json_writes_where_the_engine_reads_it() {
    let dir = tempfile::tempdir().unwrap();
    let body = br#"{"id":"1.21.11"}"#;
    let p = xenion_core::mojang::save_version_json(dir.path(), "1.21.11", body).unwrap();
    assert_eq!(p, dir.path().join("versions/1.21.11/1.21.11.json"));
    assert_eq!(std::fs::read(&p).unwrap(), body);
    // writing again replaces it and leaves no temp file behind
    xenion_core::mojang::save_version_json(dir.path(), "1.21.11", b"{}").unwrap();
    assert_eq!(std::fs::read(&p).unwrap(), b"{}");
    assert_eq!(std::fs::read_dir(p.parent().unwrap()).unwrap().count(), 1);
}

#[test]
fn save_version_json_rejects_unsafe_ids() {
    let dir = tempfile::tempdir().unwrap();
    assert!(xenion_core::mojang::save_version_json(dir.path(), "../evil", b"{}").is_err());
    assert!(!dir.path().join("evil.json").exists());
}
