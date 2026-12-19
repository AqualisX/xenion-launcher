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

private val TextShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 8f)
private val OnArt = Color(0xFFDCE7FA)
private val SectionLabel get() = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Xc.Text)

/**
 * Home (landscape):
 * left = the stage: your player standing full-body in 3D with a name tag (drag to turn, tap for a move),
 * the mode switch top-left, shortcuts to Client mods and Stats top-right, and Wave / Dance at the bottom;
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
                    HeroStage(vm, showSkin && !choosingArt && !allNews && !clientMods && !places && oldWorld == null, still, onClientMods = { clientMods = true }) { choosingArt = true }
                }
                Entrance(1, still, Modifier.width(side).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NewsCard(news, Modifier.fillMaxWidth().weight(1f)) { allNews = true }
                        PlayBlock(vm, Modifier.fillMaxWidth(), onWhere = { places = true }) {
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
private fun HeroStage(vm: LauncherViewModel, showSkin: Boolean, still: Boolean, onClientMods: () -> Unit, onArt: () -> Unit) {
    val ctx = LocalContext.current
    val art by produceState<Pair<ImageBitmap, Boolean>?>(null, vm.bannerRev) {
        value = withContext(Dispatchers.IO) { BannerArt.load(ctx)?.let { (b, own) -> b.asImageBitmap() to own } }
    }
    var pose by remember { mutableStateOf<com.xenoorigin.xenion.ui.skin.PoseRequest?>(null) }
    fun play(a: com.xenoorigin.xenion.ui.skin.Action) { pose = com.xenoorigin.xenion.ui.skin.PoseRequest(a, (pose?.id ?: 0) + 1) }
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxSize().clip(shape).background(Surf.Panel)) {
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
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Surf.App.copy(alpha = 0.5f), 0.25f to Color.Transparent, 0.7f to Color.Transparent, 1f to Surf.App.copy(alpha = 0.75f))))
        Box(Modifier.fillMaxSize().glassLight().border(1.dp, Color.White.copy(alpha = 0.08f), shape))

        // your player, standing in the middle
        Column(
            Modifier.fillMaxSize().padding(top = 54.dp, bottom = 58.dp),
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
                        label ?: "", style = Type.Small.copy(fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f))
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
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip("Wave", description = "Wave") { play(com.xenoorigin.xenion.ui.skin.Action.WAVE) }
            GlassChip("Dance", description = "Dance") { play(com.xenoorigin.xenion.ui.skin.Action.DANCE) }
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
    val fill by animateColorAsState(if (selected) Xc.Accent.copy(alpha = 0.9f) else Color.Black.copy(alpha = 0.38f), tween(200), label = "chip")
    Box(
        Modifier.heightIn(min = 48.dp).pressable(onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.height(32.dp).clip(shape).background(fill)
                .border(1.dp, Color.White.copy(alpha = if (selected) 0.4f else 0.16f), shape).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(label, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White), maxLines = 1)
        }
    }
}

/** The stage when you haven't picked your own picture: near black, a soft light of your colour behind the player and a shadow at the feet. */
@Composable
private fun DarkStage(modifier: Modifier) {
    val tint = Xc.Accent
    val wall = Xc.theme.wall
    // a theme with a picture (Aqua, Crimson) shows it here, behind the player; it fades when the theme changes
    androidx.compose.animation.Crossfade(wall, modifier, tween(if (PixelFx.reducedMotion) 0 else 600), label = "stage") { w ->
        if (w == 0) Box(Modifier.fillMaxSize().background(Color(0xFF0B0C0F)))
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
            Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, Color.White, Modifier.size(18.dp)) }
    }
}

/** "Name  You" over the player's head, like the game's own name tag. */
@Composable
private fun NameTag(name: String) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(name, style = Type.Body.copy(fontSize = 12.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
        BasicText(
            "You", style = Type.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
            modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Xc.Accent.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

// ------------------------------------------------------------------------------------------------ the side column

/** The version you will play (tap for versions) and the Play button, which names the mode's server when it has one. */
@Composable
private fun PlayBlock(vm: LauncherViewModel, modifier: Modifier, onWhere: () -> Unit, onPlay: () -> Unit) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    val game = VersionLabel.gameVersion(p.versionId)
    Column(modifier.dashCard(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { vm.tab = Tab.PROFILES }
                .semantics { contentDescription = "Minecraft $game. Tap for versions." },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                BasicText("Minecraft $game", style = Type.Title.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = when (p.state) {
                    InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                    InstallState.NOT_INSTALLED -> "Not installed yet"
                    else -> vm.serverMode.name + if (p.loader == "Fabric") "  ·  Fabric" else ""
                }
                BasicText(line, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (p.loader == "Fabric") FabricPill()
        }
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.fillMaxWidth())
        val place = vm.quickResolved.name
        // a mode with its own server always goes there, so there is nothing to pick
        if (ServerModes.joinAddress(vm.serverMode) == null) {
            val shown = place ?: "Main menu"
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.22f))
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
            drawPath(chamfer(size, r * 0.75f, -o), glow.copy(alpha = (0.16f - i * 0.035f) * (0.6f + 0.4f * k)))
        }
    }
}

// ------------------------------------------------------------------------------------------------ bottom cards

private fun Modifier.dashCard(): Modifier = this.glassPanel(16.dp, 0.8f).padding(12.dp)

/** The two newest notes, in plain words; See all opens the whole list. */
@Composable
private fun NewsCard(news: List<NewsItem>, modifier: Modifier, onAll: () -> Unit) {
    Column(modifier.dashCard(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

/** Pick where Play goes: the main menu, a recent place, a world from saves/, or a server from the game's list. */
@Composable
private fun QuickJoinSheet(vm: LauncherViewModel, haze: HazeState, still: Boolean, close: () -> Unit) {
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { vm.refreshPlaces() } } }
    val pick: (QuickTarget) -> Unit = { vm.selectQuickTarget(it); close() }
    val servers = (vm.quickServers as? ServerRead.Ok)?.servers.orEmpty()
    // each server is asked once while the sheet is open; a newly added one is asked when it shows up
    LaunchedEffect(servers.map { it.address }) { vm.refreshPings() }
    DisposableEffect(Unit) { onDispose { vm.forgetPings() } }
    val recent = vm.quickRecent.map { QuickTargets.resolve(it, vm.quickWorlds, servers) }.filter { it.target != QuickTarget.MainMenu }
    val current = vm.quickResolved.target
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    // a sheet that rises from the bottom, wide and with big rows, easy to reach with a thumb
    val rise = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) rise.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = rise.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { close() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        val top = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth(0.94f).fillMaxHeight(0.92f)
                .graphicsLayer { translationY = (1f - rise.value) * size.height * 0.4f }
                // drawn in the shape, not clipped to it: a clip with only the top corners round misses taps on some devices
                .background(Xc.Panel, top).border(1.dp, Color.White.copy(alpha = 0.07f), top)
                .pointerInput(Unit) { detectTapGestures { } }.padding(start = 18.dp, end = 18.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Where to play", style = SectionLabel, modifier = Modifier.weight(1f))
                XenionButton("Done", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                item(key = "main") { PlaceRow("Main menu", "The game's normal start", current == QuickTarget.MainMenu) { pick(QuickTarget.MainMenu) } }
                if (recent.isNotEmpty()) {
                    item(key = "recent") { PlaceHeader("Recent") }
                    items(recent, key = { "r:" + it.target.encode() }) { r ->
                        PlaceRow(r.name ?: "", if (r.target is QuickTarget.World) "World" else "Server", current == r.target) { pick(r.target) }
                    }
                }
                item(key = "worlds") { PlaceHeader("Worlds") }
                if (vm.quickWorlds.isEmpty()) item(key = "noworlds") { PlaceNote("No worlds yet. Make one in the game first.") }
                items(vm.quickWorlds, key = { "w:" + it.folder }) { w ->
                    val t = QuickTarget.World(w.folder)
                    PlaceRow(w.name, "Last played ${playedAgo(w.lastPlayed)}" + (w.version?.let { " · $it" } ?: ""), current == t,
                        thumb = { PlaceThumb(w.name, w.icon, emptyList()) }) { pick(t) }
                }
                item(key = "servers") { PlaceHeader("Servers") }
                when {
                    vm.quickServers is ServerRead.Broken -> item(key = "broken") { PlaceNote("The game's server list can't be read, so Aqualis won't change it.") }
                    servers.isEmpty() -> item(key = "noservers") { PlaceNote("No servers yet. Add one below.") }
                }
                // the game's list may hold the same server twice, so rows are keyed by their place in it
                itemsIndexed(servers, key = { i, _ -> "s:$i" }) { _, sv ->
                    val t = QuickTarget.Server(sv.address)
                    ServerRow(sv, vm.serverInfo[sv.address.trim()], current == t, still) { pick(t) }
                }
                item(key = "add") {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlaceHeader("Add server")
                        PlaceField(name, "Server name", "Name, like Home") { name = it.take(com.xenoorigin.xenion.quick.ServerList.MAX_NAME); message = null }
                        PlaceField(address, "Server address", "Address, like play.example.net") { address = it.take(260).trim(); message = null }
                        XenionButton("Add", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                            message = when (vm.addServer(name, address)) {
                                null -> "Close the game first: it uses the same list."
                                AddResult.ADDED -> { name = ""; address = ""; "Added. It's in the game's server list too." }
                                AddResult.BAD_NAME -> "Give it a name (up to ${com.xenoorigin.xenion.quick.ServerList.MAX_NAME} letters)."
                                AddResult.BAD_ADDRESS -> "That address doesn't look right."
                                AddResult.BROKEN_FILE -> "The game's server list can't be read, so Aqualis won't change it."
                                AddResult.WRITE_FAILED -> "Couldn't save the server list. Is the phone full?"
                            }
                        }
                        message?.let { BasicText(it, style = Type.Small.copy(fontSize = 12.sp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceHeader(text: String) {
    BasicText(text, style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Xc.Muted), modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}

@Composable
private fun PlaceNote(text: String) {
    BasicText(text, style = Type.Small.copy(fontSize = 12.sp), modifier = Modifier.padding(vertical = 6.dp))
}

@Composable
private fun PlaceRow(
    title: String, subtitle: String, selected: Boolean,
    thumb: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 2.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) Xc.Accent.copy(alpha = 0.16f) else Color.Transparent)
            .pressable(role = Role.Button) { onClick() }.padding(horizontal = 10.dp, vertical = if (thumb != null) 6.dp else 0.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $subtitle" + if (selected) ", selected" else "" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (selected) Xc.Accent else Color.White.copy(alpha = 0.18f)))
        thumb?.invoke()
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(subtitle, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * A world's or server's picture: [file] (a world's icon.png) or the first of [base64] (server icons, best first)
 * that decodes, shrunk off the main thread; none, or only broken ones, shows the first letter of [name] instead.
 */
@Composable
private fun PlaceThumb(name: String, file: java.io.File?, base64: List<String?>, size: androidx.compose.ui.unit.Dp = 44.dp, describe: Boolean = true) {
    val picture by produceState<ImageBitmap?>(null, file?.path, base64) {
        value = withContext(Dispatchers.IO) {
            (if (file != null) Pictures.file(file) else Pictures.firstOf(base64))?.asImageBitmap()
        }
    }
    val has = file != null || base64.any { it != null }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.18f)).background(Color.White.copy(alpha = 0.08f))
            .then(if (describe && has) Modifier.semantics { contentDescription = "$name picture" } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val p = picture
        if (p != null) Image(p, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.None)
        else BasicText(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            style = Type.Body.copy(fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.SemiBold, color = Xc.Muted),
        )
    }
}

/** A server row like the game's list: icon, name, players and ping, then up to two lines of its message. */
@Composable
private fun ServerRow(sv: ServerEntry, info: PingState?, selected: Boolean, still: Boolean, onClick: () -> Unit) {
    val status = (info as? PingState.Done)?.status
    val state = when (info) {
        is PingState.Done -> listOfNotNull(
            status?.let { s -> if (s.online != null && s.max != null) "${s.online} of ${s.max} players" else null },
            "${status?.pingMs} ms",
        ).joinToString(", ")
        PingState.Unreachable -> "Can't reach right now"
        else -> "Checking"
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) Xc.Accent.copy(alpha = 0.16f) else Color.Transparent)
            .pressable(role = Role.Button) { onClick() }.padding(horizontal = 10.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${sv.name}, ${sv.address}, $state" + if (selected) ", selected" else ""
            },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (selected) Xc.Accent else Color.White.copy(alpha = 0.18f)))
        // the live icon first, then the one the game saved (also when the live one is broken)
        PlaceThumb(sv.name, null, listOf(status?.favicon, sv.icon))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BasicText(sv.name, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (status?.online != null && status.max != null)
                    BasicText("${status.online}/${status.max}", style = Type.Small.copy(fontSize = 12.sp, color = Xc.Muted), maxLines = 1)
                if (status != null) BasicText("${status.pingMs} ms", style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pingColor(status.pingMs)), maxLines = 1)
            }
            val lines = status?.let { Motd.lines(it.motd) }.orEmpty().filter { it.isNotEmpty() }
            when {
                lines.isNotEmpty() -> lines.forEach { MotdLine(it, still) }
                info == PingState.Unreachable -> BasicText("${sv.address} · Can't reach right now", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                info == null || info == PingState.Loading -> BasicText("${sv.address} · Checking…", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                else -> BasicText(sv.address, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun pingColor(ms: Long) = when {
    ms < 150 -> Color(0xFF7BD88F)
    ms < 300 -> Color(0xFFE8C96A)
    else -> Color(0xFFE88A7A)
}

/** Letters that stand in for obfuscated (§k) text; all about the same width so the line doesn't jump. */
private const val SCRAMBLE = "ABCDEFGHJKLMNOPQRSTUVWXYZabcdefghjkmnopqrstuvwxyz0123456789"

/** One MOTD line with the server's own colours and styles; obfuscated parts flicker unless motion is reduced. */
@Composable
private fun MotdLine(runs: List<Run>, still: Boolean) {
    val scrambles = runs.any { it.obfuscated }
    val tick by produceState(0, scrambles, still) {
        if (scrambles && !still) while (true) { delay(90); value++ }
    }
    val text = remember(runs, tick) {
        val rnd = kotlin.random.Random(tick * 31 + 7)
        androidx.compose.ui.text.buildAnnotatedString {
            runs.forEach { r ->
                val deco = listOfNotNull(
                    if (r.underlined) androidx.compose.ui.text.style.TextDecoration.Underline else null,
                    if (r.strikethrough) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                )
                withStyle(androidx.compose.ui.text.SpanStyle(
                    color = r.color?.let { Color(0xFF000000 or it.toLong()) } ?: MOTD_GRAY,
                    fontWeight = if (r.bold) FontWeight.Bold else null,
                    fontStyle = if (r.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
                    textDecoration = if (deco.isEmpty()) null else androidx.compose.ui.text.style.TextDecoration.combine(deco),
                )) {
                    append(if (r.obfuscated) r.text.map { if (it.isWhitespace()) it else SCRAMBLE[rnd.nextInt(SCRAMBLE.length)] }.joinToString("") else r.text)
                }
            }
        }
    }
    BasicText(text, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The game's default colour for server messages (§7). */
private val MOTD_GRAY = Color(0xFFAAAAAA)

@Composable
private fun PlaceField(value: String, label: String, hint: String, onChange: (String) -> Unit) {
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = Type.Body.copy(fontSize = 14.sp),
        cursorBrush = SolidColor(Xc.Accent),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.25f))
            .border(1.dp, Surf.Border, RoundedCornerShape(10.dp)).semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 12.dp, vertical = 14.dp)) {
                if (value.isEmpty()) BasicText(hint, style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted))
                inner()
            }
        },
    )
}

/** Before opening a world last played in another version: it can be damaged, so ask. */
@Composable
private fun OldWorldDialog(r: Resolved, version: String, haze: HazeState, cancel: () -> Unit, play: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { cancel() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth(0.8f).glass(haze, 14.dp)
                .pointerInput(Unit) { detectTapGestures { } }.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Open ${r.name}?", style = SectionLabel)
            BasicText("Last played in ${r.worldVersion}. Opening it in $version can damage it. Make a copy in the game first if you want to keep it safe.", style = Type.Body.copy(fontSize = 13.sp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { cancel() }
                XenionButton("Play anyway", Modifier.weight(1f), variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false) { play() }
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

// ------------------------------------------------------------------------------------------------ แผงเลือกเวอร์ชัน / ภาพพื้นหลัง

/** เลือกภาพแบนเนอร์: ภาพของ Xenion, รูปจากเครื่อง (ตัวเลือกรูปของระบบ ไม่ต้องขอสิทธิ์) หรือภาพหน้าจอจากเกม */
@Composable
private fun ArtSheet(vm: LauncherViewModel, haze: HazeState, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val own by produceState(false, vm.bannerRev) { value = withContext(Dispatchers.IO) { BannerArt.file(ctx.filesDir).isFile } }
    val shots by produceState(emptyList<File>()) { value = withContext(Dispatchers.IO) { BannerArt.screenshots(vm.dataDir) } }
    fun apply(work: () -> Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { work() }
            busy = false
            if (ok) { vm.bannerRev++; close() } else vm.notice = "Couldn't open that picture."
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) apply { BannerArt.saveFromUri(ctx, uri) }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { close() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth(0.86f).glass(haze, 14.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Player card picture", style = SectionLabel)
            BasicText("Pick a picture for your player card on Home. It stays on this phone.", style = Type.Small)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item("xenion") {
                    ArtTile("Aqualis", selected = !own, onClick = { apply { BannerArt.reset(ctx); true } }) {
                        DarkStage(Modifier.fillMaxSize())
                    }
                }
                item("photos") {
                    ArtTile("Photos", selected = false, onClick = {
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Box(Modifier.fillMaxSize().background(Surf.Card), contentAlignment = Alignment.Center) {
                            GlyphIcon(Glyph.PLUS, Surf.Text, Modifier.size(18.dp))
                        }
                    }
                }
                items(shots, key = { it.path }) { f ->
                    val thumb by produceState<ImageBitmap?>(null, f) { value = withContext(Dispatchers.IO) { BannerArt.thumb(f)?.asImageBitmap() } }
                    ArtTile("Screenshot", selected = false, onClick = { apply { BannerArt.saveFromFile(ctx, f) } }) {
                        thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
            if (shots.isEmpty()) BasicText("Tip: press F2 in the game to take a screenshot. It will show up here.", style = Type.Small.copy(fontSize = 11.sp))
            if (busy) ExpBar(null)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                XenionButton("Done", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
            }
        }
    }
}

@Composable
private fun ArtTile(label: String, selected: Boolean, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.width(132.dp).height(76.dp).clip(shape).background(Surf.Card)
                .border(if (selected) 2.dp else 1.dp, if (selected) ButtonVariant.EMERALD.top else Surf.Border, shape)
                .pressable(onClick = onClick).semantics { contentDescription = label },
            content = content,
        )
        BasicText(label, style = Type.Small.copy(fontSize = 11.sp, color = if (selected) Surf.Text else Surf.Muted))
    }
}
