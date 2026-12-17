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
import androidx.compose.ui.platform.testTag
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
 * Aqualis Client settings: a row of big glass tabs on top (Mods, Edit HUD, Buttons, Waypoints),
 * then one glass panel with the categories, a search and the favourites filter, and a grid of mod
 * cards. Each card has its name, a heart in the top right corner, the mod's big icon, a gear and a
 * wide Enabled / Disabled bar that turns the mod on or off in one tap. Tapping the card or the gear
 * opens the mod's settings with its clip, with Back to return.
 */
@Composable
internal fun BoxScope.ClientMenu(state: PanelState, cine: CinemaScope) {
    var group by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }
    val shown = ModFavorites.shown(ClientTools.TOOLS, group, query, favOnly, state.favorites)
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val still = LocalCineStill.current
    val groups = listOf<String?>(null) + ClientTools.Group.entries.map { it.title }
    // cards come in one after another when the list changes, but not when you scroll to them later
    val born = remember(group, query.isBlank(), favOnly) { android.os.SystemClock.uptimeMillis() }
    Column(
        Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 12.dp).widthIn(max = 880.dp).fillMaxSize()
            .then(cine.enter)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // the big tabs
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            XenionMark(26.dp, Modifier.padding(end = 4.dp).cineIn(0, from = CineFrom.LEFT))
            // the tabs scroll sideways on narrow phones or with big text, so Close always stays on screen
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TopTab("Mods", selected = true, modifier = Modifier.cineIn(1, from = CineFrom.LEFT)) { picked = null }
            TopTab("Edit HUD", enabled = state.clientOn, modifier = Modifier.cineIn(2, from = CineFrom.LEFT)) { state.menuOpen = false; state.hudEdit = true }
            TopTab("Buttons", modifier = Modifier.cineIn(3, from = CineFrom.LEFT).semantics { contentDescription = "Move buttons" }) {
                state.menuOpen = false; state.buttonsEdit = true
            }
            TopTab("Waypoints", enabled = state.clientOn, modifier = Modifier.cineIn(4, from = CineFrom.LEFT)) { state.menuOpen = false; state.waypointsOpen = true }
            }
            Box(
                Modifier.size(40.dp).glassTile(12.dp).semantics { contentDescription = "Close" }.pressable { state.menuOpen = false },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.CLOSE, Xc.Text, Modifier.size(16.dp)) }
        }
        // the list, or the picked mod's settings: settings come in from the right, the list from the left
        val t = picked?.let { ClientTools.tool(it) }
        androidx.compose.animation.AnimatedContent(
            targetState = t,
            modifier = Modifier.fillMaxWidth().weight(1f).glassPanel(16.dp, 0.97f).then(cine.sweep),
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
            } else Column(Modifier.fillMaxSize().padding(top = 12.dp, start = 12.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()).cineIn(0, from = CineFrom.RIGHT),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) { groups.forEach { g -> Pill(g ?: ALL, g == group) { group = g } } }
                    SearchBox(query, { query = it.take(40) }, Modifier.width(190.dp).cineIn(1, from = CineFrom.RIGHT))
                    Box(
                        Modifier.size(40.dp).glassTile(10.dp, selected = favOnly).testTag("fav_filter")
                            .semantics { contentDescription = "Show favourites only"; stateDescription = if (favOnly) "On" else "Off" }
                            .pressable { favOnly = !favOnly }.cineIn(2, from = CineFrom.RIGHT),
                        contentAlignment = Alignment.Center,
                    ) { Heart(favOnly, Modifier.size(18.dp)) }
                }
                if (!state.clientOn) BasicText(
                    if (state.gameVersion.isNotEmpty() && ClientMod.assetFor(state.gameVersion) == null)
                        "Aqualis Client isn't ready for Minecraft ${state.gameVersion} yet, so this game runs without it."
                    else "Aqualis Client is off for this game. Turn it on in the launcher's Mods tab, then restart the game. You can still pick mods now.",
                    style = Type.Small.copy(color = Warn, fontSize = 11.sp),
                )
                if (shown.isEmpty()) BasicText(
                    ModFavorites.emptyMessage(favOnly, state.favorites.size, query),
                    style = Type.Body.copy(color = Xc.Muted), modifier = Modifier.padding(8.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp), state = grid, modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                ) {
                    items(shown, key = { it.key }) { tt ->
                        val i = shown.indexOf(tt)
                        val fresh = android.os.SystemClock.uptimeMillis() - born < 500
                        Box(Modifier.cineIn(i + 1, key = born, from = CineFrom.BELOW, play = fresh)) {
                            ModCard(
                                state, tt, fav = tt.key in state.favorites,
                                onFav = { state.favorites = ModFavorites.toggle(state.favorites, tt.key); state.saveFavorites(state.favorites) },
                                onSettings = { picked = tt.key },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One big glass tab on top of the Client menu. */
@Composable
private fun TopTab(label: String, selected: Boolean = false, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(40.dp).glassTile(12.dp, selected = selected)
            .semantics { if (selected) stateDescription = "Selected" }
            .pressable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label, maxLines = 1,
            style = Type.Label.copy(fontSize = 13.sp, color = when { selected -> Xc.Accent; enabled -> Xc.Text; else -> Xc.Muted }),
        )
    }
}

/**
 * One mod in the grid: name and a heart (favourite) on top, the mod's big icon in the middle,
 * and a gear (settings) next to a wide Enabled / Disabled bar at the bottom.
 */
@Composable
private fun ModCard(state: PanelState, t: ClientTools.Tool, fav: Boolean, onFav: () -> Unit, onSettings: () -> Unit) {
    val on = state.isOn(t.key)
    val still = LocalCineStill.current
    val accent = Xc.Accent
    val ms = if (still) 0 else 260
    val ink by androidx.compose.animation.animateColorAsState(if (on) Color.White else Xc.Muted, tween(ms), label = "ink")
    val barTop by androidx.compose.animation.animateColorAsState(if (on) accent else Color.White.copy(alpha = 0.06f), tween(ms), label = "bar")
    val barBottom by androidx.compose.animation.animateColorAsState(if (on) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.04f), tween(ms), label = "bar2")
    // the icon pops a little when the mod is turned on
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var was by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on && !was && !still) { pop.snapTo(0.7f); pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f)) }
        was = on
    }
    Column(
        Modifier.fillMaxWidth().glassTile(14.dp, selected = on)
            .semantics { stateDescription = if (on) "On" else "Off" }
            .pressable(onClick = onSettings).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                t.title, style = Type.Body.copy(fontSize = 13.sp, lineHeight = 15.sp, color = if (on) Xc.Text else Xc.Muted),
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(top = 4.dp),
            )
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .semantics { contentDescription = "Favourite ${t.title}"; stateDescription = if (fav) "Favourite" else "Not favourite" }
                    .pressable(onClick = onFav),
                contentAlignment = Alignment.Center,
            ) { Heart(fav, Modifier.size(17.dp)) }
        }
        // a big white line icon; grey while the mod is off
        ToolIcon(
            t.key, ink, Modifier.align(Alignment.CenterHorizontally).padding(vertical = 2.dp).size(52.dp)
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            stroke = 1.6f,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(end = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(40.dp).glassTile(10.dp).semantics { contentDescription = "Settings for ${t.title}" }.pressable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.SETTINGS, Xc.Muted, Modifier.size(18.dp)) }
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(Brush.verticalGradient(listOf(barTop, barBottom)))
                    .background(Brush.verticalGradient(0f to Color.White.copy(alpha = if (on) 0.22f else 0.04f), 0.55f to Color.Transparent))
                    .border(1.dp, if (on) Color.White.copy(alpha = 0.28f) else Surf.Border, RoundedCornerShape(10.dp))
                    .semantics { contentDescription = "${t.title} on or off"; stateDescription = if (on) "Enabled" else "Disabled" }
                    .pressable(role = androidx.compose.ui.semantics.Role.Switch) { state.setValue(t.key, if (on) "0" else "1") },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    if (on) "Enabled" else "Disabled",
                    style = Type.Label.copy(fontSize = 12.sp, color = if (on) Color.White else Xc.Muted),
                )
            }
        }
    }
}

/** A heart: filled with the accent colour for a favourite, an outline otherwise. */
@Composable
private fun Heart(filled: Boolean, modifier: Modifier) {
    val accent = Xc.Accent
    val muted = Xc.Muted
    Canvas(modifier) {
        val k = size.minDimension / 24f
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(12f * k, 20.5f * k)
            cubicTo(5f * k, 15.5f * k, 2.5f * k, 11.5f * k, 2.5f * k, 8.5f * k)
            cubicTo(2.5f * k, 5.5f * k, 4.8f * k, 3.5f * k, 7.5f * k, 3.5f * k)
            cubicTo(9.5f * k, 3.5f * k, 11f * k, 4.6f * k, 12f * k, 6.2f * k)
            cubicTo(13f * k, 4.6f * k, 14.5f * k, 3.5f * k, 16.5f * k, 3.5f * k)
            cubicTo(19.2f * k, 3.5f * k, 21.5f * k, 5.5f * k, 21.5f * k, 8.5f * k)
            cubicTo(21.5f * k, 11.5f * k, 19f * k, 15.5f * k, 12f * k, 20.5f * k)
            close()
        }
        if (filled) drawPath(p, accent) else drawPath(p, muted, style = Stroke(width = 1.8f * k, join = StrokeJoin.Round))
    }
}

/** A mod's name, what it does, its choices and, for HUD tools, the shared HUD look. */
@Composable
private fun ToolDetail(state: PanelState, t: ClientTools.Tool, onDone: (() -> Unit)? = null) {
    ClipPlayer(t.key)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ToolIcon(t.key, if (state.isOn(t.key)) Color.White else Xc.Muted, Modifier.size(40.dp), stroke = 1.7f)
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
internal fun ToolIcon(key: String, color: Color, modifier: Modifier, stroke: Float = 2f) {
    Canvas(modifier) { drawTool(key, color, stroke) }
}

/** [stroke] is the line width on a 24-unit grid; big icons look better a little thinner. */
private fun DrawScope.drawTool(key: String, c: Color, stroke: Float = 2f) {
    val u = size.minDimension / 24f
    val ox = (size.width - 24f * u) / 2; val oy = (size.height - 24f * u) / 2
    val st = Stroke(width = stroke * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
        "gloves" -> { shape(7f, 21f, 7f, 10f, 9f, 6f, 11f, 9f, 12f, 4f, 13f, 9f, 15f, 6f, 17f, 10f, 17f, 21f); line(6f, 17f, 18f, 17f) }
        "badge" -> { shape(4f, 15f, 9f, 6f, 15f, 6f, 10f, 15f); shape(11f, 18f, 15f, 11f, 20f, 11f, 16f, 18f) }
        "clear_weather" -> { arc(3f, 9f, 9f, 9f, 90f, 180f); arc(7f, 5f, 11f, 11f, 180f, 180f); arc(13f, 9f, 8f, 9f, -90f, 180f); line(7.5f, 18f, 17.5f, 18f) }
        "zoom" -> { ring(10.5f, 10.5f, 6.5f); line(15.5f, 15.5f, 20f, 20f); line(10.5f, 7.5f, 10.5f, 13.5f); line(7.5f, 10.5f, 13.5f, 10.5f) }
        "freelook" -> { arc(2.5f, 5f, 19f, 14f, 200f, 140f); arc(2.5f, 5f, 19f, 14f, 20f, 140f); ring(12f, 12f, 3f) }
        "waypoints" -> { shape(12f, 21f, 6f, 12.5f, 6f, 8f, 9f, 4f, 15f, 4f, 18f, 8f, 18f, 12.5f); ring(12f, 9f, 2.2f) }
        // a menu: a title bar and three buttons
        "title_screen" -> { line(8f, 4.5f, 16f, 4.5f); rect(6f, 8f, 12f, 3f); rect(6f, 13f, 12f, 3f); rect(6f, 18f, 12f, 3f) }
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
