package com.xenoorigin.xenion.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.pressable
import com.xenoorigin.xenion.ui.soft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What a button should do: plain things first ("Jump", "Slot 3"), then the keys of the player's mods as the
 * game has them, then any keys of a keyboard. [changing] = the name of the button being changed, null for a
 * new one; [here] = the keys that already have a button. One tap picks.
 */
@Composable
internal fun BoxScope.ButtonPicker(state: PanelState, changing: String?, here: Set<List<Int>>, onClose: () -> Unit, onPick: (PadAction) -> Unit) {
    var groups by remember { mutableStateOf(PadActions.groups()) }
    LaunchedEffect(Unit) {
        val dir = state.gameDir ?: return@LaunchedEffect
        groups = withContext(Dispatchers.IO) { PadActions.groups(runCatching { PadActions.binds(File(dir, "options.txt").readText()) }.getOrDefault(emptyMap())) }
    }
    var tab by remember { mutableIntStateOf(0) }
    val none = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(none, null, onClick = onClose))
    Column(
        Modifier.align(Alignment.Center).padding(horizontal = 24.dp, vertical = 14.dp).widthIn(max = 720.dp).fillMaxSize().cineIn(0)
            .glassPanel(20.dp, 0.97f).clickable(none, null) {}.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IconTile(if (changing == null) "plus" else "edit", 36.dp)
            Column(Modifier.weight(1f)) {
                BasicText(if (changing == null) "Add a button" else "Change $changing", style = Type.Label.copy(fontSize = 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText("What should it do?", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1)
            }
            Box(Modifier.size(40.dp).glassTile(12.dp).semantics { contentDescription = "Close" }.pressable(onClick = onClose), contentAlignment = Alignment.Center) { ToolIcon("close", Xc.Text, Modifier.size(18.dp)) }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.width(158.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEachIndexed { i, g -> Tab(g.icon, g.name, tab == i) { tab = i } }
                Tab("keystrokes", "Any key", tab == groups.size) { tab = groups.size }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                val g = groups.getOrNull(tab)
                if (g != null) Things(g, here, onPick) else Column(Modifier.fillMaxSize()) { AnyKey(onPick) }
            }
        }
    }
}

@Composable
private fun Tab(icon: String, name: String, on: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().height(42.dp).glassTile(12.dp, selected = on).semantics { stateDescription = if (on) "Selected" else "Not selected" }.pressable(onClick = onClick).padding(horizontal = 11.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
) {
    ToolIcon(icon, if (on) Xc.Text else Xc.Muted, Modifier.size(18.dp))
    BasicText(name, style = Type.Body.copy(fontSize = 12.5.sp, color = if (on) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Things(group: PadActions.Group, here: Set<List<Int>>, onPick: (PadAction) -> Unit) = LazyVerticalGrid(
    GridCells.Adaptive(104.dp), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    itemsIndexed(group.actions, key = { i, _ -> group.name + i }) { i, a ->
        val has = a.keys in here
        Box(Modifier.fillMaxWidth().height(78.dp).cineIn(i, group.name).glassTile(14.dp).semantics { contentDescription = a.name + if (has) ", already on your screen" else "" }.pressable { onPick(a) }) {
            Column(Modifier.align(Alignment.Center).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (a.icon != null) ToolIcon(a.icon, Xc.Accent, Modifier.size(26.dp))
                else BasicText(PadActions.keysName(a.keys), style = Type.Label.copy(fontSize = 19.sp, color = Xc.Accent), maxLines = 1)
                BasicText(a.name, style = Type.Body.copy(fontSize = 12.sp, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.from != null) BasicText(a.from, style = Type.Small.copy(fontSize = 10.sp, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (has) ToolIcon("check", Xc.Muted, Modifier.align(Alignment.TopEnd).padding(7.dp).size(13.dp))
        }
    }
}

/** A whole keyboard: one key, or up to four that are pressed together, and a name of your own. */
@Composable
private fun ColumnScope.AnyKey(onPick: (PadAction) -> Unit) {
    var keys by remember { mutableStateOf<List<Int>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    BoxWithConstraints(Modifier.weight(1f)) {
        val tall = ((maxHeight - 5.dp * (PadActions.BOARD.size - 1)) / PadActions.BOARD.size).coerceIn(30.dp, 44.dp)
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) { PadActions.BOARD.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { k ->
                    val on = k in keys; val label = PadActions.keyName(k)
                    Box(
                        Modifier.weight(if (k == 32) 5f else if (label.length > 3) 1.6f else 1f).height(tall).glassTile(9.dp, selected = on)
                            .semantics { contentDescription = "$label key"; stateDescription = if (on) "Picked" else "Not picked" }
                            .pressable { keys = if (on) keys - k else (keys + k).takeLast(PadActions.MOST) },
                        contentAlignment = Alignment.Center,
                    ) { BasicText(label, style = Type.Label.copy(fontSize = if (label.length > 2) 10.5.sp else 13.sp, textAlign = TextAlign.Center), maxLines = 1) }
                }
            }
        } }
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicTextField(
            name, { name = it.take(14) }, singleLine = true, textStyle = Type.Body.copy(fontSize = 14.sp, color = Xc.Text), cursorBrush = SolidColor(Xc.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), modifier = Modifier.weight(1f).semantics { contentDescription = "Name on the button" },
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().height(40.dp).clip(soft(10.dp)).background(Color.Black.copy(alpha = 0.3f)).border(1.dp, Surf.Border, soft(10.dp)).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) BasicText(if (keys.isEmpty()) "Tap a key. Tap more to press them together." else "Name it (${PadActions.keysName(keys)})", style = Type.Body.copy(fontSize = 13.sp, color = Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        XenionButton("Use", Modifier.width(110.dp), size = ButtonSize.SM, enabled = keys.isNotEmpty(), enableParticles = false) {
            onPick(PadAction(name.trim().ifEmpty { PadActions.keysName(keys).replace(" ", "") }, null, keys))
        }
    }
}
