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
 * Aqualis colour sets. Every set uses the same flat, modern look (solid dark panels, lighter cards,
 * thin borders); the set only changes the colours. GRAPHITE (neutral dark grey) is the default.
 */
enum class XTheme(
    val label: String, val scene: Int,
    val bg: Color, val rail: Color, val bar: Color, val idle: Color, val panel: Color, val line: Color,
    val text: Color, val muted: Color, val sel: Color, val link: Color,
    val face: Color, val lip: Color, val ink: Color, val sub: Color, val logo: Color,
    /** สีของแสงฟุ้งด้านหลังกระจก 3 จุด */
    val glow: List<Color>,
    /** cards inside a panel: one step lighter than [panel] */
    val card: Color,
) {
    GRAPHITE("Graphite", R.drawable.scene_muted, Color(0xFF0D0D0F), Color(0xFF141417), Color(0xFF2E8BFF), Color(0xFF9A9AA3),
        Color(0xFF141417), Color(0xFF27272C), Color(0xFFF4F4F5), Color(0xFF9A9AA3), Color(0x262E8BFF), Color(0xFF6CB6FF),
        Color(0xFFF4F4F5), Color(0xFF9A9AA3), Color(0xFF0D0D0F), Color(0xFF27272C), Color(0xFFF4F4F5),
        listOf(Color(0xFF1E5BFF), Color(0xFF22B0FF), Color(0xFF0A2A8A)), Color(0xFF1C1C20)),
    OCEAN("Ocean", R.drawable.scene_muted, Color(0xFF050A17), Color(0x0FFFFFFF), Color(0xFF2E8BFF), Color(0xFF93A6C6),
        Color(0xFF0C1528), Color(0x24FFFFFF), Color(0xFFEAF2FF), Color(0xFF93A6C6), Color(0x1F5AA0FF), Color(0xFF7FD4FF),
        Color(0xFFEAF2FF), Color(0xFF93A6C6), Color(0xFF050A17), Color(0x24FFFFFF), Color(0xFFEAF2FF),
        listOf(Color(0xFF1E5BFF), Color(0xFF22B0FF), Color(0xFF0A2A8A)), Color(0xFF13203A)),
    LAGOON("Lagoon", R.drawable.scene_muted, Color(0xFF04101A), Color(0x0FFFFFFF), Color(0xFF22C3E6), Color(0xFF8FB2C2),
        Color(0xFF0A1C28), Color(0x24FFFFFF), Color(0xFFE6F8FF), Color(0xFF8FB2C2), Color(0x1F3FD0F0), Color(0xFF7FE6FF),
        Color(0xFFE6F8FF), Color(0xFF8FB2C2), Color(0xFF04101A), Color(0x24FFFFFF), Color(0xFFE6F8FF),
        listOf(Color(0xFF0F8FB8), Color(0xFF2FD6E8), Color(0xFF0B3A6E)), Color(0xFF112837)),
    MIDNIGHT("Midnight", R.drawable.scene_muted, Color(0xFF060716), Color(0x0FFFFFFF), Color(0xFF6C7BFF), Color(0xFF9EA3C9),
        Color(0xFF0E1030), Color(0x24FFFFFF), Color(0xFFEEF0FF), Color(0xFF9EA3C9), Color(0x1F7C88FF), Color(0xFFB3BAFF),
        Color(0xFFEEF0FF), Color(0xFF9EA3C9), Color(0xFF060716), Color(0x24FFFFFF), Color(0xFFEEF0FF),
        listOf(Color(0xFF3A3FD9), Color(0xFF2E7BFF), Color(0xFF1A1060)), Color(0xFF171A42)),
    ;

    companion object {
        val DEFAULT = GRAPHITE
        fun of(label: String?) = entries.firstOrNull { it.label == label } ?: DEFAULT
    }
}

/**
 * The colour the player picks for buttons, the selected tab and highlights (Settings > Appearance).
 * AQUALIS follows the theme; the others replace its highlight colours.
 */
enum class Accent(val label: String, val base: Color, val top: Color, val lip: Color, val rim: Color, val link: Color) {
    AQUALIS("Aqualis", Color(0xFF1F5EFF), Color(0xFF2FB4FF), Color(0xFF0A2E8C), Color(0xFF7FD4FF), Color(0xFF7FD4FF)),
    CYAN("Cyan", Color(0xFF0E9BB8), Color(0xFF3BD7EA), Color(0xFF07495A), Color(0xFF8AF0FA), Color(0xFF7FEAF7)),
    VIOLET("Violet", Color(0xFF6A4BFF), Color(0xFF9A86FF), Color(0xFF2A1A80), Color(0xFFC2B6FF), Color(0xFFB7A9FF)),
    GREEN("Green", Color(0xFF1E9E5A), Color(0xFF45D68A), Color(0xFF0A4D2A), Color(0xFF9AF0C2), Color(0xFF86E8B4)),
    AMBER("Amber", Color(0xFFD9861E), Color(0xFFF7B955), Color(0xFF6E3F08), Color(0xFFFFD69A), Color(0xFFFFCB7A)),
    PINK("Pink", Color(0xFFD63A8A), Color(0xFFF77AB8), Color(0xFF6E1442), Color(0xFFFFB0D6), Color(0xFFFF9CCB)),
    RED("Red", Color(0xFFD63B4A), Color(0xFFF26B76), Color(0xFF6E1520), Color(0xFFFF8E98), Color(0xFFFF8E98));

    companion object {
        fun of(label: String?) = entries.firstOrNull { it.label == label } ?: AQUALIS
    }
}

object Xc {
    var theme by mutableStateOf(XTheme.DEFAULT)
    /** null = use the theme's own colours */
    var accent by mutableStateOf<Accent?>(null)
    /** pixels per sp right now (set by the app), for the pixel heading shadow */
    var textPx = 2.75f
    val Ground get() = theme.bg
    val Rail get() = theme.rail
    val RailLine get() = theme.line
    val Card get() = theme.card
    val CardLine get() = theme.line
    val Text get() = theme.text
    val Muted get() = theme.muted
    val Orange get() = accent?.top ?: theme.bar
    val OrangeLip get() = theme.lip
    val Ink get() = theme.ink
    val Green get() = theme.face
    val GreenLip get() = theme.lip
    val Shade = Color(0xFF2B2B33)
    val AsciiInk = Color(0x8C9DB0CC)
    val Accent get() = accent?.link ?: theme.link // สีเน้น: หัวข้อและข้อความสำคัญ
}

val PixelFont = FontFamily(Font(R.font.inter_semibold, FontWeight.Bold))
val MonoFont = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.Medium))
/** Aqualis Pixel: our own pixel heading font (built by tools/make_pixel_font.py); 1 font pixel = 1/8 em */
val DisplayFont = FontFamily(Font(R.font.aqualis_pixel, FontWeight.Normal))
val BodyFont = FontFamily(
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

object Type {
    /**
     * Pixel headings (page titles, greeting, the game name): flat letters with a hard shadow
     * one font pixel down and to the right, in a dark shade of the text colour.
     */
    fun display(size: Int, color: Color = Xc.Text): TextStyle {
        val px = size * Xc.textPx / 8f
        return TextStyle(
            fontFamily = DisplayFont, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = (size * 1.25f).sp,
            letterSpacing = 0.sp, color = color,
            shadow = androidx.compose.ui.graphics.Shadow(androidx.compose.ui.graphics.lerp(color, Color.Black, 0.72f).copy(alpha = 0.9f), androidx.compose.ui.geometry.Offset(px, px), 0f),
        )
    }
    val Title get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = (-0.4).sp, color = Xc.Text)
    val Label get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Xc.Text)
    val Body get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Xc.Text)
    val Mono get() = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Xc.Text)
    val Small get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Xc.Muted)
}
