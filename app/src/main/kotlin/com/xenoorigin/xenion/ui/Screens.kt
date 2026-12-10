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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density * scale, baseDensity.fontScale),
        com.xenoorigin.xenion.ui.pixel.LocalParticles provides particles,
    ) {
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        // ชั้นหลัง: แสงสีนุ่มๆ ที่ลอยช้าๆ ให้กระจกด้านหน้ามีอะไรให้เบลอ (+ โลก ASCII ถ้าเปิดไว้)
        Box(Modifier.fillMaxSize().haze(haze)) {
            GlowField(Xc.theme.glow, still = reduced, modifier = Modifier.fillMaxSize())
            if (vm.tab != Tab.HOME && vm.settings.bool(Setting.AsciiBackground)) AsciiBackground(Modifier.fillMaxSize().graphicsLayer { alpha = 0.35f }, reduced)
        }
        AnimatedContent(
            modifier = Modifier.fillMaxSize().padding(start = RailW + 14.dp),
            targetState = vm.tab,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 14 })
                    .togetherWith(fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 20 })
            },
            label = "tab",
        ) { tab ->
            when (tab) {
                Tab.HOME -> HomeScreen(vm, haze, showSkin = introDone && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION, still = reduced)
                Tab.PROFILES -> Page(haze, "versions") { VersionsPage(vm) }
                Tab.SKINS -> Page(haze, "accounts") { AccountsPage(vm) }
                Tab.MODS -> Page(haze, "mods") { ModsPage(vm) }
                Tab.STORE -> Page(haze, "store") { StorePage(vm) }
                Tab.SETTINGS -> Page(haze, "settings") { SettingsPage(vm) }
            }
        }
        SideRail(vm, haze)
        LaunchOverlay(vm, haze)
        NoticeBar(vm, haze)
        if (introDone && vm.settings.int(Setting.AcceptedTerms) < Legal.TERMS_VERSION)
            Onboarding(vm, haze, reduced) { vm.settings.set(Setting.AcceptedTerms, Legal.TERMS_VERSION) }
        if (!introDone) CinematicIntro(reduced) { introDone = true }
        com.xenoorigin.xenion.ui.pixel.ParticleOverlay(particles, Modifier.fillMaxSize(), baseDensity.density * scale)
    }
    }
}

private val RailW = 148.dp

/** แถบเมนูด้านซ้าย: จอแนวนอนของมือถือเตี้ย ย้ายเมนูมาด้านข้างเพื่อให้หน้าเนื้อหาใช้ความสูงได้เต็มจอ */
@Composable
private fun SideRail(vm: LauncherViewModel, haze: HazeState) {
    Column(
        Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp).width(RailW).fillMaxHeight()
            .glass(haze, 12.dp).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            XenionMark(28.dp)
            BasicText("Aqualis", style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = (-0.2).sp))
        }
        RailItem(Glyph.PLAY, "Home", vm.tab == Tab.HOME) { vm.tab = Tab.HOME }
        RailItem(Glyph.DOWNLOAD, "Versions", vm.tab == Tab.PROFILES) { vm.tab = Tab.PROFILES }
        RailItem(Glyph.MODS, "Mods", vm.tab == Tab.MODS) { vm.tab = Tab.MODS }
        RailItem(Glyph.ACCOUNTS, "Accounts", vm.tab == Tab.SKINS) { vm.tab = Tab.SKINS }
        RailItem(Glyph.STORE, "Store", vm.tab == Tab.STORE) { vm.tab = Tab.STORE }
        RailItem(Glyph.SETTINGS, "Settings", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
    }
}

@Composable
private fun RailItem(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = label }.then(if (selected) Modifier.glassChip(10.dp, selected = true) else Modifier.clip(RoundedCornerShape(10.dp)))
            .pressable(role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (selected) com.xenoorigin.xenion.ui.pixel.MaterialTile(com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD, Modifier.size(28.dp)) {
            GlyphIcon(glyph, Color.White, Modifier.size(16.dp))
        } else Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { GlyphIcon(glyph, Xc.Muted, Modifier.size(17.dp)) }
        BasicText(label, style = Type.Body.copy(fontSize = 15.sp, color = if (selected) Xc.Text else Xc.Muted), maxLines = 1, softWrap = false)
    }
}

/** หน้าย่อย: กระจกใหญ่ใต้แถบบน หัวข้อเป็นตัว monospace แบบ ~/ชื่อหน้า */
@Composable
private fun Page(haze: HazeState, name: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(end = 14.dp, top = 12.dp, bottom = 12.dp)) {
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
