package com.xenoorigin.xenion.ui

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
import dev.chrisbanes.haze.haze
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
    Xc.blurDp = vm.settings.int(Setting.BlurStrength)
    Xc.theme = XTheme.entries.firstOrNull { it.label == vm.settings.choice(Setting.AppTheme) } ?: XTheme.OCEAN
    Xc.accent = ServerModes.accent(vm.serverMode, Accent.of(vm.settings.choice(Setting.AccentColor)).takeIf { it != Accent.AQUALIS })
    com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion = reduced
    com.xenoorigin.xenion.ui.pixel.PixelFx.sfx = vm.settings.bool(Setting.ButtonSounds)
    com.xenoorigin.xenion.ui.pixel.PixelFx.particles = vm.settings.bool(Setting.ButtonParticles)
    val particles = remember { com.xenoorigin.xenion.ui.pixel.ParticleField() }
    val haze = remember { HazeState() }
    val glassClock = rememberGlassClock(still = reduced)
    var introDone by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // ขนาด UI ตามจอ: ปรับ density ของทั้งแอป (จอเตี้ยย่อลง แท็บเล็ตขยายขึ้น)
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scale = Setting.uiScale(vm.settings.choice(Setting.UiSize), cfg.screenHeightDp)
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density * scale, baseDensity.fontScale),
        com.xenoorigin.xenion.ui.pixel.LocalParticles provides particles,
        LocalGlassTime provides glassClock,
    ) {
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        // behind the glass: the player card picture, blurred, dark and drifting slowly (+ the ASCII world if it is on)
        Box(Modifier.fillMaxSize().haze(haze)) {
            MovingBackdrop(vm.bannerRev, still = reduced, modifier = Modifier.fillMaxSize())
            if (vm.tab != Tab.HOME && vm.settings.bool(Setting.AsciiBackground)) AsciiBackground(Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f }, reduced)
        }
        AnimatedContent(
            modifier = Modifier.fillMaxSize().padding(top = BarH + 14.dp),
            targetState = vm.tab,
            transitionSpec = {
                // slide the way the tabs go (right = further along), with a soft spring and a small zoom
                if (reduced) fadeIn(tween(180)).togetherWith(fadeOut(tween(120)))
                else {
                    val dir = if (TABS.indexOfFirst { it.tab == targetState } >= TABS.indexOfFirst { it.tab == initialState }) 1 else -1
                    val glide = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.86f, stiffness = 340f)
                    (fadeIn(tween(220, delayMillis = 40)) + slideInHorizontally(glide) { dir * it / 9 } +
                        scaleIn(androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 340f), initialScale = 0.975f))
                        .togetherWith(fadeOut(tween(150)) + androidx.compose.animation.slideOutHorizontally(glide) { -dir * it / 14 } +
                            androidx.compose.animation.scaleOut(tween(180), targetScale = 0.985f))
                }
            },
            label = "tab",
        ) { tab ->
            when (tab) {
                // Home's 3D player draws above every layer, so it steps out while the launch panel or the update card is up
                Tab.HOME -> HomeScreen(
                    vm, haze, still = reduced,
                    showSkin = introDone && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION && !vm.launching && !(vm.updatePrompt && vm.update != null),
                )
                Tab.PROFILES -> Page(haze, "versions") { VersionsPage(vm) }
                Tab.COSMETICS -> Page(haze, "cosmetics") { CosmeticsPage(vm) }
                Tab.SKINS -> Page(haze, "accounts") { AccountsPage(vm) }
                Tab.MODS -> Page(haze, "mods") { ModsPage(vm) }
                Tab.STATS -> Page(haze, "stats") { StatsPage(vm) }
                Tab.SETTINGS -> Page(haze, "settings") { SettingsPage(vm) }
            }
        }
        TopBar(vm, haze)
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

internal val BarH = 46.dp

private data class TabItem(val tab: Tab, val label: String)
private val TABS = listOf(
    TabItem(Tab.HOME, "Home"), TabItem(Tab.PROFILES, "Versions"), TabItem(Tab.MODS, "Mods"), TabItem(Tab.COSMETICS, "Cosmetics"),
    TabItem(Tab.SKINS, "Accounts"), TabItem(Tab.STATS, "Stats"), TabItem(Tab.SETTINGS, "Settings"),
)

/**
 * Tabs along the top: the logo on the left, the pages in the middle and your account on the right.
 * The picked tab sits on a soft accent pill that slides from tab to tab.
 */
@Composable
private fun TopBar(vm: LauncherViewModel, haze: HazeState) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp)) {
        val roomy = maxWidth > 720.dp
        Row(
            Modifier.fillMaxWidth().height(BarH).glass(haze, 10.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XenionMark(24.dp)
                if (roomy) BasicText("Aqualis", style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = (-0.2).sp))
            }
            TabStrip(vm)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) { AccountButton(vm, showName = roomy) }
        }
    }
}

@Composable
private fun TabStrip(vm: LauncherViewModel) {
    val widths = remember { mutableStateMapOf<Tab, Pair<Float, Float>>() }
    val sel = widths[vm.tab]
    val x by androidx.compose.animation.core.animateFloatAsState(sel?.first ?: 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f), label = "x")
    val w by androidx.compose.animation.core.animateFloatAsState(sel?.second ?: 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f), label = "w")
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.height(34.dp)) {
        if (sel != null) Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(x.toInt(), 0) }.width(with(density) { w.toDp() }).fillMaxHeight()
                .clip(RoundedCornerShape(10.dp)).background(Xc.Accent.copy(alpha = 0.18f)),
        )
        Row(Modifier.fillMaxHeight()) {
            TABS.forEach { t ->
                val on = vm.tab == t.tab
                val color by androidx.compose.animation.animateColorAsState(if (on) Xc.Text else Xc.Muted, tween(180), label = "c")
                Box(
                    Modifier.fillMaxHeight()
                        .onGloballyPositioned { c -> widths[t.tab] = c.positionInParent().x to c.size.width.toFloat() }
                        .clip(RoundedCornerShape(10.dp))
                        .pressable(role = androidx.compose.ui.semantics.Role.Tab) { vm.tab = t.tab }
                        .semantics { contentDescription = t.label + (if (t.tab == Tab.SETTINGS && vm.update != null) ", update ready" else "") + if (on) ", selected" else "" }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(t.label, style = Type.Body.copy(fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = color), maxLines = 1, softWrap = false)
                    if (t.tab == Tab.SETTINGS && vm.update != null) Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 7.dp).offset(x = 8.dp).size(7.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape).background(Xc.Accent),
                    )
                }
            }
        }
    }
}

/** Your account at the right of the bar: a round initial and the name; tap to manage accounts. */
@Composable
private fun AccountButton(vm: LauncherViewModel, showName: Boolean) {
    val acc = vm.accounts.activeAccount
    val name = acc?.name ?: "Add account"
    Row(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).pressable { vm.tab = Tab.SKINS }
            .semantics { contentDescription = "Account: $name" }.padding(start = 3.dp, end = if (showName) 12.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(28.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(Xc.Accent),
            contentAlignment = Alignment.Center,
        ) { BasicText(name.take(1).uppercase(), style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)) }
        if (showName) BasicText(name, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
    }
}

/** หน้าย่อย: กระจกใหญ่ใต้แถบบน หัวข้อเป็นตัว monospace แบบ ~/ชื่อหน้า */
@Composable
private fun Page(haze: HazeState, name: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
        Column(Modifier.fillMaxSize().glass(haze, 12.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(name.replaceFirstChar { it.uppercase() }, style = Type.Title.copy(fontSize = 22.sp))
            content()
        }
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
