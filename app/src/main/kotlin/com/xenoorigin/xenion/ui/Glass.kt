package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import dev.chrisbanes.haze.HazeState
import com.xenoorigin.xenion.ui.pixel.Surf

/** A hard cartoon shadow: the shape again in ink, pushed [dx],[dy] down-right, no blur. */
fun Modifier.hardShadow(shape: Shape, dx: Dp, dy: Dp, color: Color = Xc.Stroke): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    translate(dx.toPx(), dy.toPx()) { drawOutline(outline, color) }
}

/** The cartoon look: hard shadow, solid fill, thick ink outline. */
fun Modifier.cartoon(shape: Shape, fill: Color, outline: Dp = 2.5.dp, shadow: Dp = 4.dp): Modifier = this
    .then(if (shadow > 0.dp) Modifier.hardShadow(shape, shadow, shadow) else Modifier)
    .clip(shape)
    .background(fill)
    .border(outline, Xc.Stroke, shape)

/** A big panel (top bar, dialogs, notices). [state] is kept so callers don't change. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glass(state: HazeState, radius: Dp = 12.dp, strong: Boolean = true): Modifier =
    cartoon(RoundedCornerShape(radius + 4.dp), Surf.Panel)

/** A card: one step lighter; selected = accent tint and accent outline. */
fun Modifier.glassChip(radius: Dp = 10.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius + 2.dp)
    return this
        .hardShadow(shape, 3.dp, 3.dp)
        .clip(shape)
        .background(Surf.Card)
        .then(if (selected) Modifier.background(Xc.Accent.copy(alpha = 0.14f)) else Modifier)
        .border(2.dp, if (selected) Xc.Accent else Xc.Stroke, shape)
}

/** ปุ่มกดแล้วยุบนิดๆ แบบสปริง (ลื่นและนุ่ม) */
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) 0.95f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = role, onClick = onClick)
}

/** A Home card / sheet: cartoon panel. [opacity] is kept for callers. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glassPanel(radius: Dp = 20.dp, opacity: Float = 0.86f): Modifier =
    cartoon(RoundedCornerShape(radius), Surf.Panel)

/** A tile; selected = accent fill tint and accent outline. */
fun Modifier.glassTile(radius: Dp = 14.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .hardShadow(shape, 3.dp, 3.dp)
        .clip(shape)
        .background(Surf.Card)
        .then(if (selected) Modifier.background(Xc.Accent.copy(alpha = 0.18f)) else Modifier)
        .border(2.dp, if (selected) Xc.Accent else Xc.Stroke, shape)
}
