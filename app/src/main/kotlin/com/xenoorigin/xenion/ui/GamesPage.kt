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
 * Your games, out in space: each is a planet. The camera is at the shown one, with its details on the
 * panel; drag to turn it, tap another planet (or its small picture) to fly there. A game being
 * downloaded is a planet coming together block by block.
 */
@Composable
fun GamesScreen(vm: LauncherViewModel, haze: GlassBackdrop, space: GameSpace, still: Boolean) {
    val lobby = com.xenoorigin.xenion.ui.world.LocalLobby.current
    val left = Xc.panelLeft
    // all your games stand along the bottom; while one is made or changed, its page takes that room too
    val shelf = vm.newGame == null && !vm.editing
    val room by animateDpAsState(if (shelf) SHELF + 10.dp else 0.dp, if (still) snap() else spring(0.9f, 380f), label = "room")
    Box(Modifier.fillMaxSize().padding(start = if (Xc.nav == NavPlace.SIDE) 0.dp else 14.dp, end = 14.dp, bottom = 12.dp)) {
        if (lobby != null) PlanetSpots(vm, lobby, space, still)
        AnimatedVisibility(shelf, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(200, delayMillis = if (still) 0 else 120)), exit = fadeOut(tween(90))) { Shelf(vm, haze, still) }
        Box(Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd).padding(bottom = room.coerceAtLeast(0.dp)).fillMaxHeight().fillMaxWidth(GAMES_WIDTH).glass(haze, 12.dp)) {
            val making = vm.newGame
            val shown = vm.shownGame
            AnimatedContent(
                Triple(making?.step, if (making == null) shown.id else null, vm.editing && making == null), Modifier.fillMaxSize(),
                transitionSpec = {
                    if (still) fadeIn(tween(120)).togetherWith(fadeOut(tween(90)))
                    else (fadeIn(tween(260, delayMillis = 80)) + slideInHorizontally(spring(0.9f, 320f)) { (if (left) -it else it) / 12 }).togetherWith(fadeOut(tween(110)))
                }, label = "game",
            ) { (step, id, edit) ->
                val g = vm.games.firstOrNull { it.id == id }
                if (step == null && g != null && !edit) GameDetails(vm, g)
                else Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (step != null) NewGameSteps(vm, step) else if (g != null) EditGame(vm, g)
                }
            }
        }
        ImportedSettingsDialog(vm)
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

/** How high the row of games is. */
private val SHELF = 72.dp

/**
 * All your games in one row along the bottom: planet, whole name, version. They share the width when they fit and
 * can be swiped when there are more; the picked one is lit. Tap one to fly there.
 */
@Composable
private fun Shelf(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val games = vm.games
    val at = games.indexOfFirst { it.id == vm.shownGame.id }.coerceAtLeast(0)
    BoxWithConstraints(Modifier.fillMaxWidth().height(SHELF).glass(haze, 12.dp)) {
        val inside = maxWidth - 12.dp; val add = 66.dp
        val each = ((inside - add) / games.size - 4.dp).coerceIn(146.dp, 212.dp)
        val spot = with(LocalDensity.current) { (each + 4.dp).toPx() }
        // the picked one comes to the middle when the row is longer than the screen
        LaunchedEffect(at, games.size, spot) {
            val to = (spot * at - list.layoutInfo.viewportSize.width / 2f + spot / 2f).coerceAtLeast(0f)
            val i = (to / spot).toInt(); val off = (to - i * spot).toInt()
            if (still) list.scrollToItem(i, off) else list.animateScrollToItem(i, off)
        }
        androidx.compose.foundation.lazy.LazyRow(
            Modifier.fillMaxSize(), state = list, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp),
        ) {
            items(games.size, key = { games[it].id }) { i ->
                val g = games[i]
                GameTile(g, i == at, busy = vm.installingId == LauncherViewModel.mainKey(g.version) && !g.ready, vm.planetDraft?.takeIf { i == at } ?: g.planet, Modifier.width(each)) { vm.showGame(g) }
            }
            item(key = "+") {
                Column(
                    Modifier.size(add, 60.dp).clip(soft(14.dp)).pressable { vm.addGame() }.semantics(mergeDescendants = true) { contentDescription = "New game" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(20.dp))
                    BasicText("New game", style = Type.Small.copy(fontSize = 11.sp, color = Xc.Text), maxLines = 1)
                }
            }
        }
    }
}

private val READY = Color(0xFF3BD97F)

@Composable
private fun GameTile(g: Game, on: Boolean, busy: Boolean, planet: PlanetKind, modifier: Modifier, onClick: () -> Unit) {
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "tile")
    val fill = Xc.aBase; val line = Xc.Accent; val shape = soft(14.dp)
    val status = if (g.ready) "Ready" else if (busy) "Downloading" else "Not downloaded"
    Row(
        modifier.height(60.dp).clip(shape).background(fill.copy(alpha = 0.42f * lit)).border(1.5.dp, line.copy(alpha = 0.9f * lit), shape).pressable(role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${g.name}, Minecraft ${g.version.id}, $status" + if (on) ", selected" else "" }.padding(start = 5.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PlanetPicture(planet, on = false, faded = !g.ready, Modifier.size(42.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(g.name, style = Type.Label.copy(fontSize = 12.sp, lineHeight = 15.sp, color = Xc.Text), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (g.ready) Box(Modifier.size(6.dp).clip(CircleShape).background(READY)) else GlyphIcon(Glyph.DOWNLOAD, Xc.Muted, Modifier.size(11.dp))
                BasicText(if (busy) status else g.version.id, style = Type.Small.copy(fontSize = 11.5.sp, color = if (on) Xc.Text else Xc.Muted), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun PlanetPicture(k: PlanetKind, on: Boolean, faded: Boolean, modifier: Modifier) {
    val ring by animateColorAsState(if (on) Xc.Accent else Color.Transparent, tween(180), label = "ring")
    ArtImage(WorldArt.of(k), modifier.border(2.dp, ring, soft(10.dp)).padding(4.dp), alpha = if (faded) 0.45f else 1f)
}

// ------------------------------------------------------------------------------------------------ one game

/** The update's picture is the whole card. At the bottom of it stand the game's name and, brightest of all, Launch. */
@Composable
private fun GameDetails(vm: LauncherViewModel, g: Game) = Box(Modifier.fillMaxSize()) {
    VersionPicture(g.version, Modifier.fillMaxSize())
    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 8.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        if (g.version.test) TestPill()
        Spacer(Modifier.weight(1f))
        if (g.ready) Box(
            Modifier.size(44.dp).pressable { vm.planetDraft = null; vm.editing = true }.semantics { contentDescription = "Change name, text, tags and planet" }, contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xB3050A16)), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PENCIL, Color.White, Modifier.size(16.dp)) } }
    }
    // dark only behind the words, and coming on softly above them
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.30f to Color(0x99050A16), 0.62f to Color(0xD9050A16), 1f to Color(0xF2050A16)))
            .padding(start = 14.dp, end = 14.dp, top = 40.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val f by produceState<LauncherViewModel.GameFacts?>(null, g.id, g.ready, vm.modsRev, vm.launching) { value = if (g.ready) vm.gameFacts(g) else null }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(g.name, style = Type.Title.copy(fontSize = 26.sp, lineHeight = 31.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(factsLine(g, f), style = Type.Small.copy(fontSize = 12.5.sp, color = Color(0xFFD5DEEC)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val about = g.about.ifEmpty { if (g.ready) "" else "Download it once, then play it any time." }
            if (about.isNotEmpty()) BasicText(about, style = Type.Body.copy(fontSize = 12.5.sp, lineHeight = 17.sp, color = Color(0xFFD5DEEC)), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val loading = vm.installingId == LauncherViewModel.mainKey(g.version)
        if (loading) Downloading(vm)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayButton(
                busyWith(vm) ?: when {
                    loading -> "Downloading…"
                    !g.ready -> "Download"
                    else -> ServerModes.launchLabel(vm.serverMode)
                },
                Modifier.weight(1f), enabled = !loading && !vm.launching && busyWith(vm) == null, showIcon = g.ready, height = 52.dp, solid = true,
            ) {
                if (!g.ready) vm.addGame(g.version)
                // a mode with a server of its own always goes there; otherwise on to your worlds
                else { vm.showGame(g); if (ServerModes.joinAddress(vm.serverMode) != null) vm.play() else vm.choosing = true }
            }
            if (g.ready && g.kind != GameKind.VANILLA) Row(
                Modifier.height(52.dp).widthIn(min = 52.dp).clip(soft(12.dp)).background(Color(0x33FFFFFF)).border(1.dp, Color(0x40FFFFFF), soft(12.dp))
                    .pressable { vm.showGame(g); vm.tab = Tab.MODS }.semantics(mergeDescendants = true) { contentDescription = "${f?.mods.of("mod")}. Open the Mods page" }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            ) {
                GlyphIcon(Glyph.MODS, Color.White, Modifier.size(20.dp))
                BasicText(f?.mods?.toString() ?: "–", style = Type.Label.copy(fontSize = 15.sp, color = Color.White), maxLines = 1)
            }
        }
    }
}

/** "Minecraft 26.2 · SMP · 2 worlds · 3 days ago": what it is, then how it has been used. */
internal fun factsLine(g: Game, f: LauncherViewModel.GameFacts?): String = buildList {
    add("Minecraft ${g.version.id}")
    if (g.kind != GameKind.FENIX) add(g.kind.label)
    addAll(g.tags)
    if (f != null) {
        if (f.worlds > 0) add(f.worlds.of("world"))
        add(if (f.lastPlayed > 0) "Played " + playedAgo(f.lastPlayed) else "Not played yet")
    }
}.joinToString(" · ")

private fun Int?.of(thing: String) = if (this == null) "–" else "$this $thing" + if (this == 1) "" else "s"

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
