package com.xenoorigin.xenion.ui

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
 * The big Play button on Home: one clean rounded slab of the highlight colour, a little lighter at
 * the top, with a thin bright line along the top edge (like the glass). It glides to a new colour
 * with the theme. Screen readers hear [label] as it is written.
 */
@Composable
fun PlayButton(
    label: String, modifier: Modifier = Modifier, enabled: Boolean = true, showIcon: Boolean = true,
    height: androidx.compose.ui.unit.Dp = 56.dp,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val push by animateFloatAsState(if (pressed && enabled) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 900f), label = "push")
    val base = Xc.aBase; val top = Xc.aTop
    val long = label.length > 12
    Box(
        modifier.height(height)
            .graphicsLayer { val s = 1f - 0.03f * push; scaleX = s; scaleY = s; alpha = if (enabled) 1f else 0.5f }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { text = AnnotatedString(label) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())
            drawRoundRect(Brush.verticalGradient(listOf(lerp(base, top, 0.45f - 0.25f * push), base)), cornerRadius = r)
            drawRoundRect(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.45f), 0.5f to Color.White.copy(alpha = 0.08f)),
                cornerRadius = r, style = Stroke(1.dp.toPx()),
            )
        }
        Row(
            Modifier.padding(horizontal = 20.dp).clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showIcon) Canvas(Modifier.size(if (long) 14.dp else 17.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.12f, 0f); lineTo(size.width, size.height / 2f); lineTo(size.width * 0.12f, size.height); close()
                }
                drawPath(p, Color.White)
            }
            BasicText(
                label,
                style = TextStyle(
                    fontFamily = BodyFont, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    fontSize = if (long) 16.sp else 20.sp, letterSpacing = 0.sp, color = Color.White,
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { }, // the button itself reads the label
            )
        }
    }
}
