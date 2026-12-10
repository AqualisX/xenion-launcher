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

/**
 * Aqualis colours: near-black and white with one quiet blue accent. The three choices only change
 * the accent; the greys stay the same so every screen reads the same way.
 */
enum class XTheme(
    val label: String, val scene: Int,
    val bg: Color, val rail: Color, val bar: Color, val idle: Color, val panel: Color, val line: Color,
    val text: Color, val muted: Color, val sel: Color, val link: Color,
    val face: Color, val lip: Color, val ink: Color, val sub: Color, val logo: Color,
    /** Kept for old callers; the background no longer has coloured glows. */
    val glow: List<Color>,
) {
    GRAPHITE("Graphite", R.drawable.scene_muted, Color(0xFF0B0B0D), Color(0x0AFFFFFF), Color(0xFF4C9BFF), Color(0xFF8E9199),
        Color(0xFF141417), Color(0x1AFFFFFF), Color(0xFFF2F3F5), Color(0xFF8E9199), Color(0x14FFFFFF), Color(0xFF6CB0FF),
        Color(0xFFF2F3F5), Color(0xFF8E9199), Color(0xFF0B0B0D), Color(0x1AFFFFFF), Color(0xFFF2F3F5),
        listOf(Color.Transparent, Color.Transparent, Color.Transparent)),
    ICE("Ice", R.drawable.scene_muted, Color(0xFF0B0B0D), Color(0x0AFFFFFF), Color(0xFF59C2E8), Color(0xFF8E9199),
        Color(0xFF141417), Color(0x1AFFFFFF), Color(0xFFF2F3F5), Color(0xFF8E9199), Color(0x14FFFFFF), Color(0xFF8AD6F0),
        Color(0xFFF2F3F5), Color(0xFF8E9199), Color(0xFF0B0B0D), Color(0x1AFFFFFF), Color(0xFFF2F3F5),
        listOf(Color.Transparent, Color.Transparent, Color.Transparent)),
    MONO("Mono", R.drawable.scene_muted, Color(0xFF0B0B0D), Color(0x0AFFFFFF), Color(0xFFD9DCE2), Color(0xFF8E9199),
        Color(0xFF141417), Color(0x1AFFFFFF), Color(0xFFF2F3F5), Color(0xFF8E9199), Color(0x14FFFFFF), Color(0xFFB9C7DA),
        Color(0xFFF2F3F5), Color(0xFF8E9199), Color(0xFF0B0B0D), Color(0x1AFFFFFF), Color(0xFFF2F3F5),
        listOf(Color.Transparent, Color.Transparent, Color.Transparent)),
}

object Xc {
    var theme by mutableStateOf(XTheme.GRAPHITE)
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
    val Shade = Color(0xFF2A2A2E)
    val AsciiInk = Color(0x66A0A4AC)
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
