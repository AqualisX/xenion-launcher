//! ติดตั้ง JRE: ดาวน์โหลด → ตรวจ → แตกไฟล์ (ไม่ทิ้งสถานะ "ติดตั้งแล้ว" ที่ไม่จริง)

use crate::CoreError;
use sha2::{Digest, Sha256};
use std::fs;
use std::io::{Read, Write};
use std::collections::BTreeSet;
use std::path::{Path, PathBuf};
use std::sync::{Condvar, Mutex};

/// ขนาดหลังแตกไฟล์เทียบกับขนาดไฟล์บีบอัด (วัดจริงจาก JRE 21: 28.7 MB → 133 MB)
const EXTRACT_RATIO: u64 = 5;
/// ถ้าเซิร์ฟเวอร์ไม่บอกขนาด ให้ประมาณว่าไฟล์บีบอัดใหญ่เท่านี้
const FALLBACK_ARCHIVE_BYTES: u64 = 40_000_000;

#[derive(Debug, Clone)]
pub struct JreSpec {
    pub major: u32,
    pub url: String,
    pub sha256: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Phase {
    Downloading,
    Verifying,
    Extracting,
    Done,
}

#[derive(Debug, Clone, Copy)]
pub struct Progress {
    pub phase: Phase,
    pub done_bytes: u64,
    pub total_bytes: Option<u64>,
}

/// หา libjli.so ในโฟลเดอร์ JRE (jre8 วางไว้ที่ lib/aarch64/jli/ ส่วน jre17+ วางที่ lib/)
pub fn find_libjli(root: &Path) -> Option<PathBuf> {
    fn walk(dir: &Path, depth: u32) -> Option<PathBuf> {
        if depth > 6 {
            return None;
        }
        let rd = fs::read_dir(dir).ok()?;
        let mut subdirs = Vec::new();
        for e in rd.flatten() {
            let p = e.path();
            let ft = e.file_type().ok()?;
            if ft.is_file() && p.file_name().is_some_and(|n| n == "libjli.so") {
                return Some(p);
            }
            if ft.is_dir() {
                subdirs.push(p);
            }
        }
        subdirs.into_iter().find_map(|d| walk(&d, depth + 1))
    }
    walk(root, 0)
}

// ล็อกต่อปลายทางทั้งโปรเซส: เรียกซ้อน (เช่น หมุนจอแล้วกดซ้ำ) ต้องรอกัน ไม่ชนไฟล์ชั่วคราว
static BUSY: (Mutex<BTreeSet<PathBuf>>, Condvar) = (Mutex::new(BTreeSet::new()), Condvar::new());

struct DestLock(PathBuf);

impl DestLock {
    fn acquire(dest: &Path) -> DestLock {
        let mut set = BUSY.0.lock().unwrap_or_else(|e| e.into_inner());
        while set.contains(dest) {
            set = BUSY.1.wait(set).unwrap_or_else(|e| e.into_inner());
        }
        set.insert(dest.to_path_buf());
        DestLock(dest.to_path_buf())
    }
}

impl Drop for DestLock {
    fn drop(&mut self) {
        BUSY.0.lock().unwrap_or_else(|e| e.into_inner()).remove(&self.0);
        BUSY.1.notify_all();
    }
}

pub fn default_jre_spec(major: u32) -> JreSpec {
    JreSpec {
        major,
        url: format!(
            "https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download/download_jre{major}/jre{major}-android-arm64.tar.xz"
        ),
        sha256: None,
    }
}

fn net<E: std::error::Error>(e: E) -> CoreError {
    CoreError::Network(crate::mojang::describe(&e))
}

fn sibling(dest: &Path, suffix: &str) -> PathBuf {
    let name = dest.file_name().map(|n| n.to_string_lossy().into_owned()).unwrap_or_default();
    dest.with_file_name(format!(".{name}.{suffix}"))
}

fn remove_if_exists(p: &Path) {
    if p.is_dir() {
        let _ = fs::remove_dir_all(p);
    } else if p.exists() {
        let _ = fs::remove_file(p);
    }
}

pub fn ensure_jre(
    spec: &JreSpec,
    dest: &Path,
    free_mb: u64,
    on_progress: &dyn Fn(Progress),
) -> Result<PathBuf, CoreError> {
    let _lock = DestLock::acquire(dest);
    if dest.join(".installed").exists() && find_libjli(dest).is_some() {
        return Ok(dest.to_path_buf());
    }

    let client = reqwest::blocking::Client::builder()
        .connect_timeout(std::time::Duration::from_secs(20))
        .timeout(std::time::Duration::from_secs(600))
        .build()
        .map_err(net)?;

    // 1) เช็กพื้นที่ก่อนเริ่มดาวน์โหลด
    let head = client.head(&spec.url).send().map_err(net)?;
    if !head.status().is_success() {
        return Err(CoreError::Network(format!("HTTP {}", head.status())));
    }
    let announced = head
        .headers()
        .get(reqwest::header::CONTENT_LENGTH)
        .and_then(|v| v.to_str().ok())
        .and_then(|v| v.parse::<u64>().ok());
    let est_archive = announced.unwrap_or(FALLBACK_ARCHIVE_BYTES);
    let needed_mb = (est_archive * EXTRACT_RATIO) / 1_000_000;
    if free_mb < needed_mb {
        return Err(CoreError::Disk { needed_mb, free_mb });
    }

    let parent = dest.parent().ok_or_else(|| CoreError::Io("ปลายทางไม่มีโฟลเดอร์แม่".into()))?;
    fs::create_dir_all(parent)?;
    let download = sibling(dest, "download");
    let extract = sibling(dest, "extract");
    remove_if_exists(&download);
    remove_if_exists(&extract);

    let result = (|| -> Result<(), CoreError> {
        // 2) ดาวน์โหลดลงไฟล์ชั่วคราว พร้อมคำนวณ sha256
        let mut resp = client.get(&spec.url).send().map_err(net)?;
        if !resp.status().is_success() {
            return Err(CoreError::Network(format!("HTTP {}", resp.status())));
        }
        let total = resp.content_length().or(announced);
        let mut file = fs::File::create(&download)?;
        let mut hasher = Sha256::new();
        let mut buf = vec![0u8; 64 * 1024];
        let mut done: u64 = 0;
        loop {
            let n = resp.read(&mut buf).map_err(net)?;
            if n == 0 {
                break;
            }
            file.write_all(&buf[..n])?;
            hasher.update(&buf[..n]);
            done += n as u64;
            on_progress(Progress { phase: Phase::Downloading, done_bytes: done, total_bytes: total });
        }
        file.flush()?;
        drop(file);
        if let Some(t) = total {
            if done != t {
                return Err(CoreError::Corrupt(format!("ดาวน์โหลดได้ {done} จาก {t} ไบต์")));
            }
        }

        // 3) ตรวจ hash (ถ้ามี)
        on_progress(Progress { phase: Phase::Verifying, done_bytes: done, total_bytes: total });
        if let Some(expected) = &spec.sha256 {
            let got = hasher.finalize().iter().map(|b| format!("{b:02x}")).collect::<String>();
            if !got.eq_ignore_ascii_case(expected) {
                return Err(CoreError::Corrupt("sha256 ไม่ตรง".into()));
            }
        }

        // 4) แตกไฟล์ลงโฟลเดอร์ชั่วคราว (tar ข้ามพาธอันตรายอย่าง ../ ให้เอง)
        on_progress(Progress { phase: Phase::Extracting, done_bytes: done, total_bytes: total });
        fs::create_dir_all(&extract)?;
        let input = fs::File::open(&download)?;
        let decoder = xz2::read::XzDecoder::new(input);
        let mut archive = tar::Archive::new(decoder);
        archive.set_preserve_permissions(true);
        archive.unpack(&extract).map_err(|e| CoreError::Corrupt(format!("แตกไฟล์ไม่สำเร็จ: {e}")))?;
        if find_libjli(&extract).is_none() {
            return Err(CoreError::Corrupt("ไม่พบ libjli.so หลังแตกไฟล์".into()));
        }

        // 5) ย้ายเข้าที่จริง และเขียน .installed เป็นขั้นสุดท้าย
        if dest.exists() {
            fs::remove_dir_all(dest)?; // ลบของเก่าไม่สำเร็จ = ห้ามไปต่อ (กันโฟลเดอร์ครึ่งๆ กลางๆ)
        }
        fs::rename(&extract, dest)?;
        fs::write(dest.join(".installed"), spec.major.to_string())?;
        Ok(())
    })();

    remove_if_exists(&download);
    remove_if_exists(&extract);
    result?;
    on_progress(Progress { phase: Phase::Done, done_bytes: 0, total_bytes: None });
    Ok(dest.to_path_buf())
}
