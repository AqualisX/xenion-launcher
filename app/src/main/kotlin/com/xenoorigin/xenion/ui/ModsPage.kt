package com.xenoorigin.xenion.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.mods.ModGuard.Verdict
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.Action
import com.xenoorigin.xenion.ui.world.LocalLobby
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Good = Color(0xFF6FCF8E)
private val Bad = Color(0xFFFF9C9C)
private val Warn = Color(0xFFFFD27A)

/** The least room for the player between the cards. */
private val YOU = 190.dp

/**
 * Mods, texture packs, shaders and modpacks. You stand in the middle of your lobby with a card on each
 * side: two things at a time. Swipe (or tap the arrows) and both cards turn over to the next two.
 */
@Composable
fun ModsPage(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    val lobby = LocalLobby.current; val room = vm.room
    Fetching(vm)
    // you look at the card that is being worked on, and are happy when it is in
    val side = room.pair(room.page).indexOfFirst { it.id == vm.working }
    var look by remember { mutableStateOf(0f) }
    LaunchedEffect(side) { look = if (side < 0) 0f else side * 2f - 1f }
    SideEffect { lobby?.player?.glance = look }
    DisposableEffect(Unit) { onDispose { lobby?.player?.glance = 0f } }
    val cheers = remember { room.cheers }
    LaunchedEffect(room.cheers) { if (room.cheers != cheers && !still) lobby?.player?.play(Action.CHEER) }

    Column(Modifier.fillMaxSize().padding(start = if (Xc.nav == NavPlace.SIDE) 0.dp else 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Parts(vm, haze, Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(10.dp))
            Tools(vm, haze)
        }
        val cards = inSteps(3) // one card a frame
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val high = minOf(maxHeight, 380.dp)
            val wide = minOf((maxWidth - YOU) / 2, high * 1.04f, 360.dp)
            // the cards stay near you on a wide screen instead of going out to its edges
            val all = minOf(maxWidth, wide * 2 + maxOf(YOU, wide * 1.15f))
            Turner(vm, still) { at ->
                Box(Modifier.width(all).height(high)) {
                    for (i in 0..1) if (cards > i) Side(vm, haze, i, at, still, Modifier.align(if (i == 0) Alignment.CenterStart else Alignment.CenterEnd).width(wide).fillMaxHeight()) { look = it }
                    if (cards > 2) Below(vm, haze, Modifier.align(Alignment.BottomCenter).widthIn(max = all - wide * 2 - 16.dp))
                }
            }
        }
    }
}

/** Reads what the player has, asks Modrinth for more before the end is reached, and has the next cards' pictures ready. */
@Composable
private fun Fetching(vm: LauncherViewModel) {
    val room = vm.room; val h = room.hall; val ctx = LocalContext.current; val page = room.page
    LaunchedEffect(h, room.yours, vm.hallVersion()) { if (!room.yours) room.shelf.look() }
    LaunchedEffect(h, vm.modsRev, vm.hallGame?.id) { vm.readOwn(h) }
    LaunchedEffect(room.showing, page, room.pieces.size) {
        if (!room.yours && page > room.pages - 6) room.shelf.more()
        val next = listOf(1, 2, -1).flatMap { room.pair(page + it) }
        val few = Dispatchers.IO.limitedParallelism(3)
        for (p in next) launch(few) { runCatching { ModCovers.ready(h, p, ctx) } }
    }
    // what happened is told until you go on to something else
    LaunchedEffect(h, room.yours) { if (vm.working == null) vm.workStatus = "" }
    LaunchedEffect(page) { if (vm.working == null && vm.workStatus.isNotEmpty()) { delay(1200); if (vm.working == null) vm.workStatus = "" } }
}

// ------------------------------------------------------------------------------------------------ turning the cards

/** Swipes and arrows turn the pages: [content] gets where it is now, 2.5 = half way from the third to the fourth. */
@Composable
private fun Turner(vm: LauncherViewModel, still: Boolean, content: @Composable (List<Animatable<Float, *>>) -> Unit) {
    val room = vm.room
    // one for each card, so the second can follow a moment after the first
    val at = remember(room.showing) { List(2) { Animatable(room.page.toFloat()) } }
    var held by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun go(to: Int, speed: Float = 0f) = coroutineScope {
        val on = to >= at[0].value
        for (i in 0..1) launch {
            if (still) { at[i].animateTo(to.toFloat(), tween(220)); return@launch }
            if ((i == 0) != on) delay(70)
            at[i].animateTo(to.toFloat(), spring(0.84f, 150f), initialVelocity = speed)
        }
    }
    LaunchedEffect(at, room.page, held) { if (!held && at[0].targetValue != room.page.toFloat()) go(room.page) }
    Box(
        Modifier.fillMaxSize().semantics { contentDescription = "Swipe for the next two" }.pointerInput(at) {
            val track = VelocityTracker(); val step = size.width * 0.4f; var from = 0
            fun land(speed: Float) {
                val v = (-speed / step).coerceIn(-9f, 9f); val moved = at[0].value - from
                val to = (at[0].value + v * 0.22f).roundToInt().let { if (it == from && abs(moved) > 0.18f) from + (if (moved > 0) 1 else -1) else it }
                room.turn(to)
                scope.launch { go(room.page, if (still) 0f else v); }
                held = false
            }
            detectHorizontalDragGestures(
                onDragStart = { track.resetTracking(); from = room.page; held = true },
                onDragEnd = { land(track.calculateVelocity().x) }, onDragCancel = { land(0f) },
            ) { change, dx ->
                track.addPosition(change.uptimeMillis, change.position)
                val now = (at[0].value - dx / step).coerceIn(-0.2f, room.pages - 0.8f)
                scope.launch { for (a in at) a.snapTo(now) }
            }
        },
        contentAlignment = Alignment.Center,
    ) { content(at) }
}

/**
 * One side of you. The glass stays where it is and turns round its middle; what is on it changes while it
 * is edge on. Installing or choosing a version for the other side's thing asks its question here.
 */
@Composable
private fun Side(vm: LauncherViewModel, haze: GlassBackdrop, i: Int, at: List<Animatable<Float, *>>, still: Boolean, modifier: Modifier, look: (Float) -> Unit) {
    val room = vm.room; val me = at[i]
    val page by remember(at) { derivedStateOf { me.value.roundToInt() } }
    val asked = room.asking?.let { a -> room.pair(room.page).indexOfFirst { it.id == a.id } } ?: -1
    val question = room.step != Showroom.Step.LIST && i == if (asked == 1) 0 else 1
    val p = room.pair(page).getOrNull(i)
    val first = room.pieces.isEmpty() && !room.yours && room.shelf.searching
    val here by animateFloatAsState(if (p != null || question || first) 1f else 0f, tween(if (still) 0 else 220), label = "here")
    // new things (another part, a search) come up from below, the right one just after the left
    val rise = remember(room.showing) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(rise) { delay(i * 80L); rise.animateTo(1f, spring(0.82f, 230f)) }
    if (here == 0f) return
    val lean = if (i == 0) 5f else -5f
    Box(
        modifier.graphicsLayer {
            val off = me.value - me.value.roundToInt()
            cameraDistance = 16f * density
            if (still) alpha = here * (1f - 2f * abs(off)).coerceIn(0f, 1f)
            else {
                rotationY = lean - off * 180f
                val small = 1f - 0.22f * abs(off) - 0.10f * (1f - rise.value)
                scaleX = small; scaleY = small
                translationY = (1f - rise.value) * 26.dp.toPx()
                alpha = here * rise.value.coerceIn(0f, 1f)
            }
        }.glass(haze, 16.dp),
    ) {
        AnimatedContent(
            if (question) room.step else Showroom.Step.LIST, Modifier.fillMaxSize(),
            transitionSpec = { if (still) fadeIn(tween(90)).togetherWith(fadeOut(tween(60))) else (fadeIn(tween(220, delayMillis = 70)) + scaleIn(tween(260), 0.95f)).togetherWith(fadeOut(tween(90))) }, label = "side",
        ) { step ->
            when (step) {
                Showroom.Step.LIST -> if (p != null) androidx.compose.runtime.key(p.id) { Card(vm, p) { look(i * 2f - 1f) } } else if (first) Waiting(still)
                Showroom.Step.VERSIONS -> Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Versions(vm) }
                Showroom.Step.GAMES -> Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { WhichGame(vm) }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ a card

/** One mod, pack or shader: how it looks, what it is, and what to do with it. */
@Composable
private fun Card(vm: LauncherViewModel, p: Piece, touched: () -> Unit) {
    val room = vm.room; val h = room.hall; val o = p.own
    val have = o == null && p.hit?.let { room.has(h, it.id) } == true
    val busy = vm.working != null; val mine = vm.working == p.id
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(3000); sure = false } }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ModCover(h, p, Modifier.fillMaxSize())
            if (h == Hall.SHADERS && p.hit != null) Tag("Heavy on FPS", Warn, Modifier.align(Alignment.TopStart).padding(10.dp))
            if (have) Tag("Installed", Good, Modifier.align(Alignment.TopEnd).padding(10.dp))
            if (o != null && o.game == null) Box(Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = 2.dp).semantics { contentDescription = p.title }) { XSwitch(o.on) { touched(); vm.switchOwn(h, p, it) } }
        }
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, top = 9.dp, bottom = 10.dp)) {
            BasicText(p.title, style = Type.Title.copy(fontSize = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val told = vm.workStatus.takeIf { it.isNotEmpty() && vm.workedOn == p.id }
            val (text, colour) = when {
                told != null -> told to if (told.startsWith("Couldn't")) Bad else Xc.Text
                // ours comes with the app, so of course Modrinth doesn't have it
                o?.verdict != null && (!o.builtIn || o.verdict == Verdict.DANGEROUS) -> verdict(o.verdict)
                else -> p.about.ifEmpty { p.by } to Xc.Muted
            }
            if (p.about.isNotEmpty() && told == null) BasicText(p.by, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                text, Modifier.padding(top = 3.dp).semantics { if (told != null) liveRegion = LiveRegionMode.Polite },
                style = Type.Small.copy(fontSize = 12.5.sp, lineHeight = 17.sp, color = colour), minLines = 2, maxLines = if (told != null) 3 else 2, overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(42.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val id = p.hit?.id ?: o?.projectId
                when {
                    o?.game != null -> PlayButton("Open", Modifier.weight(1f), showIcon = false, height = 42.dp) { vm.showGame(o.game); vm.tab = Tab.GAMES }
                    o?.builtIn == true -> {}
                    o != null -> XenionButton(if (sure) "Sure?" else "Remove", Modifier.weight(1f), variant = if (sure) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !busy) {
                        touched(); if (sure) vm.removeOwn(h, p) else sure = true
                    }
                    have -> {}
                    mine -> Row(Modifier.weight(1f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) { Turning(); Spacer(Modifier.width(9.dp)); BasicText("Adding…", style = Type.Label.copy(fontSize = 14.sp)) }
                    else -> PlayButton("Install", Modifier.weight(1f), enabled = !busy, showIcon = false, height = 42.dp) { touched(); vm.install(p) }
                }
                if (id != null && o?.game == null && o?.builtIn != true && !mine) XenionButton("Versions", if (have) Modifier.weight(1f) else Modifier, variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !busy) { touched(); vm.openVersions(p) }
            }
        }
    }
}

/** A few words on the picture, on their own dark ground so they can be read over anything. */
@Composable
private fun Tag(text: String, colour: Color, modifier: Modifier) = Box(modifier.height(24.dp).clip(soft(8.dp)).background(Color(0xD90B0607)).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) {
    BasicText(text, style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colour), maxLines = 1)
}

/** A card that isn't there yet, while Modrinth answers. */
@Composable
private fun Waiting(still: Boolean) {
    val glow = if (still) 0.09f else rememberInfiniteTransition(label = "wait").animateFloat(0.05f, 0.12f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "glow").value
    Column(Modifier.fillMaxSize().semantics { contentDescription = "Looking on Modrinth"; liveRegion = LiveRegionMode.Polite }) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Xc.faint(glow)))
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            for (w in listOf(0.55f, 0.9f, 0.75f)) Box(Modifier.fillMaxWidth(w).height(13.dp).clip(soft(6.dp)).background(Xc.faint(glow)))
            Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(42.dp).clip(soft(12.dp)).background(Xc.faint(glow)))
        }
    }
}

// ------------------------------------------------------------------------------------------------ under you

/** The arrows and which two you see; or what there is to say when there is nothing to see. */
@Composable
private fun Below(vm: LauncherViewModel, haze: GlassBackdrop, modifier: Modifier) {
    val room = vm.room; val shelf = room.shelf; val empty = room.pieces.isEmpty()
    val told = vm.workStatus.takeIf { s -> s.isNotEmpty() && room.pair(room.page).none { it.id == vm.workedOn } }
    val say = when {
        told != null -> told
        room.yours && empty && room.own(room.hall) != null -> if (vm.hallGame == null) "Get a Fenix Client game first." else "No ${room.hall.noun}s yet."
        room.yours -> null
        shelf.error != null && (empty || room.page >= room.pages - 1 || shelf.failedAtFront) -> shelf.error
        empty && !shelf.searching && shelf.list > 0 -> "Nothing found for “${shelf.query.trim()}”."
        else -> null
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (say != null) Column(Modifier.glass(haze, 8.dp).padding(horizontal = 14.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(say, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center, color = if (told == null && shelf.error != null && !room.yours || say.startsWith("Couldn't")) Bad else Xc.Text), maxLines = 5, overflow = TextOverflow.Ellipsis)
            if (told == null && shelf.error != null && !room.yours) XenionButton("Try again", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { shelf.again() }
        }
        val more = room.page < room.pages - 1
        if (room.pages > 1) Row(Modifier.height(44.dp).glass(haze, 6.dp), verticalAlignment = Alignment.CenterVertically) {
            @Composable fun arrow(g: Glyph, name: String, by: Int, can: Boolean) = Box(
                Modifier.size(48.dp, 44.dp).pressable(enabled = can) { room.turn(room.page + by) }.semantics { contentDescription = name }, contentAlignment = Alignment.Center,
            ) { GlyphIcon(g, if (can) Xc.Text else Xc.Muted.copy(alpha = 0.4f), Modifier.size(17.dp)) }
            arrow(Glyph.LEFT, "Previous two", -1, room.page > 0)
            // how many there are on Modrinth is no help; how many you have is
            BasicText(if (room.yours) "${room.page + 1} / ${room.pages}" else "${room.page + 1}", Modifier.widthIn(min = 30.dp).semantics { contentDescription = "Page ${room.page + 1}" }, style = Type.Label.copy(fontSize = 14.sp, textAlign = TextAlign.Center))
            arrow(Glyph.RIGHT, "Next two", 1, more)
        }
    }
}

// ------------------------------------------------------------------------------------------------ over you

/** Mods, Textures, Shaders, Packs. */
@Composable
private fun Parts(vm: LauncherViewModel, haze: GlassBackdrop, modifier: Modifier) {
    val room = vm.room
    Row(modifier.height(44.dp).glass(haze, 8.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Hall.entries.forEach { h -> Word(h.label, h == room.hall) { room.open(h) } }
    }
}

@Composable
private fun Word(text: String, on: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(if (on) Xc.aBase.copy(alpha = if (Xc.light) 0.16f else 0.34f) else Color.Transparent, tween(160), label = "fill")
    val ink by animateColorAsState(if (on) Xc.Text else Xc.Muted, tween(160), label = "ink")
    Box(Modifier.height(44.dp).pressable(role = Role.Tab, onClick = onClick).semantics { contentDescription = text + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
        Box(Modifier.height(34.dp).clip(soft(11.dp)).background(fill).padding(horizontal = 13.dp), contentAlignment = Alignment.Center) { BasicText(text, style = Type.Label.copy(fontSize = 14.sp, color = ink), maxLines = 1) }
    }
}

/** Find new ones or see yours, search (or add files), and the game it is all for. */
@Composable
private fun Tools(vm: LauncherViewModel, haze: GlassBackdrop) {
    val room = vm.room; val shelf = room.shelf
    var searching by remember(room.hall) { mutableStateOf(shelf.query.isNotEmpty()) }
    Row(Modifier.height(44.dp).glass(haze, 8.dp).animateContentSize(spring(0.9f, 420f)).padding(start = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (searching && !room.yours) SearchField(shelf, Modifier.width(230.dp)) { searching = false }
        else {
            Word("Discover", !room.yours) { room.yours = false; room.step = Showroom.Step.LIST }
            Word("Yours", room.yours) { room.yours = true; room.step = Showroom.Step.LIST }
            if (!room.yours) Tool(Glyph.SEARCH, "Search ${room.hall.noun}s") { searching = true }
            else if (room.hall != Hall.PACKS) AddFiles(vm, room.hall)
        }
        val g = vm.hallGame
        if (g != null) Row(
            Modifier.fillMaxHeight().pressable { room.asking = null; room.step = if (room.step == Showroom.Step.GAMES) Showroom.Step.LIST else Showroom.Step.GAMES }
                .semantics(mergeDescendants = true) { contentDescription = "For ${g.name}, Minecraft ${g.version.id}. Change game" }.padding(start = 4.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlanetPicture(g.planet, on = false, faded = false, Modifier.size(34.dp))
            BasicText(g.version.id, style = Type.Label.copy(fontSize = 13.sp), maxLines = 1)
        }
    }
}

@Composable
private fun Tool(glyph: Glyph, description: String, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).pressable(onClick = onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) { GlyphIcon(glyph, Xc.Text, Modifier.size(17.dp)) }

@Composable
private fun AddFiles(vm: LauncherViewModel, h: Hall) {
    if (vm.hallGame == null || LocalActivityResultRegistryOwner.current == null) return
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) vm.addFiles(h, it) }
    Tool(Glyph.FOLDER, "Add ${h.noun}s from your files") {
        picker.launch(if (h == Hall.MODS) arrayOf("application/java-archive", "application/octet-stream", "application/zip") else arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }
}

private fun verdict(v: Verdict): Pair<String, Color> = when (v) {
    Verdict.VERIFIED -> "Same file as on Modrinth, no malware signs." to Good
    Verdict.CLEAN -> "Not on Modrinth. No malware signs found." to Xc.Muted
    Verdict.ALLOWED -> "Not on Modrinth. You chose to keep it." to Xc.Muted
    Verdict.SUSPICIOUS -> "Not on Modrinth, and it does unusual things. Check where it came from." to Warn
    Verdict.DANGEROUS -> "Matches known malware." to Bad
}

// ------------------------------------------------------------------------------------------------ search, versions, which game

@Composable
private fun SearchField(shelf: Shelf, modifier: Modifier, close: () -> Unit) {
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    LaunchedEffect(Unit) { if (shelf.query.isEmpty()) runCatching { focus.requestFocus() } }
    Row(modifier.height(44.dp).padding(start = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(15.dp))
        BasicTextField(
            shelf.query, { shelf.query = it.take(60); shelf.look(typing = true) }, Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Search ${shelf.hall.noun}s" }, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = SolidColor(Xc.Accent), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keys.clearFocus() }),
            decorationBox = { inner -> if (shelf.query.isEmpty()) BasicText("Search Modrinth", style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted), maxLines = 1); inner() },
        )
        Box(Modifier.size(44.dp).pressable { shelf.query = ""; shelf.look(); close() }.semantics { contentDescription = "Close search" }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(13.dp)) }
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
private fun ColumnScope.Versions(vm: LauncherViewModel) {
    val room = vm.room; val p = remember { room.asking }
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
                PlanetPicture(g.planet, on, faded = false, Modifier.size(42.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(if (packs) "Minecraft ${g.version.id}" else g.name, style = Type.Label.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(if (packs) "Becomes a game of its own" else "Minecraft ${g.version.id}", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1)
                }
                if (g.version.test) TestPill()
            }
        }
    }
}
