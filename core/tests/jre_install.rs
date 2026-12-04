mod common;

use common::{archive_has_raw_entry, serve, tar_xz, Route};
use std::cell::RefCell;
use std::collections::HashMap;
use std::sync::atomic::Ordering;
use xenion_core::jre::{ensure_jre, find_libjli, JreSpec, Phase, Progress};
use xenion_core::CoreError;

fn spec(base: &str, path: &str, sha256: Option<String>) -> JreSpec {
    JreSpec { major: 21, url: format!("{base}{path}"), sha256 }
}
fn good_archive() -> Vec<u8> {
    tar_xz(&[("lib/libjli.so", b"fake-so"), ("bin/java", b"fake-bin")])
}
fn routes(path: &str, body: Vec<u8>, head_len: Option<usize>) -> HashMap<String, Route> {
    let mut m = HashMap::new();
    m.insert(path.to_string(), Route { body, head_len, fail_first: 0 });
    m
}

#[test]
fn ensure_jre_installs_and_marks() {
    let srv = serve(routes("/jre.tar.xz", good_archive(), None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let phases = RefCell::new(Vec::new());
    let out = ensure_jre(&spec(&srv.base, "/jre.tar.xz", None), &dest, 10_000, &|p: Progress| {
        phases.borrow_mut().push(p.phase)
    })
    .unwrap();
    assert_eq!(out, dest);
    assert!(dest.join(".installed").exists());
    assert!(dest.join("lib/libjli.so").exists());
    assert_eq!(phases.borrow().last(), Some(&Phase::Done));
}

#[test]
fn ensure_jre_is_idempotent() {
    let srv = serve(routes("/jre.tar.xz", good_archive(), None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let s = spec(&srv.base, "/jre.tar.xz", None);
    ensure_jre(&s, &dest, 10_000, &|_| {}).unwrap();
    let (g, h) = (srv.gets.load(Ordering::SeqCst), srv.heads.load(Ordering::SeqCst));
    ensure_jre(&s, &dest, 10_000, &|_| {}).unwrap();
    assert_eq!(srv.gets.load(Ordering::SeqCst), g);
    assert_eq!(srv.heads.load(Ordering::SeqCst), h);
}

#[test]
fn ensure_jre_rejects_truncated_archive() {
    let full = good_archive();
    let cut = full[..full.len() / 2].to_vec();
    let srv = serve(routes("/jre.tar.xz", cut, None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let err = ensure_jre(&spec(&srv.base, "/jre.tar.xz", None), &dest, 10_000, &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
    assert!(!dest.join(".installed").exists());
}

#[test]
fn ensure_jre_rejects_hash_mismatch() {
    let srv = serve(routes("/jre.tar.xz", good_archive(), None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let wrong = Some("00".repeat(32));
    let err = ensure_jre(&spec(&srv.base, "/jre.tar.xz", wrong), &dest, 10_000, &|_| {}).unwrap_err();
    assert!(matches!(err, CoreError::Corrupt(_)), "got {err:?}");
    assert!(!dest.exists());
}

#[test]
fn ensure_jre_refuses_when_disk_too_small() {
    // HEAD ประกาศไฟล์ 40 MB → ประมาณขนาดแตก 5 เท่า = 200 MB แต่พื้นที่เหลือ 50 MB
    let srv = serve(routes("/big.tar.xz", good_archive(), Some(40_000_000)));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let err = ensure_jre(&spec(&srv.base, "/big.tar.xz", None), &dest, 50, &|_| {}).unwrap_err();
    match err {
        CoreError::Disk { needed_mb, free_mb } => {
            assert_eq!(free_mb, 50);
            assert!(needed_mb >= 200, "needed_mb={needed_mb}");
        }
        other => panic!("got {other:?}"),
    }
    assert_eq!(srv.gets.load(Ordering::SeqCst), 0, "ต้องไม่เริ่มดาวน์โหลดตัวไฟล์");
}

#[test]
fn ensure_jre_rejects_path_traversal() {
    let evil = tar_xz(&[("lib/libjli.so", b"x"), ("../evil", b"pwned")]);
    assert!(archive_has_raw_entry(&evil, "../evil"), "ไฟล์ทดสอบต้องมีพาธอันตรายอยู่จริง");
    let srv = serve(routes("/jre.tar.xz", evil, None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let _ = ensure_jre(&spec(&srv.base, "/jre.tar.xz", None), &dest, 10_000, &|_| {});
    assert!(!tmp.path().join("evil").exists());
    assert!(!tmp.path().parent().unwrap().join("evil").exists());
}

#[test]
fn ensure_jre_accepts_libjli_in_nested_directory() {
    // jre8 ของ AngelAuraMC วาง libjli.so ไว้ที่ lib/aarch64/jli/ ไม่ใช่ lib/
    let arc = tar_xz(&[("lib/aarch64/jli/libjli.so", b"x"), ("bin/java", b"y")]);
    let srv = serve(routes("/jre8.tar.xz", arc, None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre8");
    let out = ensure_jre(&spec(&srv.base, "/jre8.tar.xz", None), &dest, 10_000, &|_| {}).unwrap();
    assert_eq!(out, dest);
    assert_eq!(find_libjli(&dest), Some(dest.join("lib/aarch64/jli/libjli.so")));
}

#[test]
fn ensure_jre_concurrent_calls_install_once() {
    // หมุนจอแล้วกดซ้ำ = เรียกซ้อนบนปลายทางเดียวกัน ต้องไม่ชนกัน และดาวน์โหลดครั้งเดียว
    let srv = serve(routes("/jre.tar.xz", good_archive(), None));
    let tmp = tempfile::tempdir().unwrap();
    let dest = tmp.path().join("jre21");
    let s = spec(&srv.base, "/jre.tar.xz", None);
    std::thread::scope(|sc| {
        let a = sc.spawn(|| ensure_jre(&s, &dest, 10_000, &|_| {}));
        let b = sc.spawn(|| ensure_jre(&s, &dest, 10_000, &|_| {}));
        assert!(a.join().unwrap().is_ok());
        assert!(b.join().unwrap().is_ok());
    });
    assert_eq!(srv.gets.load(Ordering::SeqCst), 1);
    assert!(dest.join(".installed").exists());
}
