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

/**
 * Liquid Glass: เบลอของข้างหลัง (ถ้าเครื่องรองรับ) + เนื้อกระจกโปร่งแสงไล่เฉด + แสงสะท้อนมุมซ้ายบน
 * + ขอบแก้วที่สว่างบน-ซ้ายและสะท้อนอีกทีที่ล่าง-ขวา ไม่พึ่งการเบลอ จึงดูเป็นกระจกแม้เครื่องเบลอไม่ได้
 */
fun Modifier.glass(state: HazeState, radius: Dp = 24.dp, strong: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .hazeChild(
            state,
            HazeStyle(
                backgroundColor = Xc.Ground,
                tints = listOf(HazeTint(Color.White.copy(alpha = 0.05f))),
                blurRadius = Xc.blurDp.dp,
                noiseFactor = 0.03f,
            ),
        )
        .background(Xc.Ground.copy(alpha = if (strong) 0.62f else 0.45f))
        .drawBehind {
            // เนื้อแก้ว: สว่างด้านบน จางลงด้านล่าง
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f), Color.White.copy(alpha = 0.05f))))
            // แสงสะท้อนนุ่มๆ มุมซ้ายบน
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                    center = Offset(size.width * 0.12f, -size.height * 0.1f),
                    radius = maxOf(size.width, size.height) * 0.75f,
                ),
            )
        }
        .border(
            1.dp,
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.55f),
                0.35f to Color.White.copy(alpha = 0.10f),
                0.7f to Color.White.copy(alpha = 0.04f),
                1f to Color.White.copy(alpha = 0.28f),
            ),
            shape,
        )
}

/** กระจกชิ้นเล็กข้างในแผง (การ์ด/แถว): ไม่ต้องเบลอซ้ำ แค่เนื้อแก้วกับขอบ */
fun Modifier.glassChip(radius: Dp = 16.dp, selected: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (selected) 0.20f else 0.09f), Color.White.copy(alpha = if (selected) 0.10f else 0.035f))))
        .border(
            1.dp,
            Brush.linearGradient(listOf(Color.White.copy(alpha = if (selected) 0.5f else 0.24f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.14f))),
            shape,
        )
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
