//! ติดต่อ Mojang: รายการเวอร์ชัน, ข้อมูลเวอร์ชัน, ดาวน์โหลดไฟล์เกมพร้อมตรวจ SHA-1

use crate::jre::{Phase, Progress};
use crate::CoreError;
use serde::Deserialize;
use sha1::{Digest, Sha1};
use std::collections::HashMap;
use std::fs;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicUsize, Ordering};
use std::sync::Mutex;

pub const MOJANG_MANIFEST_URL: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
pub const MOJANG_RESOURCES_BASE: &str = "https://resources.download.minecraft.net";
/// จำนวนการดาวน์โหลดพร้อมกัน (assets มีไฟล์เล็กหลายพันไฟล์)
const WORKERS: usize = 8;

// ---------------- ชนิดข้อมูล ----------------

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct VersionRef {
    pub id: String,
    pub url: String,
    pub sha1: String,
}

#[derive(Debug, Clone, Deserialize)]
pub struct VersionJson {
    pub id: String,
    #[serde(rename = "mainClass")]
    pub main_class: String,
    #[serde(rename = "javaVersion")]
    pub java_version: Option<JavaVersion>,
    #[serde(rename = "assetIndex")]
    pub asset_index: AssetIndexRef,
    pub downloads: Downloads,
    #[serde(default)]
    pub libraries: Vec<Library>,
    /// รูปแบบใหม่ (1.13+): {"game":[...],"jvm":[...]} เก็บดิบไว้ให้ launch.rs ใช้
    pub arguments: Option<serde_json::Value>,
    /// รูปแบบเก่า (ก่อน 1.13)
    #[serde(rename = "minecraftArguments")]
    pub minecraft_arguments: Option<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct JavaVersion {
    #[serde(rename = "majorVersion")]
    pub major_version: u32,
}

#[derive(Debug, Clone, Deserialize)]
pub struct AssetIndexRef {
    pub id: String,
    pub url: String,
    pub sha1: String,
    #[serde(default)]
    pub size: u64,
    #[serde(rename = "totalSize", default)]
    pub total_size: u64,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Downloads {
    pub client: FileRef,
}

#[derive(Debug, Clone, Deserialize)]
pub struct FileRef {
    pub url: String,
    pub sha1: String,
    #[serde(default)]
    pub size: u64,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Library {
    pub name: String,
    pub downloads: Option<LibraryDownloads>,
    #[serde(default)]
    pub rules: Vec<Rule>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct LibraryDownloads {
    pub artifact: Option<Artifact>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Artifact {
    pub path: String,
    pub url: String,
    pub sha1: String,
    #[serde(default)]
    pub size: u64,
}

#[derive(Debug, Clone, Deserialize)]
pub struct Rule {
    pub action: String,
    pub os: Option<OsRule>,
    /// เงื่อนไขแบบ feature (เช่น is_demo_user): เราไม่เปิด feature ใดเลย จึงถือว่าไม่ตรง
    pub features: Option<serde_json::Value>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct OsRule {
    pub name: Option<String>,
    pub arch: Option<String>,
}

// ---------------- กฎของ library ----------------

/// Android ใช้ไลบรารีแบบ linux (เหมือน PojavLauncher/Amethyst)
const TARGET_OS: &str = "linux";

fn rule_matches(r: &Rule) -> bool {
    if r.features.is_some() {
        return false;
    }
    match &r.os {
        None => true,
        Some(os) => {
            os.name.as_deref().map_or(true, |n| n == TARGET_OS)
                // เครื่องเป้าหมายคือ arm64 เท่านั้น: กฎ arch อื่น (x86 ฯลฯ) ไม่ตรง
                && os.arch.as_deref().map_or(true, |a| a == "arm64" || a == "aarch64")
        }
    }
}

/// ผลของชุดกฎตามที่ Mojang กำหนด: ไม่มีกฎ = ใช้, มีกฎ = ผลของกฎสุดท้ายที่ตรงเงื่อนไข (เริ่มต้นไม่ใช้)
pub fn rules_allow(rules: &[Rule]) -> bool {
    if rules.is_empty() {
        return true;
    }
    let mut allowed = false;
    for r in rules {
        if rule_matches(r) {
            allowed = r.action == "allow";
        }
    }
    allowed
}

pub fn library_applies(lib: &Library) -> bool {
    rules_allow(&lib.rules)
}

// ---------------- ตรวจข้อมูลจากภายนอกก่อนเอาไปเป็นพาธ ----------------

/// SHA-1 ที่ใช้เป็นชื่อไฟล์ได้ต้องเป็น hex ตัวพิมพ์เล็ก 40 ตัวเท่านั้น
pub fn valid_sha1(s: &str) -> bool {
    s.len() == 40 && s.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}

/// พาธสัมพัทธ์ที่ปลอดภัย: ทุกส่วนต้องเป็นชื่อธรรมดา (ไม่มี .. ไม่ใช่พาธเต็ม)
pub fn safe_rel_path(s: &str) -> Option<PathBuf> {
    use std::path::Component;
    if s.is_empty() {
        return None;
    }
    let p = PathBuf::from(s);
    if p.components().all(|c| matches!(c, Component::Normal(_))) {
        Some(p)
    } else {
        None
    }
}

/// id ที่ใช้เป็นชื่อโฟลเดอร์/ไฟล์ได้: ไม่ว่าง ไม่มีตัวคั่นพาธ ไม่ใช่ . หรือ ..
pub fn safe_id(s: &str) -> bool {
    !s.is_empty() && s != "." && s != ".." && !s.contains('/') && !s.contains('\\') && !s.contains('\0')
}

pub fn required_java_major(v: &VersionJson) -> u32 {
    v.java_version.as_ref().map_or(8, |j| j.major_version)
}

// ---------------- เครือข่าย + ตรวจ SHA-1 ----------------

/// Text of an error with the reasons under it ("error sending request: connection error: Connection refused…").
/// reqwest's own text stops at "error sending request", which hides why (DNS, certificate, timeout, refused).
pub(crate) fn describe(e: &dyn std::error::Error) -> String {
    let mut out = e.to_string();
    let mut cur = e.source();
    while let Some(c) = cur {
        let t = c.to_string();
        if !out.contains(&t) {
            out.push_str(": ");
            out.push_str(&t);
        }
        cur = c.source();
    }
    out
}

pub(crate) fn net<E: std::error::Error>(e: E) -> CoreError {
    CoreError::Network(describe(&e))
}

pub(crate) fn client() -> Result<reqwest::blocking::Client, CoreError> {
    reqwest::blocking::Client::builder()
        .connect_timeout(std::time::Duration::from_secs(20))
        .timeout(std::time::Duration::from_secs(300))
        .build()
        .map_err(net)
}

fn sha1_hex(bytes: &[u8]) -> String {
    Sha1::digest(bytes).iter().map(|b| format!("{b:02x}")).collect()
}

fn sha1_file(path: &Path) -> std::io::Result<String> {
    let mut f = fs::File::open(path)?;
    let mut h = Sha1::new();
    let mut buf = vec![0u8; 64 * 1024];
    loop {
        let n = f.read(&mut buf)?;
        if n == 0 {
            break;
        }
        h.update(&buf[..n]);
    }
    Ok(h.finalize().iter().map(|b| format!("{b:02x}")).collect())
}

/// Gets a small file. A dropped connection or a 5xx answer is tried again (3 tries); a 4xx is not (waiting won't fix it).
pub(crate) fn get_bytes(c: &reqwest::blocking::Client, url: &str) -> Result<Vec<u8>, CoreError> {
    let mut last = None;
    for attempt in 0..3u32 {
        if attempt > 0 {
            std::thread::sleep(std::time::Duration::from_millis(300 * 2u64.pow(attempt - 1)));
        }
        let resp = match c.get(url).send() {
            Ok(r) => r,
            Err(e) => { last = Some(net(e)); continue; }
        };
        let status = resp.status();
        if status.is_success() {
            match resp.bytes() {
                Ok(b) => return Ok(b.to_vec()),
                Err(e) => { last = Some(net(e)); continue; }
            }
        }
        let err = CoreError::Network(format!("HTTP {status} จาก {url}"));
        if status.is_server_error() { last = Some(err); continue; }
        return Err(err);
    }
    Err(last.expect("มีอย่างน้อยหนึ่งครั้ง"))
}

pub fn fetch_manifest(url: &str) -> Result<Vec<VersionRef>, CoreError> {
    #[derive(Deserialize)]
    struct M {
        versions: Vec<E>,
    }
    #[derive(Deserialize)]
    struct E {
        id: String,
        url: String,
        sha1: String,
    }
    let body = get_bytes(&client()?, url)?;
    let m: M = serde_json::from_slice(&body).map_err(|e| CoreError::Corrupt(format!("manifest: {e}")))?;
    Ok(m.versions.into_iter().map(|e| VersionRef { id: e.id, url: e.url, sha1: e.sha1 }).collect())
}

/// รายการ (id, type) ตามลำดับใน manifest — type เช่น release, snapshot, old_beta
pub fn fetch_version_list(url: &str) -> Result<Vec<(String, String)>, CoreError> {
    #[derive(Deserialize)]
    struct M {
        versions: Vec<E>,
    }
    #[derive(Deserialize)]
    struct E {
        id: String,
        #[serde(rename = "type")]
        kind: String,
    }
    let body = get_bytes(&client()?, url)?;
    let m: M = serde_json::from_slice(&body).map_err(|e| CoreError::Corrupt(format!("manifest: {e}")))?;
    Ok(m.versions.into_iter().map(|e| (e.id, e.kind)).collect())
}

/// id ของ release ล่าสุดตามที่ Mojang ประกาศใน manifest
pub fn fetch_latest_release(url: &str) -> Result<String, CoreError> {
    #[derive(Deserialize)]
    struct M {
        latest: L,
    }
    #[derive(Deserialize)]
    struct L {
        release: String,
    }
    let body = get_bytes(&client()?, url)?;
    let m: M = serde_json::from_slice(&body).map_err(|e| CoreError::Corrupt(format!("manifest: {e}")))?;
    Ok(m.latest.release)
}

pub fn fetch_version(r: &VersionRef) -> Result<VersionJson, CoreError> {
    fetch_version_raw(r).map(|(v, _)| v)
}

/// เหมือน fetch_version แต่คืนไฟล์ต้นฉบับมาด้วย (เครื่องยนต์เกมต้องอ่าน versions/<id>/<id>.json จากดิสก์)
pub fn fetch_version_raw(r: &VersionRef) -> Result<(VersionJson, Vec<u8>), CoreError> {
    let body = get_bytes(&client()?, &r.url)?;
    if !sha1_hex(&body).eq_ignore_ascii_case(&r.sha1) {
        return Err(CoreError::Corrupt(format!("sha1 ของข้อมูลเวอร์ชัน {} ไม่ตรง", r.id)));
    }
    let v = serde_json::from_slice(&body).map_err(|e| CoreError::Corrupt(format!("version json: {e}")))?;
    Ok((v, body))
}

/// บันทึก versions/<id>/<id>.json แบบเขียนไฟล์ชั่วคราวแล้วเปลี่ยนชื่อ (ไม่ทิ้งไฟล์ครึ่งๆ กลางๆ)
pub fn save_version_json(game_dir: &Path, id: &str, body: &[u8]) -> Result<PathBuf, CoreError> {
    if !safe_id(id) {
        return Err(CoreError::Corrupt(format!("id เวอร์ชันไม่ปลอดภัย: {id}")));
    }
    let dir = game_dir.join("versions").join(id);
    std::fs::create_dir_all(&dir)?;
    let dest = dir.join(format!("{id}.json"));
    let tmp = dir.join(format!("{id}.json.part"));
    std::fs::write(&tmp, body)?;
    std::fs::rename(&tmp, &dest)?;
    Ok(dest)
}

// ---------------- ดาวน์โหลดเกม ----------------

pub(crate) struct Job {
    pub(crate) url: String,
    pub(crate) sha1: String,
    pub(crate) dest: PathBuf,
    pub(crate) size: u64,
}

/// ลองใหม่เมื่อเครือข่ายสะดุดหรือไฟล์เสียระหว่างทาง (สูงสุด 3 ครั้ง, หน่วงเวลาเพิ่มขึ้น)
fn fetch_job_retry(c: &reqwest::blocking::Client, job: &Job) -> Result<(), CoreError> {
    let mut last = None;
    for attempt in 0..3u32 {
        if attempt > 0 {
            std::thread::sleep(std::time::Duration::from_millis(100 * 3u64.pow(attempt - 1)));
        }
        match fetch_job(c, job) {
            Ok(()) => return Ok(()),
            Err(e @ (CoreError::Network(_) | CoreError::Corrupt(_))) => last = Some(e),
            Err(e) => return Err(e),
        }
    }
    Err(last.expect("มีอย่างน้อยหนึ่งครั้ง"))
}

/// ดาวน์โหลดไฟล์เดียว: ข้ามถ้ามีอยู่แล้วและ sha1 ตรง; เขียนผ่านไฟล์ชั่วคราว; sha1 ผิด = ลบทิ้งแล้ว Corrupt
fn fetch_job(c: &reqwest::blocking::Client, job: &Job) -> Result<(), CoreError> {
    if job.dest.exists() {
        if let Ok(h) = sha1_file(&job.dest) {
            if h.eq_ignore_ascii_case(&job.sha1) {
                return Ok(());
            }
        }
        let _ = fs::remove_file(&job.dest);
    }
    if let Some(p) = job.dest.parent() {
        fs::create_dir_all(p)?;
    }
    let tmp = job.dest.with_extension("part");
    let mut resp = c.get(&job.url).send().map_err(net)?;
    if !resp.status().is_success() {
        return Err(CoreError::Network(format!("HTTP {} จาก {}", resp.status(), job.url)));
    }
    let mut f = fs::File::create(&tmp)?;
    let mut h = Sha1::new();
    let mut buf = vec![0u8; 64 * 1024];
    loop {
        let n = resp.read(&mut buf).map_err(net)?;
        if n == 0 {
            break;
        }
        f.write_all(&buf[..n])?;
        h.update(&buf[..n]);
    }
    f.flush()?;
    drop(f);
    let got: String = h.finalize().iter().map(|b| format!("{b:02x}")).collect();
    if !got.eq_ignore_ascii_case(&job.sha1) {
        let _ = fs::remove_file(&tmp);
        return Err(CoreError::Corrupt(format!("sha1 ไม่ตรง: {}", job.url)));
    }
    fs::rename(&tmp, &job.dest)?;
    Ok(())
}

pub(crate) fn run_jobs(c: &reqwest::blocking::Client, jobs: Vec<Job>, on_progress: &(dyn Fn(Progress) + Sync)) -> Result<(), CoreError> {
    let next = AtomicUsize::new(0);
    let done = AtomicUsize::new(0);
    let failed = AtomicBool::new(false);
    let first_err: Mutex<Option<CoreError>> = Mutex::new(None);
    let total = jobs.len() as u64;
    std::thread::scope(|s| {
        for _ in 0..WORKERS.min(jobs.len().max(1)) {
            s.spawn(|| loop {
                if failed.load(Ordering::SeqCst) {
                    return;
                }
                let i = next.fetch_add(1, Ordering::SeqCst);
                let Some(job) = jobs.get(i) else { return };
                match fetch_job_retry(c, job) {
                    Ok(()) => {
                        let d = done.fetch_add(1, Ordering::SeqCst) as u64 + 1;
                        on_progress(Progress { phase: Phase::Downloading, done_bytes: d, total_bytes: Some(total) });
                    }
                    Err(e) => {
                        failed.store(true, Ordering::SeqCst);
                        first_err.lock().unwrap().get_or_insert(e);
                        return;
                    }
                }
            });
        }
    });
    match first_err.into_inner().unwrap() {
        Some(e) => Err(e),
        None => Ok(()),
    }
}

/// ดาวน์โหลดไฟล์เกมทั้งหมดของเวอร์ชันนี้ลง `game_dir` (done_bytes/total_bytes ใน Progress นับ "จำนวนไฟล์")
pub fn download_game(
    v: &VersionJson,
    game_dir: &Path,
    free_mb: u64,
    on_progress: &(dyn Fn(Progress) + Sync),
) -> Result<(), CoreError> {
    download_game_with(v, game_dir, free_mb, MOJANG_RESOURCES_BASE, on_progress)
}

pub fn download_game_with(
    v: &VersionJson,
    game_dir: &Path,
    free_mb: u64,
    resources_base: &str,
    on_progress: &(dyn Fn(Progress) + Sync),
) -> Result<(), CoreError> {
    let bad = |what: &str| CoreError::Corrupt(format!("ข้อมูลจาก Mojang ไม่ปลอดภัย: {what}"));
    if !safe_id(&v.id) {
        return Err(bad("id เวอร์ชัน"));
    }
    if !safe_id(&v.asset_index.id) {
        return Err(bad("id ของ asset index"));
    }
    let mut libs: Vec<(&Artifact, PathBuf)> = Vec::new();
    for l in v.libraries.iter().filter(|l| library_applies(l)) {
        if let Some(a) = l.downloads.as_ref().and_then(|d| d.artifact.as_ref()) {
            let rel = safe_rel_path(&a.path).ok_or_else(|| bad("พาธของ library"))?;
            libs.push((a, rel));
        }
    }

    let c = client()?;
    // 1) asset index (ไฟล์เล็ก) ต้องรู้ก่อนว่ามี object อะไรบ้าง
    let index_job = Job {
        url: v.asset_index.url.clone(),
        sha1: v.asset_index.sha1.clone(),
        dest: game_dir.join("assets/indexes").join(format!("{}.json", v.asset_index.id)),
        size: v.asset_index.size,
    };
    if !is_present(&index_job) {
        let need = index_job.size.div_ceil(1_000_000);
        if free_mb < need {
            return Err(CoreError::Disk { needed_mb: need, free_mb });
        }
    }
    fetch_job_retry(&c, &index_job)?;

    #[derive(Deserialize)]
    struct Index {
        objects: HashMap<String, Obj>,
    }
    #[derive(Deserialize)]
    struct Obj {
        hash: String,
        #[serde(default)]
        size: u64,
    }
    let index: Index = serde_json::from_slice(&fs::read(&index_job.dest)?)
        .map_err(|e| CoreError::Corrupt(format!("asset index: {e}")))?;

    // 2) รวมงานทั้งหมด (ตรวจทุกค่าที่จะกลายเป็นพาธก่อนเริ่มโหลด)
    let mut jobs = vec![Job {
        url: v.downloads.client.url.clone(),
        sha1: v.downloads.client.sha1.clone(),
        dest: game_dir.join("versions").join(&v.id).join(format!("{}.jar", v.id)),
        size: v.downloads.client.size,
    }];
    for (a, rel) in libs {
        jobs.push(Job { url: a.url.clone(), sha1: a.sha1.clone(), dest: game_dir.join("libraries").join(rel), size: a.size });
    }
    let mut seen = std::collections::HashSet::new();
    for o in index.objects.values() {
        if !valid_sha1(&o.hash) {
            return Err(bad("hash ของ asset"));
        }
        if !seen.insert(o.hash.clone()) {
            continue;
        }
        jobs.push(Job {
            url: format!("{}/{}/{}", resources_base.trim_end_matches('/'), &o.hash[..2], o.hash),
            sha1: o.hash.clone(),
            dest: game_dir.join("assets/objects").join(&o.hash[..2]).join(&o.hash),
            size: o.size,
        });
    }

    // 3) เช็กพื้นที่จากเฉพาะไฟล์ที่ยังขาด/ขนาดไม่ตรง (ดาวน์โหลดต่อได้แม้พื้นที่เหลือน้อย)
    let missing_bytes: u64 = jobs.iter().filter(|j| !is_present(j)).map(|j| j.size).sum();
    let needed_mb = missing_bytes.div_ceil(1_000_000);
    if free_mb < needed_mb {
        return Err(CoreError::Disk { needed_mb, free_mb });
    }

    run_jobs(&c, jobs, on_progress)?;
    on_progress(Progress { phase: Phase::Done, done_bytes: 0, total_bytes: None });
    Ok(())
}

/// ไฟล์ปลายทางมีอยู่และขนาดตรงกับที่ระบุ (ตรวจแบบเร็ว; การเทียบ sha1 จริงทำใน fetch_job)
pub(crate) fn is_present(j: &Job) -> bool {
    fs::metadata(&j.dest).map(|m| m.is_file() && (j.size == 0 || m.len() == j.size)).unwrap_or(false)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn lib(json: &str) -> Library {
        serde_json::from_str(json).unwrap()
    }

    #[test]
    fn library_without_rules_applies() {
        assert!(library_applies(&lib(r#"{"name":"a:b:1"}"#)));
    }

    #[test]
    fn library_allowed_only_on_windows_is_skipped() {
        let l = lib(r#"{"name":"a:b:1","rules":[{"action":"allow","os":{"name":"windows"}}]}"#);
        assert!(!library_applies(&l));
    }

    #[test]
    fn library_allow_all_but_disallow_osx_applies_on_linux() {
        let l = lib(r#"{"name":"a:b:1","rules":[{"action":"allow"},{"action":"disallow","os":{"name":"osx"}}]}"#);
        assert!(library_applies(&l));
    }

    #[test]
    fn library_allowed_on_linux_applies() {
        let l = lib(r#"{"name":"a:b:1","rules":[{"action":"allow","os":{"name":"linux"}}]}"#);
        assert!(library_applies(&l));
    }

    #[test]
    fn library_with_x86_arch_rule_is_skipped_on_arm64() {
        let x86 = lib(r#"{"name":"a:b:1","rules":[{"action":"allow","os":{"name":"linux","arch":"x86"}}]}"#);
        assert!(!library_applies(&x86));
        let arm = lib(r#"{"name":"a:b:1","rules":[{"action":"allow","os":{"name":"linux","arch":"arm64"}}]}"#);
        assert!(library_applies(&arm));
    }

    #[test]
    fn valid_sha1_accepts_only_40_lowercase_hex() {
        assert!(valid_sha1(&"ab12".repeat(10)));
        assert!(!valid_sha1("../../x"));
        assert!(!valid_sha1(&"AB".repeat(20)));
        assert!(!valid_sha1(&"a".repeat(39)));
        assert!(!valid_sha1(&format!("a\u{e9}{}", "a".repeat(38))));
    }

    #[test]
    fn safe_rel_path_accepts_only_plain_relative_paths() {
        assert!(safe_rel_path("com/example/lib-1.jar").is_some());
        assert!(safe_rel_path("../x").is_none());
        assert!(safe_rel_path("/abs/x").is_none());
        assert!(safe_rel_path("a/../../x").is_none());
        assert!(safe_rel_path("").is_none());
    }

    #[test]
    fn safe_id_rejects_separators_and_dots() {
        assert!(safe_id("1.21.1"));
        assert!(!safe_id("../x"));
        assert!(!safe_id("a/b"));
        assert!(!safe_id(".."));
        assert!(!safe_id(""));
    }
}
