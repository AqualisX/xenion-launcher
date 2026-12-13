package com.xenoorigin.xenion.engine

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pressable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** The emotes in wheel order: id to label. */
val EMOTE_LIST = listOf(
    "wave" to "Wave", "dance" to "Dance", "cheer" to "Cheer", "clap" to "Clap", "bow" to "Bow",
    "sit" to "Sit", "point" to "Point", "shrug" to "Shrug", "facepalm" to "Facepalm",
)

/**
 * Emote wheel over the game. Tap an emote, or put a finger down and slide toward one and let go.
 * The wheel springs open, the emotes come in one after another, and each little figure moves the
 * way its emote does. The middle shows the one under your finger. Reduce motion keeps it all still.
 */
@Composable
fun EmoteWheel(close: () -> Unit, play: (String) -> Unit, still: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var hot by remember { mutableIntStateOf(-1) }
    val open = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) open.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 380f)) }
    val loop = rememberInfiniteTransition(label = "emote-loop")
    val phase by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    val n = EMOTE_LIST.size
    val ringR = 124f
    fun pick(i: Int) { if (i != hot) { hot = i; if (i >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }

    Box(
        Modifier.fillMaxSize().background(Color(0xFF020A1A).copy(alpha = 0.5f * open.value.coerceIn(0f, 1f)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(344.dp)
                .graphicsLayer {
                    val o = open.value
                    scaleX = 0.82f + 0.18f * o; scaleY = scaleX; alpha = o.coerceIn(0f, 1f)
                }
                .glassPanel(172.dp, 0.84f)
                // a tap on the wheel itself (not on an emote) keeps it open; only outside closes it
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .pointerInput(Unit) {
                    // slide to choose: the emote in the direction of your finger lights up; let go to play it
                    val dead = with(density) { 46.dp.toPx() }
                    fun at(x: Float, y: Float): Int {
                        val dx = x - size.width / 2f; val dy = y - size.height / 2f
                        if (hypot(dx, dy) < dead) return -1
                        val deg = (Math.toDegrees(atan2(dy, dx).toDouble()) + 90.0 + 360.0) % 360.0
                        return ((deg / (360.0 / n)).roundToInt()) % n
                    }
                    detectDragGestures(
                        onDragStart = { pick(at(it.x, it.y)) },
                        onDragEnd = { val i = hot; hot = -1; if (i >= 0) { play(EMOTE_LIST[i].first); close() } },
                        onDragCancel = { hot = -1 },
                        onDrag = { change, _ -> pick(at(change.position.x, change.position.y)) },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            // the middle: the emote under your finger, big and moving, or a hint
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (hot >= 0) {
                    EmoteGlyph(EMOTE_LIST[hot].first, Modifier.size(54.dp), Xc.Accent, if (still) 0.25f else phase)
                    BasicText(EMOTE_LIST[hot].second, style = Type.Label.copy(fontSize = 14.sp, color = Xc.Text))
                } else {
                    BasicText("Emotes", style = Type.Label.copy(fontSize = 15.sp, color = Xc.Accent))
                    BasicText("Tap, or slide and let go", style = Type.Body.copy(fontSize = 10.sp, color = Xc.Muted, textAlign = TextAlign.Center))
                }
            }
            EMOTE_LIST.forEachIndexed { i, (id, label) ->
                val a = Math.toRadians(-90.0 + i * 360.0 / n)
                // each tile pops in a moment after the one before it
                val shown = ((open.value * 1.6f) - i * 0.07f).coerceIn(0f, 1f)
                val lit = i == hot
                val grow by animateFloatAsState(if (lit) 1.12f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "grow")
                Column(
                    Modifier.offset((cos(a) * ringR).dp, (sin(a) * ringR).dp)
                        .graphicsLayer { val k = grow * (0.6f + 0.4f * shown); scaleX = k; scaleY = k; alpha = shown }
                        .size(76.dp).glassTile(38.dp, selected = lit)
                        .then(if (lit) Modifier.border(2.dp, Xc.Accent.copy(alpha = 0.9f), CircleShape) else Modifier)
                        .semantics { role = Role.Button; contentDescription = "Emote: $label" }
                        .pressable { play(id); close() }.padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    EmoteGlyph(id, Modifier.size(32.dp), if (lit) Xc.Accent else Xc.Text, if (still) 0.25f else (phase + i * 0.11f) % 1f)
                    BasicText(label, style = Type.Body.copy(fontSize = 11.sp, color = Xc.Text, textAlign = TextAlign.Center))
                }
            }
        }
    }
}

/**
 * A small stick figure doing the emote (24-unit grid, rounded strokes). [phase] (0..1, looping)
 * moves it the way the emote moves; leave it at 0.25 for a still picture.
 */
@Composable
fun EmoteGlyph(id: String, modifier: Modifier = Modifier, color: Color = Xc.Text, phase: Float = 0.25f) {
    Canvas(modifier) { stick(id, color, phase) }
}

private fun DrawScope.stick(id: String, c: Color, phase: Float) {
    val u = size.minDimension / 24f
    val w = 1.9f * u
    val s = sin(phase * 2.0 * PI).toFloat()          // -1..1, one swing per loop
    val s2 = sin(phase * 4.0 * PI).toFloat()         // twice as fast
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun l(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, p(x1, y1), p(x2, y2), strokeWidth = w, cap = StrokeCap.Round)
    fun head(x: Float, y: Float) = drawCircle(c, 2.6f * u, p(x, y), style = Stroke(width = w))
    /** An arm from the shoulder at [deg] (0 = right, -90 = up, screen degrees) and [len] long. */
    fun arm(sx: Float, sy: Float, deg: Float, len: Float = 6f) {
        val r = Math.toRadians(deg.toDouble())
        val x0 = sx + if (cos(r) >= 0) 1.1f else -1.1f // from the shoulder, not the neck
        l(x0, sy, x0 + (cos(r) * len).toFloat(), sy + (sin(r) * len).toFloat())
    }
    fun body(dy: Float = 0f, lean: Float = 0f) {
        head(12f + lean, 5f + dy); l(12f + lean * 0.6f, 8f + dy, 12f, 15f + dy)
    }
    fun legs(dy: Float = 0f, kick: Float = 0f) { l(12f, 15f + dy, 9f - kick, 21f); l(12f, 15f + dy, 15f + kick, 21f) }
    when (id) {
        "wave" -> { // arm up out to the side, swinging like a windscreen wiper
            body(); legs()
            arm(12f, 10f, 115f)
            arm(12f, 10f, -38f + 18f * s)
        }
        "dance" -> {
            val b = abs(s2) * 1.1f
            body(-b, 1.2f * s); legs(-b, 0.8f * s)
            arm(12f, 10f - b, -150f + 25f * s); arm(12f, 10f - b, -30f + 25f * s)
        }
        "cheer" -> { // both arms up in a wide V, a little hop
            val hop = maxOf(0f, s) * 1.6f
            body(-hop); legs(-hop, 0.6f * maxOf(0f, s))
            arm(12f, 10f - hop, -138f - 8f * s2); arm(12f, 10f - hop, -42f + 8f * s2)
        }
        "clap" -> { // hands meet in front, with a little spark when they do
            val shut = abs(s2)
            body(); legs()
            arm(12f, 10f, 20f - 35f * shut, 5.5f); arm(12f, 10f, 160f + 35f * shut, 5.5f)
            if (shut > 0.85f) { l(12f, 5.5f, 12f, 4.5f); l(9.8f, 6.5f, 9.2f, 5.8f); l(14.2f, 6.5f, 14.8f, 5.8f) }
        }
        "bow" -> {
            val a = (0.5f + 0.5f * s) // 0 upright .. 1 bowed
            val hx = 12f + 4f * a; val hy = 5f + 4f * a
            head(hx, hy); l(12f + 2.6f * a, 8f + 2.6f * a, 12f, 15f); legs()
            arm(12f + 1.6f * a, 10f + 1.6f * a, 150f - 40f * a, 5f)
        }
        "sit" -> {
            val bob = 0.3f * s
            head(9f, 7f + bob); l(9f, 10f + bob, 9f, 16f); l(9f, 16f, 15f, 16f); l(15f, 16f, 15f, 21f)
            l(9f, 12f + bob, 13f, 14f)
        }
        "point" -> { // arm straight out at shoulder height, tapping
            body(); legs()
            arm(12f, 10f, 120f)
            arm(12f, 10f, -4f, 7.5f + 0.8f * maxOf(0f, s2))
        }
        "shrug" -> {
            val up = 0.9f * maxOf(0f, s)
            body(-up * 0.3f); legs()
            l(12f, 10f - up, 8f, 10f - up); l(8f, 10f - up, 6.5f, 7.5f - up)
            l(12f, 10f - up, 16f, 10f - up); l(16f, 10f - up, 17.5f, 7.5f - up)
        }
        "facepalm" -> { // hand to the forehead, head shaking slowly
            val shake = 0.6f * s
            head(12f + shake, 5.5f); l(12f, 8.5f, 12f, 15f); legs()
            arm(12f, 10f, 120f)
            l(12f, 10f, 16f, 8.5f); l(16f, 8.5f, 13.5f + shake, 4.6f)
        }
        else -> { body(); legs(); arm(12f, 10f, 120f); arm(12f, 10f, 60f) }
    }
}
