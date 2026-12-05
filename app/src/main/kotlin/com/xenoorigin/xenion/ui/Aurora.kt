package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

/** สีหลักของ Xenion: น้ำเงิน → ม่วง → ฟ้าอมเขียว */
object Aurora {
    val Blue = Color(0xFF3D7BFF)
    val Violet = Color(0xFF8B5CF6)
    val Cyan = Color(0xFF22D3EE)
    val Pink = Color(0xFFE879F9)
    val brand get() = Brush.linearGradient(listOf(Blue, Violet))
}

/**
 * พื้นหลังแสงออโรร่า: ก้อนแสงสีใหญ่ๆ ลอยช้าๆ บนพื้นมืด ให้กระจกมีสีสันให้สะท้อน
 * still = true (ลดการเคลื่อนไหว) จะหยุดนิ่ง
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, still: Boolean = false, intensity: Float = 1f) {
    val t by if (still) androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0.3f) }
    else rememberInfiniteTransition(label = "aurora").animateFloat(
        0f, 1f, infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    Canvas(modifier) {
        drawRect(Xc.Ground)
        val w = size.width; val h = size.height
        val a = (t * 2 * Math.PI).toFloat()
        fun blob(color: Color, cx: Float, cy: Float, r: Float, alpha: Float) =
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = alpha * intensity), Color.Transparent), Offset(cx, cy), r), r, Offset(cx, cy))
        blob(Aurora.Blue, w * (0.22f + 0.08f * sin(a)), h * (0.30f + 0.12f * cos(a * 1.3f)), w * 0.55f, 0.42f)
        blob(Aurora.Violet, w * (0.78f + 0.07f * cos(a * 0.8f)), h * (0.75f + 0.10f * sin(a * 1.1f)), w * 0.50f, 0.40f)
        blob(Aurora.Cyan, w * (0.62f + 0.10f * sin(a * 0.6f + 1f)), h * (0.12f + 0.08f * cos(a)), w * 0.38f, 0.22f)
        blob(Aurora.Pink, w * (0.08f + 0.05f * cos(a * 0.7f)), h * (0.95f + 0.05f * sin(a)), w * 0.30f, 0.16f)
        // ขอบมืดรอบจอ ดึงสายตาเข้ากลาง
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), Offset(w / 2, h / 2), maxOf(w, h) * 0.75f))
    }
}
