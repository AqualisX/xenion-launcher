package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.soft
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import kotlin.math.abs

/** The emotes in bar order (slot 1 to 9): id to label. */
val EMOTE_LIST = listOf(
    "wave" to "Wave", "dance" to "Dance", "cheer" to "Cheer", "clap" to "Clap", "bow" to "Bow",
    "sit" to "Sit", "point" to "Point", "shrug" to "Shrug", "facepalm" to "Facepalm",
)

/** The widest a slot gets; nine of them always fit the screen. */
private val SLOT = 74.dp
private val GAP = 6.dp
/** How long one emote is shown before the next has its turn. */
private const val TURN_MS = 1400

/** White words that can be read over anything the game shows. */
private val OVER_GAME = Shadow(Color(0xE6000000), Offset(0f, 2f), 6f)

/**
 * Your nine emotes in a row over the game. Nothing behind them is darkened: the slots are clear, so
 * the world stays in full view. Until you touch the row each figure shows its move in turn. Tap one,
 * or put a finger on the row, slide along it and let go.
 */
@Composable
fun EmoteBar(close: () -> Unit, play: (String) -> Unit, still: Boolean = false, skin: android.graphics.Bitmap? = null, slim: Boolean = false) {
    val look = remember(skin) { skin?.let(::drawableSkin) ?: plainSkin() }
    val haptic = LocalHapticFeedback.current
    var hot by remember { mutableIntStateOf(-1) }
    // one figure moves at a time: drawing nine would take frames from the game
    var turn by remember { mutableIntStateOf(0) }
    val phase = remember { Animatable(0f) }
    if (!still) LaunchedEffect(hot) {
        while (true) {
            phase.snapTo(0f); phase.animateTo(1f, tween(TURN_MS, easing = LinearEasing))
            if (hot < 0) turn = (turn + 1) % EMOTE_LIST.size
        }
    }
    val open = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) open.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 480f)) }
    fun pick(i: Int) { if (i != hot) { hot = i; if (i >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }

    BoxWithConstraints(
        Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close emotes") { close() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        val slot = minOf(SLOT, (maxWidth - 24.dp - GAP * (EMOTE_LIST.size - 1)) / EMOTE_LIST.size)
        val step = with(LocalDensity.current) { (slot + GAP).toPx() }
        Row(
            Modifier.padding(bottom = 16.dp).testTag("emote_bar")
                // a tap between two slots keeps it open; only outside closes it
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .pointerInput(step) {
                    fun at(x: Float) = (x / step).toInt().coerceIn(0, EMOTE_LIST.size - 1)
                    detectDragGestures(
                        onDragStart = { pick(at(it.x)) },
                        onDragEnd = { val i = hot; hot = -1; if (i >= 0) { play(EMOTE_LIST[i].first); close() } },
                        onDragCancel = { hot = -1 },
                        onDrag = { change, _ -> pick(at(change.position.x)) },
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(GAP),
        ) {
            EMOTE_LIST.forEachIndexed { i, (id, label) ->
                val lit = i == hot
                val moves = !still && i == if (hot >= 0) hot else turn
                val lift by animateFloatAsState(if (lit) 1f else 0f, if (still) snap() else spring(dampingRatio = 0.7f, stiffness = 700f), label = "lift")
                Column(
                    Modifier.width(slot).graphicsLayer {
                        // they come up one after another, the middle one first
                        val o = ((open.value * 1.4f) - abs(i - 4) * 0.1f).coerceIn(0f, 1f)
                        alpha = o; translationY = (1f - o) * 22.dp.toPx() - 8.dp.toPx() * lift
                        val k = 1f + 0.08f * lift; scaleX = k; scaleY = k
                    }.pressable { play(id); close() }.semantics(mergeDescendants = true) { role = Role.Button; contentDescription = "Emote: $label" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier.size(slot).clip(soft(16.dp)).background(if (lit) Xc.aBase.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.16f))
                            .border(if (lit) 2.dp else 1.dp, if (lit) Color.White else Color.White.copy(alpha = 0.42f), soft(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) { EmoteFigure(id, look, slim, Modifier.size(slot * 0.94f)) { if (moves) phase.value else 0.25f } }
                    BasicText(label, style = Type.Label.copy(fontSize = 13.sp, color = Color.White, shadow = OVER_GAME), maxLines = 1)
                }
            }
        }
    }
}
