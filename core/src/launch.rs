//! สร้างคำสั่งเปิดเกมจากข้อมูลเวอร์ชันของ Mojang (เซสชันออฟไลน์สำหรับ M1)

use crate::memory::default_heap_mb;
use crate::mojang::{library_applies, required_java_major, rules_allow, safe_rel_path, Rule, VersionJson};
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
        if !push_resolved(&mut out, s) {
            continue;
        }
    }
    out
}

/// ใส่อาร์กิวเมนต์ที่แทนตัวแปรแล้ว; ถ้ายังมี ${...} ค้าง = ทิ้ง (และถ้านี่คือ "ค่าล้วนๆ" ของธงก่อนหน้า ทิ้งธงนั้นด้วย)
fn push_resolved(out: &mut Vec<String>, s: String) -> bool {
    if !s.contains("${") {
        out.push(s);
        return true;
    }
    let value_only = s.starts_with("${") && s.ends_with('}') && s.matches("${").count() == 1;
    if value_only && out.last().is_some_and(|l| l.starts_with('-')) {
        out.pop();
    }
    false
}

/// อาร์กิวเมนต์ JVM ของ Mojang (arguments.jvm): ข้อความล้วน + รายการที่มีกฎซึ่งผ่านเงื่อนไข linux/arm64
fn jvm_args_from_mojang(v: &VersionJson, game_dir: &Path) -> Vec<String> {
    let Some(arr) = v.arguments.as_ref().and_then(|a| a.get("jvm")).and_then(|j| j.as_array()) else {
        return Vec::new();
    };
    let natives = game_dir.join("natives");
    let sub = |a: &str| {
        a.replace("${natives_directory}", &natives.to_string_lossy())
            .replace("${launcher_name}", "Xenion")
            .replace("${launcher_version}", crate::core_version())
    };
    let mut out: Vec<String> = Vec::new();
    for item in arr {
        let values: Vec<String> = match item {
            serde_json::Value::String(s) => vec![s.clone()],
            serde_json::Value::Object(o) => {
                let rules: Vec<Rule> = o
                    .get("rules")
                    .and_then(|r| serde_json::from_value(r.clone()).ok())
                    .unwrap_or_default();
                if !rules_allow(&rules) {
                    continue;
                }
                match o.get("value") {
                    Some(serde_json::Value::String(s)) => vec![s.clone()],
                    Some(serde_json::Value::Array(a)) => a.iter().filter_map(|x| x.as_str().map(String::from)).collect(),
                    _ => continue,
                }
            }
            _ => continue,
        };
        for val in values {
            push_resolved(&mut out, sub(&val));
        }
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
        .filter_map(|a| safe_rel_path(&a.path)) // พาธที่ไม่ปลอดภัยถูกปฏิเสธตั้งแต่ตอนดาวน์โหลดแล้ว
        .map(|rel| game_dir.join("libraries").join(rel))
        .collect();
    classpath.push(game_dir.join("versions").join(&v.id).join(format!("{}.jar", v.id)));

    LaunchPlan {
        java_major: required_java_major(v),
        jvm_args: {
            let mut a = vec![
                format!("-Xmx{}M", default_heap_mb(total_ram_mb)),
                "-Dminecraft.launcher.brand=xenion".to_string(),
                format!("-Dminecraft.launcher.version={}", crate::core_version()),
            ];
            a.extend(jvm_args_from_mojang(v, game_dir));
            a
        },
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

    #[test]
    fn plan_includes_mojang_jvm_args_filtered_for_arm64_linux() {
        let v: VersionJson = serde_json::from_str(
            r#"{"id":"26.3","mainClass":"M","javaVersion":{"majorVersion":25},
            "assetIndex":{"id":"1","url":"u","sha1":"s","size":1,"totalSize":1},
            "downloads":{"client":{"url":"u","sha1":"s","size":1}},"libraries":[],
            "arguments":{"game":[],"jvm":[
              "-Dx=${natives_directory}",
              {"rules":[{"action":"allow","os":{"arch":"x86"}}],"value":["-Xss1M","-XX:-UseBASE64Intrinsics"]},
              {"rules":[{"action":"allow","os":{"name":"windows"}}],"value":"-Dwin=1"},
              {"rules":[{"action":"allow","os":{"name":"linux"}}],"value":"-Dlinux=1"},
              "-Djava.library.path=${natives_directory}",
              "--add-exports","java.base/jdk.internal.misc=ALL-UNNAMED",
              "-cp","${classpath}"]}}"#,
        )
        .unwrap();
        let a = build_launch_plan(&v, Path::new("/g"), 4096, "T").jvm_args;
        assert!(a.contains(&"-Dx=/g/natives".to_string()), "{a:?}");
        assert!(a.contains(&"-Dlinux=1".to_string()), "{a:?}");
        let i = a.iter().position(|x| x == "--add-exports").expect("--add-exports");
        assert_eq!(a[i + 1], "java.base/jdk.internal.misc=ALL-UNNAMED");
        assert!(!a.contains(&"-Xss1M".to_string()), "{a:?}");
        assert!(!a.contains(&"-Dwin=1".to_string()), "{a:?}");
        assert!(!a.contains(&"-cp".to_string()) && a.iter().all(|x| !x.contains("${")), "{a:?}");
    }
}
