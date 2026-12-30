package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.launch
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
import com.xenoorigin.xenion.ui.pixel.Surf

/**
 * A page panel: liquid glass (see [GlassBackdrop]). What is behind is blurred and bent at the rim, and
 * tinted by the theme; how much of each is the player's choice in Settings > Appearance.
 */
fun Modifier.glass(state: GlassBackdrop, radius: Dp = 12.dp, strong: Boolean = true): Modifier {
    val r = (radius + 8.dp) * Xc.corners.times
    return this
        .clip(RoundedCornerShape(r))
        .liquidGlass(state, r, weight = if (radius < 11.dp) 0.7f else 1f, tintTimes = if (strong) 1.1f else 0.9f)
}

private val Edge get() = Line0

/** การ์ดข้างในกระจก: ขาวโปร่งบางๆ; selected = สว่างขึ้นและขอบเป็นสีเน้น */
fun Modifier.glassChip(radius: Dp = 10.dp, selected: Boolean = false): Modifier {
    val shape = soft(radius + 4.dp)
    return this
        .clip(shape)
        .background(if (selected) Xc.Card else Surf.Card)
        .border(1.dp, if (selected) Xc.Accent.copy(alpha = 0.45f) else Surf.Border, shape)
}

/** ปุ่มกดแล้วยุบนิดๆ แบบสปริง (ลื่นและนุ่ม) */
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier =
    // no interaction source of its own: Compose then makes one, and the dip below, only when a finger comes down
    clickable(interactionSource = null, indication = Dip, enabled = enabled, role = role, onClick = onClick)

/** The dip of a pressed button: a little smaller while the finger is down, springing back after. Costs nothing until it is touched. */
private object Dip : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = DipNode(interactionSource)
    override fun hashCode() = 1
    override fun equals(other: Any?) = other === this
}

private class DipNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val dip = Animatable(1f)
    override fun onAttach() {
        coroutineScope.launch {
            var down = 0
            source.interactions.collect { i ->
                when (i) { is PressInteraction.Press -> down++; is PressInteraction.Release, is PressInteraction.Cancel -> down--; else -> return@collect }
                val to = if (down > 0) 0.95f else 1f
                launch { dip.animateTo(to, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
            }
        }
    }
    override fun ContentDrawScope.draw() {
        val s = dip.value
        if (s == 1f) drawContent() else scale(s) { this@draw.drawContent() }
    }
}

/**
 * Glass without blur, so it also works over the running game: a dark tint you can see through a
 * little, with a thin quiet edge.
 */
fun Modifier.glassPanel(radius: Dp = 20.dp, opacity: Float = 0.86f): Modifier {
    val shape = soft(radius)
    val accent = Xc.Accent
    return this
        .clip(shape)
        .background(Panel0.copy(alpha = opacity))
        .border(1.dp, Edge, shape)
}

/** A glass tile inside a panel; selected = lit with the accent colour. */
fun Modifier.glassTile(radius: Dp = 14.dp, selected: Boolean = false): Modifier {
    val shape = soft(radius)
    val accent = Xc.Accent
    return this
        .clip(shape)
        .background(if (selected) accent.copy(alpha = 0.16f) else Xc.Fill)
        .border(1.dp, if (selected) accent.copy(alpha = 0.7f) else Edge, shape)
}
