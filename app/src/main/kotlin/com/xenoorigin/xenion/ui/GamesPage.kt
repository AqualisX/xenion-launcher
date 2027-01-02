package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.key
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.quick.Resolved
import com.xenoorigin.xenion.quick.playedAgo
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.LobbyStage
import com.xenoorigin.xenion.ui.world.PlanetKind
import com.xenoorigin.xenion.ui.world.PlanetScene
import com.xenoorigin.xenion.ui.world.Planets
import com.xenoorigin.xenion.ui.world.WorldArt
import com.xenoorigin.xenion.ui.world.WorldShop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How much of the screen the panel beside the planets takes. */
internal const val GAMES_WIDTH = 0.42f

/** What space shows now (see [GameSpace]). The part of a planet that is there never goes back down during one download. */
@Composable
internal fun rememberSpace(vm: LauncherViewModel): GameSpace {
    val loading = GameVersions.offered().firstOrNull { LauncherViewModel.mainKey(it) == vm.installingId }
    var most by remember(vm.installingId) { mutableStateOf(0f) }
    val now = vm.progress?.fraction ?: 0f
    SideEffect { if (now > most) most = now }
    return GameSpace.of(vm.games, vm.shownGame, vm.newGame, vm.planetDraft, loading, maxOf(most, now))
}

/** Builds the planets that are needed, one after another off the main thread, and hands them to the 3D world. */
@Composable
internal fun SpaceContents(space: GameSpace, stage: LobbyStage) {
    val cache = androidx.compose.ui.platform.LocalContext.current.cacheDir
    SideEffect { stage.world.picked = space.at; stage.world.built = space.built }
    LaunchedEffect(space.planets) {
        // the ones already made first, so nothing blinks while a new one is made
        fun show() { stage.world.planets = space.planets.map { WorldShop.readyPlanet(it) } }
        show()
        for (k in (listOf(space.planets[space.at]) + space.planets).distinct()) if (WorldShop.readyPlanet(k) == null) {
            withContext(Dispatchers.Default) { WorldShop.planet(k) }
            show()
        }
        // and the meteor you fly to when you press Launch
        if (stage.world.meteor == null) stage.world.meteor = withContext(Dispatchers.Default) { WorldShop.meteor(cache) }
    }
}

/**
 * Your games, out in space: each is a planet. They stand in one row of big cards, each on the picture Mojang made for its
 * version; the picked one is larger and its planet is the one behind them. While a game is made or changed its page takes
 * the side, with the planet beside it: drag to turn it. A game being downloaded is a planet coming together block by block.
 */
@Composable
fun GamesScreen(vm: LauncherViewModel, haze: GlassBackdrop, space: GameSpace, still: Boolean) {
    val lobby = com.xenoorigin.xenion.ui.world.LocalLobby.current
    val left = Xc.panelLeft
    val row = vm.newGame == null && !vm.editing
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(row, enter = fadeIn(tween(220, delayMillis = if (still) 0 else 160)), exit = fadeOut(tween(110))) { GameRow(vm, haze, still) }
        AnimatedVisibility(
            !row, enter = fadeIn(tween(240, delayMillis = if (still) 0 else 120)), exit = fadeOut(tween(120)),
        ) {
            Box(Modifier.fillMaxSize().padding(start = if (Xc.nav == NavPlace.SIDE) 0.dp else 14.dp, end = 14.dp, bottom = 12.dp)) {
                if (lobby != null) PlanetSpots(vm, lobby, space, still)
                Box(Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd).fillMaxHeight().fillMaxWidth(GAMES_WIDTH).glass(haze, 12.dp)) {
                    val making = vm.newGame
                    val shown = vm.shownGame
                    AnimatedContent(
                        making?.step to if (making == null) shown.id else null, Modifier.fillMaxSize(),
                        transitionSpec = {
                            if (still) fadeIn(tween(120)).togetherWith(fadeOut(tween(90)))
                            else (fadeIn(tween(260, delayMillis = 80)) + slideInHorizontally(spring(0.9f, 320f)) { (if (left) -it else it) / 12 }).togetherWith(fadeOut(tween(110)))
                        }, label = "game",
                    ) { (step, id) ->
                        val g = vm.games.firstOrNull { it.id == id }
                        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (step != null) NewGameSteps(vm, step) else if (g != null) EditGame(vm, g)
                        }
                    }
                }
            }
        }
        ImportedSettingsDialog(vm)
    }
}

// ------------------------------------------------------------------------------------------------ the row of games

/** What the row says about a game, read from the phone once and again when something changed. */
@Composable
private fun rememberFacts(vm: LauncherViewModel, g: Game): LauncherViewModel.GameFacts? {
    val f by produceState<LauncherViewModel.GameFacts?>(null, g.id, g.ready, vm.modsRev, vm.launching) { value = if (g.ready) vm.gameFacts(g) else null }
    return f
}

@Composable
private fun GameRow(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    // the worlds of the picked game are read, so the bar can say where Play goes
    LaunchedEffect(vm.version.id, vm.launching) { withContext(Dispatchers.IO) { runCatching { vm.refreshPlaces() } } }
    val g = vm.shownGame
    val side = if (Xc.nav == NavPlace.SIDE) 4.dp else 14.dp
    fun play() {
        if (!g.ready) { if (vm.installingId == null) vm.addGame(g.version) else vm.notice = "One download at a time. This one can start after."; return }
        if (vm.launching || busyWith(vm) != null) return
        vm.showGame(g)
        // a world of another version is asked about first, and that is done where the worlds are
        if (ServerModes.joinAddress(vm.serverMode) == null && riskyWorld(vm) != null) vm.choosing = true else vm.play()
    }
    // space gets darker towards the bottom, so the words keep their ground
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color(0x4003050C), 1f to Color(0xB303050C))))
    Column(Modifier.fillMaxSize().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = side + 4.dp, end = 14.dp).height(50.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText("Your games", style = Type.Title.copy(fontSize = 23.sp, lineHeight = 27.sp), maxLines = 1)
                BasicText(if (vm.games.size > 1) "Swipe to choose, tap again to play" else "Tap it to play", style = Type.Small.copy(fontSize = 12.sp, lineHeight = 15.sp, color = Xc.Text.copy(alpha = 0.72f)), maxLines = 1)
            }
            BarPill(Phos.PLUS, "New game", "New game", Modifier.glass(haze, 5.dp)) { vm.addGame() }
        }
        GameCards(vm, still, side, Modifier.weight(1f).fillMaxWidth()) { play() }
        GameBar(vm, haze, g, still, Modifier.fillMaxWidth().padding(start = side, end = 14.dp)) { play() }
    }
}

/** How big the cards are next to each other: the picked one takes the whole height, the others a little less. */
private const val BIG = 1.2f
private const val SMALL = 0.73f
private const val LOWER = 0.865f

/**
 * All your games as big pictures in one row. It follows the finger: the card that comes to the front grows while the one
 * before it shrinks, and it stops at a card. Tap one to bring it to the front, tap that one to play.
 */
@Composable
private fun GameCards(vm: LauncherViewModel, still: Boolean, side: androidx.compose.ui.unit.Dp, modifier: Modifier, play: () -> Unit) {
    val games = vm.games
    val at = games.indexOfFirst { it.id == vm.shownGame.id }.coerceAtLeast(0)
    val scope = rememberCoroutineScope()
    val pos = remember { Animatable(at.toFloat()) }
    var held by remember { mutableStateOf(false) }
    val settle = spring<Float>(0.84f, 240f)
    LaunchedEffect(at, games.size) { if (!held) { if (still) pos.snapTo(at.toFloat()) else pos.animateTo(at.toFloat(), settle) } }
    // they come in one after another
    val come = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { come.animateTo(1f, tween(880, easing = androidx.compose.animation.core.LinearEasing)) }
    fun coming(i: Int): Float { val k = ((come.value * 1.9f - 0.16f * minOf(i, 5)).coerceIn(0f, 1f)); return 1f - (1f - k) * (1f - k) * (1f - k) }
    Layout(
        content = { games.forEachIndexed { i, g -> key(g.id) { GameCard(vm, g, i == at, { (1f - kotlin.math.abs(i - pos.value)).coerceIn(0f, 1f) }) { if (i == at) play() else vm.showGame(g) } } } },
        modifier.pointerInput(games.size) {
            val track = VelocityTracker(); val stride = size.height * SMALL + 12.dp.toPx(); val last = vm.games.lastIndex
            fun end(v: Float) {
                held = false
                val to = (pos.value + v * 0.16f).let { kotlin.math.round(it).toInt() }.coerceIn(0, last)
                scope.launch { if (still) pos.snapTo(to.toFloat()) else pos.animateTo(to.toFloat(), settle, v) }
                vm.games.getOrNull(to)?.let { if (it.id != vm.shownGame.id) vm.showGame(it) }
            }
            detectHorizontalDragGestures(
                onDragStart = { held = true; track.resetTracking(); scope.launch { pos.stop() } },
                onDragEnd = { end((-track.calculateVelocity().x / stride).coerceIn(-12f, 12f)) }, onDragCancel = { end(0f) },
            ) { change, dx ->
                track.addPosition(change.uptimeMillis, change.position); change.consume()
                // past the ends it gives a little, and comes back
                val to = pos.value - dx / stride * if (pos.value < 0f || pos.value > last) 0.35f else 1f
                scope.launch { pos.snapTo(to.coerceIn(-0.3f, last + 0.3f)) }
            }
        },
    ) { cards, c ->
        val p = pos.value; val high = minOf(c.maxHeight, 250.dp.roundToPx()); val gap = 12.dp.toPx(); val pad = side.toPx()
        val wide = cards.indices.map { i -> val f = (1f - kotlin.math.abs(i - p)).coerceIn(0f, 1f); high * (SMALL + (BIG - SMALL) * f) }
        val tall = cards.indices.map { i -> val f = (1f - kotlin.math.abs(i - p)).coerceIn(0f, 1f); high * (LOWER + (1f - LOWER) * f) }
        val from = FloatArray(cards.size); var x = 0f
        for (i in cards.indices) { from[i] = x; x += wide[i] + gap }
        // the picked one stands at the start of the row, unless the end of it is in view before that
        val i0 = p.toInt().coerceIn(0, cards.lastIndex); val i1 = (i0 + 1).coerceAtMost(cards.lastIndex)
        val want = from[i0] + (from[i1] - from[i0]) * (p - i0).coerceIn(0f, 1f) + if (p < 0f) p * high * 0.3f else if (p > cards.lastIndex) (p - cards.lastIndex) * high * 0.3f else 0f
        val scroll = minOf(want, maxOf(0f, x - gap - (c.maxWidth - pad - 14.dp.toPx())) + maxOf(0f, p - cards.lastIndex) * high * 0.3f)
        val put = cards.mapIndexed { i, m -> m.measure(Constraints.fixed(wide[i].toInt(), tall[i].toInt())) }
        layout(c.maxWidth, c.maxHeight) {
            put.forEachIndexed { i, card ->
                card.placeWithLayer((pad + from[i] - scroll).toInt(), (c.maxHeight - card.height) / 2, zIndex = if (i == at) 1f else 0f) {
                    val k = coming(i); alpha = k; translationX = (1f - k) * 70.dp.toPx(); val s = 0.94f + 0.06f * k; scaleX = s; scaleY = s
                }
            }
        }
    }
}

/** A light around the picked card, soft at the edges. [k]: how much of it there is. */
internal fun Modifier.cardLight(color: Color, round: androidx.compose.ui.unit.Dp, k: () -> Float): Modifier = drawWithContent {
    val f = k()
    if (f > 0f) for (i in 1..5) {
        val o = (i * 2.6f).dp.toPx(); val r = round.toPx() + o
        drawRoundRect(color.copy(alpha = (0.17f - i * 0.03f) * f), Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o), CornerRadius(r), Stroke(5.2.dp.toPx()))
    }
    drawContent()
    val w = (1f + f).dp.toPx()
    drawRoundRect(androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.16f), color, f), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(round.toPx() - w / 2), Stroke(w))
}

/** Takes up room only as far as [k] goes, and comes into view with it. */
private fun Modifier.unfold(k: () -> Float): Modifier = layout { m, c ->
    val p = m.measure(c); val f = k()
    layout(p.width, (p.height * f).toInt()) { p.placeWithLayer(0, 0) { alpha = (f * 2f - 1f).coerceIn(0f, 1f) } }
}

private val READY = Color(0xFF6EAAFF)
private val OnCard = Color(0xFFD9E1EF)

/** One game: its version's picture, its name on it, and on the picked one ([front] goes to 1) how it has been used. */
@Composable
private fun GameCard(vm: LauncherViewModel, g: Game, on: Boolean, front: () -> Float, onClick: () -> Unit) {
    val busy = vm.installingId == LauncherViewModel.mainKey(g.version) && !g.ready
    val status = if (g.ready) "Ready" else if (busy) "Downloading" else "Not downloaded"
    val facts = rememberFacts(vm, g)
    val round = 20.dp * Xc.corners.times; val light = Xc.aTop
    Box(
        Modifier.graphicsLayer { alpha = 0.84f + 0.16f * front() }.pressable(role = Role.Tab, onClick = onClick).cardLight(light, round, front).clip(androidx.compose.foundation.shape.RoundedCornerShape(round))
            .semantics(mergeDescendants = true) { contentDescription = "${g.name}, Minecraft ${g.version.id}, $status" + if (on) ", selected" else "" },
    ) {
        VersionPicture(g.version, Modifier.fillMaxSize().graphicsLayer { alpha = if (g.ready) 1f else 0.6f; val s = 1.03f + 0.03f * front(); scaleX = s; scaleY = s })
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.34f to Color.Transparent, 0.66f to Color(0xA6050A16), 1f to Color(0xF2050A16))))
        Row(Modifier.fillMaxWidth().padding(9.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
            if (g.version.test) CardChip("Testing", null)
            Spacer(Modifier.weight(1f))
            if (g.ready) Box(Modifier.graphicsLayer { alpha = (front() * 2f - 1f).coerceIn(0f, 1f) }) { CardChip("Ready", Phos.CHECK) }
            else CardChip(if (busy) vm.progress?.fraction?.let { "${(it * 100).toInt()}%" } ?: "Starting" else null, Phos.DOWNLOAD_SIMPLE)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 13.dp, end = 13.dp, bottom = 11.dp)) {
            BasicText(g.name, style = Type.Title.copy(fontSize = 16.5.sp, lineHeight = 20.sp, color = Color.White), maxLines = if (on) 1 else 2, overflow = TextOverflow.Ellipsis)
            BasicText(if (on) "Minecraft ${g.version.id}" else g.version.id, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 16.sp, color = OnCard), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val used = usedLine(g, facts)
            if (used.isNotEmpty()) BasicText(used, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 17.sp, color = OnCard), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.unfold(front))
            if (g.about.isNotEmpty()) BasicText(g.about, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 16.sp, color = OnCard.copy(alpha = 0.8f)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.unfold(front))
        }
    }
}

/** A few words in a corner of a card, or only their picture. */
@Composable
internal fun CardChip(text: String?, icon: Phos?) = Row(
    Modifier.height(24.dp).clip(soft(9.dp)).background(Color(0xA6050A16)).padding(horizontal = if (text == null) 7.dp else 9.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    if (icon == Phos.CHECK) Box(Modifier.size(13.dp).clip(CircleShape).background(READY), contentAlignment = Alignment.Center) { PhosIcon(icon, Color(0xFF071022), Modifier.size(8.dp)) }
    else if (icon != null) PhosIcon(icon, Color.White, Modifier.size(12.dp))
    if (text != null) BasicText(text, style = Type.Small.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White), maxLines = 1)
}

/** "24 mods · 12 worlds · 2 hours ago" */
internal fun usedLine(g: Game, f: LauncherViewModel.GameFacts?): String = when {
    !g.ready -> "Download it once, then play any time"
    f == null -> ""
    else -> listOfNotNull(
        f.mods.takeIf { it > 0 }?.of("mod"), f.worlds.takeIf { it > 0 }?.of("world"), if (f.lastPlayed > 0) playedAgo(f.lastPlayed) else "Not played yet",
    ).joinToString(" · ")
}

private fun Int.of(thing: String) = "$this $thing" + if (this == 1) "" else "s"

/** A button with its picture and its name, for the bars and the corners out here. */
@Composable
internal fun BarPill(icon: Phos, label: String, said: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) = Row(
    modifier.height(38.dp).clip(soft(12.dp)).background(Xc.faint(0.08f)).border(1.dp, Xc.faint(0.12f), soft(12.dp)).pressable(enabled = enabled, onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = said }.padding(horizontal = 13.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
) {
    PhosIcon(icon, Xc.Text, Modifier.size(15.dp))
    BasicText(label, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
}

/** What to do with the picked game: where Play goes, its worlds, its mods, its words, and Play. */
@Composable
private fun GameBar(vm: LauncherViewModel, haze: GlassBackdrop, g: Game, still: Boolean, modifier: Modifier, play: () -> Unit) {
    val loading = vm.installingId == LauncherViewModel.mainKey(g.version) && !g.ready
    val facts = rememberFacts(vm, g)
    val mode = vm.serverMode.takeIf { ServerModes.joinAddress(it) != null }
    val place = vm.quickResolved.name
    val line = when {
        loading -> vm.progress?.label ?: "Starting…"
        !g.ready -> "Minecraft ${g.version.id} · Not downloaded yet"
        else -> listOfNotNull(
            if (mode != null) "Opens ${mode.name}" else if (place != null) "Opens $place" else "Opens the main menu",
            "FPS Boost on".takeIf { facts?.boost == true && g.kind != GameKind.VANILLA }, facts?.size?.takeIf { it > 0 }?.let(::sizeText),
        ).joinToString(" · ")
    }
    val words: @Composable (Modifier) -> Unit = { m ->
        AnimatedContent(g.id, m, transitionSpec = { fadeIn(tween(if (still) 0 else 200, delayMillis = if (still) 0 else 60)).togetherWith(fadeOut(tween(90))) }, label = "bar") { id ->
            val name = vm.games.firstOrNull { it.id == id }?.name ?: g.name
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(name, style = Type.Title.copy(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(line, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 15.sp, color = Xc.Text.copy(alpha = 0.72f)), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = if (loading) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
                if (loading) ExpBar(vm.progress?.fraction, Modifier.fillMaxWidth())
            }
        }
    }
    val go: @Composable () -> Unit = {
        PlayButton(
            busyWith(vm) ?: if (loading) "Downloading…" else if (!g.ready) "Download" else ServerModes.playLabel(vm.serverMode),
            Modifier.width(if (mode != null) 220.dp else 178.dp), enabled = !loading && !vm.launching && busyWith(vm) == null, showIcon = g.ready, height = 50.dp, solid = true, onClick = play,
        )
    }
    Row(modifier.height(60.dp).glass(haze, 10.dp).padding(5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (Xc.panelLeft) { go(); Spacer(Modifier.width(4.dp)) }
        words(Modifier.weight(1f).padding(start = 11.dp, end = 6.dp))
        if (g.ready) {
            if (mode == null) BarPill(Phos.GLOBE_HEMISPHERE_WEST, "Worlds", "Worlds and servers") { vm.showGame(g); vm.choosing = true }
            if (g.kind != GameKind.VANILLA) BarPill(Phos.PUZZLE_PIECE, "Mods", "Open the Mods page") { vm.showGame(g); vm.tab = Tab.MODS }
            BarPill(Phos.SLIDERS_HORIZONTAL, "Edit", "Change name, text, tags and planet") { vm.planetDraft = null; vm.editing = true }
        }
        if (!Xc.panelLeft) { Spacer(Modifier.width(1.dp)); go() }
    }
}

// ------------------------------------------------------------------------------------------------ the open side

/** Drag anywhere to turn the planet; every planet on screen can be tapped, and from far off they carry their names. */
@Composable
private fun BoxScope.PlanetSpots(vm: LauncherViewModel, lobby: LobbyStage, space: GameSpace, still: Boolean) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var root by remember { mutableStateOf(Size.Zero) }
    val scope = rememberCoroutineScope()
    val turn = remember { Animatable(0f) }
    LaunchedEffect(space.at) { turn.snapTo(0f); lobby.world.planetTurn = 0f }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { c -> origin = c.positionInRoot(); val r = c.findRootCoordinates().size; root = Size(r.width.toFloat(), r.height.toFloat()) }
            .semantics { contentDescription = "The planet of ${vm.shownGame.name}. Drag to turn it." }
            .pointerInput(lobby) {
                val track = VelocityTracker()
                detectDragGestures(
                    onDragStart = { track.resetTracking(); scope.launch { turn.stop() } },
                    onDragEnd = {
                        val v = track.calculateVelocity().x * TURN
                        if (!still) scope.launch { turn.animateDecay(v.coerceIn(-900f, 900f), exponentialDecay(0.9f)) { lobby.world.planetTurn = value } }
                    },
                ) { change, d ->
                    track.addPosition(change.uptimeMillis, change.position)
                    scope.launch { turn.snapTo(turn.value + d.x * TURN); lobby.world.planetTurn = turn.value }
                }
            }
            .pointerInput(space, root, origin) {
                detectTapGestures { tap ->
                    if (root.height <= 0f) return@detectTapGestures
                    val aspect = root.width / root.height; val shot = lobby.world.target
                    // nearest to the camera first: a planet in front covers the ones behind it
                    val near = vm.games.indices.filter { it >= space.at || space.far }.firstOrNull { i ->
                        val (c, r) = planetOnScreen(shot, aspect, i) ?: return@firstOrNull false
                        val d = Offset(c.x * root.width, c.y * root.height) - origin - tap
                        d.getDistance() < r * root.height
                    }
                    if (near != null && (near != space.at || space.far)) { vm.leaveNewGame(); vm.showGame(vm.games[near]) }
                }
            },
    ) {
        if (root.height > 0f) AnimatedVisibility(space.far, enter = fadeIn(tween(300, delayMillis = if (still) 0 else 1100)), exit = fadeOut(tween(90))) {
            val shot = LobbyCamera.fleet(space.planets.size, if (Xc.panelLeft) GAMES_WIDTH * 0.94f else -GAMES_WIDTH * 0.94f)
            Box(Modifier.fillMaxSize()) {
                // every other name stands above its planet, so the far ones don't run into each other
                vm.games.take(6).forEachIndexed { i, g ->
                    planetOnScreen(shot, root.width / root.height, i)?.let { (c, r) ->
                        val half = with(LocalDensity.current) { 60.dp.toPx() }
                        BasicText(
                            g.name, Modifier.offset { IntOffset((c.x * root.width - origin.x - half).toInt(), (if (i % 2 == 0) (c.y + r * 1.25f) * root.height - origin.y else (c.y - r * 1.25f) * root.height - origin.y - 20.dp.toPx()).toInt()) }.width(120.dp),
                            style = Type.Small.copy(color = OnSpace, textAlign = androidx.compose.ui.text.style.TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private const val TURN = 0.22f
private val OnSpace = Color(0xFFF1E8EA)

/** Where planet [i] is on screen (fractions of the width and height) and its size as a fraction of the height. */
private fun planetOnScreen(shot: LobbyCamera.Shot, aspect: Float, i: Int): Pair<Offset, Float>? {
    val p = Planets.place(i)
    val (x, y) = LobbyCamera.onScreen(shot, aspect, p[0], p[1], p[2]) ?: return null
    val up = LobbyCamera.unturn(shot).transform(com.xenoorigin.xenion.ui.skin.Vec3(0f, 1f, 0f))
    val r = Planets.HALF * 1.35f
    val (_, top) = LobbyCamera.onScreen(shot, aspect, p[0] + up[0] * r, p[1] + up[1] * r, p[2] + up[2] * r) ?: return null
    return Offset(x, y) to kotlin.math.abs(y - top)
}

@Composable
internal fun PlanetPicture(k: PlanetKind, on: Boolean, faded: Boolean, modifier: Modifier) {
    val ring by animateColorAsState(if (on) Xc.Accent else Color.Transparent, tween(180), label = "ring")
    ArtImage(WorldArt.of(k), modifier.border(2.dp, ring, soft(10.dp)).padding(4.dp), alpha = if (faded) 0.45f else 1f)
}

// ------------------------------------------------------------------------------------------------ changing one

@Composable
private fun Downloading(vm: LauncherViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(vm.progress?.label ?: "Starting…", style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        ExpBar(vm.progress?.fraction)
    }
}

@Composable
private fun ColumnScope.EditGame(vm: LauncherViewModel, g: Game) {
    var exporting by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    GameForm(vm, g.name, g.about, g.tags, g.planet, save = "Save", back = { vm.editing = false; vm.planetDraft = null }, onSave = { name, about, tags, planet ->
        vm.editGame(g, name, about, tags, planet); vm.editing = false; vm.planetDraft = null
    }) {
        if (g.kind != GameKind.VANILLA) XenionButton("Export", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = vm.exportStatus == null && !vm.launching) { exporting = true }
        if (vm.canRemove(g)) XenionButton(if (removing) "Sure?" else "Remove", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !vm.launching) {
            if (removing) vm.removeGame(g) else removing = true
        }
    }
    vm.exportStatus?.let { BasicText(it, style = Type.Small, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (exporting) ExportDialog(vm, g.version) { exporting = false }
}

/** The words and the look of a game: name, one line of text, up to four tags, and its planet (space shows it as you pick). */
@Composable
private fun ColumnScope.GameForm(vm: LauncherViewModel, name0: String, about0: String, tags0: List<String>, planet0: PlanetKind?, save: String, back: () -> Unit, onSave: (String, String, List<String>, PlanetKind) -> Unit, more: @Composable () -> Unit = {}) {
    var name by remember { mutableStateOf(name0) }
    var about by remember { mutableStateOf(about0) }
    var tags by remember { mutableStateOf(tags0) }
    val planet = vm.planetDraft ?: planet0 ?: PlanetKind.GREEN
    // the name is the title: no line of its own for it
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        RoundIcon(Glyph.LEFT, "Back", back)
        AqField(name, { name = it }, "Name", Modifier.weight(1f), max = GameShelf.NAME_MAX)
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AqField(about, { about = it }, "What is it for?", max = GameShelf.ABOUT_MAX)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            (tags + GameShelf.IDEAS).distinctBy { it.lowercase() }.forEach { t ->
                val on = tags.any { it.equals(t, true) }
                TagChip(t, on, Modifier.pressable(role = Role.Checkbox) { tags = if (on) tags.filterNot { it.equals(t, true) } else GameShelf.tags((tags + t).takeLast(GameShelf.TAGS)) }
                    .semantics { contentDescription = "Tag $t" + if (on) ", on" else "" })
                if (t == tags.lastOrNull()) OwnTag { own -> tags = GameShelf.tags((tags + own).takeLast(GameShelf.TAGS)) }
            }
            if (tags.isEmpty()) OwnTag { own -> tags = GameShelf.tags(listOf(own)) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            PlanetKind.entries.forEach { k ->
                Box(Modifier.size(48.dp).pressable(role = Role.RadioButton) { vm.planetDraft = k }.semantics { contentDescription = "Planet ${k.name.lowercase()}" + if (k == planet) ", picked" else "" }, contentAlignment = Alignment.Center) {
                    PlanetPicture(k, k == planet, faded = false, Modifier.size(46.dp))
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayButton(save, Modifier.weight(1f), enabled = name.isNotBlank() && vm.installingId == null, showIcon = false, height = 46.dp) { onSave(name, about, tags, planet) }
        more()
    }
}

@Composable
private fun TagChip(t: String, on: Boolean, modifier: Modifier = Modifier) {
    val fill by animateColorAsState(if (on) Xc.aBase else Xc.faint(0.08f), tween(160), label = "tag")
    Box(modifier.height(30.dp).clip(soft(9.dp)).background(fill).padding(horizontal = 11.dp), contentAlignment = Alignment.Center) {
        BasicText(t, style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (on) Xc.OnAccent else Xc.Text), maxLines = 1)
    }
}

/** A tag of the player's own words: type it, then Done. */
@Composable
private fun OwnTag(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Box(Modifier.height(30.dp).widthIn(min = 76.dp).clip(soft(9.dp)).border(1.dp, Xc.faint(0.16f), soft(9.dp)).padding(horizontal = 11.dp), contentAlignment = Alignment.CenterStart) {
        if (text.isEmpty()) BasicText("Your own", style = Type.Small.copy(fontSize = 12.sp))
        BasicTextField(
            text, { text = it.take(GameShelf.TAG_MAX) }, Modifier.width(76.dp).semantics { contentDescription = "Your own tag" }, singleLine = true,
            textStyle = Type.Small.copy(fontSize = 12.sp, color = Xc.Text), cursorBrush = SolidColor(Xc.Accent), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) { onAdd(text); text = "" } }),
        )
    }
}

@Composable
internal fun RoundIcon(glyph: Glyph, description: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).pressable(onClick = onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(Xc.faint(0.08f)), contentAlignment = Alignment.Center) { GlyphIcon(glyph, Xc.Text, Modifier.size(16.dp)) }
    }
}

// ------------------------------------------------------------------------------------------------ a new game

@Composable
internal fun StepTitle(text: String, back: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoundIcon(Glyph.LEFT, "Back", back)
        BasicText(text, style = Type.Title.copy(fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The steps to a new game; the planet it becomes is already there beside the panel. */
@Composable
private fun ColumnScope.NewGameSteps(vm: LauncherViewModel, step: NewGame.Step) {
    // the last one stays readable while the panel fades to the next
    val kept = remember { vm.newGame } ?: return
    val now = vm.newGame ?: kept
    val v = now.version
    fun go(s: NewGame.Step, kind: GameKind = now.kind) { vm.newGame = now.copy(step = s, kind = kind) }
    when (step) {
        NewGame.Step.VERSION -> {
            StepTitle("New game") { vm.leaveNewGame() }
            // all of them in view at once, each on its own picture: the newest across the top, the others in pairs below
            val all = GameVersions.offered().reversed()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(all.take(1)) + all.drop(1).chunked(2)).forEach { pair ->
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { gv -> VersionTile(gv, vm.isDownloaded(gv), Modifier.weight(1f)) { vm.addGame(gv) } }
                    }
                }
            }
        }
        NewGame.Step.LOADING -> {
            StepTitle("Minecraft ${v?.id}") { vm.leaveNewGame() }
            Spacer(Modifier.weight(1f))
            Downloading(vm)
            BasicText("You can look around while this downloads.", style = Type.Small)
        }
        NewGame.Step.KIND -> {
            StepTitle("What should it be?") { vm.leaveNewGame() }
            Options {
                GameKind.entries.forEach { k ->
                    val had = k == GameKind.VANILLA && vm.games.any { it.kind == GameKind.VANILLA && it.version == v }
                    Option(k.label, if (had) "You have this one." else k.about, { KindMark(k) }, enabled = !had) {
                        if (k == GameKind.PACK || k == GameKind.IMPORTED) go(NewGame.Step.BRING, k) else go(NewGame.Step.DETAILS, k)
                    }
                }
            }
        }
        NewGame.Step.BRING -> BringGame(vm, now.kind) { go(NewGame.Step.KIND) }
        NewGame.Step.DETAILS -> {
            if (v == null) return
            val first = vm.games.none { it.version == v && it.kind == GameKind.FENIX && it.ready }
            val space = rememberSpace(vm)
            GameForm(vm, if (now.kind == GameKind.VANILLA) "Vanilla ${v.id}" else if (first) v.name else "", "", emptyList(), space.planets[space.at], save = "Create", back = { vm.planetDraft = null; go(NewGame.Step.KIND) }, onSave = { name, about, tags, planet ->
                vm.makeGame(v, now.kind, name, about, tags, planet)
            })
            if (vm.installingId != null) Downloading(vm)
        }
    }
}

/** A version to pick: its picture from edge to edge, with the name on it. */
@Composable
private fun VersionTile(v: GameVersion, here: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val about = "Minecraft ${v.id}" + if (v.test) " · Testing" else ""
    Box(modifier.fillMaxHeight().clip(soft(12.dp)).pressable(onClick = onClick).semantics(mergeDescendants = true) { contentDescription = "${v.name}. $about" + if (here) "" else ", not downloaded" }) {
        VersionPicture(v, Modifier.fillMaxSize(), side = ModCovers.WIDE)
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.30f to Color.Transparent, 1f to Color(0xD9050A16))))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 8.dp)) {
            BasicText(v.name, style = Type.Title.copy(fontSize = 15.sp, lineHeight = 19.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(about, style = Type.Small.copy(fontSize = 12.sp, color = Color(0xFFE2E8F3)), maxLines = 1)
        }
        if (!here) Box(Modifier.align(Alignment.TopEnd).padding(7.dp).size(28.dp).clip(CircleShape).background(Color(0xB3050A16)), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.DOWNLOAD, Color.White, Modifier.size(14.dp)) }
    }
}

/** A modpack or a game from another launcher: from Modrinth, a folder or a file. */
@Composable
private fun ColumnScope.BringGame(vm: LauncherViewModel, kind: GameKind, back: () -> Unit) {
    val folder = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { if (it != null) vm.importGame(it, tree = true) }
    val file = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { if (it != null) vm.importGame(it, tree = false) }
    val zips = arrayOf("application/zip", "application/x-modrinth-modpack+zip", "application/octet-stream")
    StepTitle(kind.label, back)
    val busy = vm.importStatus
    if (busy != null) {
        Spacer(Modifier.weight(1f))
        BasicText(busy, style = Type.Small, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        ExpBar(null)
        return
    }
    Options {
        if (kind == GameKind.PACK) {
            Option("Find one", "Modpacks on Modrinth.", { Mark(Glyph.SEARCH) }) { vm.leaveNewGame(); vm.openPacks(PackKind.MODPACK) }
            Option("Open a file", "A .mrpack or .zip on this phone.", { Mark(Glyph.FOLDER) }) { file.launch(zips) }
        } else {
            Option("Pick its folder", "PojavLauncher, Amethyst, Zalith, FCL or any .minecraft folder.", { Mark(Glyph.FOLDER) }) { folder.launch(null) }
            Option("Open a .zip", "For launchers that keep the game in Android/data: export it there first.", { Mark(Glyph.DOWNLOAD) }) { file.launch(zips) }
        }
    }
}

@Composable
private fun ColumnScope.Options(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)

@Composable
private fun Option(title: String, text: String, picture: @Composable () -> Unit, enabled: Boolean = true, end: @Composable () -> Unit = {}, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(soft(12.dp)).background(Xc.faint(0.05f)).pressable(enabled = enabled, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$title. $text" }.padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        picture()
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Type.Label.copy(fontSize = 15.sp, color = if (enabled) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(text, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        end()
    }
}

@Composable
private fun Mark(g: Glyph) = Box(Modifier.size(40.dp).clip(soft(10.dp)).background(Xc.faint(0.07f)), contentAlignment = Alignment.Center) { GlyphIcon(g, Xc.Text, Modifier.size(20.dp)) }

@Composable
private fun KindMark(k: GameKind) = when (k) {
    GameKind.FENIX -> Box(Modifier.size(40.dp).clip(soft(10.dp)).background(Xc.faint(0.07f)), contentAlignment = Alignment.Center) { XenionMark(26.dp) }
    GameKind.VANILLA -> Mark(Glyph.PLANET)
    GameKind.PACK -> Mark(Glyph.PROFILES)
    GameKind.IMPORTED -> Mark(Glyph.DOWNLOAD)
}
