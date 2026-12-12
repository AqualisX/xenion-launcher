package com.xenoorigin.xenion.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Moving liquid glass and the app's motion helpers.
 *
 * The glass is more than a blur: a soft band of light sweeps slowly across every panel, faint
 * ripples drift over it like light under water, and a bright lip runs along the top edge. On
 * Android 13+ this is a small GPU shader; older phones get the sweeping band and the lip.
 * One shared clock drives every panel, so they move together, and it stops with Reduce motion.
 */

/** Seconds since the app opened; read only while drawing, so a tick redraws the glass and nothing else. */
val LocalGlassTime = staticCompositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

@Composable
fun rememberGlassClock(still: Boolean): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withFrameNanos { it } - (t.floatValue * 1e9f).toLong()
        while (true) withFrameNanos { n -> t.floatValue = (n - start) / 1e9f }
    }
    return t
}

private const val GLASS_LIGHT = """
uniform float2 size;
uniform float t;
layout(color) uniform half4 tint;

half4 main(float2 p) {
    float2 uv = p / size;
    // a soft band of light, slanted, sweeping across once every ~22 s
    float s = fract(t * 0.045);
    float diag = uv.x * 0.72 + uv.y * 0.28;
    float d = diag - (s * 1.8 - 0.4);
    float band = exp(-d * d * 26.0) * 0.085;
    // slow ripples, like light on the bottom of a pool
    float w = sin(uv.x * 6.0 + t * 0.45 + sin(uv.y * 4.0 + t * 0.30) * 1.6)
            * sin(uv.y * 5.0 - t * 0.38 + sin(uv.x * 3.0 - t * 0.22) * 1.2);
    float ripple = smoothstep(0.62, 1.0, w) * 0.045;
    // a bright lip along the top edge
    float lip = pow(1.0 - uv.y, 12.0) * 0.07;
    float a = band + ripple + lip;
    return half4(tint.rgb * a, a);
}
"""

/** The moving light drawn on a glass surface (draw it after the fill, before the content). */
fun Modifier.glassLight(tint: Color = Color.White, strength: Float = 1f): Modifier = composed {
    val time = LocalGlassTime.current
    val shader = remember {
        if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(GLASS_LIGHT) }.getOrNull() else null
    }
    drawBehind {
        val t = time.value
        if (shader != null) {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("t", t)
            shader.setColorUniform("tint", tint.toArgb())
            drawRect(ShaderBrush(shader), alpha = strength)
        } else {
            // older phones: the sweeping band and the top lip, drawn with gradients
            val s = (t * 0.045f) % 1f
            val cx = (s * 1.8f - 0.4f) * size.width * 1.2f
            val half = size.width * 0.18f
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, tint.copy(alpha = 0.08f * strength), Color.Transparent),
                    start = Offset(cx - half, 0f), end = Offset(cx + half, size.height * 0.4f),
                ),
            )
            drawRect(Brush.verticalGradient(0f to tint.copy(alpha = 0.07f * strength), 0.18f to Color.Transparent))
        }
    }
}

/**
 * The picture behind the glass: the player card picture (a game scene), blurred, darkened, and
 * drifting very slowly so the glass always has something to bend light over. Still with Reduce motion.
 */
@Composable
fun MovingBackdrop(rev: Int, still: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val art by produceState<ImageBitmap?>(null, rev) {
        value = withContext(Dispatchers.IO) { runCatching { BannerArt.load(ctx)?.first?.asImageBitmap() }.getOrNull() }
    }
    val drift = if (still) null else rememberInfiniteTransition(label = "drift").animateFloat(
        0f, 1f, infiniteRepeatable(tween(48_000, easing = LinearEasing), RepeatMode.Reverse), label = "d",
    )
    Box(modifier) {
        art?.let { a ->
            Image(
                a, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer {
                        val k = drift?.value ?: 0.5f
                        val sc = 1.12f + 0.06f * k
                        scaleX = sc; scaleY = sc
                        translationX = (k - 0.5f) * 0.05f * size.width
                        translationY = (0.5f - k) * 0.03f * size.height
                    }
                    .blur(28.dp),
            )
        }
        // dark enough that text on the glass stays easy to read
        Box(Modifier.fillMaxSize().background(com.xenoorigin.xenion.ui.pixel.Surf.App.copy(alpha = 0.74f)))
    }
}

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
