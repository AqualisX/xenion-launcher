package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** ฉากพิกเซลตอนพระอาทิตย์ขึ้น วาดเองเป็นบล็อก 49×36 ช่อง (ไม่ใช้ภาพจากเกม) */
private const val COLS = 49
private const val ROWS = 36
private val HILLS = intArrayOf(9,9,10,10,10,11,11,11,10,10,9,9,9,8,8,8,8,9,9,10,10,11,12,12,12,11,11,10,10,9,9,9,10,10,11,11,12,13,13,13,12,12,11,11,10,10,10,11,11)
private val SPECKS = listOf(3 to 30, 9 to 32, 15 to 31, 22 to 29, 27 to 33, 33 to 30, 38 to 28, 44 to 32, 47 to 30, 12 to 34, 30 to 34, 41 to 34)

private class Blocks(val scale: Float, val ox: Float, val oy: Float)

private fun DrawScope.block(b: Blocks, x: Float, y: Float, w: Float, h: Float, c: Color) {
    // +0.6px กันเส้นรอยต่อระหว่างบล็อก
    drawRect(c, Offset(b.ox + x * b.scale, b.oy + y * b.scale), Size(w * b.scale + 0.6f, h * b.scale + 0.6f))
}

@Composable
fun PixelScene(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = maxOf(size.width / COLS, size.height / ROWS) // เต็มกรอบ ชิดล่าง (เหมือน cover)
        val b = Blocks(s, (size.width - COLS * s) / 2f, size.height - ROWS * s)
        val w = COLS.toFloat()
        block(b, 0f, -20f, w, 56f, Color(0xFFF7C59F))
        block(b, 0f, -20f, w, 26f, Color(0xFF7EA7E8))
        block(b, 0f, 6f, w, 4f, Color(0xFFA9BFEA))
        block(b, 0f, 10f, w, 4f, Color(0xFFE9C2C9))
        block(b, 0f, 14f, w, 5f, Color(0xFFF9D3A8))
        block(b, 8f, 14f, 5f, 5f, Color(0xFFFFF1B8)); block(b, 7f, 15f, 7f, 3f, Color(0xFFFFF1B8))
        val cloud = Color(0xFFF4F6FB)
        block(b, 20f, 5f, 7f, 2f, cloud); block(b, 22f, 4f, 3f, 1f, cloud)
        block(b, 31f, 8f, 5f, 1f, cloud); block(b, 30f, 9f, 8f, 1f, cloud)
        HILLS.forEachIndexed { x, h ->
            val top = (ROWS - h).toFloat()
            block(b, x.toFloat(), top, 1f, 1f, Color(0xFF5FA83A))
            block(b, x.toFloat(), top + 1, 1f, 1f, Color(0xFF4C8C2E))
            block(b, x.toFloat(), top + 2, 1f, (h - 2).toFloat() + 1f, Color(0xFF7A5433))
        }
        SPECKS.forEach { (x, y) -> block(b, x.toFloat(), y.toFloat(), 1f, 1f, Color(0xFF5E3F25)) }
        block(b, 40f, 16f, 1f, 7f, Color(0xFF6B4A2B))
        block(b, 36f, 14f, 9f, 2f, Color(0xFF356B24))
        block(b, 37f, 12f, 7f, 3f, Color(0xFF3E7D2A))
        block(b, 38f, 10f, 5f, 2f, Color(0xFF4C8C2E))
    }
}

/** ตัวละครเงา (แทนสกิน จนกว่าจะล็อกอิน) สัดส่วน 16×26 */
@Composable
fun PlayerSilhouette(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = minOf(size.width / 16f, size.height / 26f)
        val ox = (size.width - 16 * s) / 2f
        val oy = size.height - 26 * s
        fun r(x: Float, y: Float, w: Float, h: Float, c: Color) =
            drawRect(c, Offset(ox + x * s, oy + y * s), Size(w * s, h * s))
        r(4f, 0f, 8f, 8f, Xc.Shade)
        r(4f, 8f, 8f, 9f, Color(0xFF3A3A44))
        r(0f, 8f, 4f, 9f, Xc.Shade); r(12f, 8f, 4f, 9f, Xc.Shade)
        r(4f, 17f, 4f, 9f, Color(0xFF24242B)); r(8f, 17f, 4f, 9f, Color(0xFF24242B))
    }
}
