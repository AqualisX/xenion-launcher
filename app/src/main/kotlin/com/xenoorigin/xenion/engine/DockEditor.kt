package com.xenoorigin.xenion.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import kotlin.math.roundToInt

/**
 * Move and resize the round in-game buttons, like the game's own button editor: drag a button to
 * move it, drag the small corner square (or use the slider) to resize the one you picked.
 * Nothing is saved until Done; Cancel puts everything back.
 */
@Composable
internal fun DockEditor(state: PanelState) {
    val keys = DockLayout.KEYS.filter { dockWanted(state, it) }
    val work = remember { mutableStateMapOf<String, DockLayout.Slot>().apply { DockLayout.KEYS.forEach { k -> put(k, state.dock[k] ?: DockLayout.default(k)) } } }
    var picked by remember { mutableStateOf(keys.firstOrNull()) }
    val density = LocalDensity.current.density

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        val w = (maxWidth.value * density).roundToInt(); val h = (maxHeight.value * density).roundToInt()
        keys.forEach { key ->
            val slot = work.getValue(key)
            val px = (slot.size * density).roundToInt()
            val (x, y) = DockLayout.toPx(slot, w, h, px)
            val on = key == picked
            Box(
                Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(slot.size.dp)
                    .semantics { contentDescription = "$key button. Drag to move." }
                    .pointerInput(key) {
                        detectDragGestures(onDragStart = { picked = key }) { change, drag ->
                            change.consume()
                            val s = work.getValue(key)
                            val p = (s.size * density).roundToInt()
                            val (cx, cy) = DockLayout.toPx(s, w, h, p)
                            work[key] = DockLayout.fromPx(cx + drag.x, cy + drag.y, w, h, p, s.size)
                        }
                    },
            ) {
                Box(Modifier.dockFace(state.look, slot.size.dp, false).border(if (on) 2.dp else 0.dp, if (on) Xc.Accent else Color.Transparent, dockShape(state.look)), contentAlignment = Alignment.Center) {
                    DockFaceIcon(key, slot.size.dp)
                }
                if (on) Box(
                    Modifier.align(Alignment.BottomEnd).offset(6.dp, 6.dp).size(18.dp).background(Xc.Accent, RoundedCornerShape(4.dp))
                        .semantics { contentDescription = "Drag to resize" }
                        .pointerInput(key) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val s = work.getValue(key)
                                val grow = ((drag.x + drag.y) / 2f / density)
                                work[key] = DockLayout.clamp(s.copy(size = (s.size + grow).roundToInt()))
                            }
                        },
                )
            }
        }
        // tools
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 12.dp).width(380.dp).glassPanel(12.dp).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicText("Move buttons", style = Type.Label)
            BasicText("Drag a button to move it. Drag its corner, or use the slider, to change its size.", style = Type.Small.copy(fontSize = 11.sp))
            picked?.let { k ->
                val s = work.getValue(k)
                XSlider(s.size, DockLayout.MIN_SIZE, DockLayout.MAX_SIZE, 2, "dp") { work[k] = DockLayout.clamp(s.copy(size = it)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                XenionButton("Reset", variant = ButtonVariant.SLATE, size = ButtonSize.SM) {
                    DockLayout.KEYS.forEach { work[it] = DockLayout.default(it) }
                }
                XenionButton("Cancel", variant = ButtonVariant.SLATE, size = ButtonSize.SM) { state.buttonsEdit = false }
                XenionButton("Done", size = ButtonSize.SM) { state.saveDock(work.toMap()); state.buttonsEdit = false }
            }
        }
    }
}
