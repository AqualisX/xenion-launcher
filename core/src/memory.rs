//! กฎคำนวณ heap ของ Java จากแรมรวม (ตัวเลขเป็นค่าเริ่มต้น ต้องปรับตามผลวัดบนเครื่องจริง)

/// สัดส่วนของแรมรวมที่ให้ heap (เปอร์เซ็นต์)
pub const HEAP_PERCENT: u64 = 30;
/// เพดาน heap (MB) จนกว่าจะวัดบนเครื่องจริงได้ว่าเพิ่มได้อีก
pub const HEAP_CAP_MB: u64 = 2048;
/// พื้นขั้นต่ำของ heap (MB)
pub const HEAP_FLOOR_MB: u64 = 512;
/// ค่าสำรองเมื่ออ่านแรมไม่ได้ (MB)
pub const HEAP_UNKNOWN_RAM_MB: u64 = 256;

/// คำนวณ -Xmx (MB) จากแรมรวมของเครื่อง
/// เพดานคือครึ่งหนึ่งของแรมเสมอ เพื่อไม่ให้ระบบฆ่าทั้งแอป
pub fn default_heap_mb(total_ram_mb: u64) -> u64 {
    if total_ram_mb == 0 {
        return HEAP_UNKNOWN_RAM_MB;
    }
    let ratio = total_ram_mb * HEAP_PERCENT / 100;
    ratio.max(HEAP_FLOOR_MB).min(total_ram_mb / 2).min(HEAP_CAP_MB)
}

#[cfg(test)]
mod tests {
    use super::*;
    const RAMS: [u64; 6] = [2048, 3072, 4096, 6144, 8192, 12288];

    #[test]
    fn heap_never_exceeds_half_of_ram() {
        for ram in RAMS {
            assert!(default_heap_mb(ram) <= ram / 2, "ram={ram}");
        }
    }

    #[test]
    fn heap_has_floor() {
        for ram in RAMS {
            assert!(default_heap_mb(ram) >= 512, "ram={ram}");
        }
    }

    #[test]
    fn heap_is_monotonic() {
        let hs: Vec<u64> = RAMS.iter().map(|r| default_heap_mb(*r)).collect();
        assert!(hs.windows(2).all(|w| w[0] <= w[1]), "{hs:?}");
    }

    #[test]
    fn heap_is_capped_for_large_phones() {
        assert!(default_heap_mb(12288) <= 2048);
        assert!(default_heap_mb(16384) <= 2048);
    }

    #[test]
    fn heap_for_4gb_phone_stays_under_1300() {
        // เครื่อง "4 GB" รายงานแรมรวมราว 3.6–3.7 GB
        assert!(default_heap_mb(3700) <= 1300, "{}", default_heap_mb(3700));
        assert!(default_heap_mb(4096) <= 1300, "{}", default_heap_mb(4096));
    }

    #[test]
    fn heap_handles_tiny_or_zero_ram() {
        assert_eq!(default_heap_mb(0), 256);
        assert!(default_heap_mb(512) <= 512);
        assert!(default_heap_mb(1) <= 1);
    }
}
