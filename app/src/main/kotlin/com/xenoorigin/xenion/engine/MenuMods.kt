package com.xenoorigin.xenion.engine

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pressable
import com.xenoorigin.xenion.ui.soft

private val GROUP_ICONS = mapOf("HUD" to "hide_hud", "PvP" to "attack", "Visual" to "hit_color", "Sky" to "skybox", "Utility" to "sliders", "Performance" to "boost")

/** Every mod as a row: its icon, its name and what it does, and its switch. Tap the row for its settings. */
@Composable
internal fun ModsPage(state: PanelState) {
    val still = LocalCineStill.current
    // kept here, outside the list, so coming back from a mod's settings finds the same search and place
    var group by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    val grid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    androidx.compose.animation.AnimatedContent(
        targetState = state.tool?.let { ClientTools.tool(it) }, modifier = Modifier.fillMaxSize(), label = "mods",
        transitionSpec = {
            val into = targetState != null
            if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (slideInHorizontally(tween(240)) { w -> if (into) w / 8 else -w / 8 } + fadeIn(tween(200, delayMillis = 30))) togetherWith fadeOut(tween(110))
        },
    ) { tool ->
        if (tool != null) { ModSettings(state, tool); return@AnimatedContent }
        val shown = ModFavorites.shown(ClientTools.TOOLS, group, query, favOnly, state.favorites)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchBox(query, { query = it.take(40) }, Modifier.weight(1f))
                IconChip("heart", "Favourites", favOnly, Modifier.testTag("fav_filter").semantics { contentDescription = "Show favourites only" }) { favOnly = !favOnly }
                IconChip("hitbox", "Move HUD", false, Modifier, enabled = state.clientOn) { state.open = false; state.hudEdit = true }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconChip("home", "All", group == null) { group = null }
                ClientTools.Group.entries.forEach { g -> IconChip(GROUP_ICONS[g.title] ?: "mods", g.title, group == g.title) { group = g.title } }
            }
            if (!state.clientOn) BasicText(
                if (state.gameVersion.isNotEmpty() && ClientMod.assetFor(state.gameVersion) == null)
                    "Fenix Client isn't ready for Minecraft ${state.gameVersion} yet, so this game runs without it."
                else "Fenix Client is off for this game. Turn it on in the launcher's Mods tab, then restart the game. You can still pick mods now.",
                style = Type.Small.copy(color = PanelWarn, fontSize = 11.sp),
            )
            if (shown.isEmpty()) BasicText(ModFavorites.emptyMessage(favOnly, state.favorites.size, query), style = Type.Body.copy(color = Xc.Muted), modifier = Modifier.padding(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(232.dp), state = grid, modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 14.dp),
            ) { items(shown, key = { it.key }) { t -> ModRow(state, t) } }
        }
    }
}

@Composable
private fun ModRow(state: PanelState, t: ClientTools.Tool) {
    val on = state.isOn(t.key)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).glassTile(14.dp, selected = on).semantics { stateDescription = if (on) "On" else "Off" }
            .pressable { state.tool = t.key }.padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconTile(t.key, 42.dp, on)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                BasicText(t.title, style = Type.Label.copy(fontSize = 13.sp, color = Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (t.key in state.favorites) ToolIcon("heart", Xc.Accent, Modifier.size(12.dp))
            }
            BasicText(t.help, style = Type.Small.copy(fontSize = 11.sp, lineHeight = 13.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.semantics { contentDescription = "${t.title} on or off" }) { XSwitch(on) { state.setValue(t.key, if (it) "1" else "0") } }
    }
}

/** One mod: its clip, what it does and its choices. */
@Composable
private fun ModSettings(state: PanelState, t: ClientTools.Tool) {
    val fav = t.key in state.favorites
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(42.dp).glassTile(12.dp).semantics { contentDescription = "Back to the mod list" }.pressable { state.tool = null },
                contentAlignment = Alignment.Center,
            ) { ToolIcon("back", Xc.Text, Modifier.size(20.dp)) }
            IconTile(t.key, 42.dp, state.isOn(t.key))
            Column(Modifier.weight(1f)) {
                BasicText(t.title, style = Type.Title.copy(fontSize = 17.sp), maxLines = 1)
                BasicText(t.group.title, style = Type.Small.copy(fontSize = 11.sp))
            }
            Box(
                Modifier.size(42.dp).glassTile(12.dp, selected = fav)
                    .semantics { contentDescription = "Favourite ${t.title}"; stateDescription = if (fav) "Favourite" else "Not favourite" }
                    .pressable { state.favorites = ModFavorites.toggle(state.favorites, t.key); state.saveFavorites(state.favorites) },
                contentAlignment = Alignment.Center,
            ) { ToolIcon("heart", if (fav) Xc.Accent else Xc.Muted, Modifier.size(20.dp)) }
            XSwitch(state.isOn(t.key)) { state.setValue(t.key, if (it) "1" else "0") }
        }
        // the clip beside the words where there is room, so the choices below stay in sight
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
            val words: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText(t.help, style = Type.Body.copy(color = Xc.Muted, fontSize = 13.sp, lineHeight = 18.sp))
                    t.note?.let { BasicText(it, style = Type.Small.copy(color = PanelWarn)) }
                }
            }
            if (maxWidth < 440.dp) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { ClipPlayer(t.key); words() }
            else Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (ModClips.hasClip(androidx.compose.ui.platform.LocalContext.current, t.key)) ClipPlayer(t.key, Modifier.weight(0.46f))
                Box(Modifier.weight(0.54f)) { words() }
            }
        }
        if (t.settings.isNotEmpty()) Section("sliders", "Settings") { t.settings.forEach { s -> ChoiceRow(state, s) } }
        if (t.key == "waypoints") BigRow("waypoints", "My waypoints", "See, add and share your points", state.clientOn) { state.open = false; state.waypointsOpen = true }
        if (t.onHud) {
            Section("hit_color", "Look of every HUD mod") { ClientTools.HUD_SETTINGS.forEach { s -> ChoiceRow(state, s) } }
            BigRow("hitbox", "Move HUD", "Drag it to where you want it on the screen", state.clientOn) { state.open = false; state.hudEdit = true }
        }
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    Row(
        modifier.height(38.dp).glassTile(12.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ToolIcon("search", Xc.Muted, Modifier.size(17.dp))
        BasicTextField(
            value, onChange, singleLine = true, textStyle = Type.Body.copy(fontSize = 13.sp), cursorBrush = SolidColor(Xc.Accent),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Search mods" },
            decorationBox = { inner -> if (value.isEmpty()) BasicText("Search mods", style = Type.Body.copy(fontSize = 13.sp, color = Xc.Muted), maxLines = 1); inner() },
        )
        if (value.isNotEmpty()) Box(
            Modifier.size(30.dp).clip(CircleShape).semantics { contentDescription = "Clear search" }.pressable { onChange("") }, contentAlignment = Alignment.Center,
        ) { ToolIcon("close", Xc.Muted, Modifier.size(14.dp)) }
    }
}

/** A small button with an icon and a word; lit when [on]. */
@Composable
internal fun IconChip(icon: String, label: String, on: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = when { on -> Color.White; enabled -> Xc.Text; else -> Xc.Muted }
    Row(
        modifier.height(38.dp).clip(soft(12.dp)).background(if (on) Xc.aBase else Color.White.copy(alpha = 0.06f)).border(1.dp, if (on) Color.White.copy(alpha = 0.25f) else Surf.Border, soft(12.dp))
            .semantics { stateDescription = if (on) "Selected" else "Not selected" }.pressable(enabled = enabled, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ToolIcon(icon, if (on) Color.White else if (enabled) Xc.Accent else Xc.Muted, Modifier.size(17.dp))
        BasicText(label, style = Type.Label.copy(fontSize = 12.sp, color = c), maxLines = 1)
    }
}

@Composable
internal fun Pill(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(34.dp).clip(soft(10.dp)).background(if (on) Xc.aBase else Color.White.copy(alpha = 0.06f)).border(1.dp, if (on) Color.White.copy(alpha = 0.25f) else Surf.Border, soft(10.dp))
            .semantics { stateDescription = if (on) "Selected" else "Not selected" }.pressable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Label.copy(fontSize = 12.sp, color = if (on) Color.White else Xc.Text), maxLines = 1) }
}

@Composable
private fun ChoiceRow(state: PanelState, s: ClientTools.Setting) {
    val current = state.values[s.key] ?: s.default
    // just on and off is a switch, not two buttons
    if (s.choices.map { it.value } == listOf("on", "off")) { SwitchRow(s.title, null, current == "on") { state.setValue(s.key, if (it) "on" else "off") }; return }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        BasicText(s.title, style = Type.Body.copy(fontSize = 13.sp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            s.choices.forEach { c -> Pill(c.label, c.value == current) { state.setValue(s.key, c.value) } }
        }
    }
}
