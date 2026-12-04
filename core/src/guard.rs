//! กัน panic ไม่ให้ทะลุข้าม JNI (ถ้าทะลุ process ของแอปจะถูก abort ทั้งตัว)

use std::panic::{catch_unwind, UnwindSafe};

pub fn run_guarded<F: FnOnce() -> String + UnwindSafe>(f: F) -> String {
    match catch_unwind(f) {
        Ok(s) => s,
        Err(_) => "ERR:เกิดข้อผิดพลาดภายในโปรแกรม กรุณาส่งออก log ให้ผู้พัฒนา".to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn run_guarded_passes_through_normal_result() {
        assert_eq!(run_guarded(|| "OK:1".to_string()), "OK:1");
    }

    #[test]
    fn run_guarded_turns_panic_into_thai_err_instead_of_aborting() {
        let r = run_guarded(|| -> String { panic!("boom") });
        assert!(r.starts_with("ERR:"), "{r}");
        assert!(r.chars().any(|c| ('\u{0E00}'..='\u{0E7F}').contains(&c)), "{r}");
    }
}
