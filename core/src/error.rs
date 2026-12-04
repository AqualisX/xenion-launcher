use std::fmt;

/// ข้อผิดพลาดของ Rust core — ข้อความที่แสดงให้ผู้ใช้เป็นภาษาไทย
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum CoreError {
    Network(String),
    Corrupt(String),
    Disk { needed_mb: u64, free_mb: u64 },
    Io(String),
    Unsupported(String),
}

impl fmt::Display for CoreError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            CoreError::Network(d) => write!(f, "เชื่อมต่ออินเทอร์เน็ตไม่สำเร็จ ลองใหม่อีกครั้ง ({d})"),
            CoreError::Corrupt(d) => write!(f, "ไฟล์ที่ดาวน์โหลดไม่สมบูรณ์หรือเสียหาย ลองใหม่อีกครั้ง ({d})"),
            CoreError::Disk { needed_mb, free_mb } => write!(
                f,
                "พื้นที่เก็บข้อมูลไม่พอ ต้องการประมาณ {needed_mb} MB แต่เหลือ {free_mb} MB"
            ),
            CoreError::Io(d) => write!(f, "อ่านหรือเขียนไฟล์ไม่สำเร็จ ({d})"),
            CoreError::Unsupported(d) => write!(f, "ยังไม่รองรับ ({d})"),
        }
    }
}

impl std::error::Error for CoreError {}

impl From<std::io::Error> for CoreError {
    fn from(e: std::io::Error) -> Self {
        CoreError::Io(e.to_string())
    }
}
