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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import com.xenoorigin.xenion.ui.pixel.PixelFx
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.animation.core.VectorConverter
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.core.XenionCore
import com.xenoorigin.xenion.ui.skin.MotionPolicy
import com.xenoorigin.xenion.ui.skin.SkinView
import kotlinx.coroutines.delay

private val Ease = tween<Float>(320, easing = FastOutSlowInEasing)

@Composable
fun XenionApp(vm: LauncherViewModel, stage: com.xenoorigin.xenion.ui.world.LobbyStage? = null) {
    val context = LocalContext.current
    val systemReduced = remember {
        MotionPolicy.reduced(
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
        )
    }
    vm.settingsRev.let { }
    val reduced = systemReduced || vm.settings.bool(Setting.ReduceMotion)
    // out in space it is dark whatever the player picked, so the glass and the words on it are too. It turns on the way there, and on the way back
    val space0 = vm.tab == Tab.GAMES || vm.launching
    var inSpace by remember { mutableStateOf(space0) }
    LaunchedEffect(space0) { if (space0 != inSpace) { if (!reduced) delay(if (space0) 420 else 150); inSpace = space0 } }
    applyLook(vm.settings, inSpace)
    Xc.accent = ServerModes.accent(vm.serverMode, Accent.of(vm.settings.choice(Setting.AccentColor)).takeIf { it != Accent.AQUALIS })
    com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion = reduced
    // the target is passed in, so a new theme or accent always starts the colour change
    AnimatedPalette(Xc.accent ?: Xc.theme.accent, reduced, Xc.theme)
    KeepRunning(vm.settings.bool(Setting.KeepOpen))
    com.xenoorigin.xenion.ui.pixel.PixelFx.sfx = vm.settings.bool(Setting.ButtonSounds)
    com.xenoorigin.xenion.ui.pixel.PixelFx.particles = vm.settings.bool(Setting.ButtonParticles)
    val particles = remember { com.xenoorigin.xenion.ui.pixel.ParticleField() }
    val haze = remember { GlassBackdrop() }
    // the lobby world and the player in it, the same for every page that shows them
    var introDone by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val lobby = remember {
        (stage ?: com.xenoorigin.xenion.ui.world.LobbyStage()).also { if (!introDone && !reduced) it.world.startAt(com.xenoorigin.xenion.ui.world.LobbyCamera.OPENING) }
    }
    // the camera waits at the far view until the world is there, then comes down
    var landing by remember { mutableStateOf(introDone || reduced) }
    LaunchedEffect(Unit) { if (!landing) { delay(750); landing = true } }
    // once the app stands still, the pictures of the pages you haven't opened yet are unpacked
    LaunchedEffect(introDone) { if (introDone) { delay(400); Art.readAhead(context.applicationContext) } }
    // ขนาด UI ตามจอ: ปรับ density ของทั้งแอป; ตัวหนังสือใหญ่ของเครื่องมีผลได้แค่นิดหน่อย ไม่งั้นล้นปุ่ม (อยากใหญ่กว่านี้มี Interface size)
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val scale = Setting.uiScale(vm.settings.choice(Setting.UiSize), cfg.screenWidthDp, cfg.screenHeightDp)
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density * scale, baseDensity.fontScale.coerceAtMost(1.15f)),
        com.xenoorigin.xenion.ui.pixel.LocalParticles provides particles,
        com.xenoorigin.xenion.ui.world.LocalLobby provides lobby,
    ) {
    val showPlayer = !(vm.updatePrompt && vm.update != null)
    // the pages step out while the camera flies to the meteor and the game starts
    val pages = introDone && !vm.launching
    val homePlayer = showPlayer && pages && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        val space = rememberSpace(vm)
        if (introDone) { SpaceContents(space, lobby) }
        // behind the glass: one world for the whole app; the camera flies to a place of its own for each page
        // a layer of its own: a new picture of the world draws nothing else again
        Box(Modifier.fillMaxSize().graphicsLayer { }.glassBackdrop(haze)) {
            LobbyBackdrop(vm, lobby, reduced, showPlayer = showPlayer, modifier = Modifier.fillMaxSize(), onFrame = haze::moved)
            val shot = if (vm.launching) com.xenoorigin.xenion.ui.world.Meteor.SHOT else if (vm.tab == Tab.GAMES && vm.choosing) com.xenoorigin.xenion.ui.world.LobbyCamera.CHOOSE else if (vm.tab == Tab.COSMETICS) com.xenoorigin.xenion.ui.world.LobbyCamera.SHOP.copy(shift = shopShift(cfg.screenWidthDp / scale, Xc.nav == NavPlace.SIDE, Xc.panelLeft)) else if (vm.tab == Tab.GAMES) space.shot(Xc.panelLeft, GAMES_WIDTH, row = vm.newGame == null && !vm.editing) else if (vm.tab == Tab.HOME || vm.tab == Tab.FRIENDS) homeShot(vm) else lobbyShot(vm.tab, Xc.panelLeft, Xc.panelWidth)
            androidx.compose.runtime.SideEffect { if (landing) lobby.world.target = shot }
        }
        val insets = navInsets(Xc.nav)
        val enter = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.9f, stiffness = 300f)
        // Friends is the same place as Home with the list open, and stays what it was while it fades out
        var friendsOpen by remember { mutableStateOf(vm.tab == Tab.FRIENDS) }
        if (vm.tab == Tab.FRIENDS) friendsOpen = true else if (vm.tab == Tab.HOME) friendsOpen = false
        // Home steps out sideways while the page's panel comes in from its own side
        val side = if (Xc.panelLeft) -1 else 1
        AnimatedVisibility(
            (vm.tab == Tab.HOME || vm.tab == Tab.FRIENDS) && pages, Modifier.fillMaxSize().padding(insets),
            enter = fadeIn(tween(if (reduced) 120 else 260, delayMillis = if (reduced) 0 else 160)),
            exit = fadeOut(tween(140)),
        ) { Later { HomeScreen(vm, haze, still = reduced, showSkin = homePlayer, friends = friendsOpen) } }
        // out in space the panel waits until the camera is nearly there
        AnimatedVisibility(
            vm.tab == Tab.GAMES && !vm.choosing && pages, Modifier.fillMaxSize().padding(insets),
            enter = if (reduced) fadeIn(tween(120)) else fadeIn(tween(260, delayMillis = 620)),
            exit = fadeOut(tween(140)),
        ) { Later(2) { GamesScreen(vm, haze, space, reduced) } }
        // choosing a world has the whole screen: the tabs step out too
        LaunchedEffect(vm.tab) { if (vm.tab != Tab.GAMES) vm.choosing = false }
        val choosing = vm.tab == Tab.GAMES && vm.choosing
        // the world you looked at stays under you until you are well up in space again
        LaunchedEffect(choosing, vm.launching) { if (!choosing || vm.launching) lobby.cover.hide(reduced); if (!choosing) { delay(if (reduced) 0 else 1_500); lobby.visit = null } }
        AnimatedVisibility(
            vm.tab == Tab.GAMES && vm.choosing && pages, Modifier.fillMaxSize(),
            // the camera comes down to the world first
            enter = if (reduced) fadeIn(tween(120)) else fadeIn(tween(320, delayMillis = 1150)),
            exit = fadeOut(tween(140)),
        ) { Later(2) { WorldsScreen(vm, haze, reduced) } }
        AnimatedVisibility(
            vm.tab == Tab.MODS && pages, Modifier.fillMaxSize().padding(insets),
            enter = fadeIn(tween(120)), exit = fadeOut(tween(90)),
        ) { Later { ModsPage(vm, haze) } }
        AnimatedVisibility(
            vm.tab == Tab.COSMETICS && pages, Modifier.fillMaxSize().padding(insets),
            enter = if (reduced) fadeIn(tween(120)) else fadeIn(tween(260, delayMillis = 120)), exit = fadeOut(tween(110)),
        ) { Later { ShopPage(vm, haze, reduced) } }
        fun paged(t: Tab) = t != Tab.HOME && t != Tab.FRIENDS && t != Tab.GAMES && t != Tab.MODS && t != Tab.COSMETICS
        var page by remember { mutableStateOf(vm.tab.takeIf(::paged) ?: Tab.SETTINGS) }
        if (paged(vm.tab)) page = vm.tab
        AnimatedVisibility(
            paged(vm.tab) && !vm.launching, Modifier.fillMaxSize().padding(insets),
            enter = if (reduced) fadeIn(tween(120)) else fadeIn(tween(240, delayMillis = 60)) + slideInHorizontally(enter) { side * it / 5 },
            exit = if (reduced) fadeOut(tween(100)) else fadeOut(tween(180)) + androidx.compose.animation.slideOutHorizontally(tween(260)) { side * it / 6 },
        ) { PagePanel(vm, haze, page, reduced) }
        AnimatedVisibility(
            pages && !(vm.tab == Tab.GAMES && vm.choosing), enter = fadeIn(tween(320)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { if (Xc.nav == NavPlace.BOTTOM) it / 8 else -it / 8 },
            exit = fadeOut(tween(160)),
        ) { NavBar(vm, haze) }
        if (vm.signInOpen) SignInSheet(vm) { vm.signInOpen = false }
        LaunchOverlay(vm, haze, reduced)
        ModCheckDialog(vm)
        NoticeBar(vm, haze)
        if (introDone && !vm.launching && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION) AchievementBanner(vm, haze)
        if (introDone && !vm.launching && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION) { InviteCard(vm, haze) }
        if (vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION) PartyBeat(vm)
        LaunchedEffect(vm.launching) { if (!vm.launching) vm.backFromGame() }
        if (introDone && vm.settings.int(Setting.AcceptedTerms) >= Legal.TERMS_VERSION) UpdateCard(vm, haze)
        if (introDone && vm.settings.int(Setting.AcceptedTerms) < Legal.TERMS_VERSION)
            Onboarding(vm, haze, reduced) { vm.settings.set(Setting.AcceptedTerms, Legal.TERMS_VERSION) }
        if (!introDone) Opening(reduced) { landing = true; introDone = true }
        com.xenoorigin.xenion.ui.pixel.ParticleOverlay(particles, Modifier.fillMaxSize(), baseDensity.density * scale)
    }
    }
}

/** Follows "Run in the background": asks for the notification once when it is turned on, then starts or ends it. */
@Composable
private fun KeepRunning(on: Boolean) {
    val ctx = LocalContext.current
    if (androidx.activity.compose.LocalActivityResultRegistryOwner.current == null) return
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    var was by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !was && android.os.Build.VERSION.SDK_INT >= 33) runCatching { ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        was = on
        com.xenoorigin.xenion.engine.KeepAlive.set(ctx, on)
    }
}

internal val BarH = 46.dp

private data class TabItem(val tab: Tab, val label: String, val glyph: Glyph)
private val TABS = listOf(
    TabItem(Tab.HOME, "Home", Glyph.HOME), TabItem(Tab.GAMES, "Games", Glyph.PLANET), TabItem(Tab.MODS, "Mods", Glyph.MODS),
    TabItem(Tab.COSMETICS, "Shop", Glyph.STORE), TabItem(Tab.FRIENDS, "Friends", Glyph.PEOPLE), TabItem(Tab.NEWS, "News", Glyph.NEWS),
    TabItem(Tab.SETTINGS, "Settings", Glyph.SETTINGS),
)

/** Copies what the player chose in Appearance into what the app draws with; [space]: the dark of space is behind it now. */
internal fun applyLook(s: Settings, space: Boolean = false) {
    Xc.theme = XTheme.of(s.choice(Setting.AppTheme))
    Xc.day = s.choice(Setting.UiMode) == "Light"
    Xc.light = Xc.day && !space
    Xc.glass = GlassKind.of(s.choice(Setting.GlassStyle))
    Xc.blurDp = s.int(Setting.BlurStrength)
    Xc.tint = s.int(Setting.GlassTint) / 100f
    Xc.corners = CornerKind.of(s.choice(Setting.Corners))
    Xc.buttons = ButtonKind.of(s.choice(Setting.ButtonLook))
    Xc.font = FontKind.of(s.choice(Setting.FontSet))
    Xc.nav = NavPlace.of(s.choice(Setting.TabsPlace))
    Xc.panelLeft = s.choice(Setting.PanelSide) == "Left"
    Xc.panelWidth = s.int(Setting.PanelWidth) / 100f
}

internal val RailW = 58.dp

/** The room the tabs take, on whichever edge they sit. */
internal fun navInsets(place: NavPlace): androidx.compose.foundation.layout.PaddingValues = when (place) {
    NavPlace.TOP -> androidx.compose.foundation.layout.PaddingValues(top = BarH + 18.dp)
    NavPlace.BOTTOM -> androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = BarH + 8.dp)
    NavPlace.SIDE -> androidx.compose.foundation.layout.PaddingValues(start = RailW + 10.dp, top = 12.dp)
}

/**
 * The tabs, in one piece of glass on the edge the player picked: the mark and name first, then the
 * pages (the open one shows its name), then coins and your face.
 */
@Composable
private fun NavBar(vm: LauncherViewModel, haze: GlassBackdrop) {
    Box(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        if (Xc.nav == NavPlace.SIDE) Column(
            Modifier.align(Alignment.CenterStart).fillMaxHeight().width(RailW - 6.dp).glass(haze, radius = 10.dp).padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            XenionMark(24.dp, Modifier.padding(bottom = 4.dp).semantics { contentDescription = "Fenix Client" })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) { TabStrip(vm, vertical = true) }
            AccountButton(vm)
        } else Row(
            Modifier.align(if (Xc.nav == NavPlace.TOP) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().height(BarH),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // the mark and the name stand on the picture itself; only what you can press is on glass
            Box(Modifier.weight(1f).padding(start = 4.dp), contentAlignment = Alignment.CenterStart) { Marked(vm) }
            Box(Modifier.fillMaxHeight().glass(haze, radius = 9.dp).padding(5.dp)) { TabStrip(vm, vertical = false) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Row(Modifier.fillMaxHeight().glass(haze, radius = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (vm.settings.bool(Setting.ShowCoins)) CoinChip(vm)
                    AccountButton(vm)
                }
            }
        }
    }
}

/** The mark and the app's name, and how many have Fenix open right now. */
@Composable
private fun Marked(vm: LauncherViewModel) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
    val shade = if (Xc.light) null else androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.55f), androidx.compose.ui.geometry.Offset(0f, 2f), 9f)
    XenionMark(27.dp)
    Column {
        BasicText("Fenix Client", style = Type.Title.copy(fontSize = 16.sp, shadow = shade), maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
        vm.openNow?.takeIf { it > 0 }?.let { n ->
            Row(
                Modifier.semantics(mergeDescendants = true) { contentDescription = "$n playing with Fenix Client now" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ONLINE))
                BasicText("%,d online".format(java.util.Locale.US, n), style = Type.Small.copy(fontSize = 11.sp, lineHeight = 13.sp, color = Xc.Text.copy(alpha = 0.85f), shadow = shade), maxLines = 1)
            }
        }
    }
}

@Composable
private fun TabStrip(vm: LauncherViewModel, vertical: Boolean) {
    // where each tab is, and the light that slides under the open one. Its place is only read when things are placed and
    // drawn, so it can move for half a second without the tabs being made again.
    val spots = remember(vertical) { mutableStateMapOf<Tab, androidx.compose.ui.geometry.Rect>() }
    val lit = remember(vertical) { androidx.compose.animation.core.Animatable(androidx.compose.ui.geometry.Rect.Zero, androidx.compose.ui.geometry.Rect.VectorConverter) }
    LaunchedEffect(vertical) {
        androidx.compose.runtime.snapshotFlow { spots[vm.tab] }.collectLatest { to ->
            if (to == null) lit.snapTo(androidx.compose.ui.geometry.Rect.Zero)
            else if (lit.value.isEmpty) lit.snapTo(to)
            else lit.animateTo(to, androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f))
        }
    }
    val shape = soft(12.dp)
    val fill = Xc.aBase.copy(alpha = if (Xc.light) 0.18f else 0.34f); val line = Xc.Accent.copy(alpha = 0.55f)
    Box(if (vertical) Modifier.width(42.dp) else Modifier.height(36.dp)) {
        Box(
            Modifier.layout { m, _ ->
                val r = lit.value
                val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(r.width.toInt().coerceAtLeast(0), r.height.toInt().coerceAtLeast(0)))
                layout(0, 0) { p.place(r.left.toInt(), r.top.toInt()) } // takes no room of its own
            }.clip(shape).background(fill).border(1.dp, line, shape),
        )
        val items: @Composable (Modifier) -> Unit = { m -> TABS.forEach { t -> TabButton(vm, t, vertical, m) { spots[t.tab] = it } } }
        if (vertical) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { items(Modifier.width(42.dp).height(38.dp)) }
        else Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp)) { items(Modifier.fillMaxHeight()) }
    }
}

@Composable
private fun TabButton(vm: LauncherViewModel, t: TabItem, vertical: Boolean, modifier: Modifier, onSpot: (androidx.compose.ui.geometry.Rect) -> Unit) {
    val on = vm.tab == t.tab
    val color = androidx.compose.animation.animateColorAsState(if (on) Xc.Text else Xc.Muted, tween(180), label = "c")
    Row(
        modifier.onGloballyPositioned { c -> val o = c.positionInParent(); onSpot(androidx.compose.ui.geometry.Rect(o, androidx.compose.ui.geometry.Size(c.size.width.toFloat(), c.size.height.toFloat()))) }
            .clip(soft(12.dp))
            .pressable(role = androidx.compose.ui.semantics.Role.Tab) { vm.tab = t.tab }
            .semantics(mergeDescendants = true) { contentDescription = t.label + (if (t.tab == Tab.SETTINGS && vm.update != null) ", update ready" else "") + if (on) ", selected" else "" }
            .padding(horizontal = if (vertical) 0.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Box {
            GlyphIcon(t.glyph, Modifier.size(20.dp)) { color.value }
            if (t.tab == Tab.SETTINGS && vm.update != null) Box(
                Modifier.align(Alignment.TopEnd).size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Xc.aTop),
            )
        }
        if (!vertical) AnimatedVisibility(
            on, enter = fadeIn(tween(200, delayMillis = 60)) + androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.spring(0.85f, 420f)),
            exit = fadeOut(tween(90)) + androidx.compose.animation.shrinkHorizontally(tween(200)),
        ) {
            BasicText(t.label, style = Type.Label.copy(fontSize = 13.sp), color = { color.value }, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { })
        }
    }
}

/** Your Fenix Coins (spent in the Shop); tap to open the Shop. */
@Composable
private fun CoinChip(vm: LauncherViewModel) {
    Row(
        Modifier.fillMaxHeight().pressable { vm.tab = Tab.COSMETICS }.semantics { contentDescription = "Fenix Coins: ${if (vm.wallet?.endless == true) "endless" else "${vm.wallet?.balance ?: 0}"}. Opens the Shop." }
            .padding(start = 13.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(18.dp))
        if (vm.wallet?.endless == true) GlyphIcon(Glyph.ENDLESS, Xc.Text, Modifier.size(20.dp))
        else BasicText("${vm.wallet?.balance ?: 0}", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
    }
}

/** You, at the right of the bar: your profile picture; tap for your profile. */
@Composable
private fun AccountButton(vm: LauncherViewModel) {
    Box(
        Modifier.size(44.dp).pressable { vm.tab = Tab.PROFILE }.semantics { contentDescription = "Profile: ${profileName(vm)}" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(34.dp).clip(soft(9.dp)).background(Xc.faint(0.06f))
                .border(1.5.dp, if (vm.tab == Tab.SKINS || vm.tab == Tab.PROFILE) Xc.Accent else Xc.faint(0.12f), soft(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Avatar(vm.me.look.copy(frame = "none"), myPictures(vm), 34.dp)
        }
    }
}

/**
 * Every page but Home: one panel of glass on the player's side of the screen that stays put while the
 * pages change inside it, and beside it the world, where the camera has flown to that page's own place.
 * Drag the open side to turn yourself round.
 */
@Composable
private fun PagePanel(vm: LauncherViewModel, haze: GlassBackdrop, page: Tab, reduced: Boolean) {
    val lobby = com.xenoorigin.xenion.ui.world.LocalLobby.current
    val left = Xc.panelLeft
    Box(Modifier.fillMaxSize().padding(start = if (Xc.nav == NavPlace.SIDE && left) 0.dp else 14.dp, end = 14.dp, bottom = 12.dp)) {
        val wide = Xc.panelWidth
        if (lobby != null) LobbyTurnSpot(lobby, Modifier.align(if (left) Alignment.CenterEnd else Alignment.CenterStart).fillMaxWidth(1f - wide - 0.02f).fillMaxHeight())
        Box(
            Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(wide)
                .glass(haze, 12.dp),
        ) {
            AnimatedContent(
                page, Modifier.fillMaxSize(),
                transitionSpec = {
                    if (reduced) fadeIn(tween(120)).togetherWith(fadeOut(tween(90)))
                    else {
                        val dir = if (TABS.indexOfFirst { it.tab == targetState } >= TABS.indexOfFirst { it.tab == initialState }) 1 else -1
                        (fadeIn(tween(240, delayMillis = 90)) + slideInHorizontally(androidx.compose.animation.core.spring(0.9f, 320f)) { dir * it / 10 })
                            .togetherWith(fadeOut(tween(120)))
                    }
                },
                label = "page",
            ) { tab ->
                Later { Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (tab) {
                        Tab.SKINS -> { YouTabs(vm); AccountsPage(vm) }
                        Tab.PROFILE -> ProfilePage(vm) { YouTabs(vm) }
                        Tab.NEWS -> { PageTitle("News"); NewsPage(vm) }
                        Tab.SETTINGS, Tab.HOME, Tab.FRIENDS, Tab.GAMES, Tab.MODS, Tab.COSMETICS -> SettingsPage(vm)
                    }
                } }
            }
        }
    }
}

@Composable
internal fun PageTitle(name: String) = BasicText(name, style = Type.Title.copy(fontSize = 22.sp))

/** The two pages about you, and the two kinds of ID: your Fenix ID (this app) and the Minecraft account you play with. */
@Composable
private fun YouTabs(vm: LauncherViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        listOf(Tab.PROFILE to "Fenix ID", Tab.SKINS to "Minecraft account").forEach { (t, name) ->
            val on = vm.tab == t
            val c by androidx.compose.animation.animateColorAsState(if (on) Xc.Text else Xc.Muted.copy(alpha = 0.75f), tween(160), label = "you")
            BasicText(
                name, style = Type.Title.copy(fontSize = 22.sp, color = c),
                modifier = Modifier.pressable(role = androidx.compose.ui.semantics.Role.Tab) { vm.tab = t }.semantics { contentDescription = name + if (on) ", selected" else "" },
            )
        }
    }
    BasicText(if (vm.tab == Tab.SKINS) "The player you join worlds and servers with." else "Your ID in this app. Friends know you by it.", style = Type.Small)
}

/**
 * Where the camera goes for each page. The panel covers [width] of the screen on one side, so the
 * picture is moved over until the player stands in the middle of what is left.
 */
internal fun lobbyShot(tab: Tab, left: Boolean, width: Float): com.xenoorigin.xenion.ui.world.LobbyCamera.Shot {
    val cam = com.xenoorigin.xenion.ui.world.LobbyCamera
    val s = when (tab) {
        Tab.HOME, Tab.GAMES, Tab.COSMETICS -> return cam.HOME
        Tab.MODS -> return cam.MODS
        Tab.SKINS, Tab.PROFILE -> cam.CLOSE
        Tab.FRIENDS -> cam.FRIENDS
        Tab.NEWS -> cam.NEWS
        Tab.SETTINGS -> cam.SETTINGS
    }
    val shift = width * 0.94f
    return s.copy(shift = if (left) shift else -shift)
}

/** The empty side beside a page about you: drag there to turn yourself round. */
@Composable
internal fun LobbyTurnSpot(lobby: com.xenoorigin.xenion.ui.world.LobbyStage, modifier: Modifier) {
    Box(
        modifier.semantics { contentDescription = "Your player. Drag to turn." }
            .pointerInput(lobby) {
                var speed = 0f; var last = 0L
                detectHorizontalDragGestures(
                    onDragStart = { lobby.grab(); speed = 0f; last = System.currentTimeMillis() },
                    onDragEnd = { lobby.letGo(if (System.currentTimeMillis() - last > 80L) 0f else speed) },
                    onDragCancel = { lobby.letGo(0f) },
                ) { _, dx ->
                    lobby.turn(dx)
                    val now = System.currentTimeMillis(); val dt = (now - last).coerceAtLeast(1L)
                    speed = speed * 0.4f + (dx * 0.5f * 1000f / dt) * 0.6f; last = now
                }
            },
    )
}

@Composable
private fun NoticeBar(vm: LauncherViewModel, haze: GlassBackdrop) {
    val msg = vm.notice
    var last by remember { mutableStateOf("") }
    if (msg != null) last = msg
    LaunchedEffect(msg) { if (msg != null) { delay(4000); if (vm.notice == msg) vm.notice = null } }
    Box(Modifier.fillMaxSize().padding(bottom = 18.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = msg != null,
            enter = fadeIn(tween(160)) + if (PixelFx.reducedMotion) androidx.compose.animation.EnterTransition.None else slideInVertically(androidx.compose.animation.core.spring(0.72f, 380f)) { it },
            exit = fadeOut(tween(180)) + if (PixelFx.reducedMotion) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutVertically(tween(200)) { it / 2 },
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
