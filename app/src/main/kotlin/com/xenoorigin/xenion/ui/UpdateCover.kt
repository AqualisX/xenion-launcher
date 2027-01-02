package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.pixel.PixelFx

/** "3.0.0: A new Fenix" or "3.0.0" -> "3.0": what is written on the picture. Nothing that looks like a version: null. */
internal fun coverVersion(text: String): String? =
    Regex("""\b(\d+)\.(\d+)(?:\.(\d+))?\b""").find(text)?.destructured?.let { (a, b, c) -> if (c.isEmpty() || c == "0") "$a.$b" else "$a.$b.$c" }

/**
 * The picture of an update (art/update_cover_sky.py): the sky, the version, and in front of it the app and the players.
 * It opens like a stage: the version comes up from behind the app.
 */
@Composable
internal fun UpdateCover(version: String?, modifier: Modifier = Modifier) {
    val up = remember(version) { Animatable(if (PixelFx.reducedMotion) 1f else 0f) }
    LaunchedEffect(version) { up.animateTo(1f, spring(0.7f, 70f)) }
    val measurer = rememberTextMeasurer(1)
    Box(modifier.clip(soft(14.dp)).semantics { contentDescription = if (version != null) "Fenix Client $version" else "Fenix Client" }, contentAlignment = Alignment.Center) {
        ArtImage(R.drawable.update_back, Modifier.matchParentSize().graphicsLayer { val s = 1.08f - 0.08f * up.value; scaleX = s; scaleY = s })
        if (version != null) Spacer(Modifier.matchParentSize().graphicsLayer { translationY = (1f - up.value) * size.height * 0.34f; alpha = (up.value * 2.5f).coerceIn(0f, 1f) }.drawWithCache {
            val s = maxOf(size.width / WIDE, size.height / TALL) // the pictures are cropped the same way
            fun ink(px: Float) = measurer.measure(version, TextStyle(fontFamily = HeadFont, fontWeight = FontWeight.Bold, fontSize = px.toSp(), color = Color.White), softWrap = false, maxLines = 1)
            val first = ink(252f * s)
            val t = if (first.size.width > ROOM * s) ink(252f * s * ROOM * s / first.size.width) else first
            val at = Offset((size.width - t.size.width) / 2f, size.height / 2f + (200f - TALL / 2) * s - t.size.height / 2f)
            val brush = Brush.verticalGradient(0.2f to Color(0xFF4AA8FF), 0.8f to Color(0xFF1D4FE0), startY = 0f, endY = t.size.height.toFloat())
            val shade = Shadow(Color(0xB30B2A73), Offset(0f, 10f * s), 30f * s)
            val rim = Stroke(13f * s, join = StrokeJoin.Round)
            onDrawBehind { drawText(t, Color.White, at, shadow = shade, drawStyle = rim); drawText(t, brush, at, shadow = Shadow.None, drawStyle = Fill) }
        })
        ArtImage(R.drawable.update_front, Modifier.matchParentSize().graphicsLayer { val s = 0.94f + 0.06f * up.value; scaleX = s; scaleY = s })
    }
}

private const val WIDE = 1280f
private const val TALL = 720f
/** How wide the version may get between the two players. */
private const val ROOM = 610f
