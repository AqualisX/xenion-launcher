package com.xenoorigin.xenion.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.pressable
import com.xenoorigin.xenion.ui.soft
import kotlinx.coroutines.delay

/** A waypoint's icon, solid, in one colour. */
@Composable
internal fun WaypointIcon(icon: String, color: Color, modifier: Modifier) {
    val shape = remember(icon) { PathParser().parsePathString(WaypointIcons.SHAPES[icon] ?: WaypointIcons.SHAPES.getValue("pin")).toPath() }
    Canvas(modifier) { scale(size.minDimension / 256f, Offset.Zero) { drawPath(shape, color) } }
}

private fun rgb(c: Int) = Color(0xFF000000.toInt() or c)
/** Dark on light colours, white on the rest: an icon has to show on any of them. */
private fun ink(c: Int) = if (rgb(c).luminance() > 0.5f) Color(0xFF10141C) else Color.White

@Composable
private fun WaypointBadge(icon: String, color: Int, size: Dp, modifier: Modifier = Modifier) = Box(
    modifier.size(size).clip(CircleShape).background(Brush.verticalGradient(listOf(lerp(rgb(color), Color.White, 0.18f), rgb(color)))),
    contentAlignment = Alignment.Center,
) { WaypointIcon(icon, ink(color), Modifier.size(size * 0.6f)) }

/**
 * The player's waypoints in this world. Left: a round map with north up and the three ways to add a point;
 * right: every point, the nearest first, with how far and which way it is. Text is typed in dialogs (their own
 * window), so the game doesn't take the keys.
 */
@Composable
internal fun WaypointSheet(state: PanelState) {
    var report by remember { mutableStateOf<WaypointLink.Report?>(null) }
    var waited by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { state.waypoint(WaypointLink.watch(false)) } }
    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            if (tick % 4 == 0) state.waypoint(WaypointLink.watch(true))
            val r = FpsListener.waypoints()
            if (r != null) report = r else waited++
            tick++
            delay(250)
        }
    }
    WaypointPanel(state, report, slow = waited > 12)
}

@Composable
internal fun WaypointPanel(state: PanelState, report: WaypointLink.Report?, slow: Boolean = false) {
    var editing by remember { mutableStateOf<WaypointLink.Point?>(null) }
    var typing by remember { mutableStateOf(false) }
    /** Highest id before "Here"/"Looking at": the next new point opens for naming. */
    var renameAfter by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(report) {
        val before = renameAfter ?: return@LaunchedEffect
        report?.points?.filter { it.id > before }?.maxByOrNull { it.id }?.let { editing = it; renameAfter = null }
    }
    fun close() { state.waypointsOpen = false }
    /** The first colour no point has yet, so new ones are easy to tell apart. */
    fun fresh(): Int = WaypointLink.COLORS.firstOrNull { c -> report?.points?.none { it.color == c } ?: true } ?: WaypointLink.COLORS[(report?.points?.size ?: 0) % WaypointLink.COLORS.size]
    fun create(message: String) {
        renameAfter = report?.points?.maxOfOrNull { it.id } ?: 0
        state.waypoint(message)
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pressable { close() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(12.dp).widthIn(max = 760.dp).fillMaxWidth().fillMaxHeight().glassPanel(22.dp, 0.92f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile("waypoints", 38.dp)
                Column(Modifier.weight(1f)) {
                    BasicText("Waypoints", style = Type.Title.copy(fontSize = 18.sp))
                    BasicText(
                        report?.let { "${it.world}  ·  ${WaypointLink.dimName(it.dim)}  ·  ${it.x} ${it.y} ${it.z}" } ?: "Waiting for the game…",
                        style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicText(if (state.isOn("waypoints")) "Shown in game" else "Hidden in game", style = Type.Small)
                XSwitch(state.isOn("waypoints")) { state.setValue("waypoints", if (it) "1" else "0") }
                Box(Modifier.size(40.dp).clip(CircleShape).background(Xc.Fill).pressable { close() }.semantics { contentDescription = "Close waypoints" }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, Xc.Text, Modifier.size(14.dp))
                }
            }

            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(232.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoundMap(report, Modifier.weight(1f).fillMaxWidth()) { editing = it }
                    val ready = report != null
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AddTile("plus", "Here", "Add a point where you stand", ready, Modifier.weight(1f), lit = true) { create(WaypointLink.here(fresh(), "")) }
                        AddTile("crosshair", "Look at", "Add a point at the block you look at", ready, Modifier.weight(1f)) { create(WaypointLink.look(fresh(), "")) }
                        AddTile("keystrokes", "Type", "Add a point at coordinates you type", ready, Modifier.weight(1f)) { typing = true }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        report == null -> Nothing("waypoints", if (slow) "No answer from the game" else "Asking the game for your waypoints…",
                            if (slow) "Be in a world with Fenix Client on, then open this again." else "")
                        report.points.isEmpty() -> Nothing("waypoints", "No waypoints in this world yet", "Tap Here to mark where you stand, or aim at a block and tap Look at.")
                        else -> Points(state, report) { editing = it }
                    }
                }
            }
        }
    }

    editing?.let { p -> EditDialog(state, p) { editing = null } }
    if (typing) CoordsDialog(report, fresh(), onAdd = { state.waypoint(it) }) { typing = false }
}

/** Your points from above: north is up, you are in the middle, and the rings are about 60 and 300 blocks away. */
@Composable
private fun RoundMap(report: WaypointLink.Report?, modifier: Modifier, onPick: (WaypointLink.Point) -> Unit) = BoxWithConstraints(
    modifier.glassTile(18.dp), contentAlignment = Alignment.Center,
) {
    val side = minOf(maxWidth, maxHeight) - 16.dp
    val line = Xc.Text; val accent = Xc.Accent
    Canvas(Modifier.size(side)) {
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.04f))), r)
        listOf(1f, 0.64f, 0.35f).forEach { k -> drawCircle(line.copy(alpha = if (k == 1f) 0.22f else 0.10f), r * k, style = Stroke(1.dp.toPx())) }
        drawLine(line.copy(alpha = 0.07f), Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1.dp.toPx())
        drawLine(line.copy(alpha = 0.07f), Offset(center.x, center.y - r), Offset(center.x, center.y + r), 1.dp.toPx())
        if (report != null) rotate(report.yaw - 180f) {
            // what you look at, and you
            drawPath(Path().apply { moveTo(center.x, center.y); lineTo(center.x - r * 0.42f, center.y - r * 0.72f); lineTo(center.x + r * 0.42f, center.y - r * 0.72f); close() },
                Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.34f)), center.y - r * 0.72f, center.y))
            val u = 7.dp.toPx()
            drawPath(Path().apply { moveTo(center.x, center.y - u); lineTo(center.x - u * 0.72f, center.y + u * 0.8f); lineTo(center.x, center.y + u * 0.42f); lineTo(center.x + u * 0.72f, center.y + u * 0.8f); close() }, Color.White)
        }
    }
    BasicText("N", Modifier.offset(y = -side / 2 + 9.dp), style = Type.Label.copy(fontSize = 10.sp, color = Xc.Accent))
    val half = side / 2 - 13.dp
    report?.points?.filter { it.dim == report.dim }?.sortedByDescending { it.distance }?.forEach { p ->
        val (x, y) = WaypointLink.onMap(report, p)
        Box(
            Modifier.offset(half * x, half * y).size(28.dp).clip(CircleShape).pressable { onPick(p) }.graphicsLayer { alpha = if (p.on) 1f else 0.45f }
                .semantics { contentDescription = "${p.name} on the map" },
            contentAlignment = Alignment.Center,
        ) { WaypointBadge(p.icon, p.color, 19.dp, Modifier.border(1.5.dp, Color(0xCC0A0E15), CircleShape)) }
    }
}

@Composable
private fun AddTile(icon: String, label: String, about: String, enabled: Boolean, modifier: Modifier, lit: Boolean = false, onClick: () -> Unit) = Column(
    modifier.graphicsLayer { alpha = if (enabled) 1f else 0.45f }.glassTile(14.dp, selected = lit).pressable(enabled = enabled, onClick = onClick)
        .semantics { contentDescription = about }.padding(vertical = 9.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
) {
    ToolIcon(icon, if (lit) Xc.Accent else Xc.Text, Modifier.size(20.dp))
    BasicText(label, style = Type.Label.copy(fontSize = 12.sp, color = if (lit) Xc.Accent else Xc.Text), maxLines = 1)
}

@Composable
private fun Nothing(icon: String, title: String, about: String) = Column(
    Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
) {
    IconTile(icon, 48.dp, on = false)
    BasicText(title, style = Type.Label.copy(fontSize = 15.sp, textAlign = TextAlign.Center))
    if (about.isNotEmpty()) BasicText(about, style = Type.Small.copy(textAlign = TextAlign.Center))
}

@Composable
private fun Points(state: PanelState, r: WaypointLink.Report, onEdit: (WaypointLink.Point) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val shown = r.points.count { it.on }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(if (r.points.size == 1) "1 point" else "${r.points.size} points", Modifier.weight(1f), style = Type.Label)
        val hide = shown > 0
        Box(Modifier.height(32.dp).clip(soft(16.dp)).background(Xc.Fill).pressable { state.waypoint(WaypointLink.all(!hide)) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            BasicText(if (hide) "Hide all" else "Show all", style = Type.Label.copy(fontSize = 12.sp))
        }
    }
    val sorted = r.points.sortedWith(compareBy<WaypointLink.Point> { it.dim != r.dim }.thenBy { if (it.distance < 0) Long.MAX_VALUE else it.distance })
    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(sorted, key = { it.id }) { p -> PointRow(state, r, p) { onEdit(p) } }
    }
}

@Composable
private fun PointRow(state: PanelState, r: WaypointLink.Report, p: WaypointLink.Point, onEdit: () -> Unit) {
    val here = p.dim == r.dim
    Row(
        Modifier.fillMaxWidth().clip(soft(16.dp))
            .background(Brush.horizontalGradient(listOf(rgb(p.color).copy(alpha = if (p.on) 0.20f else 0.05f), Xc.Fill.copy(alpha = 0.06f))))
            .border(1.dp, rgb(p.color).copy(alpha = if (p.on) 0.34f else 0.12f), soft(16.dp))
            .pressable(onClick = onEdit).semantics { contentDescription = "Edit ${p.name}" }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WaypointBadge(p.icon, p.color, 36.dp, Modifier.graphicsLayer { alpha = if (p.on) 1f else 0.5f })
        Column(Modifier.weight(1f)) {
            BasicText(p.name, style = Type.Label.copy(fontSize = 15.sp, color = if (p.on) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText("${p.x}  ${p.y}  ${p.z}", style = Type.Mono.copy(fontSize = 11.sp, color = Xc.Muted), maxLines = 1)
        }
        if (here) {
            val turn = WaypointLink.turn(r, p); val c = Xc.Text
            BasicText(WaypointLink.distance(p.distance), style = Type.Label.copy(fontSize = 13.sp))
            // the way to it from where you look: up = straight ahead
            if (p.distance > 2) Canvas(Modifier.size(22.dp)) {
                drawCircle(c.copy(alpha = 0.08f))
                rotate(turn) {
                    val u = size.minDimension / 2
                    drawPath(Path().apply { moveTo(center.x, center.y - u * 0.62f); lineTo(center.x - u * 0.44f, center.y + u * 0.46f); lineTo(center.x, center.y + u * 0.2f); lineTo(center.x + u * 0.44f, center.y + u * 0.46f); close() }, c)
                }
            }
        } else BasicText(WaypointLink.dimName(p.dim), Modifier.clip(soft(10.dp)).background(Xc.Fill).padding(horizontal = 9.dp, vertical = 4.dp), style = Type.Small.copy(fontSize = 11.sp))
        XSwitch(p.on) { state.waypoint(WaypointLink.on(p.id, it)) }
    }
}

@Composable
private fun Colours(color: Int, onPick: (Int) -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    WaypointLink.COLORS.forEach { c ->
        Box(
            Modifier.size(40.dp).clip(CircleShape).pressable { onPick(c) }
                .semantics { contentDescription = "Colour #${WaypointLink.hex(c)}"; stateDescription = if (c == color) "Selected" else "Not selected" },
            contentAlignment = Alignment.Center,
        ) {
            if (c == color) Box(Modifier.size(34.dp).border(2.dp, rgb(c), CircleShape))
            Box(Modifier.size(if (c == color) 24.dp else 28.dp).clip(CircleShape).background(rgb(c)))
        }
    }
}

@Composable
private fun Icons(icon: String, color: Int, onPick: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    WaypointLink.ICONS.chunked(7).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { i ->
                val on = i == icon
                Box(
                    Modifier.weight(1f).height(40.dp).clip(soft(12.dp)).background(if (on) rgb(color) else Xc.Fill).pressable { onPick(i) }
                        .semantics { contentDescription = "Icon $i"; stateDescription = if (on) "Selected" else "Not selected" },
                    contentAlignment = Alignment.Center,
                ) { WaypointIcon(i, if (on) ink(color) else Xc.Muted, Modifier.size(22.dp)) }
            }
        }
    }
}

/** The name, icon and colour of one point; moves it to where you stand, or deletes it. */
@Composable
private fun EditDialog(state: PanelState, p: WaypointLink.Point, close: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var color by remember(p.id) { mutableIntStateOf(p.color) }
    var icon by remember(p.id) { mutableStateOf(p.icon) }
    var confirm by remember(p.id) { mutableStateOf(false) }
    DialogCard(close) {
        WaypointForm(name, { name = it }, icon, { icon = it }, color, { color = it }, "${p.x}  ${p.y}  ${p.z}  ·  ${WaypointLink.dimName(p.dim)}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            XenionButton(if (confirm) "Sure?" else "Delete", Modifier.weight(1f), variant = if (confirm) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                if (!confirm) confirm = true else { state.waypoint(WaypointLink.delete(p.id)); close() }
            }
            XenionButton("Move here", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { state.waypoint(WaypointLink.move(p.id)); close() }
            XenionButton("Save", Modifier.weight(1f), size = ButtonSize.SM, enableParticles = false, enabled = WaypointLink.cleanName(name).isNotEmpty()) {
                if (WaypointLink.cleanName(name) != p.name) WaypointLink.rename(p.id, name)?.let { state.waypoint(it) }
                if (color != p.color) state.waypoint(WaypointLink.color(p.id, color))
                if (icon != p.icon) state.waypoint(WaypointLink.icon(p.id, icon))
                close()
            }
        }
    }
}

@Composable
internal fun WaypointForm(name: String, onName: (String) -> Unit, icon: String, onIcon: (String) -> Unit, color: Int, onColor: (Int) -> Unit, about: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        WaypointBadge(icon, color, 52.dp)
        Column(Modifier.weight(1f)) { Field(about, name, "Name", KeyboardType.Text) { onName(it.take(32)) } }
    }
    Icons(icon, color, onIcon)
    Colours(color, onColor)
}

/** A point at typed coordinates (filled with where you stand). */
@Composable
private fun CoordsDialog(report: WaypointLink.Report?, color: Int, onAdd: (String) -> Unit, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("pin") }
    var paint by remember { mutableIntStateOf(color) }
    var x by remember { mutableStateOf(report?.x?.toString() ?: "0") }
    var y by remember { mutableStateOf(report?.y?.toString() ?: "64") }
    var z by remember { mutableStateOf(report?.z?.toString() ?: "0") }
    val nx = x.toIntOrNull(); val ny = y.toIntOrNull(); val nz = z.toIntOrNull()
    DialogCard(close) {
        WaypointForm(name, { name = it }, icon, { icon = it }, paint, { paint = it }, "New point")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Coord("X", x, Modifier.weight(1f)) { x = it }
            Coord("Y", y, Modifier.weight(1f)) { y = it }
            Coord("Z", z, Modifier.weight(1f)) { z = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = close)
            val msg = if (nx != null && ny != null && nz != null) WaypointLink.at(nx, ny, nz, paint, name, icon) else null
            XenionButton("Add", Modifier.weight(1f), size = ButtonSize.SM, enableParticles = false, enabled = msg != null) { msg?.let(onAdd); close() }
        }
    }
}

/** A number box with a ± button (number keyboards often have no minus key). */
@Composable
private fun Coord(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.weight(1f)) {
            Field(label, value, "0", KeyboardType.Number) { t -> onChange(t.filter { it.isDigit() || it == '-' }.let { if (it.lastIndexOf('-') > 0) it.replace("-", "") else it }.take(9)) }
        }
        Box(
            Modifier.size(40.dp).clip(soft(10.dp)).background(Color.White.copy(alpha = 0.08f))
                .pressable { onChange(if (value.startsWith("-")) value.removePrefix("-") else "-$value") }
                .semantics { contentDescription = "Make $label negative or positive" },
            contentAlignment = Alignment.Center,
        ) { BasicText("±", style = Type.Label.copy(fontSize = 16.sp)) }
    }
}

@Composable
private fun Field(label: String, value: String, hint: String, type: KeyboardType, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText(label, style = Type.Small)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 15.sp, color = Xc.Text),
            cursorBrush = SolidColor(Xc.Accent),
            keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().height(40.dp).clip(soft(10.dp)).background(Color.Black.copy(alpha = 0.3f))
                        .border(1.dp, Surf.Border, soft(10.dp)).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) BasicText(hint, style = Type.Body.copy(fontSize = 15.sp, color = Xc.Muted))
                    inner()
                }
            },
        )
    }
}

@Composable
private fun DialogCard(close: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(vertical = 8.dp).width(420.dp).glassPanel(22.dp, 0.96f)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}
