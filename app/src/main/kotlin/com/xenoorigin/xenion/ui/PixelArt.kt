package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** เงาตัวละครนุ่มๆ (มุมมน ไล่สีฟ้าจางๆ) แสดงระหว่างโหลดสกิน */
@Composable
fun PlayerSilhouette(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = minOf(size.width / 16f, size.height / 26f)
        val ox = (size.width - 16 * s) / 2f
        val oy = size.height - 26 * s
        val fill = Brush.verticalGradient(
            listOf(Xc.Accent.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f)),
            startY = oy, endY = oy + 26 * s,
        )
        fun r(x: Float, y: Float, w: Float, h: Float, round: Float = 1.2f) =
            drawRoundRect(fill, Offset(ox + x * s, oy + y * s), Size(w * s, h * s), CornerRadius(round * s))
        r(4f, 0f, 8f, 8f, 2.2f)
        r(4f, 8.4f, 8f, 8.6f)
        r(0.2f, 8.4f, 3.6f, 8.6f); r(12.2f, 8.4f, 3.6f, 8.6f)
        r(4f, 17.4f, 3.8f, 8.6f); r(8.2f, 17.4f, 3.8f, 8.6f)
    }
}
