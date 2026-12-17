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
 * The big Play button on Home: cut corners, a darker rim, a thin line inside and a bold display font
 * (Russo One). It takes the highlight colour, so it is blue in Aqualis blue, red in Crimson or Demo,
 * and glides to a new colour with the theme. Screen readers hear [label] as it is written.
 */
@Composable
fun PlayButton(
    label: String, modifier: Modifier = Modifier, enabled: Boolean = true, showIcon: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val push by animateFloatAsState(if (pressed && enabled) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 900f), label = "push")
    val base = Xc.aBase; val top = Xc.aTop; val lip = Xc.aLip
    val long = label.length > 10
    Box(
        modifier.height(64.dp)
            .graphicsLayer { val s = 1f - 0.03f * push; scaleX = s; scaleY = s; alpha = if (enabled) 1f else 0.5f }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { text = AnnotatedString(label) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cut = 12.dp.toPx()
            // rim: the darker edge all round, a little deeper at the bottom
            drawPath(chamfer(size, cut), Brush.verticalGradient(listOf(lerp(base, lip, 0.35f), lip)))
            // face: lighter at the top, pressed in a little when held
            val face = chamfer(Size(size.width, size.height - 3.dp.toPx() + push * 2.dp.toPx()), cut, 3.dp.toPx())
            drawPath(face, Brush.verticalGradient(listOf(lerp(base, top, 0.35f + 0.15f * (1f - push)), base, lerp(base, lip, 0.15f))))
            // a soft shine across the top half
            drawPath(face, Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.5f to Color.Transparent))
            // the thin line inside, following the cut corners
            drawPath(chamfer(Size(size.width, size.height - 3.dp.toPx()), cut, 8.dp.toPx()), Color.White.copy(alpha = 0.22f), style = Stroke(1.2.dp.toPx()))
        }
        Row(
            Modifier.padding(horizontal = 22.dp).padding(bottom = 3.dp).clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showIcon) Canvas(Modifier.size(if (long) 16.dp else 20.dp)) {
                val p = Path().apply {
                    moveTo(size.width * 0.12f, 0f); lineTo(size.width, size.height / 2f); lineTo(size.width * 0.12f, size.height); close()
                }
                drawPath(Path().apply { addPath(p, Offset(0f, 2f)) }, Color.Black.copy(alpha = 0.3f))
                drawPath(p, Brush.verticalGradient(listOf(Color.White, Color(0xFFDDE3EC))))
            }
            BasicText(
                label.uppercase(),
                style = TextStyle(
                    fontFamily = PlayFont, fontSize = if (long) 18.sp else 28.sp, letterSpacing = if (long) 0.5.sp else 2.sp,
                    brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFDDE3EC))),
                    shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 3f), 4f),
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
