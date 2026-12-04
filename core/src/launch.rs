//! สร้างคำสั่งเปิดเกมจากข้อมูลเวอร์ชันของ Mojang (เซสชันออฟไลน์สำหรับ M1)

use crate::memory::default_heap_mb;
use crate::mojang::{library_applies, required_java_major, VersionJson};
use sha1::{Digest, Sha1};
use std::path::{Path, PathBuf};

#[derive(Debug, Clone)]
pub struct LaunchPlan {
    pub java_major: u32,
    pub jvm_args: Vec<String>,
    pub main_class: String,
    pub game_args: Vec<String>,
    pub classpath: Vec<PathBuf>,
}

/// UUID สำหรับโหมดออฟไลน์: คำนวณจากชื่อผู้เล่นแบบคงที่ (รูปแบบ 8-4-4-4-12)
pub fn offline_uuid(name: &str) -> String {
    let d = Sha1::digest(format!("OfflinePlayer:{name}").as_bytes());
    let mut b = [0u8; 16];
    b.copy_from_slice(&d[..16]);
    b[6] = (b[6] & 0x0f) | 0x50; // version 5
    b[8] = (b[8] & 0x3f) | 0x80; // variant
    let h: String = b.iter().map(|x| format!("{x:02x}")).collect();
    format!("{}-{}-{}-{}-{}", &h[0..8], &h[8..12], &h[12..16], &h[16..20], &h[20..32])
}

fn substitute(arg: &str, v: &VersionJson, game_dir: &Path, username: &str) -> String {
    let assets = game_dir.join("assets");
    arg.replace("${auth_player_name}", username)
        .replace("${version_name}", &v.id)
        .replace("${game_directory}", &game_dir.to_string_lossy())
        .replace("${assets_root}", &assets.to_string_lossy())
        .replace("${game_assets}", &assets.to_string_lossy())
        .replace("${assets_index_name}", &v.asset_index.id)
        .replace("${auth_uuid}", &offline_uuid(username))
        .replace("${auth_access_token}", "0")
        .replace("${auth_session}", "0")
        .replace("${user_type}", "legacy")
        .replace("${version_type}", "Xenion")
        .replace("${user_properties}", "{}")
}

/// อาร์กิวเมนต์เกม: รูปแบบใหม่ใช้เฉพาะรายการที่เป็นข้อความล้วน (ข้ามรายการที่มีเงื่อนไข เช่น --demo)
fn game_args(v: &VersionJson, game_dir: &Path, username: &str) -> Vec<String> {
    let raw: Vec<String> = match (&v.arguments, &v.minecraft_arguments) {
        (Some(a), _) => a
            .get("game")
            .and_then(|g| g.as_array())
            .map(|arr| arr.iter().filter_map(|x| x.as_str().map(String::from)).collect())
            .unwrap_or_default(),
        (None, Some(old)) => old.split_whitespace().map(String::from).collect(),
        (None, None) => Vec::new(),
    };
    let mut out: Vec<String> = Vec::new();
    for a in raw {
        let s = substitute(&a, v, game_dir, username);
        if s.contains("${") {
            // ตัวแปรที่เรายังไม่รองรับ: ทิ้งทั้งคู่ (ธง + ค่า) เพื่อไม่ให้ส่งข้อความตัวแปรดิบเข้าเกม
            if out.last().is_some_and(|l| l.starts_with("--")) {
                out.pop();
            }
            continue;
        }
        out.push(s);
    }
    out
}

pub fn build_launch_plan(v: &VersionJson, game_dir: &Path, total_ram_mb: u64, username: &str) -> LaunchPlan {
    let mut classpath: Vec<PathBuf> = v
        .libraries
        .iter()
        .filter(|l| library_applies(l))
        // เครื่องยนต์ (engine) มี LWJGL ของตัวเองที่ปรับให้ทำงานบนมือถือ จึงไม่ใช้ของ Mojang
        .filter(|l| !l.name.starts_with("org.lwjgl"))
        .filter_map(|l| l.downloads.as_ref()?.artifact.as_ref())
        .map(|a| game_dir.join("libraries").join(&a.path))
        .collect();
    classpath.push(game_dir.join("versions").join(&v.id).join(format!("{}.jar", v.id)));

    LaunchPlan {
        java_major: required_java_major(v),
        jvm_args: vec![
            format!("-Xmx{}M", default_heap_mb(total_ram_mb)),
            "-Dminecraft.launcher.brand=xenion".to_string(),
            format!("-Dminecraft.launcher.version={}", crate::core_version()),
        ],
        main_class: v.main_class.clone(),
        game_args: game_args(v, game_dir, username),
        classpath,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::memory::default_heap_mb;
    use crate::mojang::VersionJson;
    use std::path::Path;

    fn version() -> VersionJson {
        serde_json::from_str(
            r#"{"id":"1.21.1","mainClass":"net.minecraft.client.main.Main",
            "javaVersion":{"majorVersion":21},
            "assetIndex":{"id":"17","url":"u","sha1":"s","size":1,"totalSize":1},
            "downloads":{"client":{"url":"u","sha1":"s","size":1}},
            "libraries":[
              {"name":"com.google:guava:1","downloads":{"artifact":{"path":"com/google/guava/1/guava-1.jar","url":"u","sha1":"s","size":1}}},
              {"name":"org.lwjgl:lwjgl:3.3.3","downloads":{"artifact":{"path":"org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar","url":"u","sha1":"s","size":1}}}
            ],
            "arguments":{"game":["--username","${auth_player_name}","--version","${version_name}",
              "--gameDir","${game_directory}","--assetsDir","${assets_root}","--assetsIndex","${assets_index_name}",
              "--uuid","${auth_uuid}","--accessToken","${auth_access_token}","--userType","${user_type}",
              "--versionType","${version_type}",
              {"rules":[{"action":"allow","features":{"is_demo_user":true}}],"value":"--demo"}],
              "jvm":["-Dx=${natives_directory}"]}}"#,
        )
        .unwrap()
    }
    fn plan() -> LaunchPlan {
        build_launch_plan(&version(), Path::new("/g"), 4096, "XenionTester")
    }

    #[test]
    fn plan_uses_heap_rule() {
        assert!(plan().jvm_args.contains(&format!("-Xmx{}M", default_heap_mb(4096))));
    }

    #[test]
    fn plan_offline_session_uses_given_username() {
        let a = plan().game_args;
        let i = a.iter().position(|x| x == "--username").expect("--username");
        assert_eq!(a[i + 1], "XenionTester");
    }

    #[test]
    fn plan_uses_mojang_main_class_and_java_major() {
        let p = plan();
        assert_eq!(p.main_class, "net.minecraft.client.main.Main");
        assert_eq!(p.java_major, 21);
    }

    #[test]
    fn plan_substitutes_placeholders_and_skips_rule_args() {
        let a = plan().game_args;
        assert!(a.iter().all(|x| !x.contains("${")), "{a:?}");
        assert!(!a.contains(&"--demo".to_string()));
        let i = a.iter().position(|x| x == "--gameDir").unwrap();
        assert_eq!(a[i + 1], "/g");
        let i = a.iter().position(|x| x == "--assetsIndex").unwrap();
        assert_eq!(a[i + 1], "17");
    }

    #[test]
    fn plan_classpath_ends_with_client_jar_and_excludes_lwjgl() {
        let cp = plan().classpath;
        assert_eq!(cp.last().unwrap(), Path::new("/g/versions/1.21.1/1.21.1.jar"));
        assert!(cp.iter().any(|p| p.ends_with("com/google/guava/1/guava-1.jar")));
        assert!(cp.iter().all(|p| !p.to_string_lossy().contains("org/lwjgl")));
    }

    #[test]
    fn offline_uuid_is_deterministic_and_well_formed() {
        let a = offline_uuid("XenionTester");
        assert_eq!(a, offline_uuid("XenionTester"));
        assert_ne!(a, offline_uuid("Other"));
        let parts: Vec<usize> = a.split('-').map(|p| p.len()).collect();
        assert_eq!(parts, vec![8, 4, 4, 4, 12]);
        assert!(a.chars().all(|c| c == '-' || c.is_ascii_hexdigit()));
    }
}
