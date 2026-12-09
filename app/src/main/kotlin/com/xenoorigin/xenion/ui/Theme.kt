package com.xenoorigin.xenion.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** ธีมของ Aqualis: เลือกสีหลักได้ 3 แบบ (พื้นน้ำเงินเข้มเหมือนกันหมด) */
enum class XTheme(
    val label: String, val scene: Int,
    val bg: Color, val rail: Color, val bar: Color, val idle: Color, val panel: Color, val line: Color,
    val text: Color, val muted: Color, val sel: Color, val link: Color,
    val face: Color, val lip: Color, val ink: Color, val sub: Color, val logo: Color,
    /** สีของแสงฟุ้งด้านหลังกระจก 3 จุด */
    val glow: List<Color>,
) {
    OCEAN("Ocean", R.drawable.scene_muted, Color(0xFF050A17), Color(0x0FFFFFFF), Color(0xFF2E8BFF), Color(0xFF93A6C6),
        Color(0xFF0C1528), Color(0x24FFFFFF), Color(0xFFEAF2FF), Color(0xFF93A6C6), Color(0x1F5AA0FF), Color(0xFF7FD4FF),
        Color(0xFFEAF2FF), Color(0xFF93A6C6), Color(0xFF050A17), Color(0x24FFFFFF), Color(0xFFEAF2FF),
        listOf(Color(0xFF1E5BFF), Color(0xFF22B0FF), Color(0xFF0A2A8A))),
    LAGOON("Lagoon", R.drawable.scene_muted, Color(0xFF04101A), Color(0x0FFFFFFF), Color(0xFF22C3E6), Color(0xFF8FB2C2),
        Color(0xFF0A1C28), Color(0x24FFFFFF), Color(0xFFE6F8FF), Color(0xFF8FB2C2), Color(0x1F3FD0F0), Color(0xFF7FE6FF),
        Color(0xFFE6F8FF), Color(0xFF8FB2C2), Color(0xFF04101A), Color(0x24FFFFFF), Color(0xFFE6F8FF),
        listOf(Color(0xFF0F8FB8), Color(0xFF2FD6E8), Color(0xFF0B3A6E))),
    MIDNIGHT("Midnight", R.drawable.scene_muted, Color(0xFF060716), Color(0x0FFFFFFF), Color(0xFF6C7BFF), Color(0xFF9EA3C9),
        Color(0xFF0E1030), Color(0x24FFFFFF), Color(0xFFEEF0FF), Color(0xFF9EA3C9), Color(0x1F7C88FF), Color(0xFFB3BAFF),
        Color(0xFFEEF0FF), Color(0xFF9EA3C9), Color(0xFF060716), Color(0x24FFFFFF), Color(0xFFEEF0FF),
        listOf(Color(0xFF3A3FD9), Color(0xFF2E7BFF), Color(0xFF1A1060))),
}

object Xc {
    var theme by mutableStateOf(XTheme.OCEAN)
    var blurDp by mutableStateOf(22)
    val Ground get() = theme.bg
    val Rail get() = theme.rail
    val RailLine get() = theme.line
    val Card get() = theme.sel
    val CardLine get() = theme.line
    val Text get() = theme.text
    val Muted get() = theme.muted
    val Orange get() = theme.bar
    val OrangeLip get() = theme.lip
    val Ink get() = theme.ink
    val Green get() = theme.face
    val GreenLip get() = theme.lip
    val Shade = Color(0xFF2B2B33)
    val AsciiInk = Color(0x8C9DB0CC)
    val Accent get() = theme.link // สีเน้น: หัวข้อและข้อความสำคัญ
}

val PixelFont = FontFamily(Font(R.font.inter_semibold, FontWeight.Bold))
val MonoFont = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.Medium))
val BodyFont = FontFamily(
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

object Type {
    val Title get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = (-0.4).sp, color = Xc.Text)
    val Label get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Xc.Text)
    val Body get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Xc.Text)
    val Mono get() = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Xc.Text)
    val Small get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Xc.Muted)
}
