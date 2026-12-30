package com.xenoorigin.xenion.engine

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
import com.xenoorigin.xenion.voice.micTouch
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import net.kdt.pojavlaunch.MainActivity as EngineActivity
import net.kdt.pojavlaunch.R as EngineR
import net.kdt.pojavlaunch.customcontrols.ControlLayout
import net.kdt.pojavlaunch.prefs.LauncherPreferences

/** The game's button look (style, colour, opacity, corners), shared by the round buttons. */
data class DockLook(val style: String, val color: Int, val opacity: Int, val round: Int)

internal fun dockShape(look: DockLook) = when {
    look.style == "blocky" || look.round == 0 -> RoundedCornerShape(4.dp)
    look.round < 0 || look.round >= 100 -> CircleShape
    else -> RoundedCornerShape(percent = (look.round / 2).coerceIn(0, 50))
}

/** A round button's face in the game's own button look; [active] = held or flashing. */
internal fun Modifier.dockFace(look: DockLook, size: androidx.compose.ui.unit.Dp, active: Boolean): Modifier {
    val shape = dockShape(look)
    val a = look.opacity.coerceIn(10, 100) / 100f
    val fill = when {
        active -> Xc.Accent
        look.style == "outline" -> Color.Black.copy(alpha = 0.18f * a)
        look.style == "solid" -> Color(look.color).copy(alpha = a)
        else -> Color(0xFF0B1A33).copy(alpha = 0.55f + 0.4f * a)
    }
    val line = if (look.style == "outline") Color.White.copy(alpha = 0.85f * a) else Color.White.copy(alpha = 0.16f)
    return this.size(size).clip(shape).background(fill).border(if (look.style == "outline") 2.dp else 1.dp, line, shape)
}

/** Which round buttons show right now. */
internal fun dockShown(state: PanelState, key: String): Boolean {
    if (state.booting || state.open || state.menuOpen || state.hudEdit || state.waypointsOpen || state.emotesOpen || state.buttonsEdit || state.musicOpen || state.voiceOpen) return false
    return dockWanted(state, key)
}

/** Which round buttons the player has (their mod is on). */
internal fun dockWanted(state: PanelState, key: String): Boolean = when (key) {
    "menu" -> true
    "zoom" -> state.clientOn && state.isOn("zoom")
    "freelook" -> state.clientOn && state.isOn("freelook")
    "waypoint" -> state.clientOn && state.isOn("waypoints") && state.values["wp_quick"] != "off"
    "emote" -> state.clientOn && state.isOn("emotes")
    "music" -> state.music != null
    "voice" -> state.voice?.here == true
    else -> false
}

@Composable
internal fun DockButton(state: PanelState, key: String) {
    val btn = (state.dock[key] ?: DockLayout.default(key)).size.dp
    when (key) {
        "menu" -> Box(
            Modifier.dockFace(state.look, btn, false).semantics { contentDescription = "Fenix Client menu" }.pressable { state.menuOpen = true },
            contentAlignment = Alignment.Center,
        ) { XenionMark(btn * 0.55f) }
        "zoom" -> HoldButton(btn, state.look, "zoom", "Hold to zoom", state::zoom)
        "freelook" -> HoldButton(btn, state.look, "freelook", "Hold to look around", state::freelook)
        "waypoint" -> QuickWaypointButton(btn, state)
        "emote" -> EmoteButton(btn, state)
        "music" -> MusicButton(btn, state)
        "voice" -> state.voice?.let { v ->
            Box(Modifier.dockFace(state.look, btn, v.voice.mic).micTouch(v, { state.askMic() }) { state.voiceOpen = true }, contentAlignment = Alignment.Center) {
                com.xenoorigin.xenion.voice.MicFace(v, Modifier.size(btn * 0.46f))
            }
        }
    }
}

/** The face of a round button for the editor (no actions). */
@Composable
internal fun DockFaceIcon(key: String, size: androidx.compose.ui.unit.Dp) {
    when (key) {
        "menu" -> XenionMark(size * 0.55f)
        "emote" -> EmoteGlyph("wave", Modifier.size(size * 0.5f))
        "waypoint" -> ToolIcon("waypoints", Xc.Text, Modifier.size(size * 0.46f))
        "voice" -> GlyphIcon(Glyph.MIC, Xc.Text, Modifier.size(size * 0.46f))
        else -> ToolIcon(key, Xc.Text, Modifier.size(size * 0.46f))
    }
}

/** Tap: a waypoint where you stand. Hold: at the block you're looking at. The mod confirms on screen. */
@Composable
private fun EmoteButton(btn: androidx.compose.ui.unit.Dp, state: PanelState) {
    Box(
        Modifier.dockFace(state.look, btn, false)
            .semantics { contentDescription = "Emotes" }
            .pressable { state.emotesOpen = true },
        contentAlignment = Alignment.Center,
    ) { EmoteGlyph("wave", Modifier.size(btn * 0.5f)) }
}

@Composable
private fun QuickWaypointButton(btn: androidx.compose.ui.unit.Dp, state: PanelState) {
    var flash by remember { mutableStateOf(false) }
    LaunchedEffect(flash) { if (flash) { kotlinx.coroutines.delay(350); flash = false } }
    Box(
        Modifier.dockFace(state.look, btn, flash)
            .semantics { contentDescription = "Set a waypoint here. Hold to set it at the block you look at." }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { flash = true; state.quickWaypoint(look = false) },
                    onLongPress = { flash = true; state.quickWaypoint(look = true) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        ToolIcon("waypoints", if (flash) Xc.Ground else Xc.Text, Modifier.size(btn * 0.46f))
        Box(Modifier.align(Alignment.BottomEnd).padding(btn * 0.1f).size(btn * 0.29f).clip(CircleShape).background(Xc.Accent), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PLUS, Xc.Ground, Modifier.size(9.dp))
        }
    }
}

/** Round button that is "on" only while a finger holds it (zoom, freelook). */
@Composable
private fun HoldButton(btn: androidx.compose.ui.unit.Dp, look: DockLook, icon: String, label: String, onHold: (Boolean) -> Unit) {
    var held by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (held) onHold(false) } }
    Box(
        Modifier.dockFace(look, btn, held)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    held = true; onHold(true)
                    do {
                        val e = awaitPointerEvent()
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                    held = false; onHold(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) { ToolIcon(icon, if (held) Xc.Ground else Xc.Text, Modifier.size(btn * 0.46f)) }
}
