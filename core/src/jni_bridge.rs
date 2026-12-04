use crate::jre::{default_jre_spec, ensure_jre, Phase, Progress};
use jni::objects::{JClass, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use std::io::Write;
use std::path::Path;

fn read_string(env: &mut JNIEnv, s: &JString) -> String {
    env.get_string(s).map(|j| j.into()).unwrap_or_default()
}

fn to_jstring(env: &JNIEnv, s: &str) -> jstring {
    env.new_string(s).expect("new_string").into_raw()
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
    let write_status = |msg: &str| {
        if let Ok(mut f) = std::fs::File::create(&status_path) {
            let _ = f.write_all(msg.as_bytes());
        }
    };
    let spec = default_jre_spec(major as u32);
    let result = ensure_jre(&spec, Path::new(&dest), free_mb.max(0) as u64, &|p: Progress| {
        let text = match p.phase {
            Phase::Downloading => match p.total_bytes {
                Some(t) if t > 0 => format!("กำลังดาวน์โหลด Java {}%", p.done_bytes * 100 / t),
                _ => format!("กำลังดาวน์โหลด Java {} MB", p.done_bytes / 1_000_000),
            },
            Phase::Verifying => "กำลังตรวจไฟล์...".to_string(),
            Phase::Extracting => "กำลังแตกไฟล์ (อาจใช้เวลาครู่หนึ่ง)...".to_string(),
            Phase::Done => "ติดตั้ง Java เสร็จแล้ว".to_string(),
        };
        write_status(&text);
    });
    let out = match result {
        Ok(p) => format!("OK:{}", p.display()),
        Err(e) => {
            let m = format!("{e}");
            write_status(&m);
            format!("ERR:{m}")
        }
    };
    to_jstring(&env, &out)
}
