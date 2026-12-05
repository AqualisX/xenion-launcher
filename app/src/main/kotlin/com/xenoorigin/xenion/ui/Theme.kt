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

/** ชุดสีของแอป 3 แบบ (เรียบ/คลีน) เลือกได้ในหน้า Settings */
enum class XTheme(
    val label: String, val scene: Int,
    val bg: Color, val rail: Color, val bar: Color, val idle: Color, val panel: Color, val line: Color,
    val text: Color, val muted: Color, val sel: Color, val link: Color,
    val face: Color, val lip: Color, val ink: Color, val sub: Color, val logo: Color,
) {
    PLAIN("Plain", R.drawable.scene_muted, Color(0xFF131517), Color(0xFF1C1F23), Color(0xFF63C754), Color(0xFF9AA0A6),
        Color(0xFF1C1F23), Color(0xFF2E343B), Color(0xFFF2F4F3), Color(0xFF9AA0A6), Color(0xFF23272C), Color(0xFF63C754),
        Color(0xFFF2F4F3), Color(0xFF9AA0A6), Color(0xFF131517), Color(0xFF2E343B), Color(0xFFF2F4F3)),
    MONO("Mono", R.drawable.scene_mono, Color(0xFF0B0B0D), Color(0x990A0A0C), Color.White, Color(0xFF7A7C82),
        Color(0xE60E0E10), Color(0xFF26272B), Color(0xFFF2F2F2), Color(0xFF8A8C92), Color(0xFF1C1D21), Color.White,
        Color(0xFFF2F2F2), Color(0xFFA8AAB0), Color(0xFF111214), Color(0xFF4A4C52), Color(0xFFF2F2F2)),
    MUTED("Muted", R.drawable.scene_muted, Color(0xFF121316), Color(0x99121316), Color(0xFFA9B8D0), Color(0xFF6F7480),
        Color(0xE6141518), Color(0xFF2A2D33), Color(0xFFECEDEF), Color(0xFF8B909B), Color(0xFF23262C), Color(0xFFA9B8D0),
        Color(0xFFECEDEF), Color(0xFFA4A9B4), Color(0xFF16181C), Color(0xFF4B505B), Color(0xFFECEDEF)),
    LIGHT("Light", R.drawable.scene_light, Color(0xFFF6F6F3), Color(0xD1F6F6F3), Color(0xFF16181D), Color(0xFF8A8D94),
        Color(0xF2F6F6F3), Color(0xFFDFDFD9), Color(0xFF16181D), Color(0xFF6B6E76), Color(0xFFE9E9E4), Color(0xFF16181D),
        Color(0xFF16181D), Color.Black, Color(0xFFF6F6F3), Color(0xFFB9BBC1), Color(0xFFF6F6F3)),
}

object Xc {
    var theme by mutableStateOf(XTheme.PLAIN)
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
    val Accent = Color(0xFF63C754) // Emerald top: หัวข้อ ~/ และข้อความสำคัญ
}

val PixelFont = FontFamily(Font(R.font.pixelify_sans_bold, FontWeight.Bold))
val MonoFont = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.Medium))
val BodyFont = FontFamily(
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

object Type {
    val Title get() = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Xc.Text)
    val Label get() = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.6.sp, color = Xc.Text)
    val Body get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Xc.Text)
    val Mono get() = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Xc.Text)
    val Small get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Xc.Muted)
}
