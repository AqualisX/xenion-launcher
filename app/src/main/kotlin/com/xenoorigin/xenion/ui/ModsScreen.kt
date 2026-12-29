package com.xenoorigin.xenion.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.mods.ModGuard.Verdict
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.world.Exhibit
import com.xenoorigin.xenion.ui.world.Gallery
import com.xenoorigin.xenion.ui.world.Hall
import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.LobbyStage
import com.xenoorigin.xenion.ui.world.WorldShop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private val Good = Color(0xFF6FCF8E)
private val Bad = Color(0xFFFF9C9C)
private val Warn = Color(0xFFFFD27A)

/** Hands the 3D world what the open hall shows, and fetches the pictures round where you stand. */
@Composable
internal fun HallContents(vm: LauncherViewModel, stage: LobbyStage) {
    val room = vm.room; val h = room.hall; val ctx = LocalContext.current
    val here = vm.tab == Tab.MODS
    LaunchedEffect(Unit) {
        // a while after the app opens, so it never slows that down; sooner when the page is opened first
        if (!here) delay(2500)
        for (x in (listOf(h) + Hall.entries).distinct()) withContext(Dispatchers.Default) { WorldShop.ground(x, ctx.cacheDir) }.let { stage.world.halls[x.ordinal].ground = it }
    }
    if (!here) return
    val pieces = room.pieces; val chosen = room.chosen; val showing = room.showing
    val show = stage.world.halls[h.ordinal]
    val was = remember { HashMap<Hall, String>() }
    SideEffect {
        if (was.put(h, showing) != showing) { show.exhibits = shown(h, pieces); show.list++; if (stage.world.hall != h) show.glide.put(chosen.toFloat()) }
        show.chosen = chosen; show.working = vm.working != null && vm.working == room.piece?.id
        if (!show.glide.held) show.glide.aim = chosen.toFloat()
    }
    LaunchedEffect(room.cheers) { if (room.cheers > 0) show.cheers++ }
    LaunchedEffect(h, room.yours, vm.hallVersion()) { if (!room.yours) room.shelf.look() }
    LaunchedEffect(h, vm.modsRev, vm.hallGame?.id) { vm.readOwn(h) }
    LaunchedEffect(showing, pieces, chosen / 3) {
        show.exhibits = shown(h, pieces)
        val few = Dispatchers.IO.limitedParallelism(4)
        (chosen - 3..chosen + 10).filter { it in pieces.indices && Showpieces.cached(h, pieces[it]) == null }.sortedBy { abs(it - chosen) }.forEach { i ->
            launch {
                val made = withContext(few) { runCatching { Showpieces.make(h, pieces[i], ctx) }.getOrNull() } ?: return@launch
                show.exhibits = show.exhibits.toMutableList().also { l -> if (l.getOrNull(i)?.id == pieces[i].id) l[i] = Exhibit(pieces[i].id, made, Showpieces.shape(pieces[i])) }
            }
        }
    }
    LaunchedEffect(chosen, pieces.size, room.yours) { if (!room.yours && chosen > pieces.size - 9) room.shelf.more() }
}

private fun shown(h: Hall, l: List<Piece>) = l.map { Exhibit(it.id, Showpieces.cached(h, it), Showpieces.shape(it)) }

/**
 * Mods, texture packs, shaders and modpacks, each kind in a hall of its own above the clouds. Swipe to
 * go along; the one you stand before is described below it, and the panel lists them all.
 */
@Composable
fun ModsScreen(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    val lobby = com.xenoorigin.xenion.ui.world.LocalLobby.current
    val left = Xc.panelLeft; val room = vm.room
    Box(Modifier.fillMaxSize().padding(start = if (Xc.nav == NavPlace.SIDE && left) 0.dp else 14.dp, end = 14.dp, bottom = 12.dp)) {
        val open = Modifier.align(if (left) Alignment.CenterEnd else Alignment.CenterStart).fillMaxHeight().fillMaxWidth(1f - GAMES_WIDTH - 0.02f)
        Box(open) {
            if (lobby != null) HallSpots(vm, lobby)
            Caption(vm, haze, still, Modifier.align(Alignment.BottomCenter))
        }
        Column(
            Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(GAMES_WIDTH).glass(haze, 12.dp).padding(start = 14.dp, end = 14.dp, top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedContent(
                room.step, Modifier.fillMaxSize(),
                transitionSpec = {
                    val on = if (targetState == Showroom.Step.LIST) -1 else 1
                    if (still) fadeIn(tween(120)).togetherWith(fadeOut(tween(90)))
                    else (fadeIn(tween(240, delayMillis = 60)) + slideInHorizontally(spring(0.9f, 340f)) { on * it / 10 }).togetherWith(fadeOut(tween(100)))
                }, label = "step",
            ) { step ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (step) {
                        Showroom.Step.LIST -> { HallTabs(vm); ListHead(vm); PieceList(vm, still) }
                        Showroom.Step.VERSIONS -> Versions(vm)
                        Showroom.Step.GAMES -> WhichGame(vm)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ the open side

/** Swipe to go along the hall; a tap on something further back goes there. */
@Composable
private fun BoxScope.HallSpots(vm: LauncherViewModel, lobby: LobbyStage) {
    val room = vm.room
    var origin by remember { mutableStateOf(Offset.Zero) }
    var root by remember { mutableStateOf(Size.Zero) }
    val now = room.piece
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { c -> origin = c.positionInRoot(); val r = c.findRootCoordinates().size; root = Size(r.width.toFloat(), r.height.toFloat()) }
            .semantics { contentDescription = if (now == null) "Nothing here" else "${now.title}, ${room.chosen + 1} of ${room.pieces.size}. Swipe for the next." }
            .pointerInput(lobby) {
                val track = VelocityTracker(); val step = 180.dp.toPx()
                fun glide() = lobby.world.halls[room.hall.ordinal].glide
                fun land(at: Float) { glide().held = false; room.choose(at.roundToInt()); glide().aim = room.chosen.toFloat() }
                detectHorizontalDragGestures(
                    onDragStart = { track.resetTracking(); glide().run { aim = at; held = true } },
                    onDragEnd = { land(glide().aim + (-track.calculateVelocity().x / step * 0.22f).coerceIn(-3f, 3f)) },
                    onDragCancel = { land(glide().aim) },
                ) { change, dx ->
                    track.addPosition(change.uptimeMillis, change.position)
                    // a little way past the ends, so it feels like there is one
                    val g = glide(); g.aim = (g.aim - dx / step).coerceIn(-0.3f, maxOf(0, room.pieces.size - 1) + 0.3f)
                    room.choose(g.aim.roundToInt())
                }
            }
            .pointerInput(lobby, root, origin) {
                detectTapGestures { tap ->
                    if (root.height <= 0f) return@detectTapGestures
                    val aspect = root.width / root.height; val g = lobby.world.halls[room.hall.ordinal].glide
                    val shot = Gallery.shot(room.hall, g.at, lobby.world.target.shift); val at = room.chosen
                    val hit = (at..minOf(at + 6, room.pieces.size - 1)).firstOrNull { i ->
                        val p = Gallery.place(room.hall, i.toFloat())
                        val (x, y) = LobbyCamera.onScreen(shot, aspect, p[0], p[1], p[2]) ?: return@firstOrNull false
                        val (_, top) = LobbyCamera.onScreen(shot, aspect, p[0], p[1] + 17f, p[2]) ?: return@firstOrNull false
                        (Offset(x * root.width, y * root.height) - origin - tap).getDistance() < abs(y - top) * root.height
                    }
                    if (hit != null) room.choose(hit)
                }
            },
    )
}

/** What you stand before: its name, what it is, and what to do with it. */
@Composable
private fun Caption(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean, modifier: Modifier) {
    val room = vm.room; val p = room.piece ?: return
    var sure by remember(p.id, room.yours) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().glass(haze, 12.dp).padding(start = 16.dp, end = 10.dp, top = 9.dp, bottom = 7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var last by remember { mutableStateOf(room.chosen) }
            val way = if (room.chosen >= last) 1 else -1
            SideEffect { last = room.chosen }
            AnimatedContent(
                p, Modifier.weight(1f), contentKey = { it.id },
                transitionSpec = { if (still) fadeIn(tween(90)).togetherWith(fadeOut(tween(60))) else (fadeIn(tween(200)) + slideInHorizontally(tween(260)) { way * it / 9 }).togetherWith(fadeOut(tween(90))) }, label = "name",
            ) { x ->
                // one height for all of them, so the card doesn't jump as you go along; a long name takes two smaller lines
                Column(Modifier.fillMaxWidth().height(48.dp), verticalArrangement = Arrangement.Center) {
                    val long = x.title.length > 17
                    BasicText(x.title, style = Type.Title.copy(fontSize = if (long) 14.sp else 20.sp, lineHeight = if (long) 16.sp else 25.sp), maxLines = if (long) 2 else 1, overflow = TextOverflow.Ellipsis)
                    BasicText(x.by, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            val busy = vm.working != null
            val have = p.hit?.let { room.has(room.hall, it.id) } == true
            val id = p.hit?.id ?: p.own?.projectId
            if (id != null && p.own?.game == null && !(p.own?.builtIn == true)) XenionButton("Versions", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !busy) { vm.openVersions(p) }
            when {
                p.own?.game != null -> PlayButton("Open", Modifier.width(104.dp), showIcon = false, height = 42.dp) { vm.showGame(p.own.game); vm.tab = Tab.GAMES }
                p.own?.builtIn == true -> {}
                p.own != null -> XenionButton(if (sure) "Sure?" else "Remove", variant = if (sure) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !busy) {
                    if (sure) vm.removeOwn(room.hall, p) else sure = true
                }
                have -> Row(Modifier.height(42.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlyphIcon(Glyph.CHECK, Good, Modifier.size(16.dp)); BasicText("Installed", style = Type.Label.copy(fontSize = 14.sp, color = Good))
                }
                else -> PlayButton(if (vm.working == p.id) "Adding…" else "Install", Modifier.width(118.dp), enabled = !busy, showIcon = false, height = 42.dp) { vm.install(p) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val status = vm.workStatus
            val (text, colour) = when {
                status.isNotEmpty() -> status to if (status.startsWith("Couldn't")) Bad else Xc.Text
                // ours comes with the app, so of course Modrinth doesn't have it
                p.own?.verdict != null && (!p.own.builtIn || p.own.verdict == Verdict.DANGEROUS) -> verdict(p.own.verdict)
                room.hall == Hall.SHADERS && p.hit != null -> "Heavy on FPS. ${p.about}" to Xc.Text.copy(alpha = 0.8f)
                else -> p.about to Xc.Text.copy(alpha = 0.8f)
            }
            BasicText(text, Modifier.weight(1f).heightIn(min = 38.dp).semantics { if (status.isNotEmpty()) liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(fontSize = 12.5.sp, lineHeight = 18.sp, color = colour), maxLines = 2, overflow = TextOverflow.Ellipsis)
            RoundIcon(Glyph.LEFT, "Previous") { room.choose(room.chosen - 1) }
            RoundIcon(Glyph.RIGHT, "Next") { room.choose(room.chosen + 1) }
        }
    }
    // what happened is told until you go on to something else
    LaunchedEffect(room.hall, room.yours) { if (vm.working == null) vm.workStatus = "" }
    LaunchedEffect(p.id) { if (vm.working == null && vm.workStatus.isNotEmpty()) { delay(1500); if (vm.working == null) vm.workStatus = "" } }
}

private fun verdict(v: Verdict): Pair<String, Color> = when (v) {
    Verdict.VERIFIED -> "Same file as on Modrinth, no malware signs." to Good
    Verdict.CLEAN -> "Not on Modrinth. No malware signs found." to Xc.Muted
    Verdict.ALLOWED -> "Not on Modrinth. You chose to keep it." to Xc.Muted
    Verdict.SUSPICIOUS -> "Not on Modrinth, and it does unusual things. Check where it came from." to Warn
    Verdict.DANGEROUS -> "Matches known malware." to Bad
}

// ------------------------------------------------------------------------------------------------ the panel

@Composable
private fun HallTabs(vm: LauncherViewModel) {
    val room = vm.room
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Hall.entries.forEach { h -> WordTab(h.label, h == room.hall, 17) { room.open(h) } }
    }
}

/** A word to tap; the open one is bright, with a short line under it. */
@Composable
private fun WordTab(text: String, on: Boolean, size: Int, onClick: () -> Unit) {
    val c by animateColorAsState(if (on) Xc.Text else Xc.Muted.copy(alpha = 0.8f), tween(160), label = "tab")
    val line by animateFloatAsState(if (on) 1f else 0f, spring(0.75f, 420f), label = "line")
    val mark = Xc.Accent
    Box(
        Modifier.height(38.dp).pressable(role = Role.Tab, onClick = onClick).semantics { contentDescription = text + if (on) ", selected" else "" }
            .drawBehind { if (line > 0.01f) drawLine(mark, Offset(0f, this.size.height - 4.dp.toPx()), Offset(this.size.width * line * 0.6f, this.size.height - 4.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round) },
        contentAlignment = Alignment.Center,
    ) { BasicText(text, style = Type.Title.copy(fontSize = size.sp, color = c), maxLines = 1) }
}

/** Find new ones or see yours; a search that opens over the row; and the game it is all for. */
@Composable
private fun ListHead(vm: LauncherViewModel) {
    val room = vm.room; val shelf = room.shelf
    var searching by remember(room.hall) { mutableStateOf(shelf.query.isNotEmpty()) }
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (searching && !room.yours) {
            SearchField(shelf, Modifier.weight(1f)) { searching = false }
        } else {
            Chip("Discover", !room.yours) { room.yours = false }
            Chip("Yours", room.yours) { room.yours = true }
            Spacer(Modifier.weight(1f))
            if (!room.yours) RoundIcon(Glyph.SEARCH, "Search ${room.hall.noun}s") { searching = true }
        }
        val g = vm.hallGame
        if (g != null) Row(
            Modifier.height(44.dp).pressable { room.asking = null; room.step = Showroom.Step.GAMES }.semantics(mergeDescendants = true) { contentDescription = "For ${g.name}, Minecraft ${g.version.id}. Change game" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            PlanetPicture(g.planet, on = false, faded = false, Modifier.size(34.dp))
            if (!searching) BasicText(g.version.id, style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Xc.Text), maxLines = 1)
        }
    }
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(if (on) Xc.faint(0.14f) else Color.Transparent, tween(160), label = "chip")
    Box(Modifier.height(44.dp).pressable(role = Role.Tab, onClick = onClick).semantics { contentDescription = text + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
        Box(Modifier.height(32.dp).clip(soft(10.dp)).background(fill).padding(horizontal = 11.dp), contentAlignment = Alignment.Center) {
            BasicText(text, style = Type.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (on) Xc.Text else Xc.Muted), maxLines = 1)
        }
    }
}

@Composable
private fun SearchField(shelf: Shelf, modifier: Modifier, close: () -> Unit) {
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    LaunchedEffect(Unit) { if (shelf.query.isEmpty()) runCatching { focus.requestFocus() } }
    Row(modifier.height(40.dp).clip(soft(11.dp)).background(Xc.faint(0.07f)).padding(start = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(15.dp))
        BasicTextField(
            shelf.query, { shelf.query = it.take(60); shelf.look(typing = true) }, Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Search ${shelf.hall.noun}s" }, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = SolidColor(Xc.Accent), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keys.clearFocus() }),
            decorationBox = { inner -> if (shelf.query.isEmpty()) BasicText("Search Modrinth", style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted), maxLines = 1); inner() },
        )
        Box(Modifier.size(40.dp).pressable { shelf.query = ""; shelf.look(); close() }.semantics { contentDescription = "Close search" }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(13.dp)) }
    }
}

@Composable
private fun ColumnScope.PieceList(vm: LauncherViewModel, still: Boolean) {
    val room = vm.room; val h = room.hall; val yours = room.yours; val shelf = room.shelf
    val pieces = room.pieces; val chosen = room.chosen
    val list = androidx.compose.runtime.key(h, yours) { rememberLazyListState() }
    val head = if (yours && h != Hall.PACKS) 1 else 0
    // the list follows when you go along the hall by hand
    LaunchedEffect(chosen, h, yours) {
        val seen = list.layoutInfo.visibleItemsInfo; val i = chosen + head
        val whole = seen.filter { it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }.map { it.index }
        if (whole.isNotEmpty() && i !in whole) { val to = if (i < whole.first()) i else maxOf(0, i - whole.size + 1); if (still || abs(i - whole.first()) > 30) list.scrollToItem(to) else list.animateScrollToItem(to) }
    }
    LaunchedEffect(list, shelf, yours) {
        if (!yours) snapshotFlow { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) > room.shelf.found.size - 8 }.collect { if (it) shelf.more() }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth().fadeOutBelow(), list, contentPadding = BELOW, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (head == 1) item(key = "add") { AddFiles(vm, h) }
        val say = when {
            yours && pieces.isEmpty() && room.own(h) != null -> if (vm.hallGame == null) "Get a Fenix Client game first." else "No ${h.noun}s yet."
            yours -> null
            shelf.error != null -> shelf.error
            shelf.searching -> "Looking on Modrinth…"
            pieces.isEmpty() && shelf.list > 0 -> "Nothing found for “${shelf.query.trim()}”."
            else -> null
        }
        val front = !yours && shelf.failedAtFront
        fun rows() = itemsIndexed(pieces, key = { _, p -> p.id }) { i, p -> PieceRow(vm, p, i == chosen) { room.choose(i) } }
        if (!front) rows()
        if (say != null) item(key = "say") {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(say, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(color = if (shelf.error != null && !yours) Bad else Xc.Muted))
                if (shelf.error != null && !yours) XenionButton("Try again", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { shelf.again() }
            }
        }
        if (front) rows()
    }
}

@Composable
private fun PieceRow(vm: LauncherViewModel, p: Piece, on: Boolean, choose: () -> Unit) {
    val room = vm.room
    val fill by animateColorAsState(if (on) Xc.faint(0.11f) else Color.Transparent, tween(160), label = "row")
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(soft(11.dp)).background(fill).pressable(role = Role.Tab, onClick = choose)
            .semantics(mergeDescendants = true) { contentDescription = p.title + if (on) ", selected" else "" }.padding(start = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when {
            p.own?.builtIn == true -> XenionMark(38.dp)
            p.bundle != null -> Box(Modifier.size(38.dp).clip(soft(9.dp)).background(if (p.bundle == Bundle.FPS) Xc.aBase else Xc.faint(0.14f)), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PROFILES, if (p.bundle == Bundle.FPS) Xc.OnAccent else Xc.Text, Modifier.size(20.dp)) }
            else -> ModIcon(p.icon, 38.dp)
        }
        Column(Modifier.weight(1f)) {
            val off = p.own?.on == false
            BasicText(p.title, style = Type.Label.copy(fontSize = 14.sp, color = if (off) Xc.Muted else Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(p.by, style = Type.Small.copy(fontSize = 11.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            vm.working == p.id -> Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Turning() }
            p.own?.game != null -> Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.RIGHT, Xc.Muted, Modifier.size(14.dp)) }
            p.own != null -> XSwitch(p.own.on) { vm.switchOwn(room.hall, p, it) }
            p.hit != null && room.has(room.hall, p.hit.id) -> Box(Modifier.size(44.dp).semantics { contentDescription = "Installed" }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CHECK, Good, Modifier.size(16.dp)) }
            else -> Box(Modifier.size(44.dp).pressable(enabled = vm.working == null) { choose(); vm.install(p) }.semantics { contentDescription = "Install ${p.title}" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(30.dp).clip(soft(9.dp)).background(Xc.faint(0.09f)), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(15.dp)) }
            }
        }
    }
}

private val BELOW = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)

/** Rows melt away at the bottom of the panel instead of being cut in half. */
private fun Modifier.fadeOutBelow() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val h = 26.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - h, size.height), Offset(0f, size.height - h), Size(size.width, h), blendMode = BlendMode.DstIn)
}

/** Something is going on: an open ring going round. */
@Composable
private fun Turning() {
    val a by rememberInfiniteTransition(label = "turn").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val c = Xc.Accent; val back = Xc.faint(0.12f)
    Canvas(Modifier.size(20.dp)) {
        val s = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(back, style = s); drawArc(c, a, 100f, useCenter = false, style = s)
    }
}

@Composable
private fun AddFiles(vm: LauncherViewModel, h: Hall) {
    if (vm.hallGame == null || LocalActivityResultRegistryOwner.current == null) return
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) vm.addFiles(h, it) }
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(soft(11.dp)).pressable {
            picker.launch(if (h == Hall.MODS) arrayOf("application/java-archive", "application/octet-stream", "application/zip") else arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }.padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(38.dp).clip(soft(9.dp)).background(Xc.faint(0.07f)), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.FOLDER, Xc.Text, Modifier.size(18.dp)) }
        BasicText("Add from your files", style = Type.Label.copy(fontSize = 14.sp))
    }
}

// ------------------------------------------------------------------------------------------------ one thing's versions, and which game

@Composable
private fun ColumnScope.Versions(vm: LauncherViewModel) {
    val room = vm.room; val p = remember { room.piece }
    StepTitle(p?.title.orEmpty()) { room.step = Showroom.Step.LIST }
    val l = vm.pieceVersions
    val say = vm.versionsError ?: if (l == null) "Loading versions…" else if (l.isEmpty()) "No version for ${vm.hallVersion()} yet." else null
    if (say != null) BasicText(say, Modifier.padding(horizontal = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(color = if (vm.versionsError != null) Bad else Xc.Muted))
    LazyColumn(Modifier.weight(1f).fillMaxWidth().fadeOutBelow(), contentPadding = BELOW, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items(l.orEmpty().take(40), key = { it.id }) { v ->
            val on = v.file.filename == vm.versionNow
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(soft(11.dp)).background(if (on) Xc.faint(0.11f) else Color.Transparent)
                    .pressable(enabled = !on && vm.working == null) { p?.let { vm.install(it, vm.hallGame, v) } }
                    .semantics(mergeDescendants = true) { contentDescription = "Version ${v.number}" + if (on) ", installed" else "" }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText(v.number, style = Type.Label.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(listOf(v.published, if (v.downloads > 0) "${shortCount(v.downloads)} downloads" else "").filter { it.isNotEmpty() }.joinToString("  ·  "), style = Type.Small.copy(fontSize = 11.5.sp), maxLines = 1)
                }
                if (v.type != "release" && v.type.isNotEmpty()) BasicText(v.type.replaceFirstChar { it.uppercase() }, style = Type.Small.copy(fontSize = 12.sp, color = Warn))
                GlyphIcon(if (on) Glyph.CHECK else Glyph.DOWNLOAD, if (on) Good else Xc.Text, Modifier.size(16.dp))
            }
        }
    }
}

/** "Install to which game?": your games as planets. The same list also changes which game the page is for. */
@Composable
private fun ColumnScope.WhichGame(vm: LauncherViewModel) {
    val room = vm.room; val p = remember { room.asking }
    val packs = p != null && room.hall == Hall.PACKS
    StepTitle(if (p == null) "Which game?" else if (packs) "Which version?" else "Install to") { room.step = Showroom.Step.LIST }
    if (p != null) BasicText(p.title, Modifier.padding(horizontal = 6.dp), style = Type.Small.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    LazyColumn(Modifier.weight(1f).fillMaxWidth().fadeOutBelow(), contentPadding = BELOW, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items(if (packs) vm.targets(Hall.PACKS) else vm.targets(Hall.MODS), key = { it.id }) { g ->
            val on = g.id == vm.hallGame?.id
            Row(
                Modifier.fillMaxWidth().height(58.dp).clip(soft(11.dp)).background(if (on) Xc.faint(0.11f) else Color.Transparent)
                    .pressable(role = Role.RadioButton) { if (p != null) vm.install(p, g) else if (vm.useForHalls(g)) room.step = Showroom.Step.LIST }
                    .semantics(mergeDescendants = true) { contentDescription = (if (packs) "Minecraft ${g.version.id}" else "${g.name}, Minecraft ${g.version.id}") + if (on) ", the one you have open" else "" }.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlanetPicture(g.planet, on, faded = false, Modifier.size(46.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(if (packs) "Minecraft ${g.version.id}" else g.name, style = Type.Label.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(if (packs) "Becomes a game of its own" else "Minecraft ${g.version.id}", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1)
                }
                if (g.version.test) TestPill()
            }
        }
    }
}
