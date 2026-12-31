package com.xenoorigin.xenion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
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
import com.xenoorigin.xenion.quick.playedAgo
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.Vec3
import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.LocalLobby
import com.xenoorigin.xenion.ui.world.Orrery
import com.xenoorigin.xenion.ui.world.PlanetKind
import com.xenoorigin.xenion.ui.world.WorldShop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Somewhere Play can take you: a world or a server, and the little planet that stands for it. */
internal data class Place(val target: QuickTarget, val name: String, val look: PlanetKind, val world: WorldEntry? = null, val server: ServerEntry? = null)

/** Which worlds and servers are shown, in what order, on which page. */
internal object WorldChoice {
    private fun looks(all: List<String>) = Orrery.looks(all)
    private fun String.has(find: String) = find.isBlank() || contains(find.trim(), ignoreCase = true)

    fun worlds(all: List<WorldEntry>, find: String, byName: Boolean): List<Place> {
        val looks = looks(all.map { it.folder })
        val order = if (byName) all.sortedBy { it.name.lowercase() } else all.sortedByDescending { it.lastPlayed }
        return order.filter { it.name.has(find) }.map { Place(QuickTarget.World(it.folder), it.name, looks.getValue(it.folder), world = it) }
    }

    /** The ones you [went] to lately first, then as in the game's list; a server listed twice is one place. */
    fun servers(all: List<ServerEntry>, went: List<QuickTarget>, find: String): List<Place> {
        val each = all.distinctBy { it.address }; val looks = looks(each.map { it.address })
        fun rank(s: ServerEntry) = went.indexOf(QuickTarget.Server(s.address)).let { if (it < 0) went.size else it }
        return each.sortedBy(::rank).filter { it.name.has(find) || it.address.has(find) }.map { Place(QuickTarget.Server(it.address), it.name, looks.getValue(it.address), server = it) }
    }

    fun pages(n: Int) = maxOf(1, (n + Orrery.SLOTS - 1) / Orrery.SLOTS)
    fun page(all: List<Place>, i: Int) = all.drop(i.coerceIn(0, pages(all.size) - 1) * Orrery.SLOTS).take(Orrery.SLOTS)
    fun pageOf(all: List<Place>, t: QuickTarget) = all.indexOfFirst { it.target == t }.coerceAtLeast(0) / Orrery.SLOTS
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
    else -> null
}

private val OnSpace = Color(0xFFF4ECEE)
private val SpaceShadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 2f), 9f)

/**
 * Where to go in the game just launched: your worlds (or servers) are little planets round a sun, you
 * stand beside them. Tap one to pick it (again to go there), Play goes there, Main menu opens the game
 * at its own start. Swipe or use the arrows for more of them.
 */
@Composable
internal fun WorldsScreen(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    val lobby = LocalLobby.current
    val cache = LocalContext.current.cacheDir
    val left = Xc.panelLeft
    var servers by remember { mutableStateOf(vm.quickTarget is QuickTarget.Server) }
    var find by remember { mutableStateOf("") }
    var byName by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(0) }
    var picked by remember { mutableStateOf(vm.quickTarget) }
    var read by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var old by remember { mutableStateOf<Resolved?>(null) }
    // the game changes saves/ and servers.dat, so they are read again each time
    LaunchedEffect(vm.version.id, vm.launching) { withContext(Dispatchers.IO) { runCatching { vm.refreshPlaces() } }; read = true }
    val list = (vm.quickServers as? ServerRead.Ok)?.servers.orEmpty()
    // each server is asked once while the servers are open; a newly added one is asked when it shows up
    LaunchedEffect(servers, list.map { it.address }) { if (servers) vm.refreshPings() }
    DisposableEffect(Unit) { onDispose { vm.forgetPings() } }

    val places = remember(servers, find, byName, vm.quickWorlds, list, vm.quickRecent) {
        if (servers) WorldChoice.servers(list, vm.quickRecent, find) else WorldChoice.worlds(vm.quickWorlds, find, byName)
    }
    val pages = WorldChoice.pages(places.size)
    LaunchedEffect(read, servers) { if (read) page = WorldChoice.pageOf(places, picked) }
    val at = page.coerceIn(0, pages - 1)
    val shown = WorldChoice.page(places, at)
    val on = shown.indexOfFirst { it.target == picked }.let { if (it < 0 && shown.isNotEmpty()) 0 else it }

    // the 3D side: which planets, and a new round each time others come out
    val arrive = remember { Animatable(if (still) 1f else 0f) }
    var first by remember { mutableStateOf(true) }
    SideEffect { lobby?.world?.let { it.worldPicked = on; it.worldsLeft = left } }
    LaunchedEffect(shown.map { it.target }) {
        if (first) lobby?.world?.worlds = emptyList()
        if (shown.isEmpty()) { lobby?.world?.worlds = emptyList(); return@LaunchedEffect }
        if (!still) arrive.snapTo(0f)
        val from = android.os.SystemClock.uptimeMillis()
        for (p in shown) if (WorldShop.readyPlanet(p.look) == null) withContext(Dispatchers.Default) { WorldShop.planet(p.look) }
        // the first ones come out as the camera gets there
        if (first && !still) delay((950 + com.xenoorigin.xenion.ui.world.Flyer.DASH_MS - (android.os.SystemClock.uptimeMillis() - from)).coerceAtLeast(0))
        first = false
        lobby?.world?.let { w -> w.worlds = shown.map { WorldShop.readyPlanet(it.look) }; w.worldsRound++ }
        if (!still) arrive.animateTo(1f, tween(1150, easing = androidx.compose.animation.core.LinearEasing)) else arrive.snapTo(1f)
    }

    fun go(t: QuickTarget) {
        if (busyWith(vm) != null) return
        vm.selectQuickTarget(t)
        lobby?.world?.goingTo = shown.indexOfFirst { it.target == t } // you shoot into it once the game starts
        val r = riskyWorld(vm)
        if (r != null) old = r else vm.play()
    }
    fun turn(by: Int) { val to = (at + by).coerceIn(0, pages - 1); if (to != at) { page = to; picked = WorldChoice.page(places, to).first().target } }
    val back = { vm.choosing = false }
    BackHandler { when { old != null -> old = null; adding -> adding = false; else -> back() } }

    Box(
        Modifier.fillMaxSize().pointerInput(pages, at, left) {
            var far = 0f
            detectHorizontalDragGestures(onDragStart = { far = 0f }, onDragEnd = { if (kotlin.math.abs(far) > 48.dp.toPx()) turn(if (far < 0) 1 else -1) }) { _, d -> far += d }
        },
    ) {
        Planets(vm, haze, shown, on, left, arrive) { i -> if (i == on) go(shown[i].target) else picked = shown[i].target }
        Column(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoundIcon(Glyph.LEFT, "Back", back)
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        listOf(false to "Worlds", true to "Servers").forEach { (s, name) ->
                            val lit = servers == s
                            val c by animateColorAsState(if (lit) OnSpace else OnSpace.copy(alpha = 0.55f), tween(160), label = "kind")
                            BasicText(
                                name, style = Type.Title.copy(fontSize = 24.sp, color = c, shadow = SpaceShadow),
                                modifier = Modifier.pressable(role = Role.Tab) { if (!lit) { servers = s; find = ""; picked = vm.quickTarget } }
                                    .semantics { contentDescription = name + if (lit) ", selected" else "" },
                            )
                        }
                    }
                    BasicText(vm.game.name + " · " + vm.version.id, style = Type.Small.copy(fontSize = 12.sp, color = OnSpace.copy(alpha = 0.75f), shadow = SpaceShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!servers && vm.quickWorlds.size > 1) SpaceChip(haze, if (byName) "A to Z" else "Recent", "Order: " + if (byName) "by name" else "last played first") { byName = !byName; page = 0 }
                if ((if (servers) list.size else vm.quickWorlds.size) > 1) FindField(haze, find, if (servers) "Find a server" else "Find a world") { find = it; page = 0 }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val nothing = when {
                    !read || shown.isNotEmpty() -> null
                    find.isNotBlank() -> "Nothing found"
                    servers && vm.quickServers is ServerRead.Broken -> "The game's server list can't be read"
                    servers -> "No servers yet"
                    else -> "No worlds yet"
                }
                if (nothing != null) BasicText(nothing, style = Type.Title.copy(fontSize = 18.sp, color = OnSpace, shadow = SpaceShadow), modifier = Modifier.padding(top = 120.dp, end = if (left) 0.dp else 240.dp, start = if (left) 240.dp else 0.dp))
            }
            val go = shown.getOrNull(on)
            val play: @Composable () -> Unit = {
                PlayButton(busyWith(vm) ?: if (go == null) "Main menu" else "Play", Modifier.width(220.dp), enabled = busyWith(vm) == null, height = 50.dp) { go(go?.target ?: QuickTarget.MainMenu) }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (left) { play(); Box(Modifier.weight(1f)) }
                if (go != null) SpaceChip(haze, "Main menu", "Main menu") { go(QuickTarget.MainMenu) }
                if (servers && vm.quickServers is ServerRead.Ok) SpaceChip(haze, "Add server", "Add server") { adding = true }
                if (pages > 1) Pager(haze, at, pages) { turn(it) }
                if (!left) { Box(Modifier.weight(1f)); play() }
            }
        }
        if (adding) AddServer(vm, haze, { adding = false }) { address -> find = ""; page = 0; picked = QuickTarget.Server(address); adding = false }
        old?.let { r -> OldWorldDialog(r, vm.version.id, haze, cancel = { old = null }) { old = null; vm.play() } }
    }
}

// ------------------------------------------------------------------------------------------------ the planets

/** The touch spots over the small worlds, their names, and more about the picked one. */
@Composable
private fun BoxScope.Planets(vm: LauncherViewModel, haze: GlassBackdrop, shown: List<Place>, on: Int, left: Boolean, arrive: Animatable<Float, *>, tap: (Int) -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var root by remember { mutableStateOf(Size.Zero) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize().onGloballyPositioned { c -> origin = c.positionInRoot(); val r = c.findRootCoordinates().size; root = Size(r.width.toFloat(), r.height.toFloat()) }) {
        if (root.height <= 0f) return@Box
        shown.forEachIndexed { i, p ->
            val (c, r) = spotOf(i, left, root) ?: return@forEachIndexed
            val x = c.x - origin.x; val y = c.y - origin.y
            val lit = i == on
            val about = about(vm, p)
            val ping = p.server?.let { vm.serverInfo[it.address.trim()] }
            val side = maxOf(r * 2f, with(density) { 48.dp.toPx() })
            Box(
                Modifier.offset { IntOffset((x - side / 2).toInt(), (y - side / 2).toInt()) }.size(with(density) { side.toDp() })
                    .pressable(role = Role.RadioButton) { tap(i) }
                    .semantics { contentDescription = (listOf(p.name) + about + listOfNotNull(said(ping), "picked".takeIf { lit })).joinToString(", ") },
            )
            // under its planet, or over it when that would be off the screen
            val under = y + r < root.height * 0.76f
            val grow by animateFloatAsState(if (lit) 1f else 0f, spring(0.8f, 420f), label = "lit")
            val wide = with(density) { 220.dp.toPx() }
            Box(
                Modifier.offset { IntOffset((x - wide / 2).toInt(), (if (under) y + r * 1.06f + 4.dp.toPx() else y - r * 1.06f - 74.dp.toPx()).toInt()) }.width(220.dp).height(70.dp)
                    .graphicsLayer { alpha = ((arrive.value * 1.15f - 0.55f - 0.06f * i) * 6f).coerceIn(0f, 1f); translationY = (if (under) -6f else 6f) * (1f - grow) },
                contentAlignment = if (under) Alignment.TopCenter else Alignment.BottomCenter,
            ) {
                if (lit) PickedTag(vm, haze, p, about, ping)
                else BasicText(p.name, style = Type.Small.copy(fontSize = 12.sp, color = OnSpace, shadow = SpaceShadow), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp).padding(top = 2.dp).clearAndSetSemantics { })
            }
        }
    }
}

/** Where small world [i] is on a screen of [root] pixels, and how far it reaches round that. */
private fun spotOf(i: Int, left: Boolean, root: Size): Pair<Offset, Float>? {
    val shot = Orrery.shot(left); val aspect = root.width / root.height; val p = Orrery.place(i, aspect, left)
    val (x, y) = LobbyCamera.onScreen(shot, aspect, p[0], p[1], p[2]) ?: return null
    val up = LobbyCamera.unturn(shot).transform(Vec3(0f, Orrery.reach(i), 0f))
    val (_, top) = LobbyCamera.onScreen(shot, aspect, p[0] + up[0], p[1] + up[1], p[2] + up[2]) ?: return null
    return Offset(x * root.width, y * root.height) to kotlin.math.abs(y - top) * root.height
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

@Composable
private fun PickedTag(vm: LauncherViewModel, haze: GlassBackdrop, p: Place, about: List<String>, ping: PingState?) {
    val status = (ping as? PingState.Done)?.status
    Row(
        Modifier.glass(haze, 6.dp).padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp).clearAndSetSemantics { p.world?.icon?.let { contentDescription = "Picture of ${p.name}" } },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // the live icon first, then the one the game saved (also when the live one is broken)
        PlaceThumb(p.name, p.world?.icon, if (p.server != null) listOf(status?.favicon, p.server.icon) else emptyList(), 38.dp, describe = false)
        Column(Modifier.widthIn(max = 150.dp)) {
            BasicText(p.name, style = Type.Label.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val old = p.world?.version != null && p.world.version != vm.version.id
            BasicText(
                about.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = Type.Small.copy(fontSize = 11.sp, color = if (status != null) pingColor(status.pingMs) else if (old) Warm else Xc.Muted),
            )
            status?.let { Motd.lines(it.motd) }?.firstOrNull { it.isNotEmpty() }?.let { MotdLine(it, com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion) }
        }
    }
}

private val Warm = Color(0xFFE8C96A)

// ------------------------------------------------------------------------------------------------ small pieces

@Composable
private fun SpaceChip(haze: GlassBackdrop, label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).pressable(onClick = onClick).glass(haze, 6.dp).semantics { contentDescription = description }.padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Label.copy(fontSize = 14.sp), maxLines = 1) }
}

@Composable
private fun Pager(haze: GlassBackdrop, at: Int, pages: Int, turn: (Int) -> Unit) {
    Row(Modifier.height(44.dp).glass(haze, 6.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable fun arrow(g: Glyph, name: String, by: Int, can: Boolean) = Box(
            Modifier.size(44.dp).pressable(enabled = can) { turn(by) }.semantics { contentDescription = name }, contentAlignment = Alignment.Center,
        ) { GlyphIcon(g, if (can) Xc.Text else Xc.Muted.copy(alpha = 0.4f), Modifier.size(16.dp)) }
        arrow(Glyph.LEFT, "Previous page", -1, at > 0)
        BasicText("${at + 1} / $pages", style = Type.Label.copy(fontSize = 14.sp), modifier = Modifier.semantics { contentDescription = "Page ${at + 1} of $pages"; liveRegion = LiveRegionMode.Polite })
        arrow(Glyph.RIGHT, "Next page", 1, at < pages - 1)
    }
}

@Composable
private fun FindField(haze: GlassBackdrop, value: String, label: String, onChange: (String) -> Unit) {
    Row(Modifier.width(190.dp).height(44.dp).glass(haze, 6.dp).padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(16.dp))
        BasicTextField(
            value, { onChange(it.take(40)) }, Modifier.weight(1f).semantics { contentDescription = label }, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = SolidColor(Xc.Accent),
            decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { if (value.isEmpty()) BasicText(label, style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted), maxLines = 1); inner() } },
        )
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
internal fun OldWorldDialog(r: Resolved, version: String, haze: GlassBackdrop, cancel: () -> Unit, play: () -> Unit) {
    SpaceDialog(haze, cancel) {
        BasicText("Open ${r.name}?", style = Type.Title.copy(fontSize = 20.sp))
        BasicText("It was last played in ${r.worldVersion}. Opening it in $version can damage it, so make a copy first.", style = Type.Body.copy(fontSize = 13.sp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { cancel() }
            XenionButton("Play anyway", Modifier.weight(1f), variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false) { play() }
        }
    }
}
