package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.floor
import kotlin.math.sin

/** ช่วงเวลาของฉาก ตามนาฬิกาของเครื่อง */
enum class SkyTime { DAY, DUSK, NIGHT }

fun skyTimeFor(hour: Int): SkyTime = when (hour) {
    in 7..16 -> SkyTime.DAY
    5, 6, 17, 18 -> SkyTime.DUSK
    else -> SkyTime.NIGHT
}

/** สีของฉากแต่ละช่วงเวลา: ท้องฟ้าเป็นแถบสีทึบเรียงเป็นขั้น (ไม่ไล่สีแบบนุ่ม) */
internal class ScenePalette(
    val sky: List<Color>,
    val far: Color, val farTop: Color,
    val hill: Color, val hillTop: Color,
    val leaf: Color, val leafLight: Color, val trunk: Color,
    val cloud: Color, val cloudShade: Color,
    val sun: Color?, val sunCore: Color?,
) {
    companion object {
        fun of(t: SkyTime) = when (t) {
            SkyTime.DAY -> ScenePalette(
                listOf(0xFF4F86D0, 0xFF5A90D6, 0xFF669ADC, 0xFF73A5E1, 0xFF80B0E6, 0xFF8EBBEA).map(::Color),
                Color(0xFF7E9FC8), Color(0xFF93B2D6), Color(0xFF3F7A34), Color(0xFF5A9C45),
                Color(0xFF2F6B28), Color(0xFF3F8733), Color(0xFF5E4027),
                Color(0xFFF7F9FC), Color(0xFFD5DFEA), Color(0xFFFFF6B8), Color(0xFFFFE05C),
            )
            SkyTime.DUSK -> ScenePalette(
                listOf(0xFF2E4372, 0xFF485A83, 0xFF7C6A78, 0xFFB9785A, 0xFFDC8D57, 0xFFF0AB64).map(::Color),
                Color(0xFF5A4E66), Color(0xFF6E5F73), Color(0xFF2E4A2A), Color(0xFF41633A),
                Color(0xFF23401F), Color(0xFF30532A), Color(0xFF4A3220),
                Color(0xFFF6D3BC), Color(0xFFC99A8A), Color(0xFFFFC27A), Color(0xFFFF8F3D),
            )
            SkyTime.NIGHT -> ScenePalette(
                listOf(0xFF0A0F20, 0xFF0D132B, 0xFF101835, 0xFF131D3F, 0xFF172349, 0xFF1B2953).map(::Color),
                Color(0xFF1A2440), Color(0xFF222E4E), Color(0xFF15281C), Color(0xFF1F3A27),
                Color(0xFF10241A), Color(0xFF173222), Color(0xFF2C1E14),
                Color(0xFF2B3557), Color(0xFF212A47), null, null,
            )
        }
    }
}

/** ความสูงของภูเขา (0..1) ที่คอลัมน์ x — คงที่ทุกครั้งที่วาด */
internal fun ridge(x: Int, seed: Double, rough: Double): Double =
    0.5 + 0.30 * sin(x * 0.045 * rough + seed) + 0.14 * sin(x * 0.11 * rough + seed * 2.3) + 0.06 * sin(x * 0.29 * rough + seed * 4.1)

private class Cloud(val x: Int, val y: Int, val w: Int)

/**
 * ฉากโลกพิกเซลด้านหลังหน้า Home: ท้องฟ้าเป็นขั้น ดวงอาทิตย์/ดวงจันทร์สี่เหลี่ยม ภูเขาสองชั้น เนินหญ้ากับต้นโอ๊ก
 * เมฆลอยไปทีละพิกเซล ดาวกะพริบตอนกลางคืน; เปลี่ยนเช้า/เย็น/กลางคืนตามเวลาจริง
 * ลดการเคลื่อนไหว = เมฆหยุด ดาวไม่กะพริบ
 */
@Composable
fun WorldScene(modifier: Modifier = Modifier, still: Boolean) {
    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) } }
    LaunchedEffect(still) { if (!still) while (true) { delay(180); tick++ } }
    val pal = remember(hour) { ScenePalette.of(skyTimeFor(hour)) }
    val time = skyTimeFor(hour)
    Box(modifier) {
        // ชั้นนิ่ง: วาดใหม่เฉพาะเมื่อเปลี่ยนช่วงเวลาหรือขนาดจอ
        Canvas(Modifier.fillMaxSize()) { drawStatic(pal, time) }
        // ชั้นขยับ: เมฆและดาว
        Canvas(Modifier.fillMaxSize()) { drawMoving(pal, time, tick) }
    }
}

private fun DrawScope.unit() = floor(4.dp.toPx()).coerceAtLeast(2f)

private fun DrawScope.block(u: Float, gx: Int, gy: Int, w: Int, h: Int, c: Color) =
    drawRect(c, Offset(gx * u, gy * u), Size(w * u, h * u))

private fun DrawScope.drawStatic(pal: ScenePalette, time: SkyTime) {
    val u = unit()
    val gw = (size.width / u).toInt() + 1
    val gh = (size.height / u).toInt() + 1
    // ท้องฟ้า: 6 แถบ ส่วนล่างสุดใช้สีแถบสุดท้าย
    val skyH = (gh * 0.78).toInt()
    pal.sky.forEachIndexed { i, c ->
        val y0 = skyH * i / pal.sky.size
        val y1 = if (i == pal.sky.lastIndex) gh else skyH * (i + 1) / pal.sky.size
        block(u, 0, y0, gw, y1 - y0, c)
    }
    // ดวงอาทิตย์ (สี่เหลี่ยมแบบในเกม) หรือดวงจันทร์
    val sx = (gw * 0.64).toInt()
    if (pal.sun != null && pal.sunCore != null) {
        val sy = if (time == SkyTime.DUSK) (gh * 0.34).toInt() else (gh * 0.10).toInt()
        block(u, sx, sy, 12, 12, pal.sun)
        block(u, sx + 2, sy + 2, 8, 8, pal.sunCore)
    } else {
        val sy = (gh * 0.12).toInt()
        block(u, sx, sy, 9, 9, Color(0xFFE4E7EF))
        block(u, sx + 2, sy + 2, 2, 2, Color(0xFFC3C8D4)); block(u, sx + 5, sy + 5, 2, 2, Color(0xFFC3C8D4)); block(u, sx + 6, sy + 1, 1, 1, Color(0xFFC3C8D4))
    }
    // ภูเขาไกล: เป็นคอลัมน์กว้าง 2 ช่อง
    val farBase = (gh * 0.40).toInt(); val farAmp = gh * 0.22
    var x = 0
    while (x < gw) {
        val top = farBase + ((1 - ridge(x, 1.7, 1.0)) * farAmp).toInt()
        block(u, x, top, 2, gh - top, pal.far)
        block(u, x, top, 2, 1, pal.farTop)
        x += 2
    }
    // เนินใกล้ + ขอบหญ้า
    val hillBase = (gh * 0.62).toInt(); val hillAmp = gh * 0.12
    val hillTop = IntArray(gw)
    x = 0
    while (x < gw) {
        val top = hillBase + ((1 - ridge(x, 4.2, 1.6)) * hillAmp).toInt()
        for (k in 0 until 2) if (x + k < gw) hillTop[x + k] = top
        block(u, x, top, 2, gh - top, pal.hill)
        block(u, x, top, 2, 1, pal.hillTop)
        x += 2
    }
    // ต้นโอ๊กบนเนิน
    listOf(0.06, 0.24, 0.47, 0.71, 0.93).forEachIndexed { i, f ->
        val tx = (gw * f).toInt().coerceIn(3, gw - 4)
        val ground = hillTop[tx]
        val trunkH = 4 + i % 2
        block(u, tx, ground - trunkH, 1, trunkH, pal.trunk)
        val ly = ground - trunkH - 4
        block(u, tx - 2, ly, 5, 3, pal.leaf)
        block(u, tx - 1, ly - 1, 3, 1, pal.leaf)
        block(u, tx - 1, ly, 2, 1, pal.leafLight); block(u, tx + 1, ly + 1, 1, 1, pal.leafLight)
    }
}

private fun DrawScope.drawMoving(pal: ScenePalette, time: SkyTime, tick: Int) {
    val u = unit()
    val gw = (size.width / u).toInt() + 1
    val gh = (size.height / u).toInt() + 1
    if (time == SkyTime.NIGHT) {
        val r = java.util.Random(5)
        repeat(70) { i ->
            val sx = r.nextInt(gw); val sy = r.nextInt((gh * 0.45).toInt().coerceAtLeast(1))
            val big = r.nextInt(6) == 0
            if ((tick / 3 + i * 7) % 29 != 0) {
                val c = if (big) Color(0xFFF4F1D6) else Color(0xFFBFC6DA)
                block(u, sx, sy, 1, 1, c)
                if (big) { block(u, sx - 1, sy, 1, 1, c.copy(alpha = 0.5f)); block(u, sx + 1, sy, 1, 1, c.copy(alpha = 0.5f)) }
            }
        }
    }
    val clouds = listOf(Cloud(0, 6, 18), Cloud(40, 12, 12), Cloud(85, 4, 22), Cloud(130, 15, 10), Cloud(170, 8, 16))
    val span = maxOf(gw + 30, 200)
    clouds.forEachIndexed { i, c ->
        // แต่ละก้อนลอยเร็วไม่เท่ากัน ขยับทีละ 1 ช่องพิกเซล
        val cx = ((c.x + tick / (2 + i % 3)) % span) - 25
        val cy = (c.y * gh / 100.0 * 2.2).toInt() + 2
        block(u, cx, cy + 1, c.w, 2, pal.cloud)
        block(u, cx + c.w / 4, cy, c.w / 2, 1, pal.cloud)
        block(u, cx + 1, cy + 3, c.w - 2, 1, pal.cloudShade)
    }
}

/**
 * เกาะลอยฟ้าใต้เท้า Steve: บล็อกหญ้า 4 ก้อนด้านบน ใต้เป็นดินกับหินเรียวลงเป็นรูปกรวย มีรากห้อย ดอกไม้กับหญ้าสูง
 * กว้าง 4 ก้อน สูงรวม ISLAND_BLOCKS ก้อน ลอยเหนือขอบล่างของกล่อง gap (ใช้คำนวณตำแหน่งเท้า Steve)
 */
const val ISLAND_BLOCKS = 2.0f

@Composable
fun FloatingIsland(block: androidx.compose.ui.unit.Dp, gap: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val blockPx = block.toPx()
        val p = blockPx / 16f
        val left = (size.width - blockPx * 4) / 2
        val top = size.height - gap.toPx() - blockPx * ISLAND_BLOCKS
        val rnd = java.util.Random(7)
        fun px(ix: Int, iy: Int, c: Color, w: Int = 1, h: Int = 1) {
            val x0 = floor(left + ix * p); val y0 = floor(top + iy * p)
            val x1 = floor(left + (ix + w) * p); val y1 = floor(top + (iy + h) * p)
            drawRect(c, Offset(x0, y0), Size((x1 - x0).coerceAtLeast(1f), (y1 - y0).coerceAtLeast(1f)))
        }
        val grass = listOf(Color(0xFF5CA03C), Color(0xFF6DB646), Color(0xFF4E8B33), Color(0xFF7BC452))
        val dirt = listOf(Color(0xFF79553A), Color(0xFF6A4A32), Color(0xFF8A6446), Color(0xFF5B3F2A))
        val stone = listOf(Color(0xFF7D7D7D), Color(0xFF6E6E6E), Color(0xFF8C8C8C), Color(0xFF636363))
        // แถวบน: บล็อกหญ้า 4 ก้อน (64 x 16 พิกเซล)
        for (y in 0 until 16) for (x in 0 until 64) {
            val depth = 3 + (if ((x * 7 + 3) % 5 == 0) 1 else 0)
            val pal = if (y < depth) grass else dirt
            px(x, y, pal[rnd.nextInt(pal.size)])
        }
        // ใต้เกาะ: เรียวลงทีละแถว
        val rows = ((ISLAND_BLOCKS - 1f) * 16).toInt()
        for (r in 0 until rows) {
            val f = 1f - r.toFloat() / rows
            val half = (32 * Math.pow(f.toDouble(), 0.75)).toInt() + (rnd.nextInt(3) - 1)
            val x0 = 32 - half; val x1 = 32 + half
            for (x in x0 until x1) {
                val pal = if (r < 6 + (x % 3)) dirt else stone
                var c = pal[rnd.nextInt(pal.size)]
                if (x == x0 || x == x1 - 1) c = Color.Black.copy(alpha = 0.35f).compositeOver(c)
                px(x, 16 + r, c)
            }
        }
        // รากห้อย
        listOf(14 to 4, 22 to 6, 41 to 5, 49 to 3).forEach { (x, len) -> px(x, 16 + 8, Color(0xFF4A3322), 1, len + 6) }
        // หญ้าสูงและดอกไม้บนเกาะ
        listOf(3, 9, 55, 60).forEach { x -> px(x, -3, Color(0xFF4E8B33), 1, 3); px(x + 1, -2, Color(0xFF5CA03C), 1, 2) }
        px(6, -4, Color(0xFF3F7A34), 1, 4); px(5, -6, Color(0xFFD23B30), 3, 2); px(6, -7, Color(0xFFE8564A))
        px(58, -4, Color(0xFF3F7A34), 1, 4); px(57, -6, Color(0xFFF4D03A), 3, 2); px(58, -7, Color(0xFFFFE36B))
    }
}

private fun Color.compositeOver(bg: Color): Color {
    val a = alpha
    return Color(red * a + bg.red * (1 - a), green * a + bg.green * (1 - a), blue * a + bg.blue * (1 - a), 1f)
}
