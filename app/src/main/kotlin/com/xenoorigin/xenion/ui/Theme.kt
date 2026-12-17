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
 * Aqualis themes. Every theme sits on the same black ground with dark grey panels; what changes is
 * the colour of buttons, the picked tab and highlights (see [Accent]). A colour picked in
 * Settings > Appearance replaces the theme's own.
 */
enum class XTheme(
    val label: String, val scene: Int,
    val bg: Color, val rail: Color, val bar: Color, val idle: Color, val panel: Color, val line: Color,
    val text: Color, val muted: Color, val sel: Color, val link: Color,
    val face: Color, val lip: Color, val ink: Color, val sub: Color, val logo: Color,
    /** soft lights used by the intro and the theme preview */
    val glow: List<Color>,
    /** the theme's own highlight colour */
    val accent: Accent,
    /** the picture behind everything (0 = plain black) */
    val wall: Int = 0,
) {
    OCEAN("Ocean", R.drawable.scene_muted, Ground0, Color(0x0AFFFFFF), Color(0xFF2FB4FF), Muted0, Panel0, Line0, Text0, Muted0,
        Color(0x1F2E8BFF), Color(0xFF7FD4FF), Text0, Color(0xFF0A2E8C), Ground0, Line0, Text0,
        listOf(Color(0xFF1E5BFF), Color(0xFF22B0FF), Color(0xFF0A2A8A)), Accent.AQUALIS),
    LAGOON("Lagoon", R.drawable.scene_muted, Ground0, Color(0x0AFFFFFF), Color(0xFF3BD7EA), Muted0, Panel0, Line0, Text0, Muted0,
        Color(0x1F3FD0F0), Color(0xFF7FEAF7), Text0, Color(0xFF07495A), Ground0, Line0, Text0,
        listOf(Color(0xFF0F8FB8), Color(0xFF2FD6E8), Color(0xFF0B3A6E)), Accent.CYAN),
    MIDNIGHT("Midnight", R.drawable.scene_muted, Ground0, Color(0x0AFFFFFF), Color(0xFF9A86FF), Muted0, Panel0, Line0, Text0, Muted0,
        Color(0x1F7C88FF), Color(0xFFB7A9FF), Text0, Color(0xFF2A1A80), Ground0, Line0, Text0,
        listOf(Color(0xFF3A3FD9), Color(0xFF6A4BFF), Color(0xFF1A1060)), Accent.VIOLET),
    AQUA("Aqua", R.drawable.scene_muted, Ground0, Color(0x0AFFFFFF), Color(0xFF2FB4FF), Muted0, Panel0, Line0, Text0, Muted0,
        Color(0x1F2E8BFF), Color(0xFF7FD4FF), Text0, Color(0xFF0A2E8C), Ground0, Line0, Text0,
        listOf(Color(0xFF0A2A8A), Color(0xFF1E5BFF), Color(0xFF22B0FF)), Accent.AQUALIS, R.drawable.wall_aqua),
    CRIMSON("Crimson", R.drawable.scene_muted, Ground0, Color(0x0AFFFFFF), Color(0xFFF26B76), Muted0, Panel0, Line0, Text0, Muted0,
        Color(0x1FF26B76), Color(0xFFFF8E98), Text0, Color(0xFF6E1520), Ground0, Line0, Text0,
        listOf(Color(0xFF5A0008), Color(0xFFB0000E), Color(0xFFE0101C)), Accent.RED, R.drawable.wall_crimson),
}

/** The shared ground: black, dark grey panels, a quiet edge, near-white text and grey hints. */
internal val Ground0 = Color(0xFF050506)
internal val Panel0 = Color(0xFF111215)
internal val Line0 = Color(0x1AFFFFFF)
internal val Text0 = Color(0xFFF2F4F7)
internal val Muted0 = Color(0xFF8F96A1)

/**
 * The colour the player picks for buttons, the selected tab and highlights (Settings > Appearance).
 * AQUALIS follows the theme; the others replace its highlight colours.
 */
enum class Accent(val label: String, val base: Color, val top: Color, val lip: Color, val rim: Color, val link: Color) {
    AQUALIS("Aqualis", Color(0xFF1D68FF), Color(0xFF2FB4FF), Color(0xFF0A2E8C), Color(0xFF7FD4FF), Color(0xFF7FD4FF)),
    CYAN("Cyan", Color(0xFF0E9BB8), Color(0xFF3BD7EA), Color(0xFF07495A), Color(0xFF8AF0FA), Color(0xFF7FEAF7)),
    VIOLET("Violet", Color(0xFF6A4BFF), Color(0xFF9A86FF), Color(0xFF2A1A80), Color(0xFFC2B6FF), Color(0xFFB7A9FF)),
    GREEN("Green", Color(0xFF1E9E5A), Color(0xFF45D68A), Color(0xFF0A4D2A), Color(0xFF9AF0C2), Color(0xFF86E8B4)),
    AMBER("Amber", Color(0xFFD9861E), Color(0xFFF7B955), Color(0xFF6E3F08), Color(0xFFFFD69A), Color(0xFFFFCB7A)),
    PINK("Pink", Color(0xFFD63A8A), Color(0xFFF77AB8), Color(0xFF6E1442), Color(0xFFFFB0D6), Color(0xFFFF9CCB)),
    RED("Red", Color(0xFFE03B47), Color(0xFFF26B76), Color(0xFF6E1520), Color(0xFFFF8E98), Color(0xFFFF8E98));

    companion object {
        fun of(label: String?) = entries.firstOrNull { it.label == label } ?: AQUALIS
    }
}

object Xc {
    var theme by mutableStateOf(XTheme.OCEAN)
    /** null = use the theme's own colours */
    var accent by mutableStateOf<Accent?>(null)
    var blurDp by mutableStateOf(22)
    /** the highlight colours in use: the picked accent, else the theme's */
    val pick: com.xenoorigin.xenion.ui.Accent get() = accent ?: theme.accent

    // The highlight colours as drawn: they glide to a new theme or accent (see [AnimatedPalette]).
    internal var sBase: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.base)
    internal var sTop: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.top)
    internal var sLip: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.lip)
    internal var sRim: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.rim)
    internal var sLink: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.link)
    val aBase get() = sBase.value
    val aTop get() = sTop.value
    val aLip get() = sLip.value
    val aRim get() = sRim.value
    val aLink get() = sLink.value

    val Ground get() = theme.bg
    val Panel get() = theme.panel
    val Rail get() = theme.rail
    val RailLine get() = theme.line
    val Card get() = aLink.copy(alpha = 0.12f)
    val CardLine get() = theme.line
    val Text get() = theme.text
    val Muted get() = theme.muted
    val Orange get() = aTop
    val OrangeLip get() = aLip
    val Ink get() = theme.ink
    val Green get() = theme.face
    val GreenLip get() = aLip
    val Shade = Color(0xFF2B2B33)
    val AsciiInk = Color(0x8C9DB0CC)
    val Accent get() = aLink // สีเน้น: หัวข้อและข้อความสำคัญ
}

/** Moves the highlight colours smoothly to the current theme and accent (about half a second). */
@androidx.compose.runtime.Composable
fun AnimatedPalette(p: Accent, reduced: Boolean) {
    val spec = androidx.compose.animation.core.tween<Color>(if (reduced) 0 else 520, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    // whoever draws with these colours reads the animation itself, so it redraws as they glide
    Xc.sBase = androidx.compose.animation.animateColorAsState(p.base, spec, label = "base")
    Xc.sTop = androidx.compose.animation.animateColorAsState(p.top, spec, label = "top")
    Xc.sLip = androidx.compose.animation.animateColorAsState(p.lip, spec, label = "lip")
    Xc.sRim = androidx.compose.animation.animateColorAsState(p.rim, spec, label = "rim")
    Xc.sLink = androidx.compose.animation.animateColorAsState(p.link, spec, label = "link")
}

val PixelFont = FontFamily(Font(R.font.inter_semibold, FontWeight.Bold))
val PlayFont = FontFamily(Font(R.font.russo_one))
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
