package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.PixelSfx
import com.xenoorigin.xenion.ui.pixel.Silkscreen
import com.xenoorigin.xenion.ui.pixel.Surf
import kotlin.math.abs
import kotlin.math.floor

/** พิกเซลหนึ่งช่องของโลโก้ (จาก MarkPixels ซึ่งสร้างจากสคริปต์เดียวกับไอคอนแอป) */
private class MarkCell(val x: Int, val y: Int, val color: Color, val spark: Boolean)

private val MARK_W = MarkPixels.ROWS.maxOf { it.length }
private val MARK_H = MarkPixels.ROWS.size

/** เรียงจากกลางตัว X ออกไปขอบ แล้วประกายมาทีหลังสุด (ใช้ตอนประกอบโลโก้ในฉากเปิด) */
private val MARK_CELLS: List<MarkCell> = run {
    val all = MarkPixels.ROWS.flatMapIndexed { y, row ->
        row.mapIndexedNotNull { x, ch ->
            if (ch == '.') null else MarkCell(x, y, Color(MarkPixels.PALETTE[ch - 'a']), ch >= MarkPixels.SPARK_FROM)
        }
    }
    val body = all.filter { !it.spark }
    val cx = body.map { it.x }.average(); val cy = body.map { it.y }.average()
    body.sortedBy { abs(it.x - cx) + abs(it.y - cy) } + all.filter { it.spark }.sortedBy { it.y }
}

/** โลโก้ Xenion: ก้อน X พิกเซล 3D สีเขียว emerald พร้อมประกาย (เหมือนไอคอนแอป) */
@Composable
fun XenionMark(size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawMark() }
}

/**
 * วาดโลโก้ให้พอดีกรอบ; progress 0..1 = ประกอบโลโก้ทีละพิกเซลจากกลางออกไป แต่ละพิกเซลตกลงมาเข้าที่เป็นขั้นๆ
 * ทุกอย่างเป็นสี่เหลี่ยมทึบขอบคม ไม่มีไล่สีหรือแสงฟุ้ง
 */
fun DrawScope.drawMark(progress: Float = 1f) {
    val fit = minOf(size.width / MARK_W, size.height / MARK_H)
    val u = if (fit >= 2f) floor(fit) else fit
    val o = Offset(floor((size.width - MARK_W * u) / 2), floor((size.height - MARK_H * u) / 2))
    val n = MARK_CELLS.size
    val win = 0.12f
    MARK_CELLS.forEachIndexed { i, c ->
        val local = if (progress >= 1f) 1f else ((progress * (1f + win) - i.toFloat() / n) / win).coerceIn(0f, 1f)
        if (local <= 0f) return@forEachIndexed
        val lift = floor((1f - local) * 3f) * u
        drawRect(c.color, o + Offset(c.x * u, c.y * u - lift), Size(u, u))
    }
}

/** ค่าระหว่าง from..to แบบเดินเป็นขั้น (ไม่มีการไหลลื่นแบบ ease) */
private fun stepped(p: Float, from: Float, to: Float, steps: Int): Float {
    val x = ((p - from) / (to - from)).coerceIn(0f, 1f)
    return floor(x * steps) / steps
}

private fun lin(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/**
 * ฉากเปิดแอป (~2.4 วิ): ก้อน emerald เด้งขึ้นเป็นขั้น → พิกเซลของ X ตกลงมาประกอบทีละเม็ด →
 * พิมพ์ XENION ทีละตัวพร้อมเคอร์เซอร์ → แถบ EXP เติมเป็นช่อง → เสียงพร้อม → จอสลายเป็นพิกเซลเผยหน้าแอป
 * แตะเพื่อข้าม; ลดการเคลื่อนไหว = แสดงภาพนิ่งสั้นๆ แล้วจางออก
 */
@Composable
fun CinematicIntro(reduced: Boolean, onDone: () -> Unit) {
    val p = remember { Animatable(if (reduced) 1f else 0f) }
    val out = remember { Animatable(0f) }
    var chimed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!reduced) p.animateTo(1f, tween(2000, easing = LinearEasing)) else kotlinx.coroutines.delay(500)
        out.animateTo(1f, tween(if (reduced) 200 else 480, easing = LinearEasing))
        onDone()
    }
    val t = p.value
    if (!chimed && t >= 0.86f) { chimed = true; if (!reduced) PixelSfx.launchReady() }
    val cellSeeds = remember { java.util.Random(11).let { r -> FloatArray(4096) { r.nextFloat() } } }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                if (reduced) alpha = 1f - out.value
            }
            .drawWithContent {
                drawContent()
                if (!reduced && out.value > 0f) {
                    // สลายเป็นพิกเซล: แต่ละช่องหายไปในเวลาของตัวเอง เผยหน้าแอปข้างหลัง
                    val cell = 28.dp.toPx()
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    for (r in 0 until rows) for (c in 0 until cols) {
                        val seed = cellSeeds[(r * cols + c) % cellSeeds.size]
                        if (out.value >= 0.15f + seed * 0.85f || out.value >= 1f)
                            drawRect(Color.Black, Offset(c * cell, r * cell), Size(cell, cell), blendMode = BlendMode.DstOut)
                    }
                }
            }
            .background(Surf.App)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Skip intro") { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            val pop = stepped(t, 0f, 0.14f, 4)
            val build = lin(t, 0.12f, 0.5f)
            Canvas(Modifier.size(112.dp).graphicsLayer { scaleX = 0.4f + 0.6f * pop; scaleY = 0.4f + 0.6f * pop; alpha = if (pop > 0f) 1f else 0f }) {
                drawMark(progress = build)
            }
            val letters = (stepped(t, 0.5f, 0.74f, 6) * 6).toInt()
            val word = "XENION"
            val cursorOn = t < 0.86f && (floor(t * 2000 / 160f).toInt() % 2 == 0)
            BasicText(
                buildAnnotatedString {
                    append(word.take(letters))
                    withStyle(SpanStyle(color = Color.Transparent)) { append(word.drop(letters)) }
                    withStyle(SpanStyle(color = if (cursorOn && t >= 0.48f) ButtonVariant.EMERALD.top else Color.Transparent)) { append("_") }
                },
                style = TextStyle(
                    fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = Surf.Text,
                    letterSpacing = 4.sp, shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 8f), 0f),
                ),
            )
            Box(Modifier.width(260.dp).graphicsLayer { alpha = if (t >= 0.6f) 1f else 0f }) {
                ExpBar(stepped(t, 0.62f, 0.9f, 8))
            }
            BasicText(
                if (t >= 0.9f) "READY" else "LOADING",
                style = TextStyle(fontFamily = Silkscreen, fontSize = 11.sp, letterSpacing = 3.sp, color = if (t >= 0.6f) Surf.Muted else Color.Transparent),
            )
        }
    }
}
