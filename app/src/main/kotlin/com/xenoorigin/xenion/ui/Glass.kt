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

/** กระจก: เบลอสิ่งที่อยู่ข้างหลังจริง (Android 12+) + แต้มสีขาวจาง + ขอบสะท้อนแสงไล่จากบนลงล่าง */
fun Modifier.glass(state: HazeState, radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .hazeChild(
            state,
            HazeStyle(
                backgroundColor = Xc.Ground,
                tints = listOf(HazeTint(Color.White.copy(alpha = 0.07f))),
                blurRadius = Xc.blurDp.dp,
                noiseFactor = 0.04f,
            ),
        )
        // ชั้นทึบรองใต้กระจก: บางเครื่องเบลอไม่ทำงาน ตัวอักษรจะได้ไม่ทับกับโลก ASCII ด้านหลัง
        .background(Xc.Ground.copy(alpha = 0.78f))
        .border(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.05f))),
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
