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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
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
    var clientMods by remember { mutableStateOf(false) }
    var places by remember { mutableStateOf(false) }
    var oldWorld by remember { mutableStateOf<Resolved?>(null) }
    // the game changes saves/ and servers.dat, so read them again for each version and after each game
    LaunchedEffect(vm.version.id, vm.launching) { withContext(Dispatchers.IO) { runCatching { vm.refreshPlaces() } } }

    Box(Modifier.fillMaxSize()) {
        // you, standing in the world
        LobbyPlayer(vm, showSkin && !clientMods && !places && oldWorld == null, still)
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
            val side = (maxWidth * 0.32f).coerceIn(230.dp, 300.dp)
            Entrance(1, still, Modifier.align(Alignment.TopStart).width(side)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModeSwitch(vm, Modifier)
                    if (showSkin) AccountReminder(vm, haze, Modifier.fillMaxWidth())
                }
            }
            Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconChip(Glyph.MODS, "Client mods") { clientMods = true }
                IconChip(Glyph.STATS, "Stats") { vm.tab = Tab.STATS }
            }
            // the full list of places covers these, so they step out while it is open
            if (!places) Entrance(2, still, Modifier.align(Alignment.BottomStart)) { SocialBar(vm, haze) }
            if (!places) Entrance(3, still, Modifier.align(Alignment.BottomEnd).width(side)) {
                PlayPanel(vm, haze, Modifier.fillMaxWidth(), onAll = { places = true }) {
                    val r = vm.quickResolved
                    // a world last played in another version can be damaged by this one: ask first
                    if (ServerModes.joinAddress(vm.serverMode) == null && r.target is QuickTarget.World &&
                        r.worldVersion != null && r.worldVersion != vm.version.id && vm.selected.state == InstallState.INSTALLED) oldWorld = r
                    else vm.play()
                }
            }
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

// ------------------------------------------------------------------------------------------------ the lobby

/**
 * You, standing in the lobby world (drawn behind the page by [com.xenoorigin.xenion.ui.world.LobbyWorld]):
 * your name over your head, and a spot round you that takes the finger: drag to turn, tap to change
 * how you stand. The spot follows where the camera shows you.
 */
@Composable
private fun LobbyPlayer(vm: LauncherViewModel, showSkin: Boolean, still: Boolean) {
    val lobby = com.xenoorigin.xenion.ui.world.LocalLobby.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    var root by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { c ->
            origin = c.positionInRoot()
            val r = c.findRootCoordinates().size
            root = androidx.compose.ui.geometry.Size(r.width.toFloat(), r.height.toFloat())
        },
    ) {
        // where the camera shows your feet and the top of your head, in this box
        val shot = com.xenoorigin.xenion.ui.world.LobbyCamera.HOME
        val f = com.xenoorigin.xenion.ui.world.Grove.FEET
        val aspect = if (root.height > 0f) root.width / root.height else 2f
        fun at(y: Float): Offset? = com.xenoorigin.xenion.ui.world.LobbyCamera.onScreen(shot, aspect, f[0], y, f[2])
            ?.let { (x, yy) -> if (root.width > 0f) Offset(x * root.width - origin.x, yy * root.height - origin.y) else null }
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val feet = at(f[1]) ?: Offset(w / 2f, h * 0.7f)
        val head = at(f[1] + 36f) ?: Offset(w / 2f, h * 0.35f)
        val tall = (feet.y - head.y).coerceAtLeast(with(density) { 90.dp.toPx() })
        val acc = vm.accounts.activeAccount
        var standShown by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(standShown) { if (standShown != null) { delay(1400); standShown = null } }
        with(density) {
            if (showSkin) Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset((head.x - 60.dp.toPx()).toInt(), (head.y - 30.dp.toPx()).toInt()) }
                    .width(120.dp),
                contentAlignment = Alignment.Center,
            ) { NameTag(acc?.name ?: "Player") }
            // the spot that takes the finger, round where you stand
            if (showSkin) Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset((feet.x - tall * 0.45f).toInt(), (feet.y - tall).toInt()) }
                    .size((tall * 0.9f).toDp(), (tall + 8.dp.toPx()).toDp())
                    .semantics {
                        contentDescription = "Player model. Tap to see your look up close, hold to change how you stand, drag to turn."
                        onClick(label = "See up close") { vm.tab = Tab.SKINS; true }
                        onLongClick(label = "Change stand") { standShown = vm.nextStand(); true }
                    }
                    .pointerInput(lobby) {
                        detectTapGestures(onLongPress = { standShown = vm.nextStand() }) { vm.tab = Tab.SKINS }
                    }
                    .pointerInput(lobby) {
                        var speed = 0f; var last = 0L
                        detectHorizontalDragGestures(
                            onDragStart = { lobby?.grab(); speed = 0f; last = System.currentTimeMillis() },
                            onDragEnd = { lobby?.letGo(if (System.currentTimeMillis() - last > 80L) 0f else speed) },
                            onDragCancel = { lobby?.letGo(0f) },
                        ) { _, dx ->
                            lobby?.turn(dx)
                            val now = System.currentTimeMillis(); val dt = (now - last).coerceAtLeast(1L)
                            speed = speed * 0.4f + (dx * 0.5f * 1000f / dt) * 0.6f; last = now
                        }
                    },
            )
            val label = standShown ?: if (!vm.standHintSeen && showSkin) "Hold to change how you stand" else null
            androidx.compose.animation.AnimatedVisibility(
                label != null,
                Modifier.offset { androidx.compose.ui.unit.IntOffset((feet.x - 110.dp.toPx()).toInt(), (feet.y + 10.dp.toPx()).toInt()) }.width(220.dp),
                enter = fadeIn(tween(140)), exit = fadeOut(tween(260)),
            ) {
                var last by remember { mutableStateOf("") }
                label?.let { last = it }
                Box(contentAlignment = Alignment.Center) {
                    BasicText(
                        last, style = Type.Small.copy(fontSize = 12.sp, color = OnStage.text, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(OnStage.bg).padding(horizontal = 12.dp, vertical = 5.dp)
                            .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

/** Bottom left: open Friends, and your own chip (head, name, "You") that opens Accounts. */
@Composable
private fun SocialBar(vm: LauncherViewModel, haze: HazeState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.height(48.dp).glass(haze, 8.dp).pressable(role = Role.Button) { vm.tab = Tab.FRIENDS }
                .semantics(mergeDescendants = true) { contentDescription = "Friends. Opens Friends." }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlyphIcon(Glyph.PEOPLE, Xc.Muted, Modifier.size(18.dp))
            BasicText("Friends", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
        }
        val acc = vm.accounts.activeAccount
        val name = acc?.name ?: "Add account"
        Row(
            Modifier.height(48.dp).glass(haze, 8.dp).pressable(role = Role.Button) { vm.tab = Tab.SKINS }
                .semantics(mergeDescendants = true) { contentDescription = "$name, you. Opens Accounts." }.padding(start = 7.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            com.xenoorigin.xenion.ui.skin.SkinFaceImage(
                com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl), acc?.uuid, vm.gameDir,
                Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)), refresh = vm.installedRev to vm.skinRev,
            )
            Column {
                BasicText(name, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                BasicText("You", style = Type.Small.copy(fontSize = 11.sp, color = Xc.Muted))
            }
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

private enum class Side { SOLO, MULTI }

/**
 * Bottom right: Singleplayer / Multiplayer, your worlds or servers (the two most recent; All opens the
 * full list), the big Play button and, in small print, the version you will play (tap for Versions).
 * A mode with its own server always goes there, so it shows just its name.
 */
@Composable
private fun PlayPanel(vm: LauncherViewModel, haze: HazeState, modifier: Modifier, onAll: () -> Unit, onPlay: () -> Unit) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    val game = VersionLabel.gameVersion(p.versionId)
    val fixed = ServerModes.joinAddress(vm.serverMode) != null
    val target = vm.quickResolved.target
    var side by remember { mutableStateOf(if (target is QuickTarget.Server) Side.MULTI else Side.SOLO) }
    Column(modifier.dashCard(haze), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (fixed) {
            BasicText(vm.serverMode.name, style = Type.Title.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold))
            BasicText(vm.serverMode.tagline, style = Type.Small.copy(fontSize = 12.sp), maxLines = 2)
        } else {
            LobbyTabs(side) { side = it }
            val servers = (vm.quickServers as? ServerRead.Ok)?.servers.orEmpty()
            Column(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (side == Side.SOLO) {
                    val worlds = vm.quickWorlds.sortedByDescending { it.lastPlayed }.take(2)
                    if (worlds.isEmpty()) EmptyPlace(Glyph.FOLDER, "No worlds yet", "Play once and make one in the game")
                    worlds.forEach { w ->
                        val t = QuickTarget.World(w.folder)
                        LobbyPlace(w.name, "Last played ${playedAgo(w.lastPlayed)}", target == t, { PlaceThumb(w.name, w.icon, emptyList(), 34.dp, describe = false) }) {
                            vm.selectQuickTarget(if (target == t) QuickTarget.MainMenu else t)
                        }
                    }
                } else {
                    val list = servers.take(2)
                    if (list.isEmpty()) EmptyPlace(Glyph.PEOPLE, "No servers yet", "Add one to start playing")
                    list.forEach { sv ->
                        val t = QuickTarget.Server(sv.address)
                        LobbyPlace(sv.name, sv.address, target == t, { PlaceThumb(sv.name, null, listOf(sv.icon), 34.dp, describe = false) }) {
                            vm.selectQuickTarget(if (target == t) QuickTarget.MainMenu else t)
                        }
                    }
                }
            }
        }
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.fillMaxWidth())
        val place = vm.quickResolved.name
        PlayButton(
            when {
                vm.launching && vm.launchStatus != null -> "Starting…"
                vm.checkingMods -> "Checking mods…"
                vm.importStatus != null -> "Importing…"
                enabled -> ServerModes.playLabel(vm.serverMode, place); p.state == InstallState.INSTALLING -> "Installing…"; else -> "Install"
            },
            Modifier.fillMaxWidth().playGlow(enabled && !vm.launching, still = PixelFx.reducedMotion),
            enabled = p.state != InstallState.INSTALLING && !vm.launching && !vm.checkingMods && vm.importStatus == null,
            showIcon = enabled, height = 48.dp,
        ) { onPlay() }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val line = when (p.state) {
                InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                InstallState.NOT_INSTALLED -> "Not installed"
                else -> null
            }
            BasicText(
                "Minecraft $game" + (if (p.loader == "Fabric") " · Fabric" else "") + (line?.let { " · $it" } ?: ""),
                style = Type.Small.copy(fontSize = 11.sp, color = Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).pressable(role = Role.Button) { vm.tab = Tab.PROFILES }
                    .semantics { contentDescription = "Minecraft $game. Tap for versions." }.padding(vertical = 6.dp),
            )
            if (!fixed) BasicText(
                "All  ›", style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Xc.Text),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { onAll() }
                    .semantics { contentDescription = "All worlds and servers" }.padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/** Singleplayer | Multiplayer: two equal halves in a pill; the picked half slides across, filled with the accent. */
@Composable
private fun LobbyTabs(side: Side, onPick: (Side) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(17.dp)).background(Xc.faint(0.06f)).padding(3.dp)) {
        val half = maxWidth / 2
        val x by animateDpAsState(if (side == Side.SOLO) 0.dp else half, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 500f), label = "tab")
        Box(Modifier.offset(x = x).width(half).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(Xc.aBase))
        Row(Modifier.fillMaxSize()) {
            listOf(Side.SOLO to "Singleplayer", Side.MULTI to "Multiplayer").forEach { (k, label) ->
                val on = side == k
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).pressable(role = Role.Tab) { onPick(k) }
                        .semantics { contentDescription = label + if (on) ", selected" else "" },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(label, style = Type.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Xc.Muted), maxLines = 1)
                }
            }
        }
    }
}

/** A world or server in the play panel; the picked one is lit with the accent. Tap again to unpick. */
@Composable
private fun LobbyPlace(title: String, subtitle: String, selected: Boolean, thumb: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (selected) Xc.Accent.copy(alpha = 0.18f) else Xc.faint(0.05f))
            .border(1.dp, if (selected) Xc.Accent.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(12.dp))
            .pressable(role = Role.Button) { onClick() }.padding(6.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $subtitle" + if (selected) ", picked" else "" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        thumb()
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(subtitle, style = Type.Small.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyPlace(glyph: Glyph, title: String, hint: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Xc.faint(0.06f)).border(1.dp, Xc.faint(0.08f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, Xc.Muted, Modifier.size(20.dp))
        }
        Column {
            BasicText(title, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
            BasicText(hint, style = Type.Small.copy(fontSize = 11.sp, lineHeight = 13.sp), maxLines = 2)
        }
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
