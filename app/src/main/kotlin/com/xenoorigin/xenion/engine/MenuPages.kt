package com.xenoorigin.xenion.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Buttons

@Composable
internal fun ButtonsPage(state: PanelState, host: GameHost) {
    var look by remember { mutableIntStateOf(host.lookSpeed) }
    var size by remember { mutableIntStateOf(host.buttonSize) }
    var press by remember { mutableIntStateOf(host.longPressMs) }
    var gestures by remember { mutableStateOf(host.gestures) }
    var gyro by remember { mutableStateOf(host.gyro) }
    var gyroSpeed by remember { mutableIntStateOf(host.gyroSpeed) }
    Page {
        BigRow("plus", "Add a button", "Jump, a hotbar slot, a mod's key or any other: pick it, then put it where you like.", lit = true) { close(state, host); state.addButton() }
        BigRow("move", "Move, change or remove buttons", "Drag them to where your thumbs are. Tap one to change what it does.") { close(state, host); state.buttonsEdit = true }
        ButtonLook(host, state)
        Section("plus", "Size") {
            SliderRow("All buttons", "Shown when you close this menu", size, 50, 200, 5, "%") { size = it; host.setButtonSize(it); state.buttonsDirty = true }
        }
        Section("view", "Looking around") {
            SliderRow("Look speed", "How fast the view turns when you drag", look, 25, 300, 5, "%") { look = it; host.setLookSpeed(it) }
            SwitchRow("Turn with the phone", "Tilt the phone to aim (gyro)", gyro) { gyro = it; host.setGyro(it) }
            if (gyro) SliderRow("Tilt speed", "How far the view moves per tilt", gyroSpeed, 25, 300, 5, "%") { gyroSpeed = it; host.setGyroSpeed(it) }
        }
        Section("use", "Touch") {
            SwitchRow("Tap to place, hold to break", "Anywhere on the screen", gestures) { gestures = it; host.setGestures(it) }
            if (gestures) SliderRow("Hold time", "How long before a tap becomes a hold", press, 100, 1000, 50, "ms") { press = it; host.setLongPressMs(it) }
        }
        BigRow("key", "Press a key once", "For a key you need now and then, without a button for it") { close(state, host); host.sendCustomKey() }
        BigRow("sliders", "The engine's own editor", "For whole layouts, drawers and buttons with their own colours") { close(state, host); host.editControls() }
    }
}

private val LOOKS = listOf("Glass" to "glass", "Solid" to "solid", "Outline" to "outline", "Blocky" to "blocky", "Own colours" to "layout")
private val SWATCHES = listOf(0xFF2E8BFF, 0xFF22B0FF, 0xFF2DD4BF, 0xFF84CC16, 0xFFF59E0B, 0xFFF43F5E, 0xFF8B5CF6, 0xFFE5E7EB).map { it.toInt() }
private val SHAPES = listOf("As drawn" to -1, "Square" to 0, "Rounded" to 40, "Round" to 100)

/** The player's button look: icons or names, style, colour, how see-through and the corners. The buttons change as you pick. */
@Composable
private fun ButtonLook(host: GameHost, state: PanelState) {
    var style by remember { mutableStateOf(host.buttonStyle) }
    var color by remember { mutableIntStateOf(host.buttonColor) }
    var opacity by remember { mutableIntStateOf(host.buttonOpacity) }
    var round by remember { mutableIntStateOf(host.buttonRound) }
    fun apply() { host.setButtonLook(style, color, opacity, round); state.look = DockLook(style, color, opacity, round); host.setButtonIcons(state.padIcons) }
    Section("hit_color", "Look") {
        SwitchRow("Icons on the buttons", "Off shows their names", state.padIcons) { state.padIcons = it; host.setButtonIcons(it) }
        Pick("Style", LOOKS.map { it.first }, LOOKS.firstOrNull { it.second == style }?.first) { l -> style = LOOKS.first { it.first == l }.second; apply() }
        if (style == "glass" || style == "solid") Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SWATCHES.forEach { c ->
                val on = c == color
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(Color(c)).border(if (on) 3.dp else 1.dp, if (on) Xc.Text else Color.White.copy(alpha = 0.25f), CircleShape)
                        .semantics { contentDescription = if (on) "Colour, selected" else "Colour" }.pressable { color = c; apply() },
                )
            }
        }
        if (style != "layout" && style != "blocky") Pick("Corners", SHAPES.map { it.first }, SHAPES.firstOrNull { it.second == round }?.first) { l -> round = SHAPES.first { it.first == l }.second; apply() }
        if (style != "layout") SliderRow("How solid", "Lower lets more of the game show through", opacity, 10, 100, 5, "%") { opacity = it; apply() }
    }
}

// ---------------------------------------------------------------- Video

@Composable
internal fun VideoPage(state: PanelState, host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    var sustained by remember { mutableStateOf(host.sustained) }
    var thermal by remember { mutableIntStateOf(host.thermalStatus()) }
    LaunchedEffect(Unit) { while (true) { delay(2000); thermal = host.thermalStatus() } }
    val warn = Thermal.warn(thermal)
    Page {
        Presets(Preset.matching(res, sustained)) { p -> host.applyPreset(p); res = p.resolution; sustained = p.sustained }
        Section("screen", "Picture") {
            SliderRow("Sharpness", "Lower runs faster and cooler. You see it right away.", res, 25, 100, 5, "%") { res = it; host.setResolution(it) }
            SwitchRow("Even speed", "Fewer sudden drops, less heat", sustained) { sustained = it; host.setSustained(it) }
        }
        Section("steady_fps", "Your phone") {
            SwitchRow("Show speed and heat", "FPS, memory, warmth and battery at the top of the screen", state.statsOn) { state.statsOn = it; GamePanel.saveStats(it) }
            InfoRow("Warmth", Thermal.label(thermal) + if (warn) " · pick Battery to cool down" else "", if (warn) PanelWarn else null)
            InfoRow("Drawn with", "${host.renderer} · change it in the launcher's Settings")
        }
    }
}

private val PRESET_ICONS = mapOf(Preset.BATTERY to "dynamic_fps", Preset.BALANCED to "fps", Preset.MAX to "boost")

@Composable
internal fun Presets(current: Preset?, onPick: (Preset) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Preset.entries.forEach { p ->
            val on = p == current
            Column(
                Modifier.weight(1f).heightIn(min = 104.dp).glassTile(14.dp, selected = on).pressable { onPick(p) }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconTile(PRESET_ICONS.getValue(p), 30.dp, on)
                    BasicText(p.label, style = Type.Label.copy(fontSize = 14.sp, color = Xc.Text), maxLines = 1)
                }
                BasicText(p.help, style = Type.Small.copy(fontSize = 11.sp, lineHeight = 14.sp))
            }
        }
    }
}

// ---------------------------------------------------------------- pieces

@Composable
internal fun Page(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

/** Things that belong together, on one tile with an icon and a name. */
@Composable
internal fun Section(icon: String, title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().glassTile(14.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ToolIcon(icon, Xc.Accent, Modifier.size(18.dp))
        BasicText(title, style = Type.Label.copy(fontSize = 13.sp, color = Xc.Accent))
    }
    content()
}

/** A wide button that leads somewhere else. */
@Composable
internal fun BigRow(icon: String, title: String, about: String, enabled: Boolean = true, lit: Boolean = false, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.45f }.glassTile(14.dp, selected = lit).pressable(enabled = enabled, onClick = onClick).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    IconTile(icon, 42.dp, lit)
    Column(Modifier.weight(1f)) {
        BasicText(title, style = Type.Label.copy(fontSize = 14.sp, color = Xc.Text))
        BasicText(about, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 15.sp))
    }
    ToolIcon("next", Xc.Muted, Modifier.size(18.dp))
}

@Composable
private fun Pick(title: String, labels: List<String>, on: String?, onPick: (String) -> Unit) = Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    BasicText(title, style = Type.Body.copy(fontSize = 13.sp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { labels.forEach { l -> Pill(l, l == on) { onPick(l) } } }
}

@Composable
internal fun SliderRow(title: String, help: String, value: Int, min: Int, max: Int, step: Int, unit: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 14.sp))
        BasicText(help, style = Type.Small.copy(fontSize = 11.sp))
        XSlider(value, min, max, step, unit, onChange)
    }
}

@Composable
internal fun SwitchRow(title: String, help: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Type.Body.copy(fontSize = 14.sp))
            if (help != null) BasicText(help, style = Type.Small.copy(fontSize = 11.sp))
        }
        XSwitch(checked, onChange)
    }
}

@Composable
internal fun InfoRow(title: String, value: String, color: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
        BasicText(value, style = Type.Small.copy(fontSize = 12.sp, color = color ?: Xc.Muted))
    }
}
