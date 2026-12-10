package com.xenoorigin.xenion.engine

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.glassPanel
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay

private val Panel = Surf.Panel
private val Danger = Color(0xFFFF9A8F)

/**
 * The player's waypoints in this world: add one where you stand, where you look, or at coordinates;
 * turn them on or off, rename, recolour and delete. Text is typed in dialogs (their own window),
 * so the game doesn't take the keys.
 */
@Composable
internal fun WaypointSheet(state: PanelState) {
    var report by remember { mutableStateOf<WaypointLink.Report?>(null) }
    var waited by remember { mutableIntStateOf(0) }
    var color by remember { mutableIntStateOf(WaypointLink.COLORS[0]) }
    var editing by remember { mutableStateOf<WaypointLink.Point?>(null) }
    var typing by remember { mutableStateOf(false) }
    /** Highest id before "Here"/"Looking at": the next new point opens for naming. */
    var renameAfter by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) { onDispose { state.waypoint(WaypointLink.watch(false)) } }
    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            if (tick % 4 == 0) state.waypoint(WaypointLink.watch(true))
            val r = FpsListener.waypoints()
            if (r != null) {
                report = r
                renameAfter?.let { before -> r.points.filter { it.id > before }.maxByOrNull { it.id }?.let { editing = it; renameAfter = null } }
            } else waited++
            tick++
            delay(250)
        }
    }
    fun close() { state.waypointsOpen = false }
    fun create(message: String) {
        renameAfter = report?.points?.maxOfOrNull { it.id } ?: 0
        state.waypoint(message)
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pressable { close() },
        contentAlignment = Alignment.CenterEnd,
    ) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.padding(12.dp).widthIn(max = 540.dp).fillMaxWidth().fillMaxHeight().glassPanel(18.dp, 0.92f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Xc.Accent, Color(0xFF2E7BFF)))), contentAlignment = Alignment.Center) {
                    ToolIcon("waypoints", Xc.Ground, Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    BasicText("Waypoints", style = Type.Title.copy(fontSize = 18.sp))
                    val r = report
                    BasicText(
                        if (r == null) "Waiting for the game…" else "${r.world} · ${WaypointLink.dimName(r.dim)} · You: ${r.x} ${r.y} ${r.z}",
                        style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(Modifier.size(40.dp).clip(CircleShape).pressable { close() }.semantics { contentDescription = "Close waypoints" }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, Xc.Text, Modifier.size(16.dp))
                }
            }

            if (!state.isOn("waypoints")) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Xc.Accent.copy(alpha = 0.12f)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText("Waypoints are hidden in the game. Turn them on to see them.", Modifier.weight(1f), style = Type.Small.copy(color = Xc.Text))
                XSwitch(false) { state.setValue("waypoints", "1") }
            }

            // colour for new points, then the three ways to add one
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Colour", style = Type.Label)
                WaypointLink.COLORS.forEach { c -> ColorDot(c, c == color) { color = c } }
            }
            val ready = report != null
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XenionButton("Here", Modifier.weight(1f), size = ButtonSize.SM, enableParticles = false, enabled = ready,
                    icon = { GlyphIcon(Glyph.PLUS, Color.White, Modifier.size(13.dp)) }) { create(WaypointLink.here(color, "")) }
                XenionButton("Looking at", Modifier.weight(1f), size = ButtonSize.SM, enableParticles = false, enabled = ready) { create(WaypointLink.look(color, "")) }
                XenionButton("Coordinates", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = ready) { typing = true }
            }

            val r = report
            when {
                r == null -> BasicText(
                    if (waited > 12) "No answer from the game. Be in a world with Aqualis Client on, then try again." else "Asking the game for your waypoints…",
                    style = Type.Small,
                )
                r.points.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText("No waypoints in this world yet", style = Type.Label)
                    BasicText("Tap Here to mark where you stand, or aim at a block and tap Looking at.", style = Type.Small)
                }
                else -> {
                    val sorted = r.points.sortedWith(compareBy<WaypointLink.Point> { it.dim != r.dim }.thenBy { if (it.distance < 0) Long.MAX_VALUE else it.distance })
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sorted, key = { it.id }) { p -> PointRow(state, p, p.dim == r.dim) { editing = p } }
                        item(key = "foot") {
                            BasicText("Points belong to this world or server. The Nether and the End keep their own.", Modifier.padding(top = 4.dp), style = Type.Small)
                        }
                    }
                }
            }
        }
    }

    editing?.let { p -> EditDialog(state, p) { editing = null } }
    if (typing) CoordsDialog(report, color, onAdd = { state.waypoint(it) }) { typing = false }
}

@Composable
private fun ColorDot(c: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).pressable(onClick = onClick)
            .semantics { contentDescription = "Colour #${WaypointLink.hex(c)}"; stateDescription = if (selected) "Selected" else "Not selected" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(if (selected) 28.dp else 22.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or c))
                .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.3f), CircleShape),
        )
    }
}

@Composable
private fun PointRow(state: PanelState, p: WaypointLink.Point, here: Boolean, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glassTile(14.dp).graphicsLayer { alpha = if (p.on) 1f else 0.6f }
            .border(1.dp, Surf.Border, RoundedCornerShape(12.dp)).pressable(onClick = onEdit).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0xFF000000.toInt() or p.color)))
        Column(Modifier.weight(1f)) {
            BasicText(
                (if (p.death) "☠ " else "") + p.name,
                style = Type.Body.copy(fontSize = 15.sp, color = if (p.on) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                "${p.x} ${p.y} ${p.z}  ·  " + if (here) WaypointLink.distance(p.distance) else "in the ${WaypointLink.dimName(p.dim)}",
                style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(Color.White.copy(alpha = 0.08f)).pressable(onClick = onEdit)
                .semantics { contentDescription = "Edit ${p.name}" }.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { BasicText("Edit", style = Type.Label.copy(fontSize = 13.sp)) }
        XSwitch(p.on) { state.waypoint(WaypointLink.on(p.id, it)) }
    }
}

/** Rename, recolour or delete one point. */
@Composable
private fun EditDialog(state: PanelState, p: WaypointLink.Point, close: () -> Unit) {
    var name by remember(p.id) { mutableStateOf(p.name) }
    var color by remember(p.id) { mutableIntStateOf(p.color) }
    var confirm by remember(p.id) { mutableStateOf(false) }
    DialogCard(close) {
        BasicText("Waypoint", style = Type.Title.copy(fontSize = 18.sp))
        BasicText("${p.x} ${p.y} ${p.z} · ${WaypointLink.dimName(p.dim)}", style = Type.Small)
        Field("Name", name, "Name", KeyboardType.Text) { name = it.take(32) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WaypointLink.COLORS.forEach { c -> ColorDot(c, c == color) { color = c } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            XenionButton(if (confirm) "Tap to delete" else "Delete", Modifier.weight(1f), variant = if (confirm) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                if (!confirm) confirm = true else { state.waypoint(WaypointLink.delete(p.id)); close() }
            }
            XenionButton("Save", Modifier.weight(1f), size = ButtonSize.SM, enableParticles = false, enabled = WaypointLink.cleanName(name).isNotEmpty()) {
                if (WaypointLink.cleanName(name) != p.name) WaypointLink.rename(p.id, name)?.let { state.waypoint(it) }
                if (color != p.color) state.waypoint(WaypointLink.color(p.id, color))
                close()
            }
        }
    }
}

/** A point at typed coordinates (filled with where you stand). */
@Composable
private fun CoordsDialog(report: WaypointLink.Report?, color: Int, onAdd: (String) -> Unit, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var x by remember { mutableStateOf(report?.x?.toString() ?: "0") }
    var y by remember { mutableStateOf(report?.y?.toString() ?: "64") }
    var z by remember { mutableStateOf(report?.z?.toString() ?: "0") }
    val nx = x.toIntOrNull(); val ny = y.toIntOrNull(); val nz = z.toIntOrNull()
    DialogCard(close) {
        BasicText("Add at coordinates", style = Type.Title.copy(fontSize = 18.sp))
        Field("Name", name, "Name (optional)", KeyboardType.Text) { name = it.take(32) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Coord("X", x, Modifier.weight(1f)) { x = it }
            Coord("Y", y, Modifier.weight(1f)) { y = it }
            Coord("Z", z, Modifier.weight(1f)) { z = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = close)
            val msg = if (nx != null && ny != null && nz != null) WaypointLink.at(nx, ny, nz, color, name) else null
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
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.08f))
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
                    Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.3f))
                        .border(1.dp, Surf.Border, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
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
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.width(420.dp).glassPanel(18.dp, 0.96f)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}
