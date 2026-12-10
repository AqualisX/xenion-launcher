package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.sin

/**
 * Moving water for the bottom of the Home picture: three wave layers sliding at different speeds,
 * a light line on each crest and a few sparkles. With "Reduce motion" the water stands still.
 */
@Composable
fun WaterLayer(still: Boolean, modifier: Modifier = Modifier, tint: Color = Color(0xFF3AA8FF)) {
    val t = if (still) null else rememberInfiniteTransition(label = "water").animateFloat(
        0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart), label = "wave",
    )
    val sparkles = remember { List(14) { i -> Triple(((i * 37) % 100) / 100f, ((i * 53) % 100) / 100f, ((i * 71) % 100) / 100f) } }
    Canvas(modifier) {
        val phase = (t?.value ?: 0.25f) * 2f * PI.toFloat()
        val w = size.width; val h = size.height
        // back to front: darker and slower at the back, brighter and faster in front
        wave(phase * 1f, 0.18f, h * 0.06f, 1.6f, tint.copy(alpha = 0.16f), crest = 0.10f)
        wave(-phase * 2f, 0.40f, h * 0.05f, 2.3f, tint.copy(alpha = 0.20f), crest = 0.16f)
        wave(phase * 3f, 0.62f, h * 0.04f, 3.1f, Color(0xFF1A5FB4).copy(alpha = 0.30f), crest = 0.22f)
        // sparkles that blink on the water
        for ((x0, y0, p0) in sparkles) {
            val k = ((sin(phase * 2f + p0 * 6.28f) + 1f) / 2f)
            val a = (k * k * k) * 0.55f
            if (a < 0.02f) continue
            val x = (x0 * w + (t?.value ?: 0f) * w * 0.15f * (0.5f + p0)) % w
            val y = h * (0.30f + 0.65f * y0)
            drawCircle(Color.White.copy(alpha = a), radius = 1.2f + 1.8f * k, center = Offset(x, y))
        }
    }
}

/** One wave band starting at [top] (fraction of height) and filling down to the bottom. */
private fun DrawScope.wave(phase: Float, top: Float, amp: Float, cycles: Float, color: Color, crest: Float) {
    val w = size.width; val h = size.height
    val base = h * top
    val steps = 48
    val surface = Path()
    val fill = Path().apply { moveTo(0f, h) }
    for (i in 0..steps) {
        val x = w * i / steps
        val a = x / w * cycles * 2f * PI.toFloat()
        val y = base + amp * sin(a + phase) + amp * 0.35f * sin(a * 2.3f - phase * 0.7f)
        fill.lineTo(x, y)
        if (i == 0) surface.moveTo(x, y) else surface.lineTo(x, y)
    }
    fill.lineTo(w, h); fill.close()
    drawPath(fill, Brush.verticalGradient(listOf(color, color.copy(alpha = color.alpha * 1.6f)), startY = base - amp, endY = h))
    drawPath(surface, Color.White.copy(alpha = crest), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
}
