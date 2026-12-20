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

/** Pick where Play goes: the main menu, a recent place, a world from saves/, or a server from the game's list. */
@Composable
internal fun QuickJoinSheet(vm: LauncherViewModel, haze: HazeState, still: Boolean, close: () -> Unit) {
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
internal fun PlaceThumb(name: String, file: java.io.File?, base64: List<String?>, size: androidx.compose.ui.unit.Dp = 44.dp, describe: Boolean = true) {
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
internal fun OldWorldDialog(r: Resolved, version: String, haze: HazeState, cancel: () -> Unit, play: () -> Unit) {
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
