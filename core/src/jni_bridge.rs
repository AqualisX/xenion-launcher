use crate::guard::run_guarded;
use crate::jre::{default_jre_spec, ensure_jre, Phase, Progress};
use crate::mojang;
use jni::objects::{JClass, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use std::io::Write;
use std::panic::AssertUnwindSafe;
use std::path::Path;

fn read_string(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|j| j.into()).unwrap_or_default()
}

/// คืน null (แทนที่จะ panic) ถ้าสร้างสตริง Java ไม่ได้ เช่นมี exception ค้างอยู่
fn to_jstring(env: &JNIEnv, s: &str) -> jstring {
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}

fn status_writer(path: String) -> impl Fn(&str) {
    move |msg: &str| {
        if let Ok(mut f) = std::fs::File::create(&path) {
            let _ = f.write_all(msg.as_bytes());
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_coreVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&env, crate::core_version())
}

/// ติดตั้ง JRE แล้วเขียนความคืบหน้าลง `status_file` (ภาษาไทย)
/// คืน "OK:<path>" เมื่อสำเร็จ หรือ "ERR:<ข้อความไทย>" เมื่อล้มเหลว
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_ensureJre(
    mut env: JNIEnv,
    _class: JClass,
    major: jint,
    dest: JString,
    free_mb: jlong,
    status_file: JString,
) -> jstring {
    let dest = read_string(&mut env, &dest);
    let status_path = read_string(&mut env, &status_file);
    let out = run_guarded(AssertUnwindSafe(|| {
        let write_status = status_writer(status_path);
        let spec = default_jre_spec(major.max(0) as u32);
        let result = ensure_jre(&spec, Path::new(&dest), free_mb.max(0) as u64, &|p: Progress| {
            let text = match p.phase {
                Phase::Downloading => match p.total_bytes {
                    Some(t) if t > 0 => format!("Downloading Java {}%", p.done_bytes * 100 / t),
                    _ => format!("Downloading Java {} MB", p.done_bytes / 1_000_000),
                },
                Phase::Verifying => "Checking Java download…".to_string(),
                Phase::Extracting => "Unpacking Java (this can take a minute)…".to_string(),
                Phase::Done => "Java installed".to_string(),
            };
            write_status(&text);
        });
        match result {
            Ok(p) => format!("OK:{}", p.display()),
            Err(e) => {
                let m = format!("{e}");
                write_status(&m);
                format!("ERR:{m}")
            }
        }
    }));
    to_jstring(&env, &out)
}

/// ดาวน์โหลดเกมของเวอร์ชัน `version_id` ("latest" = release ล่าสุด) ลง `game_dir`
/// คืน "OK:<id>:<javaMajor>" หรือ "ERR:<ข้อความไทย>"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_downloadGame(
    mut env: JNIEnv,
    _class: JClass,
    version_id: JString,
    game_dir: JString,
    free_mb: jlong,
    status_file: JString,
) -> jstring {
    let wanted = read_string(&mut env, &version_id);
    let dir = read_string(&mut env, &game_dir);
    let status_path = read_string(&mut env, &status_file);
    let out = run_guarded(AssertUnwindSafe(|| {
        let write_status = status_writer(status_path);
        let run = || -> Result<String, crate::CoreError> {
            write_status("Reading version list from Mojang…");
            let list = mojang::fetch_manifest(mojang::MOJANG_MANIFEST_URL)?;
            let id = if wanted == "latest" || wanted.is_empty() {
                mojang::fetch_latest_release(mojang::MOJANG_MANIFEST_URL)?
            } else {
                wanted.clone()
            };
            let r = list
                .into_iter()
                .find(|v| v.id == id)
                .ok_or_else(|| crate::CoreError::Unsupported(format!("ไม่พบเวอร์ชัน {id}")))?;
            let (v, raw) = mojang::fetch_version_raw(&r)?;
            mojang::save_version_json(Path::new(&dir), &v.id, &raw)?;
            mojang::download_game(&v, Path::new(&dir), free_mb.max(0) as u64, &|p: Progress| {
                if let (Phase::Downloading, Some(t)) = (p.phase, p.total_bytes) {
                    write_status(&format!("Downloading game files {}/{}", p.done_bytes, t));
                }
            })?;
            write_status("Game files ready");
            Ok(format!("{}:{}", v.id, mojang::required_java_major(&v)))
        };
        match run() {
            Ok(s) => format!("OK:{s}"),
            Err(e) => {
                let m = format!("{e}");
                write_status(&m);
                format!("ERR:{m}")
            }
        }
    }));
    to_jstring(&env, &out)
}

/// ติดตั้ง Fabric ให้เวอร์ชัน vanilla ที่ติดตั้งแล้ว คืน "OK:<fabric id>" หรือ "ERR:<ข้อความ>"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_installFabric(
    mut env: JNIEnv,
    _class: JClass,
    game_version: JString,
    game_dir: JString,
    free_mb: jlong,
    status_file: JString,
) -> jstring {
    let gv = read_string(&mut env, &game_version);
    let dir = read_string(&mut env, &game_dir);
    let status_path = read_string(&mut env, &status_file);
    let out = run_guarded(AssertUnwindSafe(|| {
        let write_status = status_writer(status_path);
        write_status("Asking Fabric for the newest loader…");
        let r = crate::fabric::install_fabric(&gv, Path::new(&dir), free_mb.max(0) as u64, &|p: Progress| {
            if let (Phase::Downloading, Some(t)) = (p.phase, p.total_bytes) {
                write_status(&format!("Downloading Fabric files {}/{}", p.done_bytes, t));
            }
        });
        match r {
            Ok(id) => { write_status("Fabric ready"); format!("OK:{id}") }
            Err(e) => { let m = format!("{e}"); write_status(&m); format!("ERR:{m}") }
        }
    }));
    to_jstring(&env, &out)
}

/// แปลงผลการจบของเกมเป็นข้อความไทย; exit_code = Int.MIN_VALUE หมายถึง "ไม่มีรหัส" (process หายไป)
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_exitMessage(
    mut env: JNIEnv,
    _class: JClass,
    log_tail: JString,
    exit_code: jint,
) -> jstring {
    let log = read_string(&mut env, &log_tail);
    let out = run_guarded(AssertUnwindSafe(|| {
        let code = if exit_code == jint::MIN { None } else { Some(exit_code) };
        let kind = crate::exit::classify_exit(&log, code);
        crate::exit::thai_message(&kind).to_string()
    }));
    to_jstring(&env, out.strip_prefix("ERR:").unwrap_or(&out))
}

/// รายชื่อเวอร์ชัน: บรรทัดละ "id\ttype" หรือ "ERR:<ข้อความ>"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_listVersions(env: JNIEnv, _class: JClass) -> jstring {
    let out = run_guarded(AssertUnwindSafe(|| match mojang::fetch_version_list(mojang::MOJANG_MANIFEST_URL) {
        Ok(v) => v.into_iter().map(|(id, t)| format!("{id}\t{t}")).collect::<Vec<_>>().join("\n"),
        Err(e) => format!("ERR:{e}"),
    }));
    to_jstring(&env, &out)
}

// ---------------- บัญชี Microsoft (device code) ----------------

fn auth_answer(f: impl FnOnce() -> Result<String, crate::CoreError>) -> String {
    match f() { Ok(s) => s, Err(e) => format!("ERR:{e}") }
}

/// "OK:device_code\tuser_code\turi\tinterval\texpires" หรือ "ERR:…"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_msStart(mut env: JNIEnv, _c: JClass, client_id: JString) -> jstring {
    let id = read_string(&mut env, &client_id);
    let out = run_guarded(AssertUnwindSafe(|| auth_answer(|| {
        let d = crate::auth::start_device_login(&crate::auth::AuthEndpoints::microsoft(), &id)?;
        Ok(format!("OK:{}\t{}\t{}\t{}\t{}", d.device_code, d.user_code, d.verification_uri, d.interval_secs, d.expires_secs))
    })));
    to_jstring(&env, &out)
}

/// "PENDING" | "SLOW" | "EXPIRED" | "DECLINED" | "OK:access\trefresh" | "ERR:…"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_msPoll(mut env: JNIEnv, _c: JClass, client_id: JString, device_code: JString) -> jstring {
    let id = read_string(&mut env, &client_id);
    let dc = read_string(&mut env, &device_code);
    let out = run_guarded(AssertUnwindSafe(|| auth_answer(|| {
        use crate::auth::Poll;
        Ok(match crate::auth::poll_token(&crate::auth::AuthEndpoints::microsoft(), &id, &dc)? {
            Poll::Pending => "PENDING".into(),
            Poll::SlowDown => "SLOW".into(),
            Poll::Expired => "EXPIRED".into(),
            Poll::Declined => "DECLINED".into(),
            Poll::Done(t) => format!("OK:{}\t{}", t.access_token, t.refresh_token),
        })
    })));
    to_jstring(&env, &out)
}

/// "OK:uuid\tname\tmc_token\tskin_url" หรือ "ERR:…"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_msLogin(mut env: JNIEnv, _c: JClass, access: JString) -> jstring {
    let at = read_string(&mut env, &access);
    let out = run_guarded(AssertUnwindSafe(|| auth_answer(|| {
        let a = crate::auth::minecraft_login(&crate::auth::AuthEndpoints::microsoft(), &at)?;
        Ok(format!("OK:{}\t{}\t{}\t{}", a.uuid, a.name, a.mc_token, a.skin_url.unwrap_or_default()))
    })));
    to_jstring(&env, &out)
}

/// "OK:access\trefresh" หรือ "ERR:…"
#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_msRefresh(mut env: JNIEnv, _c: JClass, client_id: JString, refresh: JString) -> jstring {
    let id = read_string(&mut env, &client_id);
    let rt = read_string(&mut env, &refresh);
    let out = run_guarded(AssertUnwindSafe(|| auth_answer(|| {
        let t = crate::auth::refresh(&crate::auth::AuthEndpoints::microsoft(), &id, &rt)?;
        Ok(format!("OK:{}\t{}", t.access_token, t.refresh_token))
    })));
    to_jstring(&env, &out)
}
