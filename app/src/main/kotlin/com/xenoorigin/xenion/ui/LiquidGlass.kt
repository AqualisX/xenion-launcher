package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** The app's small motion helpers. */

/**
 * Comes in after the ones before it: rises a little, grows from 97% and fades in on a soft spring.
 * Change [key] to play it again (for example when switching a tab inside a page).
 */
fun Modifier.staggerIn(index: Int, key: Any? = Unit): Modifier = composed {
    val still = com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion
    val p = remember(key) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(key) {
        if (!still) {
            delay(30L * index.coerceAtMost(12))
            p.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f))
        }
    }
    graphicsLayer {
        val v = p.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * 14.dp.toPx()
        val s = 0.97f + 0.03f * v
        scaleX = s; scaleY = s
    }
}

/** A number that counts up to [target] the first time it shows, then glides to new values. */
@Composable
fun animatedCount(target: Long, durationMs: Int = 900): Long {
    val still = com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion
    val a = remember { Animatable(if (still) target.toFloat() else 0f) }
    LaunchedEffect(target) {
        if (still) a.snapTo(target.toFloat()) else a.animateTo(target.toFloat(), tween(durationMs, easing = FastOutSlowInEasing))
    }
    return a.value.toLong()
}
