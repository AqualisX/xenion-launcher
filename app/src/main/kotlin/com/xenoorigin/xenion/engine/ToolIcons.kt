package com.xenoorigin.xenion.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.soft

/** The shapes of the icons in use, read once each. */
private object Shapes {
    private val kept = java.util.concurrent.ConcurrentHashMap<String, Pair<Path?, Path>>()
    fun of(key: String) = kept.getOrPut(key) {
        val (soft, clear) = Ph.shape(key)
        soft.takeIf { it.isNotEmpty() }?.let { PathParser().parsePathString(it).toPath() } to PathParser().parsePathString(clear).toPath()
    }
}

/** The icon of a mod or a button: a clear shape over a soft one in the same colour. */
@Composable
internal fun ToolIcon(key: String, color: Color, modifier: Modifier) = Canvas(modifier) {
    val (soft, clear) = Shapes.of(key)
    val s = size.minDimension / 256f
    translate((size.width - size.minDimension) / 2, (size.height - size.minDimension) / 2) {
        scale(s, s, androidx.compose.ui.geometry.Offset.Zero) {
            soft?.let { drawPath(it, color.copy(alpha = color.alpha * 0.26f)) }
            drawPath(clear, color)
        }
    }
}

/** An icon on its own small tile; [on] = lit in the app's colour. */
@Composable
internal fun IconTile(key: String, size: Dp = 40.dp, on: Boolean = true, tint: Color? = null) {
    val a = tint ?: Xc.aBase
    Box(
        Modifier.size(size).clip(soft(size * 0.3f)).background(
            if (on) Brush.linearGradient(listOf(lerp(a, Color.White, 0.16f), lerp(a, Color.Black, 0.14f)))
            else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.05f))),
        ),
        contentAlignment = Alignment.Center,
    ) { ToolIcon(key, if (on) Color.White else Xc.Muted, Modifier.size(size * 0.58f)) }
}
