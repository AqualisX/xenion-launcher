package com.xenoorigin.xenion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.quick.AddResult
import com.xenoorigin.xenion.quick.Motd
import com.xenoorigin.xenion.quick.Pictures
import com.xenoorigin.xenion.quick.PingState
import com.xenoorigin.xenion.quick.QuickTarget
import com.xenoorigin.xenion.quick.Resolved
import com.xenoorigin.xenion.quick.Run
import com.xenoorigin.xenion.quick.ServerEntry
import com.xenoorigin.xenion.quick.ServerRead
import com.xenoorigin.xenion.quick.WorldEntry
import com.xenoorigin.xenion.quick.WorldFiles
import com.xenoorigin.xenion.quick.playedAgo
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.LocalLobby
import com.xenoorigin.xenion.ui.world.Sky
import com.xenoorigin.xenion.ui.world.WorldLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Somewhere Play can take you: a world or a server, and the island that stands for it here. */
internal data class Place(val target: QuickTarget, val name: String, val look: WorldLook, val world: WorldEntry? = null, val server: ServerEntry? = null)

/** Which worlds and servers are shown, in what order, and what each looks like. */
internal object WorldChoice {
    private fun String.has(find: String) = find.isBlank() || contains(find.trim(), ignoreCase = true)

    /**
     * A look for each of [ids] that stays the same while the list does, whatever order it is shown in: the islands take
     * turns, and the sky is the one over the world itself where its [clock] is known.
     */
    fun looks(ids: Collection<String>, clock: (String) -> Long? = { null }): Map<String, WorldLook> {
        val used = HashMap<Island, Int>(); val n = Island.entries.size
        return ids.distinct().sorted().associateWith { id ->
            val h = id.hashCode() * -0x61c88647; val first = Math.floorMod(h ushr 7, n)
            val island = (0 until n).map { Island.entries[(first + it) % n] }.minBy { used[it] ?: 0 }.also { used[it] = (used[it] ?: 0) + 1 }
            WorldLook(island, clock(id)?.let(::skyAt) ?: SKIES[Math.floorMod(h ushr 17, SKIES.size)])
        }
    }

    private val SKIES = listOf(Sky.MORNING, Sky.DAY, Sky.SUNSET, Sky.NIGHT)

    /** The game's day is 24000 ticks long and begins at sunrise. */
    fun skyAt(clock: Long): Sky = when (Math.floorMod(clock, 24_000L)) {
        in 0 until 2_000, in 22_500 until 24_000 -> Sky.MORNING
        in 2_000 until 11_000 -> Sky.DAY
        in 11_000 until 13_500 -> Sky.SUNSET
        else -> Sky.NIGHT
    }

    fun worlds(all: List<WorldEntry>, find: String, byName: Boolean): List<Place> {
        val clocks = all.associate { it.folder to it.clock }; val looks = looks(clocks.keys) { clocks[it] }
        val order = if (byName) all.sortedBy { it.name.lowercase() } else all.sortedByDescending { it.lastPlayed }
        return order.filter { it.name.has(find) }.map { Place(QuickTarget.World(it.folder), it.name, looks.getValue(it.folder), world = it) }
    }

    /** The ones you [went] to lately first, then as in the game's list; a server listed twice is one place. */
    fun servers(all: List<ServerEntry>, went: List<QuickTarget>, find: String): List<Place> {
        val each = all.distinctBy { it.address }; val looks = looks(each.map { it.address })
        fun rank(s: ServerEntry) = went.indexOf(QuickTarget.Server(s.address)).let { if (it < 0) went.size else it }
        return each.sortedBy(::rank).filter { it.name.has(find) || it.address.has(find) }.map { Place(QuickTarget.Server(it.address), it.name, looks.getValue(it.address), server = it) }
    }
}

/** A world last played in another version can be damaged by this one: the player is asked before it opens. */
internal fun riskyWorld(vm: LauncherViewModel): Resolved? = vm.quickResolved.takeIf { r ->
    r.target is QuickTarget.World && r.worldVersion != null && r.worldVersion != vm.version.id && vm.selected.state == InstallState.INSTALLED
}

/** What a play button says while the game can't be started just now; null = it can. */
internal fun busyWith(vm: LauncherViewModel): String? = when {
    vm.launching && vm.launchStatus != null -> "Starting…"
    vm.checkingMods -> "Checking mods…"
    vm.importStatus != null -> "Importing…"
    vm.worldStatus != null -> vm.worldStatus
    else -> null
}

private val OnWorld = Color(0xFFF1F5FC)
private val WorldShadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 2f), 12f)
private val Warm = Color(0xFFE8C96A)

/**
 * Where to go in the game just picked. The world (or server) you choose fills the screen: an island of its own, at the
 * time of day it is in there, with you already standing in it. Its name and Play are beside you, the others in a row
 * below. Tap one to go over there, tap it again to play, or swipe to the next.
 */
@Composable
internal fun WorldsScreen(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    val lobby = LocalLobby.current
    var servers by remember { mutableStateOf(vm.quickTarget is QuickTarget.Server) }
    var finding by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var byName by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(vm.quickTarget) }
    var read by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Asking?>(null) }
    // the game changes saves/ and servers.dat, so they are read again each time
    LaunchedEffect(vm.version.id, vm.launching) { withContext(Dispatchers.IO) { runCatching { vm.refreshPlaces() } }; read = true }
    val list = (vm.quickServers as? ServerRead.Ok)?.servers.orEmpty()
    // each server is asked once while the servers are open; a newly added one is asked when it shows up
    LaunchedEffect(servers, list.map { it.address }) { if (servers) vm.refreshPings() }
    DisposableEffect(Unit) { onDispose { vm.forgetPings() } }

    val places = remember(servers, find, byName, vm.quickWorlds, list, vm.quickRecent) {
        if (servers) WorldChoice.servers(list, vm.quickRecent, find) else WorldChoice.worlds(vm.quickWorlds, find, byName)
    }
    val at = places.indexOfFirst { it.target == picked }.let { if (it < 0 && places.isNotEmpty()) 0 else it }
    val here = places.getOrNull(at)
    LaunchedEffect(here?.look, read) { if (read) lobby?.visit = here?.look }

    fun go(t: QuickTarget) {
        if (busyWith(vm) != null) return
        vm.selectQuickTarget(t)
        val r = riskyWorld(vm)
        if (r != null) asking = Asking.Old(r) else vm.play()
    }
    fun turn(by: Int) { places.getOrNull(at + by)?.let { picked = it.target } }
    fun closeFind() { finding = false; find = ""; byName = false }
    val back = { vm.choosing = false }
    BackHandler { if (asking != null) asking = null else if (finding) closeFind() else back() }

    Box(
        Modifier.fillMaxSize().pointerInput(places.map { it.target }, at) {
            var far = 0f
            detectHorizontalDragGestures(onDragStart = { far = 0f }, onDragEnd = { if (kotlin.math.abs(far) > 48.dp.toPx()) turn(if (far < 0) 1 else -1) }) { _, d -> far += d }
        },
    ) {
        // the words keep their ground on every kind of day
        Box(Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.horizontalGradient(0f to Ink.copy(alpha = 0.82f), 0.34f to Ink.copy(alpha = 0.5f), 0.62f to Color.Transparent))
            drawRect(Brush.verticalGradient(0f to Ink.copy(alpha = 0.5f), 0.2f to Color.Transparent, 0.56f to Color.Transparent, 1f to Ink.copy(alpha = 0.86f)))
        })
        Column(Modifier.fillMaxSize().padding(top = 13.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconPane(haze, Phos.CARET_LEFT, "Back", onClick = back)
                KindTabs(haze, servers) { s -> if (servers != s) { servers = s; closeFind(); picked = vm.quickTarget } }
                Box(Modifier.weight(1f))
                if (!servers && finding && vm.quickWorlds.size > 1) TextPane(haze, if (byName) "A to Z" else "Recent", "Order: " + if (byName) "by name" else "last played first") { byName = !byName }
                if (finding) FindField(haze, find, if (servers) "Find a server" else "Find a world", { find = it }) { closeFind() }
                else if ((if (servers) list.size else vm.quickWorlds.size) > 1) IconPane(haze, Phos.MAGNIFYING_GLASS, if (servers) "Find a server" else "Find a world") { finding = true }
                if (here != null && !finding) TextPane(haze, "Main menu", "Main menu", Phos.HOUSE) { go(QuickTarget.MainMenu) }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(start = 28.dp), contentAlignment = Alignment.BottomStart) {
                val nothing = when {
                    !read || here != null -> null
                    find.isNotBlank() -> "Nothing found" to "Try another name"
                    servers && vm.quickServers is ServerRead.Broken -> "The game's server list can't be read" to "Open the game once to make a new one"
                    servers -> "No servers yet" to "Add one, or open the main menu"
                    else -> "No worlds yet" to "Make one in the game, or bring one in from a .zip"
                }
                Details(vm, here, servers, nothing, still)
            }
            Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 16.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PlayButton(busyWith(vm) ?: if (here == null) "Main menu" else "Play", Modifier.width(214.dp), enabled = busyWith(vm) == null, height = 50.dp, solid = true) { go(here?.target ?: QuickTarget.MainMenu) }
                here?.world?.let { w ->
                    val free = busyWith(vm) == null
                    IconPane(haze, Phos.COPY, "Copy ${w.name}", 46.dp, free) { asking = Asking.Copy(w) }
                    val save = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) vm.saveWorld(uri, w) }
                    IconPane(haze, Phos.EXPORT, "Save ${w.name} as a .zip", 46.dp, free) { runCatching { save.launch("${WorldFiles.tidy(w.name)}.zip") }.onFailure { vm.notice = "This phone has no file picker." } }
                }
            }
            Strip(vm, places, at, servers, still, add = { asking = if (servers) Asking.Server else Asking.World }.takeIf { !servers || vm.quickServers is ServerRead.Ok }) { p -> if (p == here) go(p.target) else picked = p.target }
        }
        // the small windows come and go softly, and keep what they said while they go
        var last by remember { mutableStateOf<Asking?>(null) }
        SideEffect { if (asking != null) last = asking }
        AnimatedVisibility(asking != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            val close = { asking = null }
            when (val a = asking ?: last) {
                is Asking.Old -> OldWorldDialog(a.world, vm.version.id, haze, close, copy = vm.quickWorlds.firstOrNull { QuickTarget.World(it.folder) == a.world.target }?.let { w -> { close(); vm.copyWorld(w) } }) { close(); vm.play() }
                is Asking.Copy -> CopyDialog(vm, a.world, haze, close) { close(); vm.copyWorld(a.world) { picked = QuickTarget.World(it) } }
                Asking.Server -> AddServer(vm, haze, close) { address -> closeFind(); picked = QuickTarget.Server(address); close() }
                Asking.World -> AddWorld(vm, haze, close, menu = { close(); go(QuickTarget.MainMenu) }) { picked = QuickTarget.World(it) }
                null -> {}
            }
        }
    }
}

/** What a small window over the page is about. */
private sealed class Asking {
    data class Old(val world: Resolved) : Asking()
    data class Copy(val world: WorldEntry) : Asking()
    object Server : Asking()
    object World : Asking()
}

private val Ink = Color(0xFF04070F)

// ------------------------------------------------------------------------------------------------ the one you are at

/** The chosen place in big words: what it is, its name, and how it has been. It comes in from the side, line after line. */
@Composable
private fun Details(vm: LauncherViewModel, here: Place?, servers: Boolean, nothing: Pair<String, String>?, still: Boolean) {
    AnimatedContent(
        here?.target ?: nothing, Modifier.fillMaxWidth(0.56f), contentAlignment = Alignment.BottomStart, label = "place",
        transitionSpec = { (if (still) fadeIn(tween(120)) else androidx.compose.animation.EnterTransition.None).togetherWith(fadeOut(tween(if (still) 90 else 110))).using(null) },
    ) { shown ->
        // while it goes, a place still says what it was
        var mine by remember { mutableStateOf(here) }
        if (here != null && here.target == shown) mine = here
        @Composable fun line(i: Int): Modifier = if (still) Modifier else Modifier.animateEnterExit(
            fadeIn(tween(260, delayMillis = 90 + 55 * i)) + slideInHorizontally(tween(420, delayMillis = 90 + 55 * i, easing = LinearOutSlowInEasing)) { -it.coerceAtMost(260) / 5 }, exit = androidx.compose.animation.ExitTransition.None,
        )
        val p = mine.takeIf { shown is QuickTarget }
        Column(Modifier.clearAndSetSemantics { if (p == null && nothing != null) { text = AnnotatedString(nothing.first); contentDescription = nothing.second } }) {
            if (p != null) Row(line(0), horizontalArrangement = Arrangement.spacedBy(6.dp)) { Chips(vm, p) }
            val name = p?.name ?: (shown as? Pair<*, *>)?.first?.toString().orEmpty()
            val big = when { name.length <= 12 -> 42; name.length <= 20 -> 32; name.length <= 34 -> 25; else -> 20 }
            BasicText(
                name, line(1).padding(top = 7.dp), style = Type.Title.copy(fontSize = big.sp, lineHeight = (big * 1.14f).sp, fontWeight = FontWeight.Bold, color = OnWorld, shadow = WorldShadow),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val small = Type.Body.copy(fontSize = 13.5.sp, lineHeight = 18.sp, color = OnWorld.copy(alpha = 0.86f), shadow = WorldShadow)
            BasicText(if (p != null) factsLine(vm, p) else (shown as? Pair<*, *>)?.second?.toString().orEmpty(), line(2).padding(top = 5.dp), style = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val status = (p?.server?.let { vm.serverInfo[it.address.trim()] } as? PingState.Done)?.status
            if (servers && status != null) Motd.lines(status.motd).firstOrNull { it.isNotEmpty() }?.let { Box(line(3).padding(top = 3.dp)) { MotdLine(it, still || com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion) } }
        }
    }
}

/** A few short words each: for a world how it is played, for a server whether it answers. */
@Composable
private fun Chips(vm: LauncherViewModel, p: Place) {
    p.world?.let { w ->
        if (w.lastPlayed > 0 && vm.quickWorlds.maxOfOrNull { it.lastPlayed } == w.lastPlayed) PlaceChip("Last played", Phos.CLOCK, lit = true)
        w.version?.takeIf { it != vm.version.id }?.let { PlaceChip("From $it", null, Warm) }
        w.mode?.let { PlaceChip(it, null) }
        w.difficulty?.takeIf { w.mode != "Hardcore" }?.let { PlaceChip(it, null) }
        return
    }
    when (val info = vm.serverInfo[p.server!!.address.trim()]) {
        is PingState.Done -> { PlaceChip("Online", null, pingColor(0), dot = true); PlaceChip("${info.status.pingMs} ms", null, pingColor(info.status.pingMs)) }
        PingState.Unreachable -> PlaceChip("Can't reach right now", null, Color(0xFFE88A7A), dot = true)
        else -> PlaceChip("Checking", null)
    }
}

@Composable
private fun PlaceChip(text: String, icon: Phos?, color: Color = OnWorld, lit: Boolean = false, dot: Boolean = false) {
    val shape = soft(9.dp)
    Row(
        Modifier.height(24.dp).clip(shape).background(if (lit) Xc.aBase.copy(alpha = 0.42f) else Color(0x8C0A101E)).border(1.dp, if (lit) Xc.Accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f), shape).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) PhosIcon(icon, color, Modifier.size(12.dp))
        if (dot) Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        BasicText(text, style = Type.Small.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = color), maxLines = 1)
    }
}

/** "Day 318 · 2 hours ago · 142 MB", or who is on a server and where it is. */
@Composable
private fun factsLine(vm: LauncherViewModel, p: Place): String {
    p.server?.let { s -> return listOfNotNull(about(vm, p).firstOrNull { "players" in it }, s.address).joinToString(" · ") }
    val w = p.world ?: return ""
    val size by produceState<Long?>(null, w.folder, w.lastPlayed) { value = runCatching { vm.worldSize(w) }.getOrNull() }
    return listOfNotNull(w.day?.let { "Day $it" }, if (w.lastPlayed > 0) playedAgo(w.lastPlayed) else null, size?.takeIf { it > 0 }?.let(::sizeText)).joinToString(" · ")
}

/** The short facts about a place: how a world is played and when it was, or who is on a server and how far it is. */
private fun about(vm: LauncherViewModel, p: Place): List<String> {
    p.world?.let { w -> return listOfNotNull(w.mode, w.version?.takeIf { it != vm.version.id }?.let { "from $it" } ?: playedAgo(w.lastPlayed)) }
    return when (val info = vm.serverInfo[p.server!!.address.trim()]) {
        is PingState.Done -> listOfNotNull(info.status.let { s -> if (s.online != null && s.max != null) "${s.online} of ${s.max} players" else null }, "${info.status.pingMs} ms")
        PingState.Unreachable -> listOf("Can't reach right now")
        else -> listOf("Checking")
    }
}

/** The first line of a server's message, as plain words. */
private fun said(ping: PingState?): String? =
    (ping as? PingState.Done)?.let { d -> Motd.lines(d.status.motd).firstOrNull { it.isNotEmpty() }?.joinToString("") { it.text }?.trim()?.ifEmpty { null } }

// ------------------------------------------------------------------------------------------------ the row below

/** Every place in a row of small pictures; the one you are at is larger. The last one adds another. */
@Composable
private fun Strip(vm: LauncherViewModel, places: List<Place>, at: Int, servers: Boolean, still: Boolean, add: (() -> Unit)?, tap: (Place) -> Unit) {
    val row = rememberLazyListState()
    val come = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { come.animateTo(1f, tween(760, easing = androidx.compose.animation.core.LinearEasing)) }
    LaunchedEffect(at, servers, places.size) {
        if (at < 0) return@LaunchedEffect
        // the one before it stays in view, so you can see there is more that way
        val edge = -(row.layoutInfo.viewportSize.width * 0.16f).toInt()
        if (still || servers != (places.firstOrNull()?.server != null)) row.scrollToItem(at, edge) else row.animateScrollToItem(at, edge)
    }
    LazyRow(Modifier.fillMaxWidth().height(80.dp), row, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 26.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(places, key = { _, p -> p.target.encode() ?: p.name }) { i, p ->
            PlaceCard(vm, p, i == at, Modifier.animateItem().graphicsLayer {
                val k = (come.value * 1.8f - 0.1f * minOf(i, 8)).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
                alpha = k; translationY = (1f - k) * 34.dp.toPx()
            }) { tap(p) }
        }
        if (add != null) item(key = "add") {
            val line = OnWorld.copy(alpha = 0.34f); val round = 15.dp * Xc.corners.times; val name = if (servers) "Add server" else "Add world"
            Column(
                Modifier.animateItem().size(96.dp, 64.dp).pressable(onClick = add).clip(RoundedCornerShape(round)).background(Color(0x59060A14))
                    .drawBehind {
                        val w = 1.4.dp.toPx()
                        drawRoundRect(line, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(round.toPx() - w / 2), Stroke(w, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                    }.semantics(mergeDescendants = true) { contentDescription = name },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                PhosIcon(Phos.PLUS, OnWorld, Modifier.size(17.dp))
                BasicText(name, style = Type.Small.copy(fontSize = 11.sp, lineHeight = 14.sp, color = OnWorld.copy(alpha = 0.85f)), maxLines = 1)
            }
        }
    }
}

@Composable
private fun PlaceCard(vm: LauncherViewModel, p: Place, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val front by animateFloatAsState(if (on) 1f else 0f, spring(0.74f, 380f), label = "front")
    val about = about(vm, p)
    val info = p.server?.let { vm.serverInfo[it.address.trim()] }
    val status = (info as? PingState.Done)?.status
    val round = 15.dp * Xc.corners.times
    Box(
        modifier.layout { m, _ ->
            val w = (118 + 12 * front).dp.roundToPx(); val h = (64 + 13 * front).dp.roundToPx()
            val q = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, h)); layout(w, h) { q.place(0, 0) }
        }.pressable(role = Role.RadioButton, onClick = onClick).cardLight(Xc.aTop, round) { front.coerceIn(0f, 1f) }.clip(RoundedCornerShape(round))
            .semantics(mergeDescendants = true) { contentDescription = (listOf(p.name) + about + listOfNotNull(said(info), "picked".takeIf { on })).joinToString(", ") },
    ) {
        ArtImage(com.xenoorigin.xenion.ui.world.WorldArt.of(p.look.island, p.look.sky, dark = true), Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color(0xE6050A16))))
        // its own picture, when the game or the server made one
        val live = if (p.server != null) listOf(status?.favicon, p.server.icon) else emptyList()
        if (p.world?.icon != null || live.any { it != null }) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x80050A16)).padding(1.5.dp)) { PlaceThumb(p.name, p.world?.icon, live, 24.dp, describe = false) }
        Row(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 8.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (p.server != null) Box(Modifier.size(6.dp).clip(CircleShape).background(when (info) { is PingState.Done -> pingColor(0); PingState.Unreachable -> Color(0xFFE88A7A); else -> OnWorld.copy(alpha = 0.4f) }))
            BasicText(p.name, Modifier.clearAndSetSemantics { }, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------------------------------------ small pieces

@Composable
private fun IconPane(haze: GlassBackdrop, icon: Phos, said: String, size: androidx.compose.ui.unit.Dp = 42.dp, enabled: Boolean = true, onClick: () -> Unit) = Box(
    Modifier.size(size).pressable(enabled = enabled, onClick = onClick).glass(haze, 6.dp).semantics { contentDescription = said }, contentAlignment = Alignment.Center,
) { PhosIcon(icon, if (enabled) Xc.Text else Xc.Muted.copy(alpha = 0.5f), Modifier.size(18.dp)) }

@Composable
private fun TextPane(haze: GlassBackdrop, label: String, said: String, icon: Phos? = null, onClick: () -> Unit) = Row(
    Modifier.height(42.dp).pressable(onClick = onClick).glass(haze, 6.dp).semantics { contentDescription = said }.padding(horizontal = 15.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    if (icon != null) PhosIcon(icon, Xc.Text, Modifier.size(15.dp))
    BasicText(label, style = Type.Label.copy(fontSize = 13.5.sp), maxLines = 1)
}

/** Worlds or servers; the light slides to the one that is open. */
@Composable
private fun KindTabs(haze: GlassBackdrop, servers: Boolean, pick: (Boolean) -> Unit) {
    val k by animateFloatAsState(if (servers) 1f else 0f, spring(0.8f, 420f), label = "kind")
    val fill = Xc.aBase.copy(alpha = 0.36f); val line = Xc.Accent.copy(alpha = 0.55f); val round = 11.dp * Xc.corners.times
    Row(Modifier.height(42.dp).glass(haze, 6.dp).padding(5.dp).drawBehind {
        val w = size.width / 2; val x = w * k; val r = CornerRadius(round.toPx()); val s = 1.dp.toPx()
        drawRoundRect(fill, Offset(x, 0f), Size(w, size.height), r)
        drawRoundRect(line, Offset(x + s / 2, s / 2), Size(w - s, size.height - s), r, Stroke(s))
    }) {
        listOf(Triple(false, "Worlds", Phos.GLOBE_HEMISPHERE_WEST), Triple(true, "Servers", Phos.HARD_DRIVES)).forEach { (s, name, icon) ->
            val lit = servers == s
            val c by animateColorAsState(if (lit) Xc.Text else Xc.Muted, tween(160), label = "ink")
            Row(
                Modifier.width(98.dp).fillMaxHeight().pressable(role = Role.Tab) { pick(s) }.semantics { contentDescription = name + if (lit) ", selected" else "" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            ) { PhosIcon(icon, c, Modifier.size(14.dp)); BasicText(name, style = Type.Label.copy(fontSize = 13.5.sp, color = c), maxLines = 1) }
        }
    }
}

/** Opens with the keyboard; the cross closes it and shows everything again. */
@Composable
private fun FindField(haze: GlassBackdrop, value: String, label: String, onChange: (String) -> Unit, close: () -> Unit) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val open = remember { Animatable(if (com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion) 1f else 0.3f) }
    LaunchedEffect(Unit) { launch { runCatching { focus.requestFocus() } }; open.animateTo(1f, spring(0.86f, 420f)) }
    Row(
        Modifier.layout { m, c -> val w = (250.dp.toPx() * open.value).toInt(); val p = m.measure(c.copy(minWidth = w, maxWidth = w)); layout(p.width, p.height) { p.place(0, 0) } }
            .height(42.dp).glass(haze, 6.dp).padding(start = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PhosIcon(Phos.MAGNIFYING_GLASS, Xc.Muted, Modifier.size(15.dp))
        BasicTextField(
            value, { onChange(it.take(40)) }, Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = label }, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = SolidColor(Xc.Accent),
            decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { if (value.isEmpty()) BasicText(label, style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted), maxLines = 1); inner() } },
        )
        Box(Modifier.size(42.dp).pressable(onClick = close).semantics { contentDescription = "Close the search" }, contentAlignment = Alignment.Center) { PhosIcon(Phos.X, Xc.Muted, Modifier.size(13.dp)) }
    }
}

/** A second one of a world, before you change a lot in it. */
@Composable
private fun CopyDialog(vm: LauncherViewModel, w: WorldEntry, haze: GlassBackdrop, cancel: () -> Unit, copy: () -> Unit) {
    val size by produceState<Long?>(null, w.folder) { value = runCatching { vm.worldSize(w) }.getOrNull() }
    SpaceDialog(haze, cancel) {
        BasicText("Copy ${w.name}?", style = Type.Title.copy(fontSize = 20.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        BasicText("You get a second one to try things in, and this one stays as it is." + (size?.let { " It takes another ${sizeText(it)}." } ?: ""), style = Type.Body.copy(fontSize = 13.sp, lineHeight = 18.sp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { cancel() }
            XenionButton("Copy", Modifier.weight(1f), variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false) { copy() }
        }
    }
}

/** Another world: made in the game, or from a .zip somebody gave you. */
@Composable
private fun AddWorld(vm: LauncherViewModel, haze: GlassBackdrop, cancel: () -> Unit, menu: () -> Unit, there: (String) -> Unit) {
    val open = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.bringWorld(uri, there); cancel() }
    SpaceDialog(haze, cancel) {
        BasicText("Add a world", style = Type.Title.copy(fontSize = 20.sp))
        @Composable fun way(icon: Phos, title: String, about: String, onClick: () -> Unit) = Row(
            Modifier.fillMaxWidth().pressable(onClick = onClick).glassChip(8.dp).padding(horizontal = 14.dp, vertical = 11.dp).semantics(mergeDescendants = true) { },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            PhosIcon(icon, Xc.Accent, Modifier.size(22.dp))
            Column(Modifier.weight(1f)) {
                BasicText(title, style = Type.Label.copy(fontSize = 14.5.sp))
                BasicText(about, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 16.sp))
            }
            PhosIcon(Phos.CARET_RIGHT, Xc.Muted, Modifier.size(13.dp))
        }
        way(Phos.CUBE, "Make one in the game", "Opens the main menu: Singleplayer, then Create New World", menu)
        way(Phos.FOLDER_OPEN, "Bring one in", "A world from a .zip, like one you downloaded or saved here") { runCatching { open.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }.onFailure { vm.notice = "This phone has no file picker." } }
        XenionButton("Cancel", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { cancel() }
    }
}

/** A new server for the game's own list. */
@Composable
private fun AddServer(vm: LauncherViewModel, haze: GlassBackdrop, close: () -> Unit, added: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    SpaceDialog(haze, close) {
        BasicText("Add a server", style = Type.Title.copy(fontSize = 20.sp))
        AqField(name, { name = it; message = null }, "Server name", max = com.xenoorigin.xenion.quick.ServerList.MAX_NAME)
        AqField(address, { address = it.trim(); message = null }, "Server address", keyboard = androidx.compose.ui.text.input.KeyboardType.Uri, max = 260)
        message?.let { AqNote(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
            XenionButton("Add", Modifier.weight(1f), variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false) {
                message = when (vm.addServer(name, address)) {
                    null -> "Close the game first: it uses the same list."
                    AddResult.ADDED -> { added(address.trim()); null }
                    AddResult.BAD_NAME -> "Give it a name."
                    AddResult.BAD_ADDRESS -> "That address doesn't look right."
                    AddResult.BROKEN_FILE -> "The game's server list can't be read."
                    AddResult.WRITE_FAILED -> "Couldn't save it. Is the phone full?"
                }
            }
        }
    }
}

/** A small window in the middle; tapping outside it is Cancel. */
@Composable
private fun SpaceDialog(haze: GlassBackdrop, cancel: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).pointerInput(Unit) { detectTapGestures { cancel() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth(0.8f).glass(haze, 14.dp).pointerInput(Unit) { detectTapGestures { } }.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
        )
    }
}

/**
 * A world's or server's picture: [file] (a world's icon.png) or the first of [base64] (server icons, best first)
 * that decodes, shrunk off the main thread; none, or only broken ones, shows the first letter of [name] instead.
 */
@Composable
internal fun PlaceThumb(name: String, file: java.io.File?, base64: List<String?>, size: androidx.compose.ui.unit.Dp = 44.dp, describe: Boolean = true) {
    val picture by produceState<ImageBitmap?>(null, file?.path, base64) {
        value = withContext(Dispatchers.IO) {
            (if (file != null) Pictures.file(file) else Pictures.firstOf(base64))?.asImageBitmap()
        }
    }
    val has = file != null || base64.any { it != null }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.18f)).background(Xc.faint(0.08f))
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

/** Before opening a world last played in another version: it can be damaged, so ask. */
@Composable
internal fun OldWorldDialog(r: Resolved, version: String, haze: GlassBackdrop, cancel: () -> Unit, copy: (() -> Unit)? = null, play: () -> Unit) {
    SpaceDialog(haze, cancel) {
        BasicText("Open ${r.name}?", style = Type.Title.copy(fontSize = 20.sp))
        BasicText("It was last played in ${r.worldVersion}. Opening it in $version can damage it, so make a copy first.", style = Type.Body.copy(fontSize = 13.sp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { cancel() }
            if (copy != null) XenionButton("Copy first", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { copy() }
            XenionButton("Play anyway", Modifier.weight(1f), variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false) { play() }
        }
    }
}
