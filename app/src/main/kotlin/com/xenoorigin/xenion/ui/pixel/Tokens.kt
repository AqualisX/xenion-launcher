package com.xenoorigin.xenion.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.xenoorigin.xenion.R

/** Aqualis surfaces: near-black, flat panels, thin light lines. */
object Surf {
    val App = Color(0xFF0B0B0D)      // whole app background
    val Panel = Color(0xFF141417)    // panels
    val Card = Color(0x0DFFFFFF)     // cards inside a panel: white 5%
    val Border = Color(0x1AFFFFFF)   // thin lines
    val Outline = Color(0xFF050506)
    val Text = Color(0xFFF2F3F5)
    val Muted = Color(0xFF8E9199)
}

/**
 * Button colours: base = fill, hover = fill while pressed, top = a lighter fill kept for older
 * callers, lip = unused, rim = focus ring, ink = text and icon colour on the button.
 * Old names stay so callers don't change: EMERALD is the main (white) button.
 */
enum class ButtonVariant(val base: Color, val hover: Color, val top: Color, val lip: Color, val rim: Color, val ink: Color) {
    EMERALD(Color(0xFFF2F3F5), Color(0xFFD9DCE2), Color(0xFFF2F3F5), Color(0xFF000000), Color(0xFF6CB0FF), Color(0xFF0B0B0D)), // main: white
    MOSS(Color(0xFF2F7FEF), Color(0xFF2A70D4), Color(0xFF3C8BFA), Color(0xFF000000), Color(0xFF9CC8FF), Color(0xFFFFFFFF)),     // blue accent
    PRISMARINE(Color(0xFF2F7FEF), Color(0xFF2A70D4), Color(0xFF3C8BFA), Color(0xFF000000), Color(0xFF9CC8FF), Color(0xFFFFFFFF)),
    COPPER(Color(0x1FFFFFFF), Color(0x2BFFFFFF), Color(0xFFC9CCD3), Color(0xFF000000), Color(0x80FFFFFF), Color(0xFFF2F3F5)),    // neutral tag
    SLATE(Color(0x14FFFFFF), Color(0x24FFFFFF), Color(0x14FFFFFF), Color(0xFF000000), Color(0x80FFFFFF), Color(0xFFF2F3F5)),     // quiet
    REDSTONE(Color(0xFFE5484D), Color(0xFFCC3D42), Color(0xFFE5484D), Color(0xFF000000), Color(0xFFFF9A9D), Color(0xFFFFFFFF)), // danger
}

/** ขนาดปุ่ม (§3.2): ตัวอักษร, ความลึกขอบล่าง, padding ปกติ (บน ข้าง ล่าง) และตอนกด (บน ล่าง) หน่วย dp */
enum class ButtonSize(val font: Int, val lip: Int, val padTop: Int, val padSide: Int, val padBottom: Int, val pressTop: Int, val pressBottom: Int, val minWidth: Int = 0) {
    SM(11, 3, 8, 14, 11, 9, 8),
    MD(14, 5, 12, 22, 17, 14, 12),
    HERO(18, 5, 15, 30, 20, 17, 14),
    ICON(14, 5, 11, 12, 16, 13, 10, minWidth = 46),
}

enum class CornerStyle { ROUNDED, EXTRA_ROUND, STEPPED }

/** ชื่อเดิม Silkscreen คงไว้ แต่ตอนนี้เป็นตัวอักษรเรียบ (Inter) ทั้งแอป */
val Silkscreen = FontFamily(
    Font(R.font.inter_medium, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.Bold),
)

/** สวิตช์เอฟเฟกต์ทั้งแอป (ตั้งจากหน้า Settings + ระบบลดการเคลื่อนไหว) */
object PixelFx {
    var sfx = true
    var particles = true
    var reducedMotion = false
}
