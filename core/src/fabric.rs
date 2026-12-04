//! Fabric (ตัวโหลดม็อด): ขอข้อมูลจาก meta.fabricmc.net แล้วติดตั้งเป็นเวอร์ชันที่สืบทอดจากเวอร์ชัน vanilla
//! เครื่องยนต์เกมรวม versions/<fabric id>/<fabric id>.json เข้ากับเวอร์ชันแม่ (inheritsFrom) เอง

use crate::jre::{Phase, Progress};
use crate::mojang::{client, get_bytes, is_present, run_jobs, safe_id, safe_rel_path, save_version_json, valid_sha1, Job};
use crate::CoreError;
use serde::Deserialize;
use std::path::Path;

pub const FABRIC_META_URL: &str = "https://meta.fabricmc.net";

#[derive(Debug, Clone, Deserialize)]
pub struct FabricProfile {
    pub id: String,
    #[serde(rename = "inheritsFrom")]
    pub inherits_from: String,
    #[serde(default)]
    pub libraries: Vec<MavenLib>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct MavenLib {
    pub name: String,
    pub url: Option<String>,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

/// "group:artifact:version[:classifier]" → "g/r/o/u/p/artifact/version/artifact-version[-classifier].jar"
pub fn maven_path(name: &str) -> Option<String> {
    let parts: Vec<&str> = name.split(':').collect();
    if !(3..=4).contains(&parts.len()) || parts.iter().any(|p| p.is_empty() || !safe_id(p)) {
        return None;
    }
    let (group, artifact, version) = (parts[0], parts[1], parts[2]);
    let file = match parts.get(3) {
        Some(c) => format!("{artifact}-{version}-{c}.jar"),
        None => format!("{artifact}-{version}.jar"),
    };
    let path = format!("{}/{artifact}/{version}/{file}", group.replace('.', "/"));
    safe_rel_path(&path).map(|_| path)
}

/// รุ่นของ Fabric Loader ที่จะใช้กับเวอร์ชันเกมนี้: ตัว stable ตัวแรก (meta เรียงใหม่สุดก่อน)
pub fn pick_loader(meta_base: &str, game_version: &str) -> Result<String, CoreError> {
    #[derive(Deserialize)]
    struct Entry {
        loader: Loader,
    }
    #[derive(Deserialize)]
    struct Loader {
        version: String,
        #[serde(default)]
        stable: bool,
    }
    if !safe_id(game_version) {
        return Err(CoreError::Corrupt(format!("id เวอร์ชันไม่ปลอดภัย: {game_version}")));
    }
    let url = format!("{}/v2/versions/loader/{game_version}", meta_base.trim_end_matches('/'));
    let body = get_bytes(&client()?, &url)?;
    let list: Vec<Entry> = serde_json::from_slice(&body).map_err(|e| CoreError::Corrupt(format!("fabric meta: {e}")))?;
    let pick = list.iter().find(|e| e.loader.stable).or(list.first())
        .ok_or_else(|| CoreError::Unsupported(format!("Fabric ยังไม่รองรับเวอร์ชัน {game_version}")))?;
    if !safe_id(&pick.loader.version) {
        return Err(CoreError::Corrupt("รุ่นของ Fabric Loader ไม่ปลอดภัย".into()));
    }
    Ok(pick.loader.version.clone())
}

/// ติดตั้ง Fabric ให้เวอร์ชัน vanilla `game_version` (ต้องติดตั้ง vanilla ก่อน) คืน id ของเวอร์ชัน Fabric
pub fn install_fabric(game_version: &str, game_dir: &Path, free_mb: u64, on_progress: &(dyn Fn(Progress) + Sync)) -> Result<String, CoreError> {
    install_fabric_with(FABRIC_META_URL, game_version, game_dir, free_mb, on_progress)
}

pub fn install_fabric_with(
    meta_base: &str,
    game_version: &str,
    game_dir: &Path,
    free_mb: u64,
    on_progress: &(dyn Fn(Progress) + Sync),
) -> Result<String, CoreError> {
    let bad = |what: &str| CoreError::Corrupt(format!("ข้อมูลจาก Fabric ไม่ปลอดภัย: {what}"));
    let loader = pick_loader(meta_base, game_version)?;
    let c = client()?;
    let url = format!("{}/v2/versions/loader/{game_version}/{loader}/profile/json", meta_base.trim_end_matches('/'));
    let raw = get_bytes(&c, &url)?;
    let p: FabricProfile = serde_json::from_slice(&raw).map_err(|e| CoreError::Corrupt(format!("fabric profile: {e}")))?;
    if !safe_id(&p.id) {
        return Err(bad("id เวอร์ชัน"));
    }
    if p.inherits_from != game_version {
        return Err(bad("เวอร์ชันแม่ไม่ตรง"));
    }

    let mut jobs = Vec::new();
    for l in &p.libraries {
        let rel = maven_path(&l.name).ok_or_else(|| bad("ชื่อ library"))?;
        let base = l.url.as_deref().unwrap_or("https://maven.fabricmc.net/");
        if !(base.starts_with("https://") || base.starts_with("http://127.0.0.1")) {
            return Err(bad("ที่อยู่ของ library"));
        }
        let file_url = format!("{}/{rel}", base.trim_end_matches('/'));
        // บางไฟล์ (loader, intermediary) ไม่มี sha1 ใน profile: ใช้ไฟล์ .sha1 ที่ maven เผยแพร่คู่กัน
        let sha1 = match &l.sha1 {
            Some(s) => s.to_ascii_lowercase(),
            None => String::from_utf8_lossy(&get_bytes(&c, &format!("{file_url}.sha1"))?)
                .split_whitespace().next().unwrap_or("").to_ascii_lowercase(),
        };
        if !valid_sha1(&sha1) {
            return Err(bad("sha1 ของ library"));
        }
        jobs.push(Job { url: file_url, sha1, dest: game_dir.join("libraries").join(rel), size: l.size.unwrap_or(0) });
    }

    let missing: u64 = jobs.iter().filter(|j| !is_present(j)).map(|j| j.size).sum();
    let needed_mb = missing.div_ceil(1_000_000);
    if free_mb < needed_mb {
        return Err(CoreError::Disk { needed_mb, free_mb });
    }
    run_jobs(&c, jobs, on_progress)?;
    // เขียน json เป็นขั้นสุดท้าย: มี json = ไฟล์ library ครบแล้ว
    save_version_json(game_dir, &p.id, &raw)?;
    std::fs::create_dir_all(game_dir.join("mods"))?;
    on_progress(Progress { phase: Phase::Done, done_bytes: 0, total_bytes: None });
    Ok(p.id)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn maven_path_builds_standard_layout() {
        assert_eq!(maven_path("net.fabricmc:fabric-loader:0.20.1").unwrap(), "net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar");
        assert_eq!(maven_path("org.ow2.asm:asm:9.10.1").unwrap(), "org/ow2/asm/asm/9.10.1/asm-9.10.1.jar");
        assert_eq!(maven_path("a.b:c:1:natives").unwrap(), "a/b/c/1/c-1-natives.jar");
    }

    #[test]
    fn maven_path_rejects_traversal_and_bad_shapes() {
        assert!(maven_path("..:x:1").is_none());
        assert!(maven_path("a:../x:1").is_none());
        assert!(maven_path("a:b/c:1").is_none());
        assert!(maven_path("a:b").is_none());
        assert!(maven_path("a::1").is_none());
    }
}
