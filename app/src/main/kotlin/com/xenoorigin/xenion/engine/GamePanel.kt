package com.xenoorigin.xenion.engine

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Chips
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

/** Xenion's in-game panel, laid over the engine's game screen. Replaces the engine's MORE drawer. */
object GamePanel {
    private const val TAG_KEY = "xenion-panel"
    private const val STATS_PREF = "xenion_stats_overlay"

    fun attach(activity: EngineActivity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(TAG_KEY) != null) return
        val host = GameHost(activity)
        FpsListener.start()
        val state = PanelState(
            statsOn = LauncherPreferences.DEFAULT_PREF?.getBoolean(STATS_PREF, false) ?: false,
            reduceMotion = activity.getSharedPreferences("xenion", 0).getString("reduce_motion", null) == "true",
        )
        val view = ComposeView(activity).apply {
            tag = TAG_KEY
            // The engine's game screen doesn't hand its lifecycle to the views it holds,
            // which Compose needs; give it ours directly.
            setViewTreeLifecycleOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setContent { Overlay(state, host) }
        }
        content.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // The engine's menu button and the MENU button in the control layout now open our panel,
        // except inside the controls editor, which keeps the engine's own editor menu.
        val open = { if (inEditor(activity)) activity.onClickedMenu() else state.open = true }
        activity.findViewById<View>(EngineR.id.drawer_button)?.setOnClickListener { open() }
        activity.findViewById<ControlLayout>(EngineR.id.main_control_layout)?.setMenuListener { open() }
    }

    private fun inEditor(a: Activity): Boolean = runCatching {
        EngineActivity::class.java.getDeclaredField("isInEditor").apply { isAccessible = true }.getBoolean(a)
    }.getOrDefault(false)

    internal fun saveStats(on: Boolean) {
        LauncherPreferences.DEFAULT_PREF?.edit()?.putBoolean(STATS_PREF, on)?.apply()
    }
}

class PanelState(statsOn: Boolean, val reduceMotion: Boolean) {
    var open by mutableStateOf(false)
    var tab by mutableStateOf("Play")
    var statsOn by mutableStateOf(statsOn)
    /** Button size changed while open: rebuild the buttons when the panel closes. */
    var buttonsDirty = false
}

private val Sheet = Color(0xEB101217)
private val Tile = Color.White.copy(alpha = 0.07f)
private val Warn = Color(0xFFFFB26B)
private val Danger = Color(0xFFFF9A8F)
private val TABS = listOf("Play", "Graphics", "Controls", "Performance")

@Composable
private fun Overlay(state: PanelState, host: GameHost) {
    val dur = if (state.reduceMotion) 0 else 220
    Box(Modifier.fillMaxSize()) {
        if (state.statsOn && !state.open) StatsPill(host, Modifier.align(Alignment.TopCenter))

        AnimatedVisibility(state.open, enter = fadeIn(tween(dur)), exit = fadeOut(tween(dur))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).pressable { close(state, host) })
        }
        AnimatedVisibility(
            state.open,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally(tween(dur)) { it / 3 } + fadeIn(tween(dur)),
            exit = slideOutHorizontally(tween(dur * 3 / 4)) { it / 3 } + fadeOut(tween(dur * 3 / 4)),
        ) {
            val shape = RoundedCornerShape(28.dp)
            Column(
                Modifier.padding(12.dp).width(470.dp).fillMaxHeight().clip(shape).background(Sheet)
                    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.05f))), shape)
                    // keep taps inside the sheet from reaching the scrim (no press animation on the sheet)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        BasicText("~/xenion", style = Type.Mono.copy(fontSize = 13.sp, color = Xc.Accent))
                        BasicText("Game menu", style = Type.Body.copy(fontSize = 20.sp))
                    }
                    Box(
                        Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(Tile)
                            .pressable { close(state, host) }.padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) { BasicText("Back to game", style = Type.Body) }
                }
                Chips(TABS, state.tab, { state.tab = it })
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (state.tab) {
                        "Play" -> PlayTab(state, host)
                        "Graphics" -> GraphicsTab(state, host)
                        "Controls" -> ControlsTab(state, host)
                        else -> PerformanceTab(host)
                    }
                }
            }
        }
    }
}

private fun close(state: PanelState, host: GameHost) {
    state.open = false
    if (state.buttonsDirty) { state.buttonsDirty = false; host.reloadButtons() }
}

// ------------------------------------------------------------------ tabs

@Composable
private fun PlayTab(state: PanelState, host: GameHost) {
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
    tiles.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { (title, hint, onClick) -> ActionTile(title, hint, Modifier.weight(1f), onClick = onClick) }
        }
    }
    ActionTile("Quit game", "EXIT", Modifier.fillMaxWidth(), danger = true, onClick = act(host::quit))
}

@Composable
private fun ActionTile(title: String, hint: String, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.height(72.dp).clip(RoundedCornerShape(18.dp)).background(Tile).pressable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(hint, style = Type.Mono.copy(fontSize = 12.sp, color = if (danger) Danger else Xc.Accent))
        BasicText(title, style = Type.Body.copy(fontSize = 14.sp, color = if (danger) Danger else Xc.Text))
    }
}

@Composable
private fun GraphicsTab(state: PanelState, host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    SliderRow("Resolution", "Lower renders faster and runs cooler. Applies right away.", res, 25, 100, 5, "%") { res = it; host.setResolution(it) }
    Divider()
    SwitchRow("Device stats", "FPS (Fabric versions), RAM, battery temperature and charge at the top of the screen.", state.statsOn) {
        state.statsOn = it; GamePanel.saveStats(it)
    }
    Divider()
    InfoRow("Renderer", "${host.renderer} · change it in the launcher's Settings before you play.")
    Divider()
    InfoRow("FPS", "Tap Debug / FPS on the Play tab to see the game's own counter.")
}

@Composable
private fun ControlsTab(state: PanelState, host: GameHost) {
    var look by remember { mutableIntStateOf(host.lookSpeed) }
    var size by remember { mutableIntStateOf(host.buttonSize) }
    var press by remember { mutableIntStateOf(host.longPressMs) }
    var gestures by remember { mutableStateOf(host.gestures) }
    var gyro by remember { mutableStateOf(host.gyro) }
    var gyroSpeed by remember { mutableIntStateOf(host.gyroSpeed) }
    SliderRow("Look speed", "How fast the camera turns when you drag.", look, 25, 300, 5, "%") { look = it; host.setLookSpeed(it) }
    Divider()
    SliderRow("Button size", "Buttons are rebuilt at the new size when you close this menu.", size, 50, 200, 5, "%") {
        size = it; host.setButtonSize(it); state.buttonsDirty = true
    }
    Divider()
    SliderRow("Hold to break", "How long to hold before a tap becomes a hold.", press, 100, 1000, 50, "ms") { press = it; host.setLongPressMs(it) }
    Divider()
    SwitchRow("Touch gestures", "Tap to place, hold to break, anywhere on the screen.", gestures) { gestures = it; host.setGestures(it) }
    Divider()
    SwitchRow("Gyro aiming", "Tilt the phone to aim.", gyro) { gyro = it; host.setGyro(it) }
    if (gyro) SliderRow("Gyro speed", "How far the camera moves per tilt.", gyroSpeed, 25, 300, 5, "%") { gyroSpeed = it; host.setGyroSpeed(it) }
}

@Composable
private fun PerformanceTab(host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    var sustained by remember { mutableStateOf(host.sustained) }
    val current = Preset.matching(res, sustained)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        Preset.entries.forEach { p ->
            val on = p == current
            Column(
                Modifier.weight(1f).height(108.dp).clip(RoundedCornerShape(18.dp))
                    .background(if (on) Xc.Text else Tile)
                    .pressable { host.applyPreset(p); res = p.resolution; sustained = p.sustained }.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BasicText(p.label, style = Type.Body.copy(fontSize = 15.sp, color = if (on) Xc.Ground else Xc.Text))
                BasicText(p.help, style = Type.Small.copy(color = if (on) Xc.Ground.copy(alpha = 0.8f) else Xc.Muted))
            }
        }
    }
    if (current == null) BasicText("Custom: resolution $res%, steady clocks ${if (sustained) "on" else "off"}.", style = Type.Small)
    Divider()
    SwitchRow("Steady clocks", "Android's sustained performance mode: fewer FPS spikes, less heat.", sustained) { sustained = it; host.setSustained(it) }
    Divider()
    var thermal by remember { mutableIntStateOf(host.thermalStatus()) }
    var stats by remember { mutableStateOf(host.statsLine()) }
    LaunchedEffect(Unit) { while (true) { delay(2000); thermal = host.thermalStatus(); stats = host.statsLine() } }
    val warn = Thermal.warn(thermal)
    InfoRow("Phone heat", Thermal.label(thermal) + if (warn) " · switch to Battery to cool down" else "", if (warn) Warn else null)
    InfoRow("Now", stats)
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

@Composable
private fun StatsPill(host: GameHost, modifier: Modifier) {
    var line by remember { mutableStateOf(host.statsLine()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); line = host.statsLine() } }
    // sit just below any touch button in the top-centre band, so it never covers one
    val density = androidx.compose.ui.platform.LocalDensity.current
    var top by remember { mutableStateOf(0) }
    Box(
        modifier
            .onGloballyPositioned { c ->
                val w = c.parentLayoutCoordinates?.size?.width ?: return@onGloballyPositioned
                val half = c.size.width / 2 + with(density) { 8.dp.roundToPx() }
                top = host.buttonsBottomIn(w / 2 - half, w / 2 + half)
            }
            .padding(top = with(density) { top.toDp() } + 6.dp)
            .clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        BasicText(line, style = Type.Mono.copy(fontSize = 12.sp, color = Color.White.copy(alpha = 0.9f)))
    }
}
