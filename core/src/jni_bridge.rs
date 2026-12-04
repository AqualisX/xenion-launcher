use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_xenoorigin_xenion_core_XenionCore_coreVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string(crate::core_version())
        .expect("new_string")
        .into_raw()
}
