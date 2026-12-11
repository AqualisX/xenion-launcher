package com.xenoorigin.xenion.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.xenoorigin.xenion.R

/** Aqualis surfaces, taken from the colour set the player picked (see XTheme). */
object Surf {
    private val t get() = com.xenoorigin.xenion.ui.Xc.theme
    val App get() = t.bg                 // the whole app
    val Panel get() = t.panel            // big panels and the top bar
    val Card get() = t.card              // cards inside a panel
    val Border get() = t.line            // thin borders
    val Outline get() = androidx.compose.ui.graphics.lerp(t.bg, Color.Black, 0.45f) // sunken fields (search)
    val Text get() = t.text
    val Muted get() = t.muted
}

/**
 * สีของปุ่มแต่ละแบบ: base = ปลายไล่สีด้านล่าง, top = ปลายไล่สีด้านบน, hover = ตอนกด/ชี้,
 * lip = เงาใต้ปุ่ม, rim = วงโฟกัส  (ชื่อแบบเดิมคงไว้เพื่อไม่ต้องแก้ทุกที่ที่เรียก)
 */
enum class ButtonVariant(private val b0: Color, private val h0: Color, private val t0: Color, private val l0: Color, private val r0: Color) {
    EMERALD(Color(0xFF1F5EFF), Color(0xFF2E6BFF), Color(0xFF2FB4FF), Color(0xFF0A2E8C), Color(0xFF7FD4FF)),   // หลัก: ฟ้า → น้ำเงิน
    MOSS(Color(0xFF1C8FD6), Color(0xFF27A0E8), Color(0xFF55CCFF), Color(0xFF0B4D7A), Color(0xFF9FE3FF)),      // ฟ้าอ่อน
    PRISMARINE(Color(0xFF138A9C), Color(0xFF1A9DB0), Color(0xFF3CC9D6), Color(0xFF0A4B57), Color(0xFF8AEFF5)),// น้ำทะเล
    COPPER(Color(0xFFD9822B), Color(0xFFE8913A), Color(0xFFF5B262), Color(0xFF7A4210), Color(0xFFFFCB8A)),    // อุ่น (Fabric)
    SLATE(Color(0x00000000), Color(0x00000000), Color(0x00000000), Color(0x66000000), Color(0x80FFFFFF)),     // quiet button: card colour (see XenionButton)
    REDSTONE(Color(0xFFD63B4A), Color(0xFFE64A58), Color(0xFFF26B76), Color(0xFF6E1520), Color(0xFFFF8E98)), // อันตราย
    ;

    /** the main button follows the accent colour the player picked */
    private val pick get() = if (this == EMERALD) com.xenoorigin.xenion.ui.Xc.accent else null
    val base: Color get() = pick?.base ?: b0
    val hover: Color get() = pick?.let { androidx.compose.ui.graphics.lerp(it.base, it.top, 0.25f) } ?: h0
    val top: Color get() = pick?.top ?: t0
    val lip: Color get() = pick?.lip ?: l0
    val rim: Color get() = pick?.rim ?: r0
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
