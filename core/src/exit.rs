//! จำแนกสาเหตุที่เกมจบ เพื่อบอกผู้ใช้เป็นภาษาไทย (ไม่ใช่หน้าจอดำเงียบๆ)

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ExitKind {
    Normal,
    OutOfMemory,
    NativeCrash,
    KilledBySystem,
    Unknown,
}

/// `log_tail` = ท้าย log ของเกม (รวม hs_err ถ้ามี), `exit_code` = รหัสที่ JVM คืน (None = process หายไปโดยไม่มีรหัส)
pub fn classify_exit(log_tail: &str, exit_code: Option<i32>) -> ExitKind {
    if log_tail.contains("OutOfMemoryError") {
        return ExitKind::OutOfMemory;
    }
    if log_tail.contains("SIGSEGV")
        || log_tail.contains("SIGABRT")
        || log_tail.contains("A fatal error has been detected")
    {
        return ExitKind::NativeCrash;
    }
    match exit_code {
        Some(0) => ExitKind::Normal,
        None => ExitKind::KilledBySystem,
        Some(_) => ExitKind::Unknown,
    }
}

pub fn thai_message(kind: &ExitKind) -> &'static str {
    match kind {
        ExitKind::Normal => "เกมปิดตามปกติ",
        ExitKind::OutOfMemory => "เกมหยุดเพราะหน่วยความจำ (แรม) ไม่พอ ลองลดระยะมองเห็นหรือปิดแอปอื่นก่อน แล้วส่งออก log ให้ผู้พัฒนา",
        ExitKind::NativeCrash => "เกมล่มในส่วนกราฟิกหรือไลบรารีเนทีฟ ลองเปลี่ยนตัวแปลงกราฟิกแล้วส่งออก log ให้ผู้พัฒนา",
        ExitKind::KilledBySystem => "ระบบ Android ปิดเกมกลางคัน (มักเกิดจากแรมหมดหรือเครื่องร้อน) ลองลดการตั้งค่าแล้วเล่นใหม่",
        ExitKind::Unknown => "เกมหยุดทำงานโดยไม่ทราบสาเหตุ กรุณาส่งออก log ให้ผู้พัฒนา",
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn out_of_memory_is_detected() {
        assert_eq!(classify_exit("java.lang.OutOfMemoryError: Java heap space", Some(1)), ExitKind::OutOfMemory);
    }

    #[test]
    fn native_crash_is_detected() {
        let log = "# A fatal error has been detected by the Java Runtime Environment:\n#  SIGSEGV";
        assert_eq!(classify_exit(log, None), ExitKind::NativeCrash);
    }

    #[test]
    fn clean_exit_is_normal() {
        assert_eq!(classify_exit("", Some(0)), ExitKind::Normal);
    }

    #[test]
    fn vanished_process_is_killed_by_system() {
        assert_eq!(classify_exit("", None), ExitKind::KilledBySystem);
        assert_eq!(classify_exit("[INFO] Setting user: X\n", None), ExitKind::KilledBySystem);
    }

    #[test]
    fn nonzero_exit_without_trace_is_unknown() {
        assert_eq!(classify_exit("", Some(1)), ExitKind::Unknown);
    }

    #[test]
    fn oom_wins_over_exit_code_zero_and_crash_wins_over_normal() {
        assert_eq!(classify_exit("OutOfMemoryError", Some(0)), ExitKind::OutOfMemory);
        assert_eq!(classify_exit("SIGSEGV", Some(0)), ExitKind::NativeCrash);
    }

    #[test]
    fn thai_message_is_nonempty_thai_for_every_kind() {
        for k in [ExitKind::Normal, ExitKind::OutOfMemory, ExitKind::NativeCrash, ExitKind::KilledBySystem, ExitKind::Unknown] {
            let m = thai_message(&k);
            assert!(!m.is_empty());
            assert!(m.chars().any(|c| ('\u{0E00}'..='\u{0E7F}').contains(&c)), "{k:?}");
        }
    }
}
