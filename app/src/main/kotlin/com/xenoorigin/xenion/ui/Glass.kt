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
 * กระจก Liquid Glass: เบลอสิ่งที่อยู่ข้างหลัง (Android 12+) ทับด้วยสีน้ำเงินจางๆ,
 * ไล่แสงขาวบางๆ จากบนลงล่าง และขอบสว่างด้านบนที่ค่อยๆ จางลง
 */
fun Modifier.glass(state: HazeState, radius: Dp = 12.dp, strong: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius + 8.dp)
    return this
        .clip(shape)
        .hazeChild(
            state, shape,
            HazeStyle(
                backgroundColor = Surf.App,
                tint = HazeTint(Surf.Panel.copy(alpha = if (strong) 0.55f else 0.38f)),
                blurRadius = Xc.blurDp.dp,
                noiseFactor = 0f,
            ),
        )
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.075f), Color.White.copy(alpha = 0.02f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f))), shape)
}

/** การ์ดข้างในกระจก: ขาวโปร่งบางๆ; selected = สว่างขึ้นและขอบเป็นสีเน้น */
fun Modifier.glassChip(radius: Dp = 10.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius + 4.dp)
    return this
        .clip(shape)
        .background(if (selected) Xc.Card else Surf.Card)
        .border(1.dp, if (selected) Xc.Accent.copy(alpha = 0.45f) else Surf.Border, shape)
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

/**
 * Clean blue Liquid Glass without blur, so it also works over the running game:
 * a deep blue tint you can see through a little, a soft light along the top, a faint blue glow
 * in the corner and a bright rim that fades downward.
 */
fun Modifier.glassPanel(radius: Dp = 20.dp, opacity: Float = 0.86f): Modifier {
    val shape = RoundedCornerShape(radius)
    val accent = Xc.Accent
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFF10264A).copy(alpha = opacity), Color(0xFF081630).copy(alpha = opacity))))
        .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.14f), Color.Transparent), center = Offset(0f, 0f), radius = 900f))
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.09f), 0.35f to Color.Transparent))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), accent.copy(alpha = 0.10f), Color.White.copy(alpha = 0.05f))), shape)
}

/** A glass tile inside a panel; selected = lit with the accent colour. */
fun Modifier.glassTile(radius: Dp = 14.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    val accent = Xc.Accent
    return this
        .clip(shape)
        .background(
            if (selected) Brush.verticalGradient(listOf(accent.copy(alpha = 0.26f), accent.copy(alpha = 0.12f)))
            else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.04f))),
        )
        .border(1.dp, Brush.verticalGradient(
            if (selected) listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.35f))
            else listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.06f)),
        ), shape)
}
