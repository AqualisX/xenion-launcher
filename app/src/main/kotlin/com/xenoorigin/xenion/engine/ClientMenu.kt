package com.xenoorigin.xenion.engine

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.graphics.Brush
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.glassPanel
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.XenionMark
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val Sheet = Surf.Panel
private val CardBg = Surf.Card
private val Warn = Color(0xFFFFB26B)
private const val ALL = "All"

// ================================================================== Client menu

/**
 * Aqualis Client settings in two panes: categories (and the editors) on the left, and on the right
 * a grid of mod cards, each with a still from its clip, its coloured icon and a switch. Tapping a card
 * opens the mod in the right pane with its clip playing and its settings, with Back to return.
 */
@Composable
internal fun BoxScope.ClientMenu(state: PanelState, cine: CinemaScope) {
    var group by remember { mutableStateOf(ALL) }
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<String?>(null) }
    val q = query.trim().lowercase()
    val shown = ClientTools.TOOLS.filter { t ->
        (group == ALL || t.group.title == group) &&
            (q.isEmpty() || t.title.lowercase().contains(q) || t.help.lowercase().contains(q) || t.group.title.lowercase().contains(q))
    }
    val onCount = ClientTools.TOOLS.count { state.isOn(it.key) }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()

    val still = LocalCineStill.current
    val groups = listOf(ALL) + ClientTools.Group.entries.map { it.title }
    // cards come in one after another when the list changes, but not when you scroll to them later
    val born = remember(group, q.isEmpty()) { android.os.SystemClock.uptimeMillis() }
    Row(
        Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 18.dp).widthIn(max = 820.dp).fillMaxSize()
            .then(cine.enter).glassPanel(16.dp, 0.97f).then(cine.sweep)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        // categories and editors
        Column(
            Modifier.width(168.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 12.dp).cineIn(0, from = CineFrom.LEFT),
            ) {
                XenionMark(22.dp)
                Column {
                    BasicText("Aqualis", style = Type.Label.copy(fontSize = 12.sp, color = Xc.Accent))
                    androidx.compose.animation.AnimatedContent(
                        targetState = onCount,
                        transitionSpec = {
                            val up = targetState > initialState
                            if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else (slideInVertically(tween(220)) { if (up) it else -it } + fadeIn(tween(220))) togetherWith
                                (slideOutVertically(tween(180)) { if (up) -it else it } + fadeOut(tween(160)))
                        },
                        label = "on-count",
                    ) { n -> BasicText("$n of ${ClientTools.TOOLS.size} on", style = Type.Body.copy(fontSize = 13.sp, color = Xc.Text)) }
                }
                Spacer(Modifier.weight(1f))
                RoundIcon(Glyph.CLOSE, "Close", 30) { state.menuOpen = false }
            }
            CineRail(
                groups, groups.indexOf(group), { group = groups[it]; picked = null },
                trailing = { i -> "${if (i == 0) ClientTools.TOOLS.size else ClientTools.TOOLS.count { it.group.title == groups[i] }}" },
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SideAction("Edit HUD", state.clientOn, Modifier.weight(1f).cineIn(groups.size + 1, from = CineFrom.LEFT)) { state.menuOpen = false; state.hudEdit = true }
                SideAction("Buttons", true, Modifier.weight(1f).cineIn(groups.size + 2, from = CineFrom.LEFT).semantics { contentDescription = "Move buttons" }) {
                    state.menuOpen = false; state.buttonsEdit = true
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Surf.Border))
        // the list, or the picked mod's settings: settings come in from the right, the list from the left
        val t = picked?.let { ClientTools.tool(it) }
        androidx.compose.animation.AnimatedContent(
            targetState = t,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            transitionSpec = {
                val into = targetState != null
                if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else (slideInHorizontally(spring(dampingRatio = 0.86f, stiffness = 320f, visibilityThreshold = IntOffset.VisibilityThreshold)) { w -> if (into) w / 5 else -w / 5 } +
                    fadeIn(tween(220, delayMillis = 40)) + scaleIn(tween(320), initialScale = 0.97f)) togetherWith
                    (slideOutHorizontally(tween(180)) { w -> if (into) -w / 10 else w / 10 } + fadeOut(tween(150)) + scaleOut(tween(180), targetScale = 0.98f))
            },
            label = "client-menu",
        ) { tool ->
            if (tool != null) Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).pressable { picked = null }.padding(end = 10.dp, top = 4.dp, bottom = 4.dp)
                        .semantics { contentDescription = "Back to the mod list" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BasicText("‹", style = Type.Title.copy(fontSize = 20.sp, color = Xc.Accent))
                    BasicText("All mods", style = Type.Body.copy(fontSize = 13.sp, color = Xc.Accent))
                }
                ToolDetail(state, tool)
            } else Column(Modifier.fillMaxSize().padding(top = 14.dp, start = 14.dp, end = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchBox(query, { query = it.take(40) }, Modifier.fillMaxWidth().cineIn(0, from = CineFrom.RIGHT))
                if (!state.clientOn) BasicText(
                    "Aqualis Client is off for this game. Turn it on in the launcher's Mods tab, then restart the game. You can still pick mods now.",
                    style = Type.Small.copy(color = Warn, fontSize = 11.sp),
                )
                if (shown.isEmpty()) BasicText("Nothing matches \"${query.trim()}\".", style = Type.Body.copy(color = Xc.Muted), modifier = Modifier.padding(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(126.dp), state = grid, modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(shown, key = { it.key }) { tt ->
                        val i = shown.indexOf(tt)
                        val fresh = android.os.SystemClock.uptimeMillis() - born < 500
                        Box(Modifier.cineIn(i + 1, key = born, from = CineFrom.BELOW, play = fresh)) {
                            ToolCard(state, tt) { picked = tt.key }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideAction(label: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(32.dp).clip(RoundedCornerShape(8.dp))
            .border(1.dp, Surf.Border, RoundedCornerShape(8.dp))
            .pressable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Body.copy(fontSize = 12.sp, color = if (enabled) Xc.Text else Xc.Muted), maxLines = 1) }
}

/**
 * One mod in the grid: a still from its clip (dimmed while the mod is off), its coloured icon,
 * name and switch. Tapping the card opens the mod with its clip playing.
 */
@Composable
private fun ToolCard(state: PanelState, t: ClientTools.Tool, onPick: () -> Unit) {
    val on = state.isOn(t.key)
    val still = LocalCineStill.current
    val thumb = rememberModThumb(t.key)
    val (top, bottom) = tileColors(t.key)
    val dim by androidx.compose.animation.core.animateFloatAsState(if (on) 0f else 0.45f, tween(if (still) 0 else 280), label = "dim")
    val edge by androidx.compose.animation.animateColorAsState(if (on) Xc.Accent.copy(alpha = 0.7f) else Surf.Border, tween(if (still) 0 else 280), label = "edge")
    // the icon pops a little when the mod is turned on
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var was by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !was && !still) { pop.snapTo(0.7f); pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f)) }
        was = on
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardBg).border(1.dp, edge, RoundedCornerShape(12.dp))
            .semantics { stateDescription = if (on) "On" else "Off" }
            .pressable(onClick = onPick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Brush.linearGradient(listOf(top.copy(alpha = 0.45f), bottom.copy(alpha = 0.65f))))) {
            if (thumb != null) androidx.compose.foundation.Image(thumb, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            else ToolIcon(t.key, Color.White.copy(alpha = 0.5f), Modifier.align(Alignment.Center).size(34.dp))
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
            ModTile(t.key, on, 30.dp, Modifier.align(Alignment.BottomStart).padding(8.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value })
            if (thumb != null) Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) { PlayGlyph(Modifier.size(8.dp)) }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // the name can take two lines; the category is already on the left
            BasicText(
                t.title, style = Type.Body.copy(fontSize = 12.5.sp, lineHeight = 15.sp, color = Xc.Text),
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).height(30.dp).wrapContentHeight(Alignment.CenterVertically),
            )
            // a smaller switch that also takes less room (scaling alone keeps the full-size space)
            Box(Modifier.size(40.dp, 30.dp).wrapContentSize(unbounded = true).graphicsLayer { scaleX = 0.72f; scaleY = 0.72f }) {
                XSwitch(on) { state.setValue(t.key, if (it) "1" else "0") }
            }
        }
    }
}

@Composable
private fun PlayGlyph(modifier: Modifier) {
    Canvas(modifier) {
        drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(size.width * 0.15f, 0f); lineTo(size.width, size.height / 2); lineTo(size.width * 0.15f, size.height); close()
        }, Color.White)
    }
}

/** A mod's name, what it does, its choices and, for HUD tools, the shared HUD look. */
@Composable
private fun ToolDetail(state: PanelState, t: ClientTools.Tool, onDone: (() -> Unit)? = null) {
    ClipPlayer(t.key)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ModTile(t.key, state.isOn(t.key), 40.dp)
        Column(Modifier.weight(1f)) {
            BasicText(t.title, style = Type.Title.copy(fontSize = 17.sp))
            BasicText(t.group.title, style = Type.Small.copy(fontSize = 11.sp))
        }
        XSwitch(state.isOn(t.key)) { state.setValue(t.key, if (it) "1" else "0") }
    }
    BasicText(t.help, style = Type.Body.copy(color = Xc.Muted, fontSize = 12.sp, lineHeight = 17.sp))
    t.note?.let { BasicText(it, style = Type.Small.copy(color = Warn)) }
    t.settings.forEach { s -> ChoiceRow(state, s) }
    if (t.key == "waypoints") XenionButton("Open my waypoints", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enabled = state.clientOn) {
        state.settingsFor = null; state.menuOpen = false; state.waypointsOpen = true
    }
    if (t.onHud) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Surf.Border))
        BasicText("HUD look (all HUD mods)", style = Type.Small)
        ClientTools.HUD_SETTINGS.forEach { s -> ChoiceRow(state, s) }
        XenionButton("Move & resize on screen", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enabled = state.clientOn) {
            state.settingsFor = null; state.menuOpen = false; state.hudEdit = true
        }
    }
    if (onDone != null) XenionButton("Done", Modifier.fillMaxWidth(), size = ButtonSize.SM, onClick = onDone)
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    Row(
        modifier.height(34.dp).glassTile(8.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(16.dp))
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 13.sp),
            cursorBrush = SolidColor(Xc.Accent),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Search mods" },
            decorationBox = { inner ->
                if (value.isEmpty()) BasicText("Search mods", style = Type.Body.copy(fontSize = 13.sp, color = Xc.Muted))
                inner()
            },
        )
        if (value.isNotEmpty()) Box(
            Modifier.size(28.dp).clip(CircleShape).pressable { onChange("") }.semantics { contentDescription = "Clear search" },
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(12.dp)) }
    }
}

@Composable
private fun RoundIcon(glyph: Glyph, label: String, sizeDp: Int = 40, onClick: () -> Unit) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
            .semantics { contentDescription = label }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, Xc.Text, Modifier.size((sizeDp * 0.45f).dp)) }
}

@Composable
internal fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(30.dp).clip(RoundedCornerShape(8.dp))
            .background(if (on) Xc.Accent else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (on) Color.Transparent else Surf.Border, RoundedCornerShape(8.dp))
            .semantics { stateDescription = if (on) "Selected" else "Not selected" }
            .pressable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Label.copy(fontSize = 12.sp, color = if (on) Color.White else Xc.Text)) }
}

// ================================================================== settings sheet

/** One mod's settings: its choices, notes, and for HUD tools the shared HUD look and the editor. */
@Composable
internal fun ToolSettings(state: PanelState, key: String) {
    val t = ClientTools.tool(key) ?: run { state.settingsFor = null; return }
    Box(
        Modifier.fillMaxSize().background(Color(0xFF000000).copy(alpha = 0.55f)).pressable { state.settingsFor = null },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(16.dp).widthIn(max = 440.dp).fillMaxWidth().glassPanel(14.dp, 0.97f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { ToolDetail(state, t) { state.settingsFor = null } }
    }
}

@Composable
private fun ChoiceRow(state: PanelState, s: ClientTools.Setting) {
    val current = state.values[s.key] ?: s.default
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(s.title, style = Type.Label)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.choices.forEach { c -> Pill(c.label, c.value == current) { state.setValue(s.key, c.value) } }
        }
    }
}

// ================================================================== HUD editor

/**
 * Move and resize HUD tools right on the game screen. The mod reports where it draws each tool
 * (see [FpsListener.hudBoxes]); dragging a box sends its new place live and saves it when you let go.
 * Pinch anywhere (or use the slider) to resize the selected tool.
 */
@Composable
internal fun HudEditor(state: PanelState) {
    var boxes by remember { mutableStateOf<List<ClientTools.Box>>(emptyList()) }
    var waited by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<String?>(null) }
    /** key -> (x, y, scale) the player set in this session */
    val moved = remember { mutableStateMapOf<String, Triple<Float, Float, Float>>() }

    DisposableEffect(Unit) {
        state.edit(true)
        onDispose { state.edit(false) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            FpsListener.hudBoxes()?.let { boxes = it }
            waited++
            // the mod only reports while in edit mode; ask again now and then in case a packet was lost
            if (waited % 20 == 0) state.edit(true)
            delay(100)
        }
    }

    fun placeOf(b: ClientTools.Box) = moved[b.key] ?: Triple(b.x, b.y, b.scale)
    fun sizeOf(b: ClientTools.Box, s: Float) = Pair(b.w / b.scale * s, b.h / b.scale * s)
    fun push(key: String, save: Boolean) {
        val (x, y, s) = moved[key] ?: return
        state.setPlace(key, ClientTools.place(x, y, s), save)
    }
    fun rescale(key: String, newScale: Float, save: Boolean) {
        val b = boxes.firstOrNull { it.key == key } ?: return
        val (x, y, _) = placeOf(b)
        val s = newScale.coerceIn(0.5f, 3f)
        val (w, h) = sizeOf(b, s)
        moved[key] = Triple(x.coerceIn(0f, (1f - w).coerceAtLeast(0f)), y.coerceIn(0f, (1f - h).coerceAtLeast(0f)), s)
        push(key, save)
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f))
            // pinch anywhere resizes the selected tool; also keeps touches away from the game
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pinched = false
                    do {
                        val e = awaitPointerEvent()
                        val key = selected
                        if (e.changes.size >= 2 && key != null) {
                            val z = e.calculateZoom()
                            val b = boxes.firstOrNull { it.key == key }
                            if (b != null && z != 1f) { pinched = true; rescale(key, placeOf(b).third * z, false) }
                            e.changes.forEach { it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                    if (pinched) selected?.let { push(it, true) }
                }
            },
    ) {
        val d = LocalDensity.current
        val wPx = with(d) { maxWidth.toPx() }
        val hPx = with(d) { maxHeight.toPx() }

        boxes.forEach { b ->
            val (x, y, s) = placeOf(b)
            val (w, h) = sizeOf(b, s)
            val sel = selected == b.key
            val title = ClientTools.tool(b.key)?.title ?: b.key
            Box(
                Modifier.offset { IntOffset((x * wPx).roundToInt(), (y * hPx).roundToInt()) }
                    .size(with(d) { (w * wPx).toDp() }.coerceAtLeast(24.dp), with(d) { (h * hPx).toDp() }.coerceAtLeast(16.dp))
                    .border(if (sel) 2.dp else 1.dp, if (sel) Xc.Accent else Color.White.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                    .background(if (sel) Xc.Accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f))
                    .semantics { contentDescription = "$title. Drag to move." }
                    .pointerInput(b.key) {
                        detectDragGestures(
                            onDragStart = { selected = b.key },
                            onDragEnd = { push(b.key, true) },
                        ) { change, drag ->
                            change.consume()
                            val cur = boxes.firstOrNull { it.key == b.key } ?: return@detectDragGestures
                            val (cx, cy, cs) = placeOf(cur)
                            val (cw, ch) = sizeOf(cur, cs)
                            moved[b.key] = Triple(
                                (cx + drag.x / wPx).coerceIn(0f, (1f - cw).coerceAtLeast(0f)),
                                (cy + drag.y / hPx).coerceIn(0f, (1f - ch).coerceAtLeast(0f)),
                                cs,
                            )
                            push(b.key, false)
                        }
                    }
                    .pointerInput(b.key + "tap") {
                        awaitEachGesture { awaitFirstDown(requireUnconsumed = false); selected = b.key }
                    },
            )
        }

        // toolbar
        val sel = selected?.let { k -> boxes.firstOrNull { it.key == k } }
        Column(
            Modifier.align(if ((sel?.let { placeOf(it).second } ?: 1f) < 0.5f) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(10.dp).widthIn(max = 560.dp).fillMaxWidth()
                .glassPanel(16.dp, 0.9f)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    BasicText("Edit HUD", style = Type.Label)
                    BasicText(
                        when {
                            boxes.isNotEmpty() -> "Drag a tool to move it. Pinch or use the slider to resize."
                            waited < 25 -> "Waiting for the game…"
                            else -> "Nothing to place. Join a world and turn on a HUD tool in the Client menu."
                        },
                        style = Type.Small,
                    )
                }
                XenionButton("Reset", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                    moved.clear(); selected = null; state.resetPlaces()
                }
                XenionButton("Done", size = ButtonSize.SM, enableParticles = false) { state.hudEdit = false }
            }
            if (sel != null) {
                val s = placeOf(sel).third
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicText(ClientTools.tool(sel.key)?.title ?: sel.key, style = Type.Body, modifier = Modifier.widthIn(min = 90.dp))
                    Box(Modifier.weight(1f)) {
                        XSlider((s * 100).roundToInt(), 50, 300, 10, "%") { rescale(sel.key, it / 100f, true) }
                    }
                }
            }
        }
    }
}

// ================================================================== icons

/** Line icon for each mod, drawn on the same 24-unit grid as the app's other icons. */
@Composable
internal fun ToolIcon(key: String, color: Color, modifier: Modifier) {
    Canvas(modifier) { drawTool(key, color) }
}

private fun DrawScope.drawTool(key: String, c: Color) {
    val u = size.minDimension / 24f
    val ox = (size.width - 24f * u) / 2; val oy = (size.height - 24f * u) / 2
    val st = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
    fun line(vararg pts: Float) = drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(ox + pts[0] * u, oy + pts[1] * u)
        var i = 2
        while (i < pts.size) { lineTo(ox + pts[i] * u, oy + pts[i + 1] * u); i += 2 }
    }, c, style = st)
    fun shape(vararg pts: Float) = drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(ox + pts[0] * u, oy + pts[1] * u)
        var i = 2
        while (i < pts.size) { lineTo(ox + pts[i] * u, oy + pts[i + 1] * u); i += 2 }
        close()
    }, c, style = st)
    fun ring(x: Float, y: Float, r: Float) = drawCircle(c, r * u, p(x, y), style = st)
    fun dot(x: Float, y: Float, r: Float = 1.3f) = drawCircle(c, r * u, p(x, y))
    fun rect(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(c, p(x, y), Size(w * u, h * u), androidx.compose.ui.geometry.CornerRadius(1.5f * u), style = st)
    fun arc(x: Float, y: Float, w: Float, h: Float, start: Float, sweep: Float) =
        drawArc(c, start, sweep, false, p(x, y), Size(w * u, h * u), style = st)

    when (key) {
        "fps", "fps_cap" -> {
            arc(3f, 5f, 18f, 18f, 180f, 180f); line(12f, 14f, 16.5f, 8.5f); dot(12f, 14f, 1.6f)
            if (key == "fps_cap") line(6f, 19.5f, 18f, 19.5f)
        }
        "ping" -> { line(5f, 19f, 5f, 16f); line(10f, 19f, 10f, 12f); line(15f, 19f, 15f, 8f); line(20f, 19f, 20f, 4.5f) }
        "cps" -> { rect(6.5f, 3.5f, 11f, 17f); line(12f, 3.5f, 12f, 10f); line(6.5f, 10f, 17.5f, 10f) }
        "keystrokes" -> { rect(9f, 3.5f, 6f, 6f); rect(2.5f, 12f, 6f, 6f); rect(9f, 12f, 6f, 6f); rect(15.5f, 12f, 6f, 6f) }
        "coords" -> { ring(12f, 10f, 3f); line(12f, 21f, 6.5f, 14f); line(12f, 21f, 17.5f, 14f); arc(5f, 3f, 14f, 14f, 140f, 260f) }
        "direction" -> { ring(12f, 12f, 9f); shape(12f, 6f, 14.5f, 12f, 12f, 18f, 9.5f, 12f); dot(12f, 12f, 1f) }
        "armor" -> shape(7f, 3.5f, 10f, 5f, 14f, 5f, 17f, 3.5f, 21f, 6f, 19f, 10f, 17f, 9.5f, 17f, 20.5f, 7f, 20.5f, 7f, 9.5f, 5f, 10f, 3f, 6f)
        "potions" -> { line(10f, 3.5f, 14f, 3.5f); line(10.5f, 3.5f, 10.5f, 9f); line(13.5f, 3.5f, 13.5f, 9f); arc(5f, 8f, 14f, 13f, -60f, 300f); line(6f, 15f, 18f, 15f) }
        "clock" -> { ring(12f, 12f, 9f); line(12f, 7f, 12f, 12f, 15.5f, 14f) }
        "biome" -> { shape(12f, 3f, 19f, 15f, 5f, 15f); line(12f, 15f, 12f, 21f) }
        "speed" -> { line(3f, 8f, 14f, 8f); line(6f, 12f, 19f, 12f); line(3f, 16f, 14f, 16f); line(16f, 5f, 21f, 12f, 16f, 19f) }
        "day" -> {
            ring(12f, 12f, 4f)
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0); val cs = Math.cos(a).toFloat(); val sn = Math.sin(a).toFloat()
                line(12f + cs * 7f, 12f + sn * 7f, 12f + cs * 9.5f, 12f + sn * 9.5f)
            }
        }
        "session" -> { line(6f, 3.5f, 18f, 3.5f); line(6f, 20.5f, 18f, 20.5f); line(7.5f, 3.5f, 7.5f, 7f, 16.5f, 17f, 16.5f, 20.5f); line(16.5f, 3.5f, 16.5f, 7f, 7.5f, 17f, 7.5f, 20.5f) }
        "items" -> { line(4f, 20f, 18f, 6f); line(13f, 5f, 19f, 5f, 19f, 11f); line(4f, 16f, 4f, 20f, 8f, 20f) }
        "fullbright" -> { arc(6f, 3f, 12f, 12f, 150f, 240f); line(7f, 12.5f, 9f, 16f, 15f, 16f, 17f, 12.5f); line(9.5f, 19f, 14.5f, 19f); line(10.5f, 21.5f, 13.5f, 21.5f) }
        "crosshair" -> { ring(12f, 12f, 6.5f); line(12f, 2.5f, 12f, 8f); line(12f, 16f, 12f, 21.5f); line(2.5f, 12f, 8f, 12f); line(16f, 12f, 21.5f, 12f) }
        "outline" -> { shape(12f, 3f, 20f, 7.5f, 12f, 12f, 4f, 7.5f); line(4f, 7.5f, 4f, 16.5f, 12f, 21f, 20f, 16.5f, 20f, 7.5f); line(12f, 12f, 12f, 21f) }
        "low_fire" -> { shape(12f, 3f, 16f, 9f, 18f, 14f, 15.5f, 19.5f, 12f, 21f, 8.5f, 19.5f, 6f, 14f, 8.5f, 10f, 10.5f, 12.5f); }
        "no_hurt_cam" -> shape(12f, 20f, 4f, 12f, 3.5f, 8f, 6f, 5f, 9.5f, 5f, 12f, 8f, 14.5f, 5f, 18f, 5f, 20.5f, 8f, 20f, 12f)
        "motion_blur" -> { ring(15f, 12f, 5f); line(3f, 9f, 8.5f, 9f); line(2f, 12f, 8f, 12f); line(3f, 15f, 8.5f, 15f) }
        "sky_colors" -> { arc(3f, 9f, 18f, 18f, 180f, 180f); arc(6.5f, 12.5f, 11f, 11f, 180f, 180f); line(2.5f, 18f, 21.5f, 18f); dot(17.5f, 4.5f, 1.1f); dot(6.5f, 5f, 0.9f) }
        "skybox" -> { shape(4f, 8f, 12f, 4f, 20f, 8f, 20f, 16f, 12f, 20f, 4f, 16f); line(4f, 8f, 12f, 12f, 20f, 8f); line(12f, 12f, 12f, 20f) }
        "time_changer" -> arc(4f, 4f, 16f, 16f, 60f, 260f).also { line(16f, 4.8f, 13f, 9f, 13.5f, 14f, 19.2f, 16.5f) }
        "kill_effect" -> { line(5f, 19f, 15f, 9f); line(13f, 7f, 17f, 11f); line(4f, 20f, 6f, 18f); line(18.5f, 3f, 18.5f, 7f); line(16.5f, 5f, 20.5f, 5f); dot(20.5f, 9.5f, 1f) }
        "music" -> { ring(6.5f, 17.5f, 2.6f); ring(16.5f, 15.5f, 2.6f); line(9.1f, 17.5f, 9.1f, 5.5f, 19.1f, 3.5f, 19.1f, 15.5f); line(9.1f, 9f, 19.1f, 7f) }
        "lyrics" -> { ring(8f, 17f, 2.8f); line(10.8f, 17f, 10.8f, 5f, 18f, 3.5f, 18f, 7f, 10.8f, 8.5f) }
        "emotes" -> { ring(12f, 12f, 9f); dot(9f, 10f); dot(15f, 10f); arc(7.5f, 9.5f, 9f, 7f, 20f, 140f) }
        "steady_fps" -> { arc(3f, 5f, 18f, 18f, 180f, 180f); line(12f, 14f, 16.5f, 8.5f); dot(12f, 14f, 1.6f); line(4f, 19.5f, 8f, 18f, 12f, 19.5f, 16f, 18f, 20f, 19.5f) }
        "cape" -> { shape(7f, 4f, 17f, 4f, 19f, 20f, 12f, 17.5f, 5f, 20f); line(9f, 4f, 9f, 8f); line(15f, 4f, 15f, 8f) }
        "badge" -> { shape(4f, 15f, 9f, 6f, 15f, 6f, 10f, 15f); shape(11f, 18f, 15f, 11f, 20f, 11f, 16f, 18f) }
        "clear_weather" -> { arc(3f, 9f, 9f, 9f, 90f, 180f); arc(7f, 5f, 11f, 11f, 180f, 180f); arc(13f, 9f, 8f, 9f, -90f, 180f); line(7.5f, 18f, 17.5f, 18f) }
        "zoom" -> { ring(10.5f, 10.5f, 6.5f); line(15.5f, 15.5f, 20f, 20f); line(10.5f, 7.5f, 10.5f, 13.5f); line(7.5f, 10.5f, 13.5f, 10.5f) }
        "freelook" -> { arc(2.5f, 5f, 19f, 14f, 200f, 140f); arc(2.5f, 5f, 19f, 14f, 20f, 140f); ring(12f, 12f, 3f) }
        "waypoints" -> { shape(12f, 21f, 6f, 12.5f, 6f, 8f, 9f, 4f, 15f, 4f, 18f, 8f, 18f, 12.5f); ring(12f, 9f, 2.2f) }
        "pause_menu" -> { shape(4f, 5f, 20f, 5f, 20f, 19f, 4f, 19f); line(9.5f, 9f, 9.5f, 15f); line(14.5f, 9f, 14.5f, 15f) }
        "toggle_sprint" -> { line(5f, 6f, 11f, 12f, 5f, 18f); line(12f, 6f, 18f, 12f, 12f, 18f) }
        "chat_time" -> { shape(4f, 5f, 20f, 5f, 20f, 16f, 11f, 16f, 7f, 20f, 7f, 16f, 4f, 16f); line(8f, 9f, 16f, 9f); line(8f, 12.5f, 13f, 12.5f) }
        "hide_scoreboard" -> { line(9f, 6f, 20f, 6f); line(9f, 12f, 20f, 12f); line(9f, 18f, 20f, 18f); dot(5f, 6f); dot(5f, 12f); dot(5f, 18f); line(3f, 21f, 21f, 3f) }
        "own_name" -> { shape(3f, 7f, 15f, 7f, 21f, 12f, 15f, 17f, 3f, 17f); dot(7f, 12f) }
        "boost" -> shape(13.5f, 2.5f, 5f, 13.5f, 11f, 13.5f, 10f, 21.5f, 19f, 10f, 13f, 10f)
        "dynamic_fps" -> { rect(3f, 7f, 16f, 10f); line(21f, 10.5f, 21f, 13.5f); line(6.5f, 10f, 6.5f, 14f); line(10f, 10f, 10f, 14f) }
        "bigger_gui" -> { rect(3f, 13f, 8f, 8f); line(3f, 9f, 3f, 3f, 9f, 3f); line(15f, 21f, 21f, 21f, 21f, 15f); line(13f, 11f, 20f, 4f); line(15f, 4f, 20f, 4f, 20f, 9f) }
        "shulker_preview" -> { shape(4f, 9f, 20f, 9f, 20f, 20f, 4f, 20f); shape(3f, 5f, 21f, 5f, 21f, 9f, 3f, 9f); line(10f, 13f, 14f, 13f) }
        "combo" -> { line(4f, 19f, 9f, 9f, 13f, 15f, 20f, 4f); line(15f, 4f, 20f, 4f, 20f, 9f) }
        "auto_gg" -> { shape(4f, 5f, 20f, 5f, 20f, 16f, 11f, 16f, 7f, 20f, 7f, 16f, 4f, 16f); line(8.5f, 11f, 11f, 13.5f, 16f, 8f) }
        "reach" -> { line(3f, 12f, 21f, 12f); line(6f, 9f, 3f, 12f, 6f, 15f); line(18f, 9f, 21f, 12f, 18f, 15f); line(12f, 9.5f, 12f, 14.5f) }
        "hitbox" -> { rect(6f, 3f, 12f, 18f); dot(12f, 7f, 1.6f); line(9f, 11f, 15f, 11f) }
        "wtap" -> { line(3f, 6f, 6f, 18f, 9f, 9f, 12f, 18f, 15f, 6f); line(15.5f, 13f, 18f, 16f, 21f, 9f) }
        "target_hud" -> { ring(12f, 12f, 8f); ring(12f, 12f, 3.5f); line(12f, 2f, 12f, 6f); line(12f, 18f, 12f, 22f); line(2f, 12f, 6f, 12f); line(18f, 12f, 22f, 12f) }
        "trajectory" -> { arc(3f, 5f, 18f, 26f, 200f, 120f); dot(4f, 19f, 1.4f); rect(16.5f, 15.5f, 4.5f, 4.5f) }
        "low_hp" -> { shape(12f, 20f, 4f, 12f, 4f, 7.5f, 7.5f, 4.5f, 12f, 8f, 16.5f, 4.5f, 20f, 7.5f, 20f, 12f); line(8f, 12f, 10.5f, 12f, 12f, 9f, 13.5f, 14f, 15f, 12f, 16.5f, 12f) }
        "pack_display" -> { rect(4f, 6f, 13f, 13f); line(7f, 3.5f, 19.5f, 3.5f, 19.5f, 16f) }
        "hit_color" -> { ring(12f, 12f, 3.5f); line(12f, 3f, 12f, 6f); line(12f, 18f, 12f, 21f); line(3f, 12f, 6f, 12f); line(18f, 12f, 21f, 12f); line(5.5f, 5.5f, 7.5f, 7.5f); line(16.5f, 16.5f, 18.5f, 18.5f) }
        "item_physics" -> { line(3f, 20f, 21f, 20f); shape(5f, 17.5f, 15f, 15f, 19f, 17.5f, 9f, 20f); line(12f, 4f, 12f, 11f); line(9.5f, 8.5f, 12f, 11f, 14.5f, 8.5f) }
        "sword_trail" -> { line(5f, 19f, 15f, 9f); line(13f, 7f, 17f, 11f); arc(4f, 2f, 18f, 18f, 200f, 110f) }
        "hand_sway" -> { shape(9f, 21f, 9f, 11f, 11f, 9.5f, 13f, 11f, 13f, 8f, 15f, 7f, 17f, 8.5f, 17f, 21f); arc(2f, 2f, 9f, 9f, 180f, 90f); arc(15f, 2f, 9f, 9f, 270f, 90f) }
        "aura" -> { ring(12f, 9f, 3.2f); line(8f, 21f, 8.5f, 15f, 15.5f, 15f, 16f, 21f); arc(3f, 15f, 18f, 7f, 0f, 360f) }
        "music_hud" -> { line(5f, 19f, 5f, 13f); line(9f, 19f, 9f, 7f); line(13f, 19f, 13f, 10f); line(17f, 19f, 17f, 4f); line(3f, 21f, 21f, 21f) }
        "fight_replay" -> { rect(3f, 6f, 13f, 12f); shape(16f, 10f, 21f, 7f, 21f, 17f, 16f, 14f); line(7.5f, 9.5f, 7.5f, 14.5f, 11.5f, 12f, 7.5f, 9.5f) }
        "particle_limit" -> { dot(6f, 7f, 1.6f); dot(15f, 5f, 1.2f); dot(18f, 12f, 1.6f); dot(9f, 14f, 1.2f); dot(14f, 18.5f, 1.6f); dot(5f, 19f, 1.1f) }
        else -> ring(12f, 12f, 8f)
    }
}
