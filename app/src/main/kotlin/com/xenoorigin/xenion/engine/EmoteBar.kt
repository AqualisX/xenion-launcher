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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.xenoorigin.xenion.ui.MonoFont
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** The emotes in bar order (slot 1 to 9): id to label. */
val EMOTE_LIST = listOf(
    "wave" to "Wave", "dance" to "Dance", "cheer" to "Cheer", "clap" to "Clap", "bow" to "Bow",
    "sit" to "Sit", "point" to "Point", "shrug" to "Shrug", "facepalm" to "Facepalm",
)

private val SLOT = 58.dp
private val GAP = 4.dp
private val PAD = 6.dp

/**
 * Emotes as a row of nine slots at the bottom of the screen, laid out like the game's hotbar.
 * Tap a slot, or put a finger on the bar, slide along it and let go. The slot under your finger
 * lifts and its figure moves; its name shows above the bar the way an item name does.
 */
@Composable
fun EmoteBar(close: () -> Unit, play: (String) -> Unit, still: Boolean = false, skin: android.graphics.Bitmap? = null, slim: Boolean = false) {
    val look = remember(skin) { skin?.let(::drawableSkin) ?: plainSkin() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var hot by remember { mutableIntStateOf(-1) }
    val open = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) open.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 520f)) }
    val loop = rememberInfiniteTransition(label = "emote-loop")
    val phase by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    fun pick(i: Int) { if (i != hot) { hot = i; if (i >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f * open.value.coerceIn(0f, 1f))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.padding(bottom = 14.dp).graphicsLayer {
                val o = open.value
                translationY = (1f - o) * 28.dp.toPx(); alpha = o.coerceIn(0f, 1f)
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // the name above the bar, like an item name over the hotbar
            Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
                if (hot >= 0) BasicText(EMOTE_LIST[hot].second, style = Type.Label.copy(fontSize = 15.sp, color = Color.White))
                else BasicText("Tap an emote, or slide along the bar", style = Type.Body.copy(fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f)))
            }
            Row(
                Modifier.testTag("emote_bar")
                    .shadow(18.dp, RoundedCornerShape(12.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .background(Brush.verticalGradient(listOf(Color(0xFF18202B), Color(0xFF0C1118))), RoundedCornerShape(12.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    // a tap on the bar between slots keeps it open; only outside closes it
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .pointerInput(Unit) {
                        val pad = with(density) { PAD.toPx() }; val step = with(density) { (SLOT + GAP).toPx() }
                        fun at(x: Float) = ((x - pad) / step).toInt().coerceIn(0, EMOTE_LIST.size - 1)
                        detectDragGestures(
                            onDragStart = { pick(at(it.x)) },
                            onDragEnd = { val i = hot; hot = -1; if (i >= 0) { play(EMOTE_LIST[i].first); close() } },
                            onDragCancel = { hot = -1 },
                            onDrag = { change, _ -> pick(at(change.position.x)) },
                        )
                    }
                    .padding(PAD),
                horizontalArrangement = Arrangement.spacedBy(GAP),
            ) {
                EMOTE_LIST.forEachIndexed { i, (id, label) ->
                    val lit = i == hot
                    val lift by animateFloatAsState(if (lit) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 700f), label = "lift")
                    Box(
                        Modifier.size(SLOT)
                            .graphicsLayer { translationY = -7.dp.toPx() * lift }
                            // a slot sits on the bar with a small shadow; the picked one lifts and its shadow grows
                            .shadow(3.dp + 11.dp * lift, RoundedCornerShape(7.dp), ambientColor = Color.Black, spotColor = Color.Black)
                            .background(Brush.verticalGradient(if (lit) listOf(lerp(Color(0xFF1E2835), Xc.Accent, 0.35f), Color(0xFF16202B))
                                else listOf(Color(0xFF222B37), Color(0xFF161D27))), RoundedCornerShape(7.dp))
                            .border(if (lit) 2.dp else 1.dp, if (lit) Xc.Accent else Color.White.copy(alpha = 0.07f), RoundedCornerShape(7.dp))
                            .semantics { role = Role.Button; contentDescription = "Emote ${i + 1}: $label" }
                            .pressable { play(id); close() },
                    ) {
                        EmoteFigure(id, look, slim, Modifier.align(Alignment.Center).size(SLOT), if (lit && !still) phase else 0.25f)
                        BasicText("${i + 1}", Modifier.padding(start = 5.dp, top = 3.dp),
                            style = Type.Body.copy(fontFamily = MonoFont, fontSize = 9.sp, color = Color.White.copy(alpha = if (lit) 0.95f else 0.5f)))
                    }
                }
            }
        }
    }
}

/**
 * A blocky player doing the emote, drawn from the front: head, body, arms and legs in the game's
 * own proportions (16 x 32). [phase] (0..1, looping) moves it; 0.25 gives a still picture.
 */
@Composable
fun EmoteGlyph(id: String, modifier: Modifier = Modifier, color: Color = Xc.Text, phase: Float = 0.25f) {
    Canvas(modifier) { blocky(id, color, phase) }
}

private fun DrawScope.blocky(id: String, tint: Color, phase: Float) {
    val u = size.height / 38f                           // one model pixel; room above the head for raised arms
    val s = sin(phase * 2.0 * PI).toFloat()             // -1..1, one swing per loop
    val s2 = sin(phase * 4.0 * PI).toFloat()            // twice as fast
    // solid shades of the tint (no see-through parts, so overlaps stay clean)
    val c = tint.copy(alpha = 1f); val dark = Color(0xFF0E141C)
    val skin = c; val sleeve = lerp(dark, c, 0.9f); val shirt = lerp(dark, c, 0.74f); val pants = lerp(dark, c, 0.5f)
    val eye = lerp(dark, c, 0.18f)

    // pose, in model pixels and degrees: arms turn about the shoulder, outward from hanging down
    var dy = 0f; var headDx = 0f; var headDy = 0f; var eyes = true; var bodyH = 12f
    var armL = 6f; var armR = 6f; var lenL = 12f; var lenR = 12f; var lift = 0f; var handOnFace = false
    var legL = 0f; var legR = 0f; var legLen = 12f
    when (id) {
        "wave" -> { armL = 8f; armR = 135f + 22f * s; headDx = 0.4f * s }
        "dance" -> { dy = -abs(s2) * 1.2f; armL = 140f + 30f * s; armR = 140f - 30f * s; legL = 8f * s; legR = -8f * s; headDx = 0.6f * s }
        "cheer" -> { dy = -maxOf(0f, s) * 2f; armL = 150f + 6f * s2; armR = 150f - 6f * s2; legL = 5f * maxOf(0f, s); legR = legL }
        "clap" -> { val shut = abs(s2); armL = -30f - 12f * shut; armR = armL; lenL = 8f; lenR = 8f }
        "bow" -> { // head and chest tip toward you: the face turns down out of sight and the body looks shorter
            val a = 0.5f + 0.5f * s
            headDy = 3f * a; bodyH = 12f - 3f * a; eyes = a < 0.45f; armL = 3f; armR = 3f; lenL = 12f - 2f * a; lenR = lenL
        }
        "sit" -> { dy = 5f; legLen = 7f; legL = 28f; legR = 28f; armL = 10f; armR = 10f; lenL = 10f; lenR = 10f; headDy = 0.3f * s }
        "point" -> { armL = -18f; lenL = 9f; armR = 90f; lenR = 12f + 0.8f * maxOf(0f, s2) }
        "shrug" -> { lift = 1.5f * maxOf(0f, s); armL = 38f; armR = 38f; lenL = 10f; lenR = 10f; headDx = 0.5f * s }
        "facepalm" -> { armR = -152f; lenR = 9f; armL = 4f; headDx = 0.4f * s; headDy = 0.6f; handOnFace = true }
    }

    val x0 = (size.width - 16f * u) / 2f
    fun r(x: Float, y: Float, w: Float, h: Float, col: Color) = drawRect(col, Offset(x0 + x * u, y * u), Size(w * u, h * u))
    val hip = 8f + bodyH
    fun armRight() = rotate(-armR, Offset(x0 + 14f * u, (9f - lift) * u)) { r(12f, 8f - lift, 4f, lenR, sleeve) }
    translate(top = (5f + dy) * u) {
        // legs from the hips, turning about the top, with a small gap so they read as two
        rotate(legL, Offset(x0 + 6f * u, hip * u)) { r(4f, hip, 3.8f, legLen, pants) }
        rotate(-legR, Offset(x0 + 10f * u, hip * u)) { r(8.2f, hip, 3.8f, legLen, pants) }
        r(4f, 8f, 8f, bodyH, shirt)
        rotate(armL, Offset(x0 + 2f * u, (9f - lift) * u)) { r(0f, 8f - lift, 4f, lenL, sleeve) }
        if (!handOnFace) armRight()
        val hy = headDy - lift * 0.5f
        r(4f + headDx, hy, 8f, 8f, skin)
        if (eyes) { r(5.5f + headDx, 4f + hy, 1.6f, 1.4f, eye); r(8.9f + headDx, 4f + hy, 1.6f, 1.4f, eye) }
        else r(4f + headDx, 6.6f + hy, 8f, 1.4f, lerp(dark, c, 0.82f)) // the top of the head, bowed
        if (handOnFace) armRight()
    }
}
