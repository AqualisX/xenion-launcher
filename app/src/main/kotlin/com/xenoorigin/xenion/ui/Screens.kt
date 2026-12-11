package com.xenoorigin.xenion.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.positionInRoot
import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.core.XenionCore
import com.xenoorigin.xenion.ui.ascii.AsciiBackground
import com.xenoorigin.xenion.ui.skin.MotionPolicy
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.border
import com.xenoorigin.xenion.ui.pixel.Surf
import kotlinx.coroutines.delay

private val Ease = tween<Float>(320, easing = FastOutSlowInEasing)

@Composable
fun XenionApp(vm: LauncherViewModel) {
    val context = LocalContext.current
    val systemReduced = remember {
        MotionPolicy.reduced(
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
        )
    }
    vm.settingsRev.let { }
    val reduced = systemReduced || vm.settings.bool(Setting.ReduceMotion)
    Xc.theme = XTheme.of(vm.settings.choice(Setting.AppTheme))
    Xc.accent = Accent.of(vm.settings.choice(Setting.AccentColor)).takeIf { it != Accent.AQUALIS }
    com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion = reduced
    com.xenoorigin.xenion.ui.pixel.PixelFx.sfx = vm.settings.bool(Setting.ButtonSounds)
    com.xenoorigin.xenion.ui.pixel.PixelFx.particles = vm.settings.bool(Setting.ButtonParticles)
    val particles = remember { com.xenoorigin.xenion.ui.pixel.ParticleField() }
    val haze = remember { HazeState() }
    var introDone by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // ขนาด UI ตามจอ: ปรับ density ของทั้งแอป (จอเตี้ยย่อลง แท็บเล็ตขยายขึ้น)
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scale = Setting.uiScale(vm.settings.choice(Setting.UiSize), cfg.screenHeightDp)
    Xc.textPx = baseDensity.density * scale * baseDensity.fontScale
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density * scale, baseDensity.fontScale),
        com.xenoorigin.xenion.ui.pixel.LocalParticles provides particles,
    ) {
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        // flat background in the theme colour (+ the ASCII world if it is on)
        Box(Modifier.fillMaxSize()) {
            if (vm.tab != Tab.HOME && vm.settings.bool(Setting.AsciiBackground)) AsciiBackground(Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f }, reduced)
        }
        SideRail(vm, Modifier.fillMaxHeight().width(RailW))
        AnimatedContent(
            modifier = Modifier.fillMaxSize().padding(start = RailW),
            targetState = vm.tab,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 14 })
                    .togetherWith(fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 20 })
            },
            label = "tab",
        ) { tab ->
            when (tab) {
                Tab.HOME -> HomeScreen(vm, haze, showSkin = introDone && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION, still = reduced)
                Tab.PROFILES -> Page("Versions", "The Minecraft version Aqualis plays") { VersionsPage(vm) }
                Tab.SKINS -> Page("Accounts", "Your accounts, name and cape") { AccountsPage(vm) }
                Tab.MODS -> Page("Mods", "Client mods, Modrinth mods, packs and shaders") { ModsPage(vm) }
                Tab.STATS -> Page("Stats", "How much and how often you play. It stays on this phone.") { StatsPage(vm) }
                Tab.SETTINGS -> Page("Settings", "Look, game, graphics, touch and Java") { SettingsPage(vm) }
            }
        }
        LaunchOverlay(vm, haze)
        NoticeBar(vm, haze)
        if (introDone && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION) UpdateCard(vm, haze)
        if (introDone && vm.settings.int(Setting.AcceptedTerms) < Legal.TERMS_VERSION)
            Onboarding(vm, haze, reduced) { vm.settings.set(Setting.AcceptedTerms, Legal.TERMS_VERSION) }
        if (!introDone) CinematicIntro(reduced) { introDone = true }
        com.xenoorigin.xenion.ui.pixel.ParticleOverlay(particles, Modifier.fillMaxSize(), baseDensity.density * scale)
    }
    }
}

/** width of the menu down the left side */
internal val RailW = 68.dp

private data class TabItem(val tab: Tab, val label: String, val glyph: Glyph)
private val MAIN_TABS = listOf(
    TabItem(Tab.HOME, "Home", Glyph.HOME), TabItem(Tab.PROFILES, "Versions", Glyph.PROFILES), TabItem(Tab.MODS, "Mods", Glyph.MODS),
    TabItem(Tab.SKINS, "Accounts", Glyph.ACCOUNTS), TabItem(Tab.STATS, "Stats", Glyph.STATS),
)
private val SETTINGS_TAB = TabItem(Tab.SETTINGS, "Settings", Glyph.SETTINGS)

/**
 * The menu down the left side: the logo, the pages as icons (the picked one sits on a card with an
 * accent bar that slides between them), Settings at the bottom and a Play button under it.
 * Items shrink a little on short screens so everything always fits.
 */
@Composable
private fun SideRail(vm: LauncherViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier.background(Surf.Panel).drawBehind {
        drawRect(Surf.Border, androidx.compose.ui.geometry.Offset(size.width - 1.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(1.dp.toPx(), size.height))
    }) {
        // logo 40 + 7 items + 8 gaps (the spacer counts too) + padding; items 34..50dp tall
        val item = ((maxHeight - 40.dp - 20.dp - 6.dp * 8) / 7).coerceIn(34.dp, 50.dp)
        val centres = remember { mutableStateMapOf<Tab, Float>() }
        val y by androidx.compose.animation.core.animateFloatAsState(centres[vm.tab] ?: -1000f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 420f), label = "rail")
        val density = androidx.compose.ui.platform.LocalDensity.current
        Column(
            Modifier.fillMaxSize().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) { XenionMark(28.dp) }
            MAIN_TABS.forEach { RailItem(vm, it, item, centres) }
            Spacer(Modifier.weight(1f))
            RailItem(vm, SETTINGS_TAB, item, centres, dot = vm.update != null)
            RailPlay(vm, item)
        }
        // the accent bar on the left edge, sliding to the picked page
        if (centres[vm.tab] != null) Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(0, (y - with(density) { 11.dp.toPx() }).toInt()) }
                .width(3.dp).height(22.dp).clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)).background(Xc.Accent),
        )
    }
}

@Composable
private fun RailItem(vm: LauncherViewModel, t: TabItem, size: androidx.compose.ui.unit.Dp, centres: MutableMap<Tab, Float>, dot: Boolean = false) {
    val on = vm.tab == t.tab
    val tint by androidx.compose.animation.animateColorAsState(if (on) Xc.Accent else Xc.Muted, tween(180), label = "tint")
    val bg by androidx.compose.animation.animateColorAsState(if (on) Surf.Card else Color.Transparent, tween(180), label = "bg")
    Box(
        Modifier.size(size)
            .onGloballyPositioned { c -> centres[t.tab] = c.positionInRoot().y + c.size.height / 2f }
            .clip(RoundedCornerShape(12.dp)).background(bg)
            .then(if (on) Modifier.border(1.dp, Surf.Border, RoundedCornerShape(12.dp)) else Modifier)
            .pressable(role = androidx.compose.ui.semantics.Role.Tab) { vm.tab = t.tab }
            .semantics { contentDescription = t.label + (if (dot) ", update ready" else "") + if (on) ", selected" else "" },
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(t.glyph, tint, Modifier.size(22.dp))
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Xc.Accent))
    }
}

/** Play from any page: plays the picked version, or takes you Home to install it first. */
@Composable
private fun RailPlay(vm: LauncherViewModel, size: androidx.compose.ui.unit.Dp) {
    val v = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD
    val ready = HomeRules.playEnabled(vm.selected.state)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(if (ready) v.base else Surf.Card)
            .border(1.5.dp, if (ready) androidx.compose.ui.graphics.lerp(v.top, Color.White, 0.15f) else Surf.Border, RoundedCornerShape(12.dp))
            .pressable(enabled = !vm.launching) { if (ready) vm.play() else vm.tab = Tab.HOME }
            .semantics { contentDescription = if (ready) "Play" else "Go Home to install" },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(if (ready) Glyph.PLAY else Glyph.DOWNLOAD, if (ready) Color.White else Xc.Muted, Modifier.size(20.dp)) }
}

/** Your account: a round initial and the name; tap to manage accounts. */
@Composable
internal fun AccountButton(vm: LauncherViewModel, showName: Boolean) {
    val acc = vm.accounts.activeAccount
    val name = acc?.name ?: "Add account"
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(Surf.Card).border(1.dp, Surf.Border, RoundedCornerShape(12.dp))
            .pressable { vm.tab = Tab.SKINS }
            .semantics { contentDescription = "Account: $name" }.padding(start = 6.dp, end = if (showName) 14.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        val v = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(v.base),
            contentAlignment = Alignment.Center,
        ) { BasicText(name.take(1).uppercase(), style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)) }
        if (showName) BasicText(name, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp))
    }
}

/** A page: a pixel heading and a short line under it, then the page itself straight on the background. */
@Composable
private fun Page(title: String, subtitle: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 18.dp, top = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BasicText(title.uppercase(), Modifier.semantics { heading() }, style = Type.display(24))
            BasicText(subtitle, style = Type.Small.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        content()
    }
}

@Composable
private fun NoticeBar(vm: LauncherViewModel, haze: HazeState) {
    val msg = vm.notice
    var last by remember { mutableStateOf("") }
    if (msg != null) last = msg
    LaunchedEffect(msg) { if (msg != null) { delay(4000); if (vm.notice == msg) vm.notice = null } }
    Box(Modifier.fillMaxSize().padding(bottom = 18.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = msg != null,
            enter = fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.94f),
            exit = fadeOut(tween(180)),
        ) {
            Box(Modifier.glass(haze, 10.dp).pressable { vm.notice = null }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                BasicText(last, style = Type.Body)
            }
        }
    }
}


/** แสงสีสามดวงลอยช้าๆ ด้านหลังกระจก (ลดการเคลื่อนไหว = อยู่นิ่ง) */
@Composable
fun GlowField(colors: List<Color>, still: Boolean, modifier: Modifier = Modifier) {
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "glow")
    val anim by inf.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(26000, easing = androidx.compose.animation.core.LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "t")
    val t = if (still) 0f else anim
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width; val h = size.height; val m = maxOf(w, h)
        fun blob(c: Color, x: Float, y: Float, r: Float, a: Float) =
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), androidx.compose.ui.geometry.Offset(x, y), r), r, androidx.compose.ui.geometry.Offset(x, y))
        blob(colors[0], w * (0.12f + 0.10f * t), h * (0.05f + 0.12f * t), m * 0.55f, 0.55f)
        blob(colors[1], w * (0.92f - 0.12f * t), h * (0.45f + 0.10f * t), m * 0.42f, 0.38f)
        blob(colors[2], w * (0.45f + 0.08f * t), h * (1.05f - 0.06f * t), m * 0.6f, 0.6f)
    }
}
