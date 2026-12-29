package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** An octagon: a rectangle with its corners cut at 45° by [cut] px, grown or shrunk by [inset]. */
internal fun chamfer(size: Size, cut: Float, inset: Float = 0f): Path = Path().apply {
    val l = inset; val t = inset; val r = size.width - inset; val b = size.height - inset
    val c = (cut - inset * 0.41f).coerceAtLeast(0f)
    moveTo(l + c, t); lineTo(r - c, t); lineTo(r, t + c); lineTo(r, b - c)
    lineTo(r - c, b); lineTo(l + c, b); lineTo(l, b - c); lineTo(l, t + c); close()
}

/**
 * The outline of the Play button: a slab whose top right and bottom left corners are cut on the same
 * slant as the Fenix mark, the other two rounded by [r].
 */
internal fun blade(size: Size, cut: Float, r: Float, inset: Float = 0f): Path = Path().apply {
    val l = inset; val t = inset; val rt = size.width - inset; val b = size.height - inset
    val c = cut.coerceAtMost(size.height * 0.8f); val q = r.coerceAtMost((b - t) / 2)
    moveTo(l + q, t); lineTo(rt - c, t); lineTo(rt, t + c); lineTo(rt, b - q)
    quadraticTo(rt, b, rt - q, b); lineTo(l + c, b); lineTo(l, b - c); lineTo(l, t + q)
    quadraticTo(l, t, l + q, t); close()
}

/**
 * The big Play button on Home, cut like the Fenix mark. Two folds of the highlight colour meet on a
 * slant, as in the logo; a light slides across once in a while. Follows the player's button style.
 * Screen readers hear [label] as it is written.
 */
@Composable
fun PlayButton(
    label: String, modifier: Modifier = Modifier, enabled: Boolean = true, showIcon: Boolean = true,
    height: androidx.compose.ui.unit.Dp = 56.dp,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val push by animateFloatAsState(if (pressed && enabled) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "push")
    val base = Xc.aBase; val top = Xc.aTop; val lip = Xc.aLip
    val kind = Xc.buttons
    val ink = if (kind == ButtonKind.FILLED) Xc.OnAccent else Xc.Text
    val long = label.length > 12
    val still = com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion || !enabled
    val sweep = if (still) null else androidx.compose.animation.core.rememberInfiniteTransition(label = "sweep").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(5200, easing = androidx.compose.animation.core.LinearEasing)), label = "s",
    )
    Box(
        modifier.height(height)
            .graphicsLayer { val s = 1f - 0.035f * push; scaleX = s; scaleY = s; alpha = if (enabled) 1f else 0.5f }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { text = AnnotatedString(label) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cut = 14.dp.toPx(); val r = 6.dp.toPx() * Xc.corners.times
            val shape = blade(size, cut, r)
            when (kind) {
                ButtonKind.FILLED -> drawPath(shape, lerp(base, top, 0.12f - 0.12f * push))
                ButtonKind.GLASS -> drawPath(shape, base.copy(alpha = 0.38f + 0.12f * push))
                ButtonKind.OUTLINE -> drawPath(shape, base.copy(alpha = 0.08f + 0.18f * push))
            }
            drawContext.canvas.save()
            drawContext.canvas.clipPath(shape)
            if (kind == ButtonKind.FILLED) {
                // the darker fold, as in the mark
                drawPath(Path().apply { moveTo(size.width * 0.62f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(size.width * 0.62f - size.height * 0.9f, size.height); close() }, lip.copy(alpha = 0.26f))
            }
            sweep?.value?.let { p ->
                // the light crosses in the first fifth of the loop, then rests
                val k = p * 5f
                if (k < 1f) {
                    val x = -size.height + (size.width + 2 * size.height) * k; val w = size.height * 0.5f
                    drawPath(Path().apply { moveTo(x, 0f); lineTo(x + w, 0f); lineTo(x + w - size.height, size.height); lineTo(x - size.height, size.height); close() }, Color.White.copy(alpha = 0.16f))
                }
            }
            drawContext.canvas.restore()
            val w = 1.dp.toPx()
            drawPath(
                blade(size, cut, r, w / 2),
                if (kind == ButtonKind.OUTLINE) Brush.linearGradient(listOf(top, base))
                else Brush.verticalGradient(0f to Color.White.copy(alpha = 0.42f), 0.6f to Color.White.copy(alpha = 0.06f)),
                style = Stroke(w),
            )
        }
        Row(
            Modifier.padding(horizontal = 20.dp).clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showIcon) Canvas(Modifier.size(if (long) 14.dp else 16.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.12f, 0f); lineTo(size.width, size.height / 2f); lineTo(size.width * 0.12f, size.height); close()
                }
                drawPath(p, ink)
            }
            BasicText(
                label,
                style = TextStyle(
                    fontFamily = HeadFont, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = if (long) 16.sp else 20.sp, letterSpacing = 0.2.sp, color = ink,
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { }, // the button itself reads the label
            )
        }
    }
}
