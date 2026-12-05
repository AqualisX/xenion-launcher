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

/**
 * แผงหลัก (Andesite): สีทึบ ขอบ 1px Stone, เส้นสว่างบน 2px กับขอบล่างเข้ม 3px แบบปุ่ม (ไม่เบลอ ไม่ไล่สี)
 * ชื่อเดิม glass() คงไว้เพื่อไม่ต้องแก้ทุกที่ที่เรียก; state ไม่ได้ใช้แล้ว
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.glass(state: HazeState, radius: Dp = 12.dp, strong: Boolean = true): Modifier {
    val r = minOf(radius, 14.dp)
    val shape = RoundedCornerShape(r)
    return this
        .clip(shape)
        .background(com.xenoorigin.xenion.ui.pixel.Surf.Panel)
        .drawBehind {
            drawRect(Color.White.copy(alpha = 0.035f), Offset.Zero, androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            drawRect(Color.Black.copy(alpha = 0.25f), Offset(0f, size.height - 3.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()))
        }
        .border(1.dp, com.xenoorigin.xenion.ui.pixel.Surf.Border, shape)
}

/** การ์ดข้างในแผง (Polished Andesite) ขอบ 1px; selected = สว่างขึ้นนิดและขอบชัดขึ้น */
fun Modifier.glassChip(radius: Dp = 10.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(minOf(radius, 10.dp))
    return this
        .clip(shape)
        .background(if (selected) Color(0xFF2B3036) else com.xenoorigin.xenion.ui.pixel.Surf.Card)
        .border(1.dp, if (selected) Color(0xFF3F464F) else com.xenoorigin.xenion.ui.pixel.Surf.Border, shape)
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
