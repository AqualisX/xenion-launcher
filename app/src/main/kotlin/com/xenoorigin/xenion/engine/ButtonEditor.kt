package com.xenoorigin.xenion.engine

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.pressable
import kotlin.math.roundToInt

private val Clash = Color(0xFFFFB26B)
private val Gone = Color(0xFFFF9B93)

/**
 * One place for every button on the game's screen: the game's own and the round Fenix ones.
 * Drag one and it lines up by itself with the edges and the other buttons; pinch or use − and + for
 * its size. With none picked the size buttons change them all. The game's own can also be added, given
 * something else to do and taken away ([ButtonPicker]). Nothing is kept until Done.
 */
@Composable
internal fun ButtonEditor(state: PanelState, pad: PadHost) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF020814).copy(alpha = 0.55f))) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        fun items(layout: PadLayout?, dock: Map<String, DockLayout.Slot>): List<ButtonPlan.Item> {
            val own = ButtonPlan.ofDock(dock.filterKeys { dockWanted(state, it) }, w, h, density)
            return layout?.items(w, h, density, pad.scale).orEmpty() +
                DockLayout.KEYS.mapNotNull { k -> own[k]?.let { ButtonPlan.Item("dock:$k", DOCK_NAMES[k] ?: k, k, it, square = true, corner = 100f) } }
        }
        var layout by remember { mutableStateOf(pad.current()) }
        var all by remember(w, h) { mutableStateOf(items(layout, DockLayout.KEYS.associateWith { state.dock[it] ?: DockLayout.default(it) })) }
        var fresh by remember { mutableStateOf(false) }
        var picked by remember { mutableStateOf<String?>(null) }
        var dragging by remember { mutableStateOf(false) }
        var lines by remember { mutableStateOf<Pair<Float?, Float?>>(null to null) }
        // what new buttons and changed ones do; a button of the layout that is no longer in [all] is taken away
        var acts by remember { mutableStateOf<Map<String, PadAction>>(emptyMap()) }
        // the list of things to do is open: for a new button (""), or for the one with this id
        var choosing by remember { mutableStateOf(if (state.buttonsAdd) "" else null) }
        var made by remember { mutableIntStateOf(0) }
        fun act(id: String) = acts[id] ?: layout?.action(id)
        data class Step(val items: List<ButtonPlan.Item>, val layout: PadLayout?, val fresh: Boolean, val acts: Map<String, PadAction>)
        val undo = remember { mutableStateListOf<Step>() }
        fun keep() { undo += Step(all, layout, fresh, acts); if (undo.size > 40) undo.removeAt(0) }
        fun move(id: String, b: ButtonPlan.Box) { all = all.map { if (it.id == id) it.copy(box = b) else it } }
        fun resize(by: Float) {
            val p = picked
            all = all.map { if (p == null || it.id == p) it.copy(box = ButtonPlan.scale(it.box, by, (if (it.id.startsWith("dock:")) DockLayout.MIN_SIZE else 26) * density, if (it.id.startsWith("dock:")) DockLayout.MAX_SIZE * density else h * 0.7f, w, h)) else it }
        }
        fun back() { val s = undo.removeAt(undo.size - 1); all = s.items; layout = s.layout; fresh = s.fresh; acts = s.acts; if (all.none { it.id == picked }) picked = null }
        fun close() { state.buttonsAdd = false; state.buttonsEdit = false }
        /** A new button next to the tools, or button [id] with something else to do. */
        fun choose(id: String, a: PadAction) {
            keep(); choosing = null
            if (id.isNotEmpty()) { acts = acts + (id to a); all = all.map { if (it.id == id) it.copy(name = a.name, icon = PadIcons.of(a.keys, false)) else it }; return }
            val new = "new:${made++}"; val size = PadLayout.NEW_SIZE * density * pad.scale / 100f
            val tools = ButtonPlan.Box(w / 2 - 170 * density, h / 2 - 105 * density, 340 * density, 210 * density)
            acts = acts + (new to a)
            all = all + ButtonPlan.Item(new, a.name, PadIcons.of(a.keys, false), ButtonPlan.free(size, all.map { it.box } + tools, w, h, 8 * density, w * 0.7f, h * 0.4f), square = true, corner = PadLayout.NEW_CORNER)
            picked = new
        }
        fun done() {
            val dock = state.dock.toMutableMap()
            all.filter { it.id.startsWith("dock:") }.forEach { dock[it.id.removePrefix("dock:")] = ButtonPlan.toDock(it.box, w, h, density) }
            if (fresh) DockLayout.KEYS.filter { k -> all.none { it.id == "dock:$k" } }.forEach { dock[it] = DockLayout.default(it) }
            state.saveDock(dock)
            layout?.let { l ->
                val here = all.associateBy { it.id }
                l.put(all.filter { !it.id.startsWith("dock:") }.associate { it.id to it.box }, w, h, density, pad.scale)
                val gone = l.items(w, h, density, pad.scale).map { it.id }.filter { it !in here && l.action(it) != null }.toSet()
                l.edit(gone, acts.filterKeys { it in here }, acts.entries.filter { it.key.startsWith("new:") }.mapNotNull { (id, a) -> here[id]?.let { a to it.box } }, w, h, density, pad.scale)
                pad.save(l)
            }
            close()
        }
        val clash = ButtonPlan.clashes(all.associate { it.id to it.box })

        // the ground: a tap lets go of the picked button, two fingers resize it; the lines it lined up with
        Box(
            Modifier.fillMaxSize()
                .drawBehind {
                    val c = Xc.Accent.copy(alpha = 0.9f)
                    if (dragging) { lines.first?.let { drawLine(c, Offset(it, 0f), Offset(it, size.height), 1.5.dp.toPx()) }; lines.second?.let { drawLine(c, Offset(0f, it), Offset(size.width, it), 1.5.dp.toPx()) } }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var pinched = false
                        do {
                            val e = awaitPointerEvent()
                            if (e.changes.size >= 2) { val z = e.calculateZoom(); if (z != 1f) { if (!pinched) { pinched = true; keep() }; resize(z) }; e.changes.forEach { it.consume() } }
                        } while (e.changes.any { it.pressed })
                        if (!pinched) picked = null
                    }
                },
        )

        all.forEach { item ->
            val b = item.box; val on = item.id == picked; val bad = item.id in clash
            val shape = when {
                state.look.style == "blocky" -> RoundedCornerShape(3.dp)
                item.id.startsWith("dock:") -> dockShape(state.look)
                else -> RoundedCornerShape(percent = ((if (state.look.round >= 0 && state.look.style != "layout") state.look.round.toFloat() else item.corner) / 2).roundToInt().coerceIn(0, 50))
            }
            Box(
                Modifier.offset { IntOffset(b.x.roundToInt(), b.y.roundToInt()) }.size((b.w / density).dp, (b.h / density).dp)
                    .clip(shape)
                    .background(if (on) Brush.verticalGradient(listOf(Xc.Accent.copy(alpha = 0.7f), Xc.aBase.copy(alpha = 0.7f))) else Brush.verticalGradient(listOf(Color(0xE0213250), Color(0xE00E1A30))))
                    .border(if (on || bad) 2.dp else 1.dp, when { on -> Color.White; bad -> Clash; else -> Color.White.copy(alpha = 0.45f) }, shape)
                    .semantics { contentDescription = "${item.name} button. Drag to move."; stateDescription = if (on) "Picked" else "Not picked" }
                    .pointerInput(item.id) {
                        awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume(); picked = item.id }
                    }
                    .pointerInput(item.id, w, h) {
                        var raw = ButtonPlan.Box(0f, 0f, 1f, 1f)
                        detectDragGestures(
                            onDragStart = { keep(); picked = item.id; dragging = true; raw = all.first { it.id == item.id }.box },
                            onDragEnd = { dragging = false; lines = null to null },
                            onDragCancel = { dragging = false; lines = null to null },
                        ) { change, drag ->
                            change.consume()
                            raw = raw.copy(x = raw.x + drag.x, y = raw.y + drag.y)
                            val s = ButtonPlan.snap(ButtonPlan.keepIn(raw, w, h), all.filter { it.id != item.id }.map { it.box }, w, h, 10 * density, 8 * density, 7 * density)
                            val now = s.lineX to s.lineY
                            if (now != lines && (now.first != null || now.second != null)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lines = now; move(item.id, s.box)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(b.w, b.h) / density
                if (item.icon != null && state.padIcons || item.id.startsWith("dock:")) DockFaceIcon(item.icon ?: "more", side.dp)
                else BasicText(item.name, style = Type.Label.copy(fontSize = 12.sp, color = Color.White, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 3.dp))
            }
        }

        // the tools, in the middle where no button belongs; drag the card away if it is
        var ox by remember { mutableFloatStateOf(0f) }; var oy by remember { mutableFloatStateOf(0f) }
        val seen by animateFloatAsState(if (dragging) 0.12f else 1f, tween(140), label = "tools")
        val it = all.firstOrNull { i -> i.id == picked }
        Column(
            Modifier.align(Alignment.Center).offset { IntOffset(ox.roundToInt(), oy.roundToInt()) }.graphicsLayer { alpha = seen }
                .width(340.dp).glassPanel(16.dp, 0.95f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .pointerInput(w, h) { detectDragGestures { c, d -> c.consume(); ox = (ox + d.x).coerceIn(-w / 2, w / 2); oy = (oy + d.y).coerceIn(-h / 2, h / 2) } }
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconTile(it?.icon ?: "move", 36.dp)
                Column(Modifier.weight(1f)) {
                    BasicText(it?.name ?: "All buttons", style = Type.Label.copy(fontSize = 14.sp), maxLines = 1)
                    BasicText(
                        when { it == null -> "Drag to move, tap to change"; it.id in clash -> "It lies on another button"; else -> act(it.id)?.let { a -> PadActions.keysName(a.keys) }?.ifBlank { null } ?: "Drag it, or change its size" },
                        style = Type.Small.copy(fontSize = 11.sp, color = if (it != null && it.id in clash) Clash else Xc.Muted), maxLines = 1,
                    )
                }
                Tool("minus", "Smaller") { keep(); resize(1 / 1.08f) }
                Tool("plus", "Bigger") { keep(); resize(1.08f) }
            }
            val does = it?.let { i -> act(i.id) }
            if (it == null) Row(
                Modifier.fillMaxWidth().height(44.dp).glassTile(12.dp, selected = true).pressable { choosing = "" }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                ToolIcon("plus", Xc.Text, Modifier.size(18.dp))
                BasicText("Add a button", style = Type.Label.copy(fontSize = 14.sp), maxLines = 1)
            } else if (does != null) {
                fun set(a: PadAction) { keep(); acts = acts + (it.id to a) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Wide("undo", "Undo", Modifier.weight(1f), undo.isNotEmpty(), onClick = ::back)
                    Wide("edit", "Change", Modifier.weight(1f)) { choosing = it.id }
                    Wide("remove", "Remove", Modifier.weight(1f), tint = Gone) { keep(); all = all.filter { i -> i.id != it.id }; picked = null }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Wide("hold", "Stays pressed", Modifier.weight(1f), on = does.hold) { set(does.copy(hold = !does.hold)) }
                    Wide("in_menus", "Show in menus", Modifier.weight(1f), on = does.menus) { set(does.copy(menus = !does.menus)) }
                }
            }
            if (does == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Wide("undo", "Undo", Modifier.weight(1f), undo.isNotEmpty(), onClick = ::back)
                Wide("mirror", "Swap sides", Modifier.weight(1.3f)) { keep(); all = all.map { i -> i.copy(box = ButtonPlan.mirror(i.box, w)) } }
                Wide("time_changer", "Reset", Modifier.weight(1f)) {
                    keep(); picked = null; fresh = true; acts = emptyMap()
                    pad.fresh()?.let { f -> layout = f }
                    all = items(layout, DockLayout.KEYS.associateWith { k -> DockLayout.default(k) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XenionButton("Cancel", Modifier.weight(1f), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
                XenionButton("Done", Modifier.weight(1.3f), size = ButtonSize.SM, enableParticles = false) { done() }
            }
        }

        choosing?.let { id ->
            val here = all.mapNotNull { i -> act(i.id)?.keys?.filter { k -> k != 0 } }.toSet()
            ButtonPicker(state, it?.takeIf { i -> i.id == id }?.name, here, onClose = { choosing = null }) { a -> choose(id, a) }
        }
    }
}

internal val DOCK_NAMES = mapOf("menu" to "Fenix menu", "zoom" to "Zoom", "freelook" to "Look around", "waypoint" to "Waypoint", "emote" to "Emotes", "music" to "Music", "voice" to "Voice")

@Composable
private fun Tool(icon: String, label: String, onClick: () -> Unit) = Box(
    Modifier.size(40.dp).glassTile(12.dp).semantics { contentDescription = label }.pressable(onClick = onClick), contentAlignment = Alignment.Center,
) { ToolIcon(icon, Xc.Text, Modifier.size(20.dp)) }

@Composable
private fun Wide(icon: String, label: String, modifier: Modifier, enabled: Boolean = true, on: Boolean? = null, tint: Color? = null, onClick: () -> Unit) = Row(
    modifier.height(38.dp).glassTile(10.dp, selected = on == true).semantics { if (on != null) stateDescription = if (on) "On" else "Off" }.pressable(enabled = enabled, onClick = onClick).graphicsLayer { alpha = if (enabled) 1f else 0.4f }.padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
) {
    ToolIcon(icon, tint ?: if (on == true) Xc.Text else Xc.Accent, Modifier.size(17.dp))
    BasicText(label, style = Type.Body.copy(fontSize = 12.sp), maxLines = 1)
}
