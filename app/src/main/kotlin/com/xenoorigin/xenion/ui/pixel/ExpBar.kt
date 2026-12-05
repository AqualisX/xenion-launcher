package com.xenoorigin.xenion.ui.pixel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.floor

/** transition: steps(8) */
private val Steps8 = Easing { floor(it * 8f) / 8f }

/**
 * แถบ EXP แบบช่อง (§5.4): ราง #0E1012 ขอบ 2px #2E343B มุม 5, เนื้อ #5CD649 มีเส้นสว่างบน/เงาล่าง,
 * เส้นแบ่งทุก 22px; fraction = null คือไม่รู้ความคืบหน้า (ก้อนวิ่งเป็นช่องๆ)
 */
@Composable
fun ExpBar(fraction: Float?, modifier: Modifier = Modifier) {
    val shown = remember { Animatable(fraction ?: 0f) }
    LaunchedEffect(fraction) { if (fraction != null) shown.animateTo(fraction.coerceIn(0f, 1f), tween(140, easing = Steps8)) }
    val crawl = remember { Animatable(0f) }
    LaunchedEffect(fraction == null) {
        if (fraction == null) crawl.animateTo(1f, infiniteRepeatable(tween(1400, easing = Steps8)))
    }
    Canvas(modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(5.dp))) {
        val bw = 2.dp.toPx()
        drawRect(Surf.Outline)
        val inner = size.width - 2 * bw
        val (x0, w) = if (fraction == null) {
            val seg = inner * 0.3f
            (bw + (inner + seg) * crawl.value - seg) to seg
        } else bw to inner * shown.value
        val left = x0.coerceAtLeast(bw); val right = (x0 + w).coerceAtMost(bw + inner)
        if (right > left) {
            val h = size.height - 2 * bw
            drawRect(Color(0xFF5CD649), Offset(left, bw), Size(right - left, h))
            drawRect(Color(0xFF9BF589), Offset(left, bw), Size(right - left, 3.dp.toPx()))
            drawRect(Color(0xFF25641F), Offset(left, bw + h - 3.dp.toPx()), Size(right - left, 3.dp.toPx()))
        }
        // เส้นแบ่งช่องทุก 22px
        val step = 22.dp.toPx(); var x = 20.dp.toPx()
        while (x < size.width) { drawRect(Color(0xB30E1012), Offset(x, 0f), Size(2.dp.toPx(), size.height)); x += step }
        drawRoundRect(Surf.Border, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(5.dp.toPx() - bw / 2), style = Stroke(bw))
    }
}
