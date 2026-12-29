package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.sin

/** The names players see for the preset banners. */
val BANNER_NAMES = mapOf(
    "tide" to "Tide", "aurora" to "Aurora", "abyss" to "Abyss", "frost" to "Frost",
    "reef" to "Reef", "storm" to "Storm", "nebula" to "Nebula", "midnight" to "Midnight", "custom" to "Your picture",
)

/**
 * A profile banner: one of the 8 Fenix presets (drawn here, no pictures), or the player's own
 * picture when [id] is "custom" and it has loaded (until then, Tide).
 */
@Composable
fun ProfileBanner(id: String, custom: ImageBitmap?, modifier: Modifier = Modifier, shape: Shape? = null) {
    val m = (if (shape != null) modifier.clip(shape) else modifier).semantics { contentDescription = "Banner: ${BANNER_NAMES[id] ?: "Tide"}" }
    if (id == "custom" && custom != null) {
        Image(custom, null, m, contentScale = ContentScale.Crop)
        return
    }
    Box(m) { Canvas(Modifier.fillMaxSize()) { drawBanner(if (id == "custom") "tide" else id) } }
}

private fun DrawScope.waves(colors: List<Color>, amp: Float, freq: Float, base: Float) {
    colors.forEachIndexed { i, c ->
        val p = Path()
        val y0 = size.height * (base + i * 0.13f)
        p.moveTo(0f, size.height)
        var x = 0f
        while (x <= size.width + 8f) {
            p.lineTo(x, y0 + sin(x / size.width * freq * 6.283f + i * 1.3f) * size.height * amp)
            x += 8f
        }
        p.lineTo(size.width, size.height); p.close()
        drawPath(p, c)
    }
}

private fun DrawScope.stars(n: Int, seed: Int, color: Color) {
    var s = seed
    repeat(n) {
        s = s * 1103515245 + 12345
        val x = ((s ushr 8) and 0xFFFF) / 65535f * size.width
        s = s * 1103515245 + 12345
        val y = ((s ushr 8) and 0xFFFF) / 65535f * size.height
        drawCircle(color.copy(alpha = 0.35f + (it % 5) * 0.12f), radius = 1f + (it % 3), center = Offset(x, y))
    }
}

private fun DrawScope.glow(c: Color, x: Float, y: Float, r: Float) {
    val o = Offset(size.width * x, size.height * y)
    drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), o, size.maxDimension * r), size.maxDimension * r, o)
}

internal fun DrawScope.drawBanner(id: String) {
    val w = size.width; val h = size.height
    when (id) {
        "aurora" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF04101C), Color(0xFF0A1F2E))))
            stars(40, 3, Color.White)
            listOf(Color(0xFF2EE6A8), Color(0xFF3AB8FF), Color(0xFF8A7BFF)).forEachIndexed { i, c ->
                val p = Path()
                var x = 0f
                p.moveTo(0f, h * (0.35f + i * 0.08f))
                while (x <= w + 8f) { p.lineTo(x, h * (0.35f + i * 0.08f) + sin(x / w * 7f + i) * h * 0.12f); x += 8f }
                drawPath(p, Brush.horizontalGradient(listOf(Color.Transparent, c.copy(alpha = 0.75f), Color.Transparent)), style = Stroke(h * 0.09f))
            }
        }
        "abyss" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF071A33), Color(0xFF020611))))
            glow(Color(0xFF1C6DD0).copy(alpha = 0.45f), 0.5f, -0.2f, 0.55f)
            stars(26, 9, Color(0xFF7FD4FF))
            waves(listOf(Color(0x33103A66), Color(0x55081F3D)), 0.05f, 1.2f, 0.62f)
        }
        "frost" -> {
            drawRect(Brush.linearGradient(listOf(Color(0xFFDDF3FF), Color(0xFF8FC8F0), Color(0xFF3D7FB8)), Offset.Zero, Offset(w, h)))
            for (i in 0 until 9) {
                val cx = w * (0.08f + i * 0.11f); val cy = h * (0.25f + (i % 3) * 0.25f); val r = h * (0.10f + (i % 4) * 0.03f)
                for (k in 0 until 3) {
                    val a = k * 1.047f
                    drawLine(Color.White.copy(alpha = 0.55f), Offset(cx - r * kotlin.math.cos(a), cy - r * kotlin.math.sin(a)), Offset(cx + r * kotlin.math.cos(a), cy + r * kotlin.math.sin(a)), 2f)
                }
            }
        }
        "reef" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0B6E79), Color(0xFF07343F))))
            glow(Color(0xFFFF5FA2).copy(alpha = 0.35f), 0.2f, 1.0f, 0.35f)
            glow(Color(0xFF5BF0D0).copy(alpha = 0.3f), 0.8f, 0.9f, 0.35f)
            for (i in 0 until 14) drawCircle(Color.White.copy(alpha = 0.25f), h * 0.02f + (i % 3) * 2f, Offset(w * (0.05f + i * 0.07f), h * (0.15f + (i * 37 % 60) / 100f)), style = Stroke(1.5f))
        }
        "storm" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2F45), Color(0xFF12141F))))
            glow(Color(0xFF6E7BFF).copy(alpha = 0.3f), 0.7f, 0.2f, 0.4f)
            val bolt = Path().apply {
                moveTo(w * 0.62f, 0f); lineTo(w * 0.56f, h * 0.42f); lineTo(w * 0.61f, h * 0.42f); lineTo(w * 0.53f, h)
            }
            drawPath(bolt, Color(0xFFDDE4FF), style = Stroke(3f))
            drawPath(bolt, Color(0xFF8C9BFF).copy(alpha = 0.4f), style = Stroke(10f))
            waves(listOf(Color(0x441C2033), Color(0x88101320)), 0.04f, 2f, 0.7f)
        }
        "nebula" -> {
            drawRect(Color(0xFF0B0716))
            glow(Color(0xFFB04DFF).copy(alpha = 0.5f), 0.3f, 0.4f, 0.45f)
            glow(Color(0xFFFF4DB8).copy(alpha = 0.35f), 0.7f, 0.6f, 0.4f)
            glow(Color(0xFF4D8BFF).copy(alpha = 0.3f), 0.55f, 0.1f, 0.3f)
            stars(60, 21, Color.White)
        }
        "midnight" -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF05070D), Color(0xFF0E1526))))
            stars(80, 42, Color.White)
            drawCircle(Color(0xFFE8EEFF), h * 0.16f, Offset(w * 0.82f, h * 0.3f))
            drawCircle(Color(0xFF05070D), h * 0.15f, Offset(w * 0.79f, h * 0.27f))
        }
        else -> { // tide: in the colours of the app
            val c = Xc.aBase
            fun dark(k: Float) = androidx.compose.ui.graphics.lerp(Color(0xFF0B0608), c, k)
            drawRect(Brush.verticalGradient(listOf(dark(0.42f), dark(0.10f))))
            glow(Xc.Accent.copy(alpha = 0.30f), 0.25f, 0.0f, 0.45f)
            waves(listOf(dark(0.62f).copy(alpha = 0.55f), dark(0.40f).copy(alpha = 0.75f), dark(0.20f)), 0.06f, 1.6f, 0.45f)
        }
    }
}
