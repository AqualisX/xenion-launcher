package com.xenoorigin.xenion.ui.ascii

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.content.res.ResourcesCompat
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.Xc

/** ฉากหลัง: โลก ASCII หมุนช้าๆ (ประมาณ 12 เฟรม/วินาที แบบตัวอักษรเปลี่ยนเป็นจังหวะ); reduced = นิ่ง */
@Composable
fun AsciiBackground(modifier: Modifier = Modifier, reduced: Boolean = false) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(context, R.font.jetbrains_mono_medium)
            textSize = with(density) { 11f * fontScale * this.density }
        }
    }
    var spin by remember { mutableDoubleStateOf(0.6) }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - last > 80_000_000L) { // ~12 fps
                    spin += 0.012
                    last = now
                }
            }
        }
    }
    val color = Xc.AsciiInk.toArgb()
    Canvas(modifier) {
        val charW = paint.measureText("M")
        val lineH = paint.fontSpacing
        val cols = (size.width / charW).toInt().coerceAtLeast(1)
        val rows = (size.height / lineH).toInt().coerceAtLeast(1)
        val frame = AsciiEarth.render(cols, rows, spin)
        paint.color = color
        val native = drawContext.canvas.nativeCanvas
        frame.rows.forEachIndexed { i, row -> native.drawText(row, 0f, (i + 1) * lineH - paint.descent(), paint) }
    }
}
