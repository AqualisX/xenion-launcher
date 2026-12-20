package com.xenoorigin.xenion.ui.pixel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/**
 * แถบความคืบหน้าแบบเรียบ: รางกระจกโปร่ง เนื้อไล่ฟ้า → น้ำเงิน ปลายมน มีแสงขาวบาง
 * fraction = null คือไม่รู้ความคืบหน้า (แถบสั้นๆ ไหลไปเรื่อยๆ)
 */
@Composable
fun ExpBar(fraction: Float?, modifier: Modifier = Modifier) {
    val shown = remember { Animatable(fraction ?: 0f) }
    LaunchedEffect(fraction) { if (fraction != null) shown.animateTo(fraction.coerceIn(0f, 1f), androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 60f)) }
    // a soft light that keeps running along the filled part, so a slow download still looks alive
    val shine = if (com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion) null
        else androidx.compose.animation.core.rememberInfiniteTransition(label = "shine").animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = androidx.compose.animation.core.LinearEasing)), label = "s")
    val crawl = remember { Animatable(0f) }
    LaunchedEffect(fraction == null) {
        if (fraction == null) crawl.animateTo(1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)))
    }
    val accent = com.xenoorigin.xenion.ui.Xc.Accent
    Canvas(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(com.xenoorigin.xenion.ui.Xc.faint(0.08f), cornerRadius = r)
        val (x0, w) = if (fraction == null) {
            val seg = size.width * 0.3f
            ((size.width + seg) * crawl.value - seg) to seg
        } else 0f to size.width * shown.value
        val left = x0.coerceAtLeast(0f); val right = (x0 + w).coerceAtMost(size.width)
        if (right > left) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(accent, Color(0xFF1F5EFF)), left, right),
                Offset(left, 0f), Size(right - left, size.height), r,
            )
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(left, 0f), Size(right - left, size.height * 0.45f), r)
            shine?.let { sh ->
                val w2 = 60.dp.toPx(); val sx = left - w2 + (right - left + 2 * w2) * sh.value
                drawRoundRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent), sx - w2 / 2, sx + w2 / 2), Offset(left, 0f), Size(right - left, size.height), r)
            }
        }
    }
}
