package com.xenoorigin.xenion.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import com.xenoorigin.xenion.ui.pixel.PixelFx
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.account.AccountType
import com.xenoorigin.xenion.quick.AddResult
import com.xenoorigin.xenion.quick.QuickTarget
import com.xenoorigin.xenion.quick.QuickTargets
import com.xenoorigin.xenion.quick.Resolved
import com.xenoorigin.xenion.quick.ServerRead
import com.xenoorigin.xenion.quick.ServerEntry
import com.xenoorigin.xenion.quick.PingState
import com.xenoorigin.xenion.quick.Pictures
import com.xenoorigin.xenion.quick.Motd
import com.xenoorigin.xenion.quick.Run
import com.xenoorigin.xenion.quick.playedAgo
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.MaterialTile
import com.xenoorigin.xenion.ui.pixel.PixelBadge
import com.xenoorigin.xenion.ui.pixel.Silkscreen
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Little chips over the player card: dark glass in dark mode, white glass in light mode. */
private object OnStage {
    val bg get() = if (Xc.light) Color.White.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.45f)
    val rim get() = if (Xc.light) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)
    val text get() = if (Xc.light) Color(0xFF14161B) else Color.White
}

private val TextShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 8f)
private val OnArt = Color(0xFFDCE7FA)
internal val SectionLabel get() = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Xc.Text)

/**
 * Home (landscape):
 * left = the stage: your player standing full-body in 3D with a name tag (drag to turn, tap for a move),
 * the mode switch top-left, shortcuts to Client mods and Stats top-right;
 * right = the two newest notes and the Play box.
 * Cards rise in one after another; Reduce motion shows them at once.
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    val ctx = LocalContext.current
    var choosingArt by remember { mutableStateOf(false) }
    var allNews by remember { mutableStateOf(false) }
    var clientMods by remember { mutableStateOf(false) }
    var places by remember { mutableStateOf(false) }
    var oldWorld by remember { mutableStateOf<Resolved?>(null) }
    // the game changes saves/ and servers.dat, so read them again for each version and after each game
    LaunchedEffect(vm.version.id, vm.launching) { withContext(Dispatchers.IO) { runCatching { vm.refreshPlaces() } } }
    val news by produceState(News.BUILT_IN) {
        value = withContext(Dispatchers.IO) { News.load(ctx.cacheDir) }
    }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
            val side = (maxWidth * 0.3f).coerceIn(200.dp, 300.dp)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Entrance(0, still, Modifier.weight(1f).fillMaxHeight()) {
                    // the 3D player draws above everything on the screen, so it steps out while a sheet is open
                    HeroStage(vm, haze, showSkin && !choosingArt && !allNews && !clientMods && !places && oldWorld == null, still, onClientMods = { clientMods = true }) { choosingArt = true }
                }
                Entrance(1, still, Modifier.width(side).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (showSkin) AccountReminder(vm, haze, Modifier.fillMaxWidth())
                        NewsCard(news, haze, Modifier.fillMaxWidth().weight(1f)) { allNews = true }
                        PlayBlock(vm, haze, Modifier.fillMaxWidth(), onWhere = { places = true }) {
                            val r = vm.quickResolved
                            // a world last played in another version can be damaged by this one: ask first
                            if (ServerModes.joinAddress(vm.serverMode) == null && r.target is QuickTarget.World &&
                                r.worldVersion != null && r.worldVersion != vm.version.id && vm.selected.state == InstallState.INSTALLED) oldWorld = r
                            else vm.play()
                        }
                    }
                }
            }
        }
        AnimatedVisibility(choosingArt, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            ArtSheet(vm, haze) { choosingArt = false }
        }
        AnimatedVisibility(allNews, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            NewsSheet(news, haze) { allNews = false }
        }
        AnimatedVisibility(clientMods, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            ClientModsSheet(vm, haze) { clientMods = false }
        }
        AnimatedVisibility(places, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            QuickJoinSheet(vm, haze, still) { places = false }
        }
        oldWorld?.let { r ->
            OldWorldDialog(r, vm.version.id, haze, cancel = { oldWorld = null }) { oldWorld = null; vm.play() }
        }
    }
}

/** Cards come in one by one: rise a little, grow from 96% and fade in, on a soft spring. */
@Composable
private fun Entrance(index: Int, still: Boolean, modifier: Modifier, onDone: () -> Unit = {}, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay(40L + 110L * index)
            p.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 170f))
        }
        onDone()
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * 22.dp.toPx()
            val s = 0.96f + 0.04f * v
            scaleX = s; scaleY = s
        },
    ) { content() }
}

// ------------------------------------------------------------------------------------------------ the stage

/**
 * The big card: the mode's colours (or your banner picture) behind your player, who stands in the
 * middle with the cape you picked. Changing mode fades the background over 300 ms (at once with Reduce motion).
 */
@Composable
private fun HeroStage(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean, onClientMods: () -> Unit, onArt: () -> Unit) {
    val ctx = LocalContext.current
    val art by produceState<Pair<ImageBitmap, Boolean>?>(null, vm.bannerRev) {
        value = withContext(Dispatchers.IO) { BannerArt.load(ctx)?.let { (b, own) -> b.asImageBitmap() to own } }
    }
    var pose by remember { mutableStateOf<com.xenoorigin.xenion.ui.skin.PoseRequest?>(null) }
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxSize().glass(haze, 10.dp)) {
        Crossfade(vm.serverMode, animationSpec = tween(if (still) 0 else 300), label = "stage") { m ->
            val g = m.gradient
            if (m.art != null) Image(
                ImageBitmap.imageResource(m.art), contentDescription = null, contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium, modifier = Modifier.fillMaxSize(),
            )
            else if (g != null) Box(Modifier.fillMaxSize().background(Brush.linearGradient(g)))
            else art?.takeIf { it.second }?.let { a ->
                Image(
                    a.first, contentDescription = null, contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize(),
                )
            } ?: DarkStage(Modifier.fillMaxSize())
        }
        // a little darker at the top and the bottom so the chips and the name read well
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Surf.App.copy(alpha = 0.35f), 0.25f to Color.Transparent, 0.7f to Color.Transparent, 1f to Surf.App.copy(alpha = 0.45f))))

        // your player, standing in the middle
        Column(
            Modifier.fillMaxSize().padding(top = 54.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            val acc = vm.accounts.activeAccount
            NameTag(acc?.name ?: "Player")
            val gl = rememberGloves(vm)
            // wider with wings on, so they and the bats fit without the player getting smaller
            val body = Modifier.weight(1f).aspectRatio(if (gl.wings) 1.15f else 0.62f, matchHeightConstraintsFirst = true)
            var standShown by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(standShown) { if (standShown != null) { kotlinx.coroutines.delay(1400); standShown = null } }
            if (showSkin) Box(body, contentAlignment = Alignment.BottomCenter) {
                SkinView(
                    Modifier.fillMaxSize(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl), still = still, request = pose,
                    cape = rememberCape(vm), gameDir = vm.gameDir, uuid = acc?.uuid, refresh = vm.installedRev to vm.skinRev, stand = standPin(vm), gloves = gl.on, glovesAura = gl.aura, wings = gl.wings, wingsAura = gl.wingsMist,
                    outline = if (vm.settings.bool(Setting.PlayerGlow)) Xc.Accent.toArgb() else 0,
                    onTap = { standShown = vm.nextStand() },
                )
                val label = standShown ?: if (!vm.standHintSeen) "Tap to change how you stand" else null
                androidx.compose.animation.AnimatedVisibility(label != null, enter = fadeIn(tween(140)), exit = fadeOut(tween(260))) {
                    BasicText(
                        label ?: "", style = Type.Small.copy(fontSize = 12.sp, color = OnStage.text, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(50)).background(OnStage.bg)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
                    )
                }
            } else Spacer(body)
        }

        ModeSwitch(vm, Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 2.dp))
        Row(Modifier.align(Alignment.TopEnd).padding(end = 10.dp, top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip(Glyph.MODS, "Client mods", onClick = onClientMods)
            IconChip(Glyph.STATS, "Stats") { vm.tab = Tab.STATS }
            IconChip(Glyph.IMAGE, "Change the player card picture", onClick = onArt)
        }
    }
}

/** Aqualis and the other modes on offer, with the picked mode's tagline; shown only when there is more than one to pick from. */
@Composable
private fun ModeSwitch(vm: LauncherViewModel, modifier: Modifier) {
    val modes = ServerModes.offered(vm.testVersions)
    if (modes.size < 2) return
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            modes.forEach { m ->
                val on = m.id == vm.serverMode.id
                GlassChip(m.name, selected = on, description = "Mode ${m.name}" + if (on) ", selected" else "") { vm.selectMode(m) }
            }
        }
        BasicText(
            vm.serverMode.tagline, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = Type.Small.copy(fontSize = 12.sp, color = OnArt, shadow = TextShadow), modifier = Modifier.padding(start = 6.dp).widthIn(max = 220.dp),
        )
    }
}

/** A glass pill, 48dp tall to touch; the selected one is filled with the accent. */
@Composable
private fun GlassChip(label: String, selected: Boolean = false, description: String = label, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val fill by animateColorAsState(if (selected) Xc.Accent.copy(alpha = 0.9f) else OnStage.bg, tween(200), label = "chip")
    Box(
        Modifier.heightIn(min = 48.dp).pressable(onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.height(32.dp).clip(shape).background(fill)
                .border(1.dp, if (selected) Color.White.copy(alpha = 0.4f) else OnStage.rim, shape).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(label, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else OnStage.text), maxLines = 1)
        }
    }
}

/** The stage when you haven't picked your own picture: near black, a soft light of your colour behind the player and a shadow at the feet. */
@Composable
internal fun DarkStage(modifier: Modifier) {
    val tint = Xc.Accent
    val wall = Xc.theme.wall
    // a theme with a picture (Aqua, Crimson) shows it here, behind the player; it fades when the theme changes
    androidx.compose.animation.Crossfade(wall, modifier, tween(if (PixelFx.reducedMotion) 0 else 600), label = "stage") { w ->
        if (w == 0) Box(Modifier.fillMaxSize()) // plain glass: the backdrop shows through
        else Image(androidx.compose.ui.res.painterResource(w), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    androidx.compose.foundation.Canvas(modifier) {
        if (wall != 0) drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.45f))))
        val c = Offset(size.width / 2f, size.height * 0.48f)
        val r = size.height * 0.62f
        drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.05f), Color.Transparent), c, r), r, c)
        val feet = Offset(size.width / 2f, size.height * 0.86f)
        drawOval(
            Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), feet, size.height * 0.16f),
            topLeft = Offset(feet.x - size.height * 0.16f, feet.y - size.height * 0.035f), size = Size(size.height * 0.32f, size.height * 0.07f),
        )
    }
}

/** A round icon button over the player card (48dp to touch); [description] is read out and shown on long press. */
@Composable
private fun IconChip(glyph: Glyph, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).pressable(onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(OnStage.bg)
                .border(1.dp, OnStage.rim, CircleShape),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, OnStage.text, Modifier.size(18.dp)) }
    }
}

/** "Name  You" over the player's head, like the game's own name tag. */
@Composable
private fun NameTag(name: String) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(OnStage.bg)
            .border(1.dp, OnStage.rim, RoundedCornerShape(8.dp))
            .padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(name, style = Type.Body.copy(fontSize = 12.sp, color = OnStage.text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
        BasicText(
            "You", style = Type.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
            modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Xc.aBase).padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

// ------------------------------------------------------------------------------------------------ the side column

/** The version you will play (tap for versions) and the Play button, which names the mode's server when it has one. */
@Composable
private fun PlayBlock(vm: LauncherViewModel, haze: HazeState, modifier: Modifier, onWhere: () -> Unit, onPlay: () -> Unit) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    val game = VersionLabel.gameVersion(p.versionId)
    Column(modifier.dashCard(haze), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { vm.tab = Tab.PROFILES }
                .semantics { contentDescription = "Minecraft $game. Tap for versions." },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText("Minecraft $game", style = Type.Title.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = when (p.state) {
                    InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                    InstallState.NOT_INSTALLED -> "Not installed yet"
                    else -> vm.serverMode.name
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (p.loader == "Fabric") FabricPill()
                    BasicText(line, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.fillMaxWidth())
        val place = vm.quickResolved.name
        // a mode with its own server always goes there, so there is nothing to pick
        if (ServerModes.joinAddress(vm.serverMode) == null) {
            val shown = place ?: "Main menu"
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (Xc.light) Xc.faint(0.06f) else Color.Black.copy(alpha = 0.22f))
                    .pressable(role = Role.Button) { onWhere() }.padding(horizontal = 12.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "Where to play: $shown. Tap to change." },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (place != null) {
                    val t = vm.quickResolved.target
                    val world = (t as? QuickTarget.World)?.let { w -> vm.quickWorlds.firstOrNull { it.folder == w.folder } }
                    val server = (t as? QuickTarget.Server)?.let { sv -> (vm.quickServers as? ServerRead.Ok)?.servers?.firstOrNull { it.address == sv.address } }
                    PlaceThumb(place, world?.icon, listOf(server?.icon), 24.dp, describe = false)
                }
                BasicText(
                    androidx.compose.ui.text.buildAnnotatedString {
                        withStyle(androidx.compose.ui.text.SpanStyle(color = Xc.Muted, fontSize = 12.sp)) { append("Where: ") }
                        withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold)) { append(shown) }
                    },
                    style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                BasicText("▾", style = Type.Body.copy(fontSize = 13.sp, color = Xc.Muted))
            }
        }
        PlayButton(
            when {
                vm.launching && vm.launchStatus != null -> "Starting…"
                vm.checkingMods -> "Checking mods…"
                vm.importStatus != null -> "Importing…"
                enabled -> ServerModes.playLabel(vm.serverMode, place); p.state == InstallState.INSTALLING -> "Installing…"; else -> "Install"
            },
            Modifier.fillMaxWidth().playGlow(enabled && !vm.launching, still = PixelFx.reducedMotion),
            enabled = p.state != InstallState.INSTALLING && !vm.launching && !vm.checkingMods && vm.importStatus == null,
            showIcon = enabled,
        ) { onPlay() }
    }
}

/** A soft light that breathes around the Play button. */
private fun Modifier.playGlow(on: Boolean, still: Boolean): Modifier = composed {
    val breathe = if (on && !still) rememberInfiniteTransition(label = "glow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
    ) else null
    val glow = ButtonVariant.EMERALD.top
    drawBehind {
        if (!on) return@drawBehind
        val k = breathe?.value ?: 0.5f
        val r = 16.dp.toPx()
        for (i in 1..3) {
            val o = (i * 3f + k * 3f).dp.toPx()
            // the same cut corners as the Play button, a bit bigger each ring
            drawRoundRect(glow.copy(alpha = (0.16f - i * 0.035f) * (0.6f + 0.4f * k)), Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o), androidx.compose.ui.geometry.CornerRadius(r + o))
        }
    }
}

// ------------------------------------------------------------------------------------------------ bottom cards

private fun Modifier.dashCard(haze: HazeState): Modifier = this.glass(haze, 8.dp).padding(12.dp)

/** The two newest notes, in plain words; See all opens the whole list. */
@Composable
private fun NewsCard(news: List<NewsItem>, haze: HazeState, modifier: Modifier, onAll: () -> Unit) {
    Column(modifier.dashCard(haze), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText("What's new", style = SectionLabel, modifier = Modifier.weight(1f))
            if (news.size > 2) BasicText(
                "See all", style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Xc.Accent),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).heightIn(min = 40.dp).pressable(onClick = onAll)
                    .semantics { contentDescription = "See all news" }.padding(horizontal = 8.dp, vertical = 12.dp),
            )
        }
        // on a short screen the two notes keep their titles and drop the summaries
        BoxWithConstraints(Modifier.weight(1f)) {
            val lines = if (maxHeight >= 150.dp) 2 else 0
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                news.take(2).forEach { n -> NewsEntry(n, summaryLines = lines) }
            }
        }
    }
}

@Composable
private fun NewsEntry(n: NewsItem, summaryLines: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BasicText(n.title, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText("${n.version}${if (n.date.isNotEmpty()) "  ·  ${n.date}" else ""}", style = Type.Small.copy(fontSize = 11.sp), maxLines = 1)
        if (n.summary.isNotEmpty() && summaryLines > 0) BasicText(n.summary, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 16.sp), maxLines = summaryLines, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Client mods: the in-game mods that are on, each with a switch to turn it off before you play.
 * The rest are turned on from the Client menu in game.
 */
@Composable
private fun ClientModsSheet(vm: LauncherViewModel, haze: HazeState, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val values by produceState(emptyMap<String, String>(), vm.launching, vm.clientRev) {
        value = withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.ClientTools.read(vm.dataDir) }.getOrDefault(emptyMap()) }
    }
    val tools = com.xenoorigin.xenion.engine.ClientTools.TOOLS
    val on = tools.filter { values[it.key] == "1" }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { close() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth(0.86f).fillMaxHeight(0.9f).glass(haze, 14.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Client mods", style = SectionLabel)
                BasicText("  ${animatedCount(on.size.toLong())} of ${tools.size} on", style = Type.Small.copy(fontSize = 12.sp), modifier = Modifier.weight(1f))
                XenionButton("Done", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
            }
            if (on.isEmpty()) BasicText("None are on. Turn some on from the Client menu in game.", style = Type.Small.copy(fontSize = 12.sp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                itemsIndexed(on, key = { _, t -> t.key }) { i, t ->
                    Row(Modifier.animateItem().staggerIn(i).fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.xenoorigin.xenion.engine.ToolIcon(t.key, Xc.Muted, Modifier.size(16.dp))
                        BasicText(t.title, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        XSwitch(true) {
                            scope.launch {
                                withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, t.key, false) }
                                vm.clientRev++
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Every note, newest first. */
@Composable
private fun NewsSheet(news: List<NewsItem>, haze: HazeState, close: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { close() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth(0.86f).fillMaxHeight(0.9f).glass(haze, 14.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText("What's new", style = SectionLabel, modifier = Modifier.weight(1f))
                XenionButton("Done", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                items(news, key = { it.build }) { n -> NewsEntry(n, summaryLines = 8) }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ เล่นล่าสุด

/** เวอร์ชันที่จะแสดง: ที่เคยเล่น (ล่าสุดก่อน) แล้วตามด้วยที่ติดตั้งแต่ยังไม่เคยเล่น */
internal fun lastPlayedRows(stats: PlayStats, installed: List<String>, limit: Int = 3): List<Pair<String, VersionPlay?>> {
    val played = stats.recent().filter { it.first in installed }
    val rest = installed.filter { id -> played.none { it.first == id } }.map { it to null }
    return (played + rest).take(limit)
}

/**
 * Now and then (at most once every 3 days, only while signed out): a small card at the top of the
 * side column saying an account keeps your coins safe. "Not now" hides it until next time.
 */
@Composable
private fun AccountReminder(vm: LauncherViewModel, haze: HazeState, modifier: Modifier) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(vm.account, vm.cloudOn) {
        if (!vm.cloudOn || vm.account != null) { show = false; return@LaunchedEffect }
        delay(2500) // after the account is read back
        val due = withContext(Dispatchers.IO) {
            com.xenoorigin.xenion.cloud.Reminder.due(com.xenoorigin.xenion.cloud.Reminder.lastShown(ctx.filesDir), System.currentTimeMillis(), vm.account != null)
        }
        if (due && vm.account == null) {
            show = true
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Reminder.shown(ctx.filesDir, System.currentTimeMillis()) }
        }
    }
    AnimatedVisibility(show && vm.account == null, modifier, enter = fadeIn(tween(220)), exit = fadeOut(tween(160))) {
        Column(Modifier.fillMaxWidth().dashCard(haze), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlyphIcon(Glyph.SHIELD, Xc.Accent, Modifier.size(16.dp))
                BasicText("Keep your coins and items safe with an Aqualis account", style = Type.Body.copy(fontSize = 12.sp, lineHeight = 16.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    "Sign in", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Xc.aBase).pressable { show = false; vm.signInOpen = true }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
                BasicText(
                    "Not now", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Xc.Muted),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).pressable { show = false }.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
    }
}
