package com.xenoorigin.xenion.engine

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.LocalGlassTime
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import com.xenoorigin.xenion.ui.rememberGlassClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Reduce motion, for everything drawn inside the in-game menus. */
internal val LocalCineStill = staticCompositionLocalOf { false }

/** What a [CinemaStage] hands its panel: the entrance move, and the light that sweeps across once. */
internal class CinemaScope(val enter: Modifier, val sweep: Modifier)

/**
 * The cinematic way the in-game menus open: the game darkens toward the edges, black bars slide in
 * at the top and bottom like a film, and the panel glides forward out of the screen (tilted back a
 * little, then settling flat) while a band of light runs across the glass once. Closing is quicker.
 * The glass light only moves while a menu is open, so nothing runs during play.
 */
@Composable
internal fun CinemaStage(
    visible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable BoxScope.(CinemaScope) -> Unit,
) {
    val still = LocalCineStill.current
    val p = remember { Animatable(0f) }
    val sweep = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            shown = true
            if (still) { p.snapTo(1f); sweep.snapTo(1f); return@LaunchedEffect }
            launch { sweep.snapTo(0f); delay(160); sweep.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
            p.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 150f))
        } else if (shown) {
            if (still) p.snapTo(0f) else p.animateTo(0f, tween(190, easing = FastOutLinearInEasing))
            shown = false
        }
    }
    if (!shown) return

    val clock = rememberGlassClock(still)
    CompositionLocalProvider(LocalGlassTime provides clock) {
        Box(Modifier.fillMaxSize()) {
            // the game behind: darker, most at the edges
            Box(
                Modifier.fillMaxSize()
                    .drawBehind {
                        val a = p.value.coerceIn(0f, 1f)
                        drawRect(Color(0xFF020814).copy(alpha = 0.46f * a))
                        drawRect(
                            Brush.radialGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f * a)),
                                center = Offset(size.width / 2, size.height / 2),
                                radius = size.maxDimension * 0.62f,
                            ),
                        )
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            )
            // film bars
            val bar = 12.dp
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().height(bar)
                    .graphicsLayer { translationY = -(1f - ease(p.value)) * size.height }
                    .background(Color.Black),
            )
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bar)
                    .graphicsLayer { translationY = (1f - ease(p.value)) * size.height }
                    .background(Color.Black),
            )
            val enter = Modifier.graphicsLayer {
                val v = p.value
                alpha = v.coerceIn(0f, 1f)
                val s = 0.9f + 0.1f * v
                scaleX = s; scaleY = s
                rotationX = (1f - v) * 9f
                translationY = (1f - v) * 26.dp.toPx()
                cameraDistance = 14f * density
            }
            val light = Modifier.drawWithContent {
                drawContent()
                val k = sweep.value
                if (k <= 0f || k >= 1f) return@drawWithContent
                val cx = -0.35f * size.width + k * 1.7f * size.width
                val half = size.width * 0.16f
                val fade = 1f - k * 0.4f
                drawRect(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.10f * fade), Color.Transparent),
                        start = Offset(cx - half, 0f), end = Offset(cx + half, size.height * 0.5f),
                    ),
                )
            }
            content(CinemaScope(enter, light))
        }
    }
}

private fun ease(v: Float) = FastOutSlowInEasing.transform(v.coerceIn(0f, 1f))

/** Which way an item comes in from. */
internal enum class CineFrom(val dx: Float, val dy: Float) { LEFT(-1f, 0f), BELOW(0f, 1f), RIGHT(1f, 0f) }

/**
 * Comes in after the items before it, sliding a short way and fading in on a soft spring.
 * Change [key] to play it again. With [play] false it simply shows (a row scrolled into view later).
 */
internal fun Modifier.cineIn(index: Int, key: Any? = Unit, from: CineFrom = CineFrom.BELOW, play: Boolean = true): Modifier = composed {
    val still = LocalCineStill.current
    val p = remember(key) { Animatable(if (still || !play) 1f else 0f) }
    LaunchedEffect(key) {
        if (p.value < 1f) {
            delay(70L + 32L * index.coerceAtMost(12))
            p.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 220f))
        }
    }
    graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        translationX = from.dx * (1f - v) * 22.dp.toPx()
        translationY = from.dy * (1f - v) * 14.dp.toPx()
    }
}

/**
 * The left-hand list in the in-game menus. The highlight glides from item to item instead of
 * jumping, and the items come in one after another when the menu opens.
 */
@Composable
internal fun CineRail(
    labels: List<String>,
    selected: Int,
    onPick: (Int) -> Unit,
    trailing: ((Int) -> String)? = null,
    icon: (@Composable (Int, Color) -> Unit)? = null,
    itemHeight: Dp = 34.dp,
    gap: Dp = 2.dp,
) {
    val still = LocalCineStill.current
    val y by animateDpAsState(
        (itemHeight + gap) * selected.coerceAtLeast(0),
        if (still) tween(0) else spring(dampingRatio = 0.74f, stiffness = 360f),
        label = "rail",
    )
    Box(Modifier.fillMaxWidth()) {
        if (selected >= 0) Box(
            Modifier.offset(y = y).fillMaxWidth().height(itemHeight).clip(RoundedCornerShape(9.dp))
                .background(Brush.horizontalGradient(listOf(Xc.Accent.copy(alpha = 0.26f), Xc.Accent.copy(alpha = 0.08f)))),
        ) {
            Box(Modifier.align(Alignment.CenterStart).width(3.dp).height(itemHeight * 0.5f).clip(RoundedCornerShape(2.dp)).background(Xc.Accent))
        }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                val c by animateColorAsState(if (on) Xc.Text else Xc.Muted, tween(if (still) 0 else 220), label = "rail-text")
                Row(
                    Modifier.fillMaxWidth().height(itemHeight).cineIn(i, from = CineFrom.LEFT).clip(RoundedCornerShape(9.dp))
                        .semantics { stateDescription = if (on) "Selected" else "Not selected" }
                        .pressable { onPick(i) }.padding(start = 12.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    icon?.invoke(i, if (on) Xc.Accent else c)
                    BasicText(label, style = Type.Body.copy(fontSize = 13.sp, color = c), modifier = Modifier.weight(1f), maxLines = 1)
                    trailing?.let { BasicText(it(i), style = Type.Mono.copy(fontSize = 10.sp, color = Xc.Muted)) }
                }
            }
        }
    }
}

/** A page title with a short accent line that draws itself in under it. */
@Composable
internal fun CineTitle(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        BasicText(text, style = Type.Title.copy(fontSize = 20.sp), modifier = Modifier.cineIn(0, from = CineFrom.RIGHT))
        val still = LocalCineStill.current
        val w = remember { Animatable(if (still) 1f else 0f) }
        LaunchedEffect(Unit) { if (!still) { delay(160); w.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) } }
        Box(
            Modifier.size(28.dp, 2.dp)
                .graphicsLayer { scaleX = w.value; transformOrigin = TransformOrigin(0f, 0.5f) }
                .clip(RoundedCornerShape(1.dp)).background(Xc.Accent),
        )
    }
}
