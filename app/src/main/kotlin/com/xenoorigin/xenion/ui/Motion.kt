package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.ui.pixel.PixelFx

/*
 * How things come and go on the pages, in one place so that they all move alike: words come in from the side line after
 * line, and cards rise one after the other. With reduced motion everything is simply there.
 */

/** Other words in the same place: the old ones go at once, the new ones come in by [line]. */
internal fun <S> otherWords(still: Boolean): AnimatedContentTransitionScope<S>.() -> ContentTransform =
    { (if (still) fadeIn(tween(120)) else EnterTransition.None).togetherWith(fadeOut(tween(if (still) 90 else 110))).using(null) }

/** The [i]th line of words that come in. */
@Composable
internal fun AnimatedVisibilityScope.line(i: Int, still: Boolean): Modifier = if (still) Modifier else with(this) {
    val wait = 90 + 55 * i
    Modifier.animateEnterExit(fadeIn(tween(260, delayMillis = wait)) + slideInHorizontally(tween(420, delayMillis = wait, easing = LinearOutSlowInEasing)) { -it.coerceAtMost(260) / 5 }, ExitTransition.None)
}

/** Cards that come in one after the other; they do so again when [what] changes. */
internal class Arrival(still: Boolean) {
    private val k = Animatable(if (still) 1f else 0f)
    suspend fun come(still: Boolean) { if (still) k.snapTo(1f) else { k.snapTo(0f); k.animateTo(1f, tween(760, easing = LinearEasing)) } }
    /** The [i]th card. */
    fun card(i: Int): Modifier = Modifier.graphicsLayer {
        val p = (k.value * 1.8f - 0.1f * minOf(i, 8)).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
        alpha = p; translationY = (1f - p) * 34.dp.toPx(); val s = 0.94f + 0.06f * p; scaleX = s; scaleY = s
    }
}

@Composable
internal fun rememberArrival(still: Boolean, vararg what: Any?): Arrival {
    val a = remember { Arrival(still) }
    LaunchedEffect(*what) { a.come(still) }
    return a
}

/** A window in the middle of the screen: it comes up a little from below on a soft spring. */
internal fun Modifier.popIn(): Modifier = composed {
    val still = PixelFx.reducedMotion
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) p.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 380f)) }
    graphicsLayer { val v = p.value; alpha = (v * 1.6f).coerceIn(0f, 1f); translationY = (1f - v) * 26.dp.toPx(); val s = 0.92f + 0.08f * v; scaleX = s; scaleY = s }
}

/** What dims the page behind such a window. */
internal fun Modifier.dimIn(): Modifier = composed {
    val still = PixelFx.reducedMotion
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { if (!still) p.animateTo(1f, tween(180)) }
    drawBehind { drawRect(Color.Black.copy(alpha = 0.6f * p.value)) }
}
