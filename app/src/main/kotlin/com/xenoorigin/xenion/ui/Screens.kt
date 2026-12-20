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
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.asImageBitmap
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
    Xc.light = vm.settings.choice(Setting.UiMode) == "Light"
    Xc.backdrop = vm.settings.choice(Setting.Backdrop)
    Xc.accent = ServerModes.accent(vm.serverMode, Accent.of(vm.settings.choice(Setting.AccentColor)).takeIf { it != Accent.AQUALIS })
    com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion = reduced
    // the target is passed in, so a new theme or accent always starts the colour change
    AnimatedPalette(Xc.accent ?: Xc.theme.accent, reduced)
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
        // the ground: black, with a very faint glow of the highlight colour at the top
        Box(Modifier.fillMaxSize().haze(haze)) {
            AppBackdrop(Modifier.fillMaxSize(), reduced)
            if (vm.tab != Tab.HOME && vm.settings.bool(Setting.AsciiBackground)) AsciiBackground(Modifier.fillMaxSize().graphicsLayer { alpha = 0.25f }, reduced)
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
                Tab.COSMETICS -> Page(haze, "shop") { ShopPage(vm) }
                Tab.SKINS -> Page(haze, "accounts") { AccountsPage(vm) }
                Tab.MODS -> Page(haze, "mods") { ModsPage(vm) }
                Tab.STATS -> Page(haze, "stats") { StatsPage(vm) }
                Tab.SETTINGS -> Page(haze, "settings") { SettingsPage(vm) }
                Tab.PROFILE -> Page(haze, "profile") { ProfilePage(vm) }
                Tab.FRIENDS -> Page(haze, "friends") { FriendsPage(vm) }
            }
        }
        TopBar(vm, haze)
        if (introDone && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION && vm.tab == Tab.HOME) AccountReminder(vm) // the Shop has its own Sign in button
        if (vm.signInOpen) SignInSheet(vm) { vm.signInOpen = false }
        LaunchOverlay(vm, haze)
        ModCheckDialog(vm)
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

private data class TabItem(val tab: Tab, val label: String, val glyph: Glyph)
private val TABS = listOf(
    TabItem(Tab.HOME, "Home", Glyph.HOME), TabItem(Tab.PROFILES, "Versions", Glyph.PROFILES), TabItem(Tab.MODS, "Mods", Glyph.MODS),
    TabItem(Tab.COSMETICS, "Shop", Glyph.STORE), TabItem(Tab.FRIENDS, "Friends", Glyph.PEOPLE), TabItem(Tab.SKINS, "Accounts", Glyph.ACCOUNTS), TabItem(Tab.STATS, "Stats", Glyph.STATS),
    TabItem(Tab.SETTINGS, "Settings", Glyph.SETTINGS),
)

/**
 * The bar along the top: the logo on the left, the pages as icons in the middle (hold one to see its
 * name) and, on the right, your Aqua Coins and your skin's face.
 */
@Composable
private fun TopBar(vm: LauncherViewModel, haze: HazeState) {
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hint) { if (hint != null) { delay(1400); hint = null } }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp)) {
        val roomy = maxWidth > 720.dp
        Row(
            Modifier.fillMaxWidth().height(BarH).glass(haze, radius = BarH / 2 - 8.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XenionMark(22.dp)
                if (roomy) BasicText("Aqualis", style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = (-0.2).sp))
            }
            TabStrip(vm) { hint = it }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                CoinChip(vm)
                AccountButton(vm)
            }
        }
        // the name of a tab you hold, just under the bar
        AnimatedVisibility(
            hint != null, Modifier.align(Alignment.TopCenter).padding(top = BarH + 6.dp),
            enter = fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.9f), exit = fadeOut(tween(160)),
        ) {
            var last by remember { mutableStateOf("") }
            hint?.let { last = it }
            BasicText(
                last, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (Xc.light) Color(0xFFFFFFFF) else Color(0xFF1C1E23)).padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TabStrip(vm: LauncherViewModel, onHint: (String) -> Unit) {
    val widths = remember { mutableStateMapOf<Tab, Pair<Float, Float>>() }
    val sel = widths[vm.tab]
    val x by androidx.compose.animation.core.animateFloatAsState(sel?.first ?: 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f), label = "x")
    val w by androidx.compose.animation.core.animateFloatAsState(sel?.second ?: 0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 380f), label = "w")
    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(Modifier.height(38.dp)) {
        if (sel != null) Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(x.toInt(), 0) }.width(with(density) { w.toDp() }).fillMaxHeight()
                .clip(RoundedCornerShape(19.dp)).background(Xc.Accent.copy(alpha = 0.18f)),
        )
        Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TABS.forEach { t ->
                val on = vm.tab == t.tab
                val color by androidx.compose.animation.animateColorAsState(if (on) Xc.Accent else Xc.Muted, tween(180), label = "c")
                val lift by androidx.compose.animation.core.animateFloatAsState(if (on) 1.08f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 500f), label = "s")
                Box(
                    Modifier.fillMaxHeight().width(48.dp)
                        .onGloballyPositioned { c -> widths[t.tab] = c.positionInParent().x to c.size.width.toFloat() }
                        .clip(RoundedCornerShape(19.dp))
                        .combinedClickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null,
                            role = androidx.compose.ui.semantics.Role.Tab, onLongClick = { onHint(t.label) },
                        ) { vm.tab = t.tab }
                        .semantics { contentDescription = t.label + (if (t.tab == Tab.SETTINGS && vm.update != null) ", update ready" else "") + if (on) ", selected" else "" },
                    contentAlignment = Alignment.Center,
                ) {
                    GlyphIcon(t.glyph, color, Modifier.size(21.dp).graphicsLayer { scaleX = lift; scaleY = lift })
                    if (t.tab == Tab.SETTINGS && vm.update != null) Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 9.dp).size(7.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape).background(Xc.Accent),
                    )
                }
            }
        }
    }
}

/** Your Aqua Coins (spent in the Shop); tap to open the Shop. */
@Composable
private fun CoinChip(vm: LauncherViewModel) {
    Row(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(Xc.faint(0.06f))
            .pressable { vm.tab = Tab.COSMETICS }.semantics { contentDescription = "Aqua Coins: ${vm.wallet?.balance ?: 0}. Opens the Shop." }
            .padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(18.dp))
        LaunchedEffect(vm.launching) { if (!vm.launching) vm.refreshWallet() }
        BasicText("${vm.wallet?.balance ?: 0}", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
    }
}

/** Your account at the right of the bar: your skin's face (with its hat layer); tap to manage accounts. */
@Composable
private fun AccountButton(vm: LauncherViewModel) {
    val acc = vm.accounts.activeAccount
    val name = acc?.name ?: "Add account"
    val ctx = LocalContext.current
    val face by androidx.compose.runtime.produceState<ImageBitmap?>(null, acc?.uuid, acc?.skinUrl, vm.skinRev, vm.installedRev) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val skin = com.xenoorigin.xenion.ui.skin.PlayerSkin.load(ctx, vm.gameDir, com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl), acc?.uuid)
                skin?.bitmap?.let { SkinFace.face(it) }?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier.size(44.dp).pressable { vm.tab = Tab.PROFILE }.semantics { contentDescription = "Profile: ${vm.profile?.name ?: name}" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Xc.faint(0.06f))
                .border(1.5.dp, if (vm.tab == Tab.SKINS || vm.tab == Tab.PROFILE) Xc.Accent else Xc.faint(0.12f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val f = face
            if (f != null) Image(f, null, Modifier.fillMaxSize(), filterQuality = FilterQuality.None, contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            else BasicText(name.take(1).uppercase(), style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp))
        }
    }
}

/**
 * Now and then (at most once every 3 days, only while signed out): a small note under the bar that an
 * account keeps your coins safe. "Not now" hides it until next time.
 */
@Composable
private fun AccountReminder(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(vm.account, vm.cloudOn) {
        if (!vm.cloudOn || vm.account != null) { show = false; return@LaunchedEffect }
        delay(2500) // after the account is read back
        val due = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.xenoorigin.xenion.cloud.Reminder.due(com.xenoorigin.xenion.cloud.Reminder.lastShown(ctx.filesDir), System.currentTimeMillis(), vm.account != null)
        }
        if (due && vm.account == null) {
            show = true
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.xenoorigin.xenion.cloud.Reminder.shown(ctx.filesDir, System.currentTimeMillis()) }
        }
    }
    Box(Modifier.fillMaxWidth().padding(top = BarH + 18.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(show && vm.account == null, enter = fadeIn(tween(220)) + slideInVertically { -it / 2 }, exit = fadeOut(tween(160))) {
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(Xc.Panel).border(1.dp, Xc.Accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphIcon(Glyph.SHIELD, Xc.Accent, Modifier.size(16.dp))
                BasicText("Keep your coins and items safe with an Aqualis account", style = Type.Body.copy(fontSize = 13.sp))
                BasicText(
                    "Sign in", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF06121F)),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Xc.Accent).pressable { show = false; vm.signInOpen = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                BasicText(
                    "Not now", style = Type.Small.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).pressable { show = false }.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** หน้าย่อย: กระจกใหญ่ใต้แถบบน หัวข้อเป็นตัว monospace แบบ ~/ชื่อหน้า */
@Composable
private fun Page(haze: HazeState, name: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
        Column(Modifier.fillMaxSize().glass(haze, 12.dp).padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Mods, Settings and the Shop carry their own headers; other pages get a small title
            if (name != "mods" && name != "settings" && name != "shop") BasicText(name.replaceFirstChar { it.uppercase() }, style = Type.Title.copy(fontSize = 20.sp))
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

/**
 * What shows through the glass. "World": our own Minecraft scene, blurred ahead of time (no live
 * blur cost), dimmed for dark mode or washed white for light mode. "Gradient": soft blobs of the
 * accent colour on the plain ground.
 */
@Composable
fun AppBackdrop(modifier: Modifier = Modifier, reduced: Boolean = false) {
    val light = Xc.light
    androidx.compose.animation.Crossfade(Xc.backdrop == "World", modifier, tween(if (reduced) 0 else 500), label = "backdrop") { world ->
        Box(Modifier.fillMaxSize().background(Xc.Ground)) {
            if (world) Image(
                androidx.compose.ui.res.painterResource(com.xenoorigin.xenion.R.drawable.bg_world), null, Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
            val tint = Xc.Accent
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                if (world) drawRect(if (light) Color.White.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.55f))
                else {
                    val m = size.maxDimension
                    fun blob(c: Color, x: Float, y: Float, r: Float) =
                        drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), androidx.compose.ui.geometry.Offset(x, y), r), r, androidx.compose.ui.geometry.Offset(x, y))
                    val a = if (light) 0.30f else 0.38f
                    blob(tint.copy(alpha = a), size.width * 0.15f, size.height * 0.1f, m * 0.55f)
                    blob(tint.copy(alpha = a * 0.7f), size.width * 0.9f, size.height * 0.95f, m * 0.5f)
                    blob(Color(0xFF7C9CFF).copy(alpha = a * 0.45f), size.width * 0.6f, size.height * 0.35f, m * 0.35f)
                }
            }
        }
    }
}

/** Black, with the highlight colour glowing very faintly from the top edge. */
@Composable
fun BlackGround(modifier: Modifier = Modifier, wall: Int = 0, reduced: Boolean = false) {
    // the theme's picture (if it has one) fades into the next one when you change theme
    androidx.compose.animation.Crossfade(wall, modifier, tween(if (reduced) 0 else 600), label = "wall") { w ->
        if (w == 0) Box(Modifier.fillMaxSize().background(Xc.Ground))
        else Image(
            androidx.compose.ui.res.painterResource(w), null, Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    }
    val tint = Xc.Accent
    androidx.compose.foundation.Canvas(modifier) {
        // a little darker over a picture, so cards and text stay easy to read
        if (wall != 0) drawRect(Color.Black.copy(alpha = 0.28f))
        val r = size.maxDimension * 0.7f
        val c = androidx.compose.ui.geometry.Offset(size.width * 0.5f, -r * 0.55f)
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.07f), Color.Transparent), c, r), r, c)
    }
}
