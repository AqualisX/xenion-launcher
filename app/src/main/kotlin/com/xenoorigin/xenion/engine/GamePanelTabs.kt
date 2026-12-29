package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.soft
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.glassPanel
import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import java.io.File
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Chips
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.XenionMark
import com.xenoorigin.xenion.ui.Divider
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import net.kdt.pojavlaunch.MainActivity as EngineActivity
import net.kdt.pojavlaunch.R as EngineR
import net.kdt.pojavlaunch.customcontrols.ControlLayout
import net.kdt.pojavlaunch.prefs.LauncherPreferences

@Composable
internal fun PlayTab(state: PanelState, host: GameHost) {
    fun act(f: () -> Unit): () -> Unit = { close(state, host); f() }
    val tiles = listOf(
        Triple("Screenshot", "F2", act(host::screenshot)),
        Triple("Hide HUD", "F1", act(host::toggleHud)),
        Triple("Debug / FPS", "F3", act(host::toggleDebug)),
        Triple("Chat", "T", act(host::openChat)),
        Triple("Keyboard", "IME", act(host::toggleKeyboard)),
        Triple("Virtual mouse", "PTR", act(host::toggleMouse)),
        Triple("Send a key", "KEY", act(host::sendCustomKey)),
        Triple("Edit buttons", "EDIT", act(host::editControls)),
        Triple("Game log", "LOG", act(host::openLog)),
    )
    var n = 0
    tiles.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { (title, hint, onClick) -> ActionTile(title, hint, Modifier.weight(1f).cineIn(++n), onClick = onClick) }
        }
    }
    ActionTile("Quit game", "EXIT", Modifier.fillMaxWidth().cineIn(++n), danger = true, onClick = act(host::quit))
}

@Composable
private fun ActionTile(title: String, hint: String, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.height(72.dp).glassTile(14.dp).pressable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(hint, style = Type.Mono.copy(fontSize = 12.sp, color = if (danger) PanelDanger else Xc.Accent))
        BasicText(title, style = Type.Body.copy(fontSize = 14.sp, color = if (danger) PanelDanger else Xc.Text))
    }
}

@Composable
internal fun ModsTab(state: PanelState) {
    val on = ClientTools.TOOLS.filter { state.isOn(it.key) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 8.dp).cineIn(1)) {
        XenionMark(36.dp)
        Column(Modifier.weight(1f)) {
            BasicText("Fenix Client", style = Type.Body.copy(fontSize = 16.sp))
            BasicText(
                if (state.clientOn) "${on.size} of ${ClientTools.TOOLS.size} mods on" + if (on.isNotEmpty()) ": " + on.take(4).joinToString { it.title } + if (on.size > 4) "…" else "" else ""
                else "Fenix Client is off. Turn it on in the launcher's Mods tab, then restart the game.",
                style = Type.Small.copy(color = if (state.clientOn) Xc.Muted else PanelWarn),
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionTile("Open Client menu", "MODS", Modifier.weight(1f).cineIn(2)) { state.open = false; state.menuOpen = true }
        ActionTile("Edit HUD", "HUD", Modifier.weight(1f).cineIn(3)) { if (state.clientOn) { state.open = false; state.hudEdit = true } }
    }
}

@Composable
internal fun GraphicsTab(state: PanelState, host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    Cue(1) {
        SliderRow("Resolution", "Lower renders faster and runs cooler. Applies right away.", res, 25, 100, 5, "%") { res = it; host.setResolution(it) }
    }
    Divider()
    Cue(2) {
        SwitchRow("Device stats", "FPS (Fabric versions), RAM, battery temperature and charge at the top of the screen.", state.statsOn) {
            state.statsOn = it; GamePanel.saveStats(it)
        }
    }
    Divider()
    Cue(3) {
        InfoRow("Renderer", "${host.renderer} · change it in the launcher's Settings before you play.")
    }
    Divider()
    Cue(4) {
        InfoRow("FPS", "Tap Debug / FPS on the Play tab to see the game's own counter.")
    }
}

@Composable
internal fun ControlsTab(state: PanelState, host: GameHost) {
    var look by remember { mutableIntStateOf(host.lookSpeed) }
    var size by remember { mutableIntStateOf(host.buttonSize) }
    var press by remember { mutableIntStateOf(host.longPressMs) }
    var gestures by remember { mutableStateOf(host.gestures) }
    var gyro by remember { mutableStateOf(host.gyro) }
    var gyroSpeed by remember { mutableIntStateOf(host.gyroSpeed) }
    Cue(1) {
        SliderRow("Look speed", "How fast the camera turns when you drag.", look, 25, 300, 5, "%") { look = it; host.setLookSpeed(it) }
    }
    Divider()
    Cue(2) {
        SliderRow("Button size", "Buttons are rebuilt at the new size when you close this menu.", size, 50, 200, 5, "%") {
            size = it; host.setButtonSize(it); state.buttonsDirty = true
        }
    }
    Divider()
    Cue(3) {
        ButtonLook(host) { state.look = it }
    }
    Divider()
    Cue(4) {
        SliderRow("Hold to break", "How long to hold before a tap becomes a hold.", press, 100, 1000, 50, "ms") { press = it; host.setLongPressMs(it) }
    }
    Divider()
    Cue(5) {
        SwitchRow("Touch gestures", "Tap to place, hold to break, anywhere on the screen.", gestures) { gestures = it; host.setGestures(it) }
    }
    Divider()
    Cue(6) {
        SwitchRow("Gyro aiming", "Tilt the phone to aim.", gyro) { gyro = it; host.setGyro(it) }
    }
    Cue(7) {
        if (gyro) SliderRow("Gyro speed", "How far the camera moves per tilt.", gyroSpeed, 25, 300, 5, "%") { gyroSpeed = it; host.setGyroSpeed(it) }
    }
}

private val LOOKS = listOf("Glass" to "glass", "Solid" to "solid", "Outline" to "outline", "Blocky" to "blocky", "Layout" to "layout")
private val SWATCHES = listOf(0xFF2E8BFF, 0xFF22B0FF, 0xFF2DD4BF, 0xFF84CC16, 0xFFF59E0B, 0xFFF43F5E, 0xFF8B5CF6, 0xFFE5E7EB).map { it.toInt() }
private val SHAPES = listOf("Own shape" to -1, "Square" to 0, "Rounded" to 40, "Round" to 100)

/** The player's button look: style, colour, opacity and corner shape. The buttons behind the menu change as you pick. */
@Composable
private fun ButtonLook(host: GameHost, onLook: (DockLook) -> Unit = {}) {
    var style by remember { mutableStateOf(host.buttonStyle) }
    var color by remember { mutableIntStateOf(host.buttonColor) }
    var opacity by remember { mutableIntStateOf(host.buttonOpacity) }
    var round by remember { mutableIntStateOf(host.buttonRound) }
    fun apply() { host.setButtonLook(style, color, opacity, round); onLook(DockLook(style, color, opacity, round)) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText("Button look", style = Type.Body.copy(fontSize = 15.sp))
        BasicText(
            if (style == "layout") "Each button keeps the colours you gave it in Edit buttons."
            else "Changes show on your buttons right away. Pick Layout to use the colours you set in Edit buttons.",
            style = Type.Small,
        )
        Chips(LOOKS.map { it.first }, LOOKS.first { it.second == style }.first, { label ->
            style = LOOKS.first { it.first == label }.second; apply()
        })
        if (style == "glass" || style == "solid") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SWATCHES.forEach { c ->
                    val on = c == color
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                            .border(if (on) 3.dp else 1.dp, if (on) Xc.Text else Color.White.copy(alpha = 0.25f), CircleShape)
                            .semantics { contentDescription = if (on) "Colour, selected" else "Colour" }
                            .pressable { color = c; apply() },
                    )
                }
            }
        }
        if (style != "layout") {
            BasicText("Opacity", style = Type.Small.copy(color = Xc.Text))
            XSlider(opacity, 10, 100, 5, "%") { opacity = it; apply() }
        }
        if (style != "layout" && style != "blocky") {
            BasicText("Corners", style = Type.Small.copy(color = Xc.Text))
            Chips(SHAPES.map { it.first }, SHAPES.firstOrNull { it.second == round }?.first ?: "Own shape", { label ->
                round = SHAPES.first { it.first == label }.second; apply()
            })
        }
    }
}

@Composable
internal fun PerformanceTab(host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    var sustained by remember { mutableStateOf(host.sustained) }
    val current = Preset.matching(res, sustained)
    Cue(1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            Preset.entries.forEach { p ->
                val on = p == current
                Column(
                    Modifier.weight(1f).height(108.dp).clip(soft(10.dp))
                        .background(if (on) Xc.Text else PanelTile)
                        .pressable { host.applyPreset(p); res = p.resolution; sustained = p.sustained }.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BasicText(p.label, style = Type.Body.copy(fontSize = 15.sp, color = if (on) Xc.Ground else Xc.Text))
                    BasicText(p.help, style = Type.Small.copy(color = if (on) Xc.Ground.copy(alpha = 0.8f) else Xc.Muted))
                }
            }
        }
    }
    Cue(2) {
        if (current == null) BasicText("Custom: resolution $res%, steady clocks ${if (sustained) "on" else "off"}.", style = Type.Small)
    }
    Divider()
    Cue(3) {
        SwitchRow("Steady clocks", "Android's sustained performance mode: fewer FPS spikes, less heat.", sustained) { sustained = it; host.setSustained(it) }
    }
    Divider()
    var thermal by remember { mutableIntStateOf(host.thermalStatus()) }
    var stats by remember { mutableStateOf(host.statsLine()) }
    LaunchedEffect(Unit) { while (true) { delay(2000); thermal = host.thermalStatus(); stats = host.statsLine() } }
    val warn = Thermal.warn(thermal)
    Cue(4) {
        InfoRow("Phone heat", Thermal.label(thermal) + if (warn) " · switch to Battery to cool down" else "", if (warn) PanelWarn else null)
    }
    Cue(5) {
        InfoRow("Now", stats)
    }
}

// ------------------------------------------------------------------ rows

@Composable
private fun SliderRow(title: String, help: String, value: Int, min: Int, max: Int, step: Int, unit: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
        BasicText(help, style = Type.Small)
        XSlider(value, min, max, step, unit, onChange)
    }
}

@Composable
private fun SwitchRow(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
            BasicText(help, style = Type.Small)
        }
        XSwitch(checked, onChange)
    }
}

@Composable
private fun InfoRow(title: String, value: String, color: Color? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
        BasicText(value, style = Type.Small.copy(color = color ?: Xc.Muted))
    }
}
