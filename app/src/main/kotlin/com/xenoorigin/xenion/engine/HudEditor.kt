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
