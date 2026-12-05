package com.xenoorigin.xenion.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.xenoorigin.xenion.R

/** พื้นผิวของ Launcher (Xenion_Rounded_Pixel_Button_Spec.md §2.1) */
object Surf {
    val App = Color(0xFF131517)      // Deepslate: พื้นหลังทั้งแอป
    val Panel = Color(0xFF1C1F23)    // Andesite: แถบข้างและแผงหลัก
    val Card = Color(0xFF23272C)     // Polished Andesite: การ์ดข้างใน
    val Border = Color(0xFF2E343B)   // Stone Border: เส้นโครงสร้าง 1px
    val Outline = Color(0xFF0E1012)  // Obsidian: ขอบนอก 2px ของปุ่ม
    val Text = Color(0xFFF2F4F3)     // Quartz
    val Muted = Color(0xFF9AA0A6)    // Cobblestone
}

/** วัสดุของปุ่ม 6 แบบ (§2.2): base, hover, top (เส้นสว่างบน), lip (ขอบล่าง 3D), rim (กรอบ hover + สีอนุภาค) */
enum class ButtonVariant(val base: Color, val hover: Color, val top: Color, val lip: Color, val rim: Color) {
    EMERALD(Color(0xFF3E9C35), Color(0xFF47B03D), Color(0xFF63C754), Color(0xFF25641F), Color(0xFF80FF20)),
    MOSS(Color(0xFF4A8B2C), Color(0xFF559E33), Color(0xFF73B84D), Color(0xFF2D5919), Color(0xFF96E06C)),
    PRISMARINE(Color(0xFF2A9D8F), Color(0xFF32B3A3), Color(0xFF52C4B6), Color(0xFF1A635A), Color(0xFF76EDE0)),
    COPPER(Color(0xFFD4722A), Color(0xFFE37F34), Color(0xFFEE9B54), Color(0xFF8C4514), Color(0xFFFFB870)),
    SLATE(Color(0xFF3A4048), Color(0xFF464D57), Color(0xFF555D68), Color(0xFF22262B), Color(0xFF7D8794)),
    REDSTONE(Color(0xFFC93B32), Color(0xFFDB453B), Color(0xFFE8645B), Color(0xFF7E1F1A), Color(0xFFFF786E)),
}

/** ขนาดปุ่ม (§3.2): ตัวอักษร, ความลึกขอบล่าง, padding ปกติ (บน ข้าง ล่าง) และตอนกด (บน ล่าง) หน่วย dp */
enum class ButtonSize(val font: Int, val lip: Int, val padTop: Int, val padSide: Int, val padBottom: Int, val pressTop: Int, val pressBottom: Int, val minWidth: Int = 0) {
    SM(11, 3, 8, 14, 11, 9, 8),
    MD(14, 5, 12, 22, 17, 14, 12),
    HERO(18, 5, 15, 30, 20, 17, 14),
    ICON(14, 5, 11, 12, 16, 13, 10, minWidth = 46),
}

enum class CornerStyle { ROUNDED, EXTRA_ROUND, STEPPED }

val Silkscreen = FontFamily(
    Font(R.font.silkscreen_regular, FontWeight.Normal),
    Font(R.font.silkscreen_bold, FontWeight.Bold),
)

/** สวิตช์เอฟเฟกต์ทั้งแอป (ตั้งจากหน้า Settings + ระบบลดการเคลื่อนไหว) */
object PixelFx {
    var sfx = true
    var particles = true
    var reducedMotion = false
}
