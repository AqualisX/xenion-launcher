package com.xenoorigin.xenion.ui.pixel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.xenoorigin.xenion.R

/** พื้นผิวของ Aqualis: น้ำเงินเข้มเกือบดำ + กระจกใส (Liquid Glass) */
object Surf {
    private val light get() = com.xenoorigin.xenion.ui.Xc.light
    val App get() = com.xenoorigin.xenion.ui.Ground0       // พื้นหลังทั้งแอป
    val Panel get() = com.xenoorigin.xenion.ui.Panel0      // แผงหลัก (กระจก)
    val Card get() = if (light) Color(0x0D000000) else Color(0x0DFFFFFF)   // การ์ดข้างใน
    val Border get() = com.xenoorigin.xenion.ui.Line0      // เส้นขอบ
    val Outline = Color(0xFF000000)  // ขอบมืด (ใช้น้อยมาก)
    val Text get() = com.xenoorigin.xenion.ui.Text0
    val Muted get() = com.xenoorigin.xenion.ui.Muted0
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
    SLATE(Color(0x1FFFFFFF), Color(0x2BFFFFFF), Color(0x2EFFFFFF), Color(0x66000000), Color(0x80FFFFFF)),     // กระจก
    REDSTONE(Color(0xFFD63B4A), Color(0xFFE64A58), Color(0xFFF26B76), Color(0xFF6E1520), Color(0xFFFF8E98)), // อันตราย
    ;

    /** the main button follows the theme or the accent colour the player picked (gliding between them) */
    private val main get() = this == EMERALD
    private val x get() = com.xenoorigin.xenion.ui.Xc
    val base: Color get() = if (main) x.aBase else b0
    val hover: Color get() = if (main) androidx.compose.ui.graphics.lerp(x.aBase, x.aTop, 0.25f) else h0
    val top: Color get() = if (main) x.aTop else t0
    val lip: Color get() = if (main) x.aLip else l0
    val rim: Color get() = if (main) x.aRim else r0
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
    Font(R.font.poppins_medium, FontWeight.Normal),
    Font(R.font.poppins_semibold, FontWeight.Bold),
)

/** สวิตช์เอฟเฟกต์ทั้งแอป (ตั้งจากหน้า Settings + ระบบลดการเคลื่อนไหว) */
object PixelFx {
    var sfx = true
    var particles = true
    var reducedMotion = false
}
