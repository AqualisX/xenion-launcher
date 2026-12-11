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
import dev.chrisbanes.haze.HazeState
import com.xenoorigin.xenion.ui.pixel.Surf

/**
 * A big panel (pages, the top bar, dialogs): flat and solid, with a thin border.
 * [state] is kept so callers don't change; nothing is blurred any more, which is also lighter on the GPU.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glass(state: HazeState, radius: Dp = 12.dp, strong: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius + 4.dp)
    return this
        .clip(shape)
        .background(Surf.Panel)
        .border(1.dp, Surf.Border, shape)
}

/** A card inside a panel: one step lighter; selected = tinted with the accent and an accent border. */
fun Modifier.glassChip(radius: Dp = 10.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius + 2.dp)
    return this
        .clip(shape)
        .background(Surf.Card)
        .then(if (selected) Modifier.background(Xc.Accent.copy(alpha = 0.10f)) else Modifier)
        .border(1.dp, if (selected) Xc.Accent.copy(alpha = 0.55f) else Surf.Border, shape)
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

/** A solid panel (Home cards, sheets, dialogs). [opacity] is kept for callers; panels are solid now. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glassPanel(radius: Dp = 20.dp, opacity: Float = 0.86f): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(Surf.Panel)
        .border(1.dp, Surf.Border, shape)
}

/** A tile inside a panel; selected = lit with the accent colour. */
fun Modifier.glassTile(radius: Dp = 14.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    val accent = Xc.Accent
    return this
        .clip(shape)
        .background(Surf.Card)
        .then(if (selected) Modifier.background(accent.copy(alpha = 0.14f)) else Modifier)
        .border(1.dp, if (selected) accent.copy(alpha = 0.8f) else Surf.Border, shape)
}
