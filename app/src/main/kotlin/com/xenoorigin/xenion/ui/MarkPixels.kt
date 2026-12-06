package com.xenoorigin.xenion.ui

// สร้างโดย art/gen_icon.py: อย่าแก้ด้วยมือ — ตารางพิกเซลของก้อน X (ตรงกับไอคอนแอป)
internal object MarkPixels {
    /** สี ARGB ของตัวอักษร a, b, c, … ใน [ROWS] */
    val PALETTE = longArrayOf(0xFF06100A, 0xFF0C2C10, 0xFF123F16, 0xFF17501B, 0xFF1D5E20, 0xFF2F8A2B, 0xFF43A936, 0xFF5CC845, 0xFF8DE565, 0xFFD2FFB0, 0xFF06100A, 0xFFD8FF6E)
    /** ตัวอักษรตั้งแต่ตัวนี้ขึ้นไป = ประกาย (โผล่ทีหลังในฉากเปิดแอป) */
    const val SPARK_FROM = 'k'
    val ROWS = listOf(
        "..............kkk.....",
        "..............klk.....",
        "..............klkkkk..",
        "..............klkklk..",
        "..............kkklkk..",
        "aaaaaa....aaaaaakkkkkk",
        "ajjjjaa..aajjjja.klllk",
        "aiiiijaaaajgiifa.kkkkk",
        "aciiiijaajiiifca......",
        "abeihhhjjhiifeba......",
        "abdeihhhhhhfedba......",
        "aabdeihhhhfedbaa......",
        ".aabdihhhhfdbaa.......",
        "..aaigggiigiaa........",
        ".aaigggffgigiaa.......",
        "aaigggfeehigiiaa......",
        "aiffffeddehfffia......",
        "ahfffedccdehfffa......",
        "aceeedbaabdeeeca......",
        "abdddbaaaabdddba......",
        "abccbaa..aabccba......",
        "aaaaaa....aaaaaa......",
    )
}
