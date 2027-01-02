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
 * Fenix Client's colour themes. Each one is a whole set: the ground the app stands on, the tint of
 * the glass, the quiet grey for small text and the highlight (see [Accent]). Blue on black is ours;
 * the player picks another in Settings > Appearance, and a colour picked there replaces the highlight.
 */
enum class XTheme(
    val label: String,
    /** the plain ground, dark mode */
    val ground: Color,
    /** what the glass is tinted with, dark mode */
    val panel: Color,
    /** small text, dark mode */
    val muted: Color,
    /** the page behind everything in light mode */
    val paper: Color,
    /** the theme's own highlight colour */
    val accent: Accent,
) {
    FENIX("Fenix", Color(0xFF05060B), Color(0xFF0B0F1C), Color(0xFF94A0AF), Color(0xFFE8EDF4), Accent.AQUALIS),
    OCEAN("Ocean", Color(0xFF04070C), Color(0xFF0A111C), Color(0xFF94A0AF), Color(0xFFE8EDF4), Accent.BLUE),
    LAGOON("Lagoon", Color(0xFF040909), Color(0xFF091616), Color(0xFF90A5A5), Color(0xFFE6F0F0), Accent.CYAN),
    MIDNIGHT("Midnight", Color(0xFF07060D), Color(0xFF110E1E), Color(0xFF9D99AF), Color(0xFFECEAF4), Accent.VIOLET),
    FOREST("Forest", Color(0xFF050805), Color(0xFF0C150D), Color(0xFF97A597), Color(0xFFE9F0E9), Accent.GREEN),
    SUNSET("Sunset", Color(0xFF0A0704), Color(0xFF1A1109), Color(0xFFABA094), Color(0xFFF4EEE6), Accent.AMBER),
    SAKURA("Sakura", Color(0xFF0A0608), Color(0xFF1A0D14), Color(0xFFAB9BA3), Color(0xFFF6EBF0), Accent.PINK),
    STEEL("Steel", Color(0xFF060607), Color(0xFF111214), Color(0xFF9A9DA3), Color(0xFFEDEEF0), Accent.STEEL);

    /** soft lights for the theme's preview */
    val glow: List<Color> get() = listOf(accent.lip, accent.base, accent.top)

    companion object {
        fun of(label: String?) = entries.firstOrNull { it.label == label } ?: FENIX
    }
}

/** The shared ground, in the theme's own tint. Follows [Xc.light]. */
internal val Ground0 get() = if (Xc.light) Xc.sPaper.value else Xc.sGround.value
internal val Panel0 get() = if (Xc.light) Color(0xD9FFFFFF) else Xc.sPanel.value.copy(alpha = 0.84f)
internal val Line0 get() = if (Xc.light) Color(0x1A000000) else Color(0x1AFFFFFF)
internal val Text0 get() = if (Xc.light) Color(0xFF12161F) else Color(0xFFF7F3F4)
internal val Muted0 get() = if (Xc.light) Color(0xFF4F5B6E) else Xc.sMuted.value

/**
 * The colour the player picks for buttons, the selected tab and highlights (Settings > Appearance).
 * AQUALIS is the Fenix blue and, as a pick, means "follow the theme"; the others replace its highlight.
 * [ink] is the text on a filled button; [onPaper] is the highlight as text in light mode.
 */
enum class Accent(
    val label: String, val base: Color, val top: Color, val lip: Color, val rim: Color, val link: Color,
    val ink: Color = Color.White, val onPaper: Color = base,
) {
    AQUALIS("Theme", Color(0xFF1D5FE6), Color(0xFF4AA8FF), Color(0xFF0B2A73), Color(0xFF9CCBFF), Color(0xFF7DB8FF)),
    RED("Red", Color(0xFFDB2F2A), Color(0xFFFF6A5C), Color(0xFF6A1512), Color(0xFFFFA79E), Color(0xFFFF8074), onPaper = Color(0xFFB8231F)),
    AMBER("Amber", Color(0xFFA95F08), Color(0xFFF7B955), Color(0xFF5E3506), Color(0xFFFFD69A), Color(0xFFFFC36B), onPaper = Color(0xFF8F5106)),
    GREEN("Green", Color(0xFF1A8349), Color(0xFF45D68A), Color(0xFF0A4D2A), Color(0xFF9AF0C2), Color(0xFF74E3A7), onPaper = Color(0xFF14693A)),
    CYAN("Cyan", Color(0xFF0B7F98), Color(0xFF3BD7EA), Color(0xFF07495A), Color(0xFF8AF0FA), Color(0xFF6FE3F2), onPaper = Color(0xFF096A7F)),
    BLUE("Blue", Color(0xFF1D5FE6), Color(0xFF4AA8FF), Color(0xFF0B2A73), Color(0xFF9CCBFF), Color(0xFF7DB8FF)),
    VIOLET("Violet", Color(0xFF6A4BE8), Color(0xFF9A86FF), Color(0xFF2A1A80), Color(0xFFC2B6FF), Color(0xFFB7A9FF)),
    PINK("Pink", Color(0xFFC9307E), Color(0xFFF77AB8), Color(0xFF6E1442), Color(0xFFFFB0D6), Color(0xFFFF93C6), onPaper = Color(0xFFAE2269)),
    STEEL("Steel", Color(0xFFDADDE3), Color(0xFFFFFFFF), Color(0xFF5A5E66), Color(0xFFFFFFFF), Color(0xFFE6E8EC), ink = Color(0xFF111214), onPaper = Color(0xFF3B3F47));

    companion object {
        fun of(label: String?) = entries.firstOrNull { it.label == label } ?: AQUALIS
    }
}

/** How the panels are made (Settings > Appearance > Glass). */
enum class GlassKind(val label: String) {
    /** bends what is behind it at the rim, softly blurred */
    LIQUID("Liquid"),
    /** the same bend with almost no blur or tint */
    CLEAR("Clear"),
    /** a heavy blur, no bend */
    FROSTED("Frosted"),
    /** no see-through: the lightest on the phone */
    SOLID("Solid");
    companion object { fun of(label: String?) = entries.firstOrNull { it.label == label } ?: LIQUID }
}

/** How much corners are rounded (Settings > Appearance > Corners). */
enum class CornerKind(val label: String, val times: Float) {
    SHARP("Sharp", 0.25f), SOFT("Soft", 1f), ROUND("Round", 1.7f);
    companion object { fun of(label: String?) = entries.firstOrNull { it.label == label } ?: SOFT }
}

/** How buttons are drawn (Settings > Appearance > Buttons). */
enum class ButtonKind(val label: String) {
    FILLED("Filled"), GLASS("Glass"), OUTLINE("Outline");
    companion object { fun of(label: String?) = entries.firstOrNull { it.label == label } ?: FILLED }
}

/** The app's letters (Settings > Appearance > Font): [head] for names and titles, [body] for the rest. */
enum class FontKind(val label: String, val head: FontFamily, val body: FontFamily) {
    FENIX("Fenix", ChakraFont, KanitFont),
    CLEAN("Clean", PoppinsFont, PoppinsFont),
    WIDE("Wide", SoraFont, SoraFont),
    PIXEL("Pixel", JerseyFont, KanitFont);
    companion object { fun of(label: String?) = entries.firstOrNull { it.label == label } ?: FENIX }
}

/** Where the tabs sit (Settings > Appearance > Tabs). */
enum class NavPlace(val label: String) {
    TOP("Top"), SIDE("Side"), BOTTOM("Bottom");
    companion object { fun of(label: String?) = entries.firstOrNull { it.label == label } ?: TOP }
}

/** A corner radius as the player likes it: use this for every card, chip and picture. */
fun soft(r: androidx.compose.ui.unit.Dp): androidx.compose.foundation.shape.RoundedCornerShape =
    androidx.compose.foundation.shape.RoundedCornerShape(r * Xc.corners.times)

object Xc {
    var theme by mutableStateOf(XTheme.FENIX)
    /** The player's own choice of light or dark (Settings > Appearance > Mode). */
    var day by mutableStateOf(false)
    /** Light glass instead of dark: [day], except out in space, where it is always dark. */
    var light by mutableStateOf(false)
    /** null = use the theme's own colours */
    var accent by mutableStateOf<Accent?>(null)
    var glass by mutableStateOf(GlassKind.LIQUID)
    /** how strongly the glass blurs, and how much of its own colour it has (0..1) */
    var blurDp by mutableStateOf(14)
    var tint by mutableStateOf(0.62f)
    var corners by mutableStateOf(CornerKind.SOFT)
    var buttons by mutableStateOf(ButtonKind.FILLED)
    var font by mutableStateOf(FontKind.FENIX)
    var nav by mutableStateOf(NavPlace.TOP)
    /** pages and the Play panel on the left instead of the right */
    var panelLeft by mutableStateOf(false)
    /** how much of the screen a page takes (0..1) */
    var panelWidth by mutableStateOf(0.58f)
    /** the highlight colours in use: the picked accent, else the theme's */
    val pick: com.xenoorigin.xenion.ui.Accent get() = accent ?: theme.accent

    // The colours as drawn: they glide to a new theme or accent (see [AnimatedPalette]).
    internal var sBase: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.base)
    internal var sTop: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.top)
    internal var sLip: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.lip)
    internal var sRim: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.rim)
    internal var sLink: androidx.compose.runtime.State<Color> = mutableStateOf(com.xenoorigin.xenion.ui.Accent.AQUALIS.link)
    internal var sGround: androidx.compose.runtime.State<Color> = mutableStateOf(XTheme.FENIX.ground)
    internal var sPaper: androidx.compose.runtime.State<Color> = mutableStateOf(XTheme.FENIX.paper)
    internal var sPanel: androidx.compose.runtime.State<Color> = mutableStateOf(XTheme.FENIX.panel)
    internal var sMuted: androidx.compose.runtime.State<Color> = mutableStateOf(XTheme.FENIX.muted)
    /** 1 = light glass, 0 = dark, and between while it changes */
    internal var sLight: androidx.compose.runtime.State<Float> = mutableStateOf(0f)
    val aBase get() = sBase.value
    val aTop get() = sTop.value
    val aLip get() = sLip.value
    val aRim get() = sRim.value
    val aLink get() = if (light) pick.onPaper else sLink.value
    /** text and icons on a button filled with the highlight colour */
    val OnAccent get() = pick.ink

    val Ground get() = Ground0
    val Panel get() = Panel0
    val Card get() = aLink.copy(alpha = 0.12f)
    val CardLine get() = Line0
    val Text get() = Text0
    val Muted get() = Muted0
    /** A faint fill for rows and chips inside a panel. */
    val Fill get() = if (light) Color(0x0D000000) else Color(0x0FFFFFFF)
    /** A faint tint on top of the glass: white in dark mode, a soft grey in light mode. */
    fun faint(alpha: Float): Color = if (light) Color.Black.copy(alpha = alpha * 0.9f) else Color.White.copy(alpha = alpha)
    val Accent get() = aLink // สีเน้น: หัวข้อและข้อความสำคัญ
}

/** Moves the highlight colours smoothly to the current theme and accent (about half a second). */
@androidx.compose.runtime.Composable
fun AnimatedPalette(p: Accent, reduced: Boolean, theme: XTheme = Xc.theme) {
    val spec = androidx.compose.animation.core.tween<Color>(if (reduced) 0 else 520, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    // whoever draws with these colours reads the animation itself, so it redraws as they glide
    Xc.sBase = androidx.compose.animation.animateColorAsState(p.base, spec, label = "base")
    Xc.sTop = androidx.compose.animation.animateColorAsState(p.top, spec, label = "top")
    Xc.sLip = androidx.compose.animation.animateColorAsState(p.lip, spec, label = "lip")
    Xc.sRim = androidx.compose.animation.animateColorAsState(p.rim, spec, label = "rim")
    Xc.sLink = androidx.compose.animation.animateColorAsState(p.link, spec, label = "link")
    Xc.sLight = androidx.compose.animation.core.animateFloatAsState(if (Xc.light) 1f else 0f, androidx.compose.animation.core.tween(if (reduced) 0 else 420), label = "light")
    Xc.sGround = androidx.compose.animation.animateColorAsState(theme.ground, spec, label = "ground")
    Xc.sPaper = androidx.compose.animation.animateColorAsState(theme.paper, spec, label = "paper")
    Xc.sPanel = androidx.compose.animation.animateColorAsState(theme.panel, spec, label = "panel")
    Xc.sMuted = androidx.compose.animation.animateColorAsState(theme.muted, spec, label = "muted")
}

/** Chakra Petch (OFL): squared letters with cut corners, like the Fenix mark; has Thai letters too. */
internal val ChakraFont = FontFamily(
    Font(R.font.chakra_petch_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
    Font(R.font.chakra_petch_bold, FontWeight.Bold),
)
/** Kanit (OFL): easy to read small, has Thai letters too. */
internal val KanitFont = FontFamily(
    Font(R.font.kanit_regular, FontWeight.Normal),
    Font(R.font.kanit_medium, FontWeight.Medium),
    Font(R.font.kanit_semibold, FontWeight.SemiBold),
)
internal val SoraFont = FontFamily(Font(R.font.sora_regular, FontWeight.Normal), Font(R.font.sora_semibold, FontWeight.SemiBold))
/** Jersey 20 (OFL): blocky letters that stay easy to read small. */
internal val JerseyFont = FontFamily(Font(R.font.jersey_20, FontWeight.Normal), Font(R.font.jersey_20, FontWeight.SemiBold), Font(R.font.jersey_20, FontWeight.Bold))
/** Poppins (OFL), the same face as the game's glass screens. */
internal val PoppinsFont = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
)
val HeadFont get() = Xc.font.head
val BodyFont get() = Xc.font.body
val PlayFont get() = HeadFont
val MonoFont = FontFamily(Font(R.font.jetbrains_mono_medium, FontWeight.Medium))

object Type {
    val Title get() = TextStyle(fontFamily = HeadFont, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = 0.sp, color = Xc.Text)
    val Label get() = TextStyle(fontFamily = HeadFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Xc.Text)
    val Body get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 13.sp, color = Xc.Text)
    val Mono get() = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Xc.Text)
    val Small get() = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 12.sp, color = Xc.Muted)
}
