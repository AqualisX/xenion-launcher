package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import com.xenoorigin.xenion.ui.pixel.Surf

/**
 * A panel: flat near-black, a thin light line. [state] stays for callers; nothing is blurred any
 * more (it cost GPU time and only made the colours muddy).
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glass(state: HazeState, radius: Dp = 12.dp, strong: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius + 4.dp)
    return this
        .clip(shape)
        .background(Surf.Panel.copy(alpha = if (strong) 0.96f else 0.9f))
        .border(1.dp, Surf.Border, shape)
}

/** A card inside a panel; selected = a little lighter with an accent line. */
fun Modifier.glassChip(radius: Dp = 10.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(if (selected) Color.White.copy(alpha = 0.08f) else Surf.Card)
        .border(1.dp, if (selected) Xc.Accent.copy(alpha = 0.5f) else Surf.Border, shape)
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

/** A flat panel that also works over the running game: near-black, see-through a little, a thin line. */
fun Modifier.glassPanel(radius: Dp = 16.dp, opacity: Float = 0.92f): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(Color(0xFF111113).copy(alpha = opacity.coerceAtLeast(0.85f)))
        .border(1.dp, Color.White.copy(alpha = 0.09f), shape)
}

/** A tile inside a panel; selected = lighter with an accent line. */
fun Modifier.glassTile(radius: Dp = 12.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.04f))
        .border(1.dp, if (selected) Xc.Accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.07f), shape)
}
