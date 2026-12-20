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
