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
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/** ช่วงเวลาของฉาก ตามนาฬิกาของเครื่อง */
enum class SkyTime { DAY, DUSK, NIGHT }

fun skyTimeFor(hour: Int): SkyTime = when (hour) {
    in 7..16 -> SkyTime.DAY
    5, 6, 17, 18 -> SkyTime.DUSK
    else -> SkyTime.NIGHT
}

/** ขอบบนของพื้นบล็อกหญ้า (สัดส่วนความสูงจอ) — หน้า Home ใช้วางเท้า Steve ให้ตรงพื้น */
const val GROUND_Y = 0.80f
private const val WATER_Y = 0.66f

private fun hex(vararg v: Long) = v.map(::Color)

/** สีของฉาก: ท้องฟ้า 10 ขั้น ต่อกันด้วยลายจุดสลับ (dither) แทนการไล่สีแบบนุ่ม */
internal class ScenePalette(
    val sky: List<Color>,
    val far: Color, val farLight: Color, val snow: Color,
    val forest: Color, val forestLight: Color,
    val water: Color, val waterDeep: Color, val shimmer: Color,
    val cloud: Color, val cloudShade: Color,
    val sun: Color?, val sunCore: Color?,
) {
    companion object {
        fun of(t: SkyTime) = when (t) {
            SkyTime.DAY -> ScenePalette(
                hex(0xFF3E78C6, 0xFF4580CB, 0xFF4D88D0, 0xFF5690D5, 0xFF6098DA, 0xFF6AA1DE, 0xFF75AAE2, 0xFF81B3E6, 0xFF8DBCE9, 0xFF9AC5EC),
                Color(0xFF6F8FB8), Color(0xFF86A4C8), Color(0xFFE9F0F8),
                Color(0xFF2C5A3A), Color(0xFF3A6E45),
                Color(0xFF3D72B4), Color(0xFF2F5E9A), Color(0xFFB7D5F2),
                Color(0xFFF7F9FC), Color(0xFFD3DEEA), Color(0xFFFFF4B0), Color(0xFFFFDE55),
            )
            SkyTime.DUSK -> ScenePalette(
                hex(0xFF223463, 0xFF2D3F6C, 0xFF3D4B74, 0xFF55577A, 0xFF73627A, 0xFF956C72, 0xFFB77866, 0xFFD3865C, 0xFFE69A5F, 0xFFF2B26C),
                Color(0xFF4B4562), Color(0xFF5E546E), Color(0xFFF2D2C2),
                Color(0xFF1F3329), Color(0xFF2A4232),
                Color(0xFF35406A), Color(0xFF283157), Color(0xFFF2AF6E),
                Color(0xFFF5D0BA), Color(0xFFC6978A), Color(0xFFFFC27A), Color(0xFFFF8C3B),
            )
            SkyTime.NIGHT -> ScenePalette(
                hex(0xFF070B18, 0xFF090E1E, 0xFF0B1124, 0xFF0D142A, 0xFF0F1730, 0xFF121B36, 0xFF141E3C, 0xFF172242, 0xFF1A2648, 0xFF1D2A4F),
                Color(0xFF1A2440), Color(0xFF212C4B), Color(0xFF8E9BB8),
                Color(0xFF0E1A16), Color(0xFF14241C),
                Color(0xFF0E1630), Color(0xFF0A1024), Color(0xFFC9D2E8),
                Color(0xFF283252), Color(0xFF1E2744), null, null,
            )
        }
    }
}

/** ความสูงของสันเขา (ราว 0..1) ที่คอลัมน์ x — คงที่ทุกครั้งที่วาด */
internal fun ridge(x: Int, seed: Double, rough: Double): Double =
    0.5 + 0.30 * sin(x * 0.045 * rough + seed) + 0.14 * sin(x * 0.11 * rough + seed * 2.3) + 0.06 * sin(x * 0.29 * rough + seed * 4.1)

/** ยอดเขาแหลมแบบสันเขาหิน (ใช้ |sin| ให้ได้ยอด) */
private fun peaks(x: Int): Double =
    0.55 * (1 - abs(sin(x * 0.028 + 0.7))) + 0.30 * (1 - abs(sin(x * 0.067 + 2.1))) + 0.15 * (1 - abs(sin(x * 0.15 + 4.0)))

/**
 * ฉากโลกพิกเซลเต็มจอหลังหน้า Home (ลึกไปหน้า):
 * ท้องฟ้า 10 ขั้นต่อด้วยลายจุด → ดวงอาทิตย์/ดวงจันทร์สี่เหลี่ยม → เมฆสองชั้น → ภูเขาหินยอดหิมะ →
 * ป่าสน → ทะเลสาบมีแสงระยิบ → พื้นบล็อกหญ้า
 * เปลี่ยนกลางวัน/เย็น/กลางคืนตามนาฬิกา, กลางคืนมีดาวและหิ่งห้อย; ลดการเคลื่อนไหว = ทุกอย่างหยุด
 */
@Composable
fun WorldScene(modifier: Modifier = Modifier, still: Boolean) {
    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) } }
    LaunchedEffect(still) { if (!still) while (true) { delay(150); tick++ } }
    val time = skyTimeFor(hour)
    val pal = remember(time) { ScenePalette.of(time) }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) { drawBack(pal, time) }      // ฟ้า ดวงอาทิตย์ ภูเขา ป่า
        Canvas(Modifier.fillMaxSize()) { drawSkyLife(pal, time, tick) } // ดาว เมฆ
        Canvas(Modifier.fillMaxSize()) { drawFront(pal, time) }     // ทะเลสาบ พื้นบล็อก
        Canvas(Modifier.fillMaxSize()) { drawGroundLife(pal, time, tick) } // แสงบนน้ำ หิ่งห้อย
    }
}

private fun DrawScope.unit() = floor(3.dp.toPx()).coerceAtLeast(2f)

private fun DrawScope.cell(u: Float, gx: Int, gy: Int, w: Int, h: Int, c: Color) {
    if (w > 0 && h > 0) drawRect(c, Offset(gx * u, gy * u), Size(w * u, h * u))
}

private fun DrawScope.drawBack(pal: ScenePalette, time: SkyTime) {
    val u = unit()
    val gw = (size.width / u).toInt() + 2
    val gh = (size.height / u).toInt() + 2
    // ท้องฟ้า: 10 แถบ ขอบระหว่างแถบเป็นลายจุดสลับหนึ่งแถว
    val skyH = (gh * WATER_Y).toInt()
    val n = pal.sky.size
    for (i in 0 until n) {
        val y0 = skyH * i / n; val y1 = if (i == n - 1) skyH else skyH * (i + 1) / n
        cell(u, 0, y0, gw, y1 - y0, pal.sky[i])
    }
    for (i in 1 until n) {
        val y = skyH * i / n
        for (x in 0 until gw) {
            if (x % 2 == 0) cell(u, x, y - 1, 1, 1, pal.sky[i])
        }
    }
    // ดวงอาทิตย์/ดวงจันทร์ + วงลายจุดรอบๆ (แทนแสงฟุ้ง)
    val sx = (gw * 0.60).toInt()
    if (pal.sun != null && pal.sunCore != null) {
        val sy = if (time == SkyTime.DUSK) (gh * 0.40).toInt() else (gh * 0.09).toInt()
        val s = 14
        for (y in -3 until s + 3) for (x in -3 until s + 3) {
            val inside = x in 0 until s && y in 0 until s
            if (!inside && (x + y) % 2 == 0) cell(u, sx + x, sy + y, 1, 1, pal.sun.copy(alpha = 0.55f))
        }
        cell(u, sx, sy, s, s, pal.sun)
        cell(u, sx + 2, sy + 2, s - 4, s - 4, pal.sunCore)
    } else {
        val sy = (gh * 0.10).toInt(); val s = 11
        for (y in -2 until s + 2) for (x in -2 until s + 2) {
            val inside = x in 0 until s && y in 0 until s
            if (!inside && (x + y) % 2 == 0) cell(u, sx + x, sy + y, 1, 1, Color(0x40C9D2E8))
        }
        cell(u, sx, sy, s, s, Color(0xFFE6E9F1))
        cell(u, sx + 2, sy + 3, 3, 2, Color(0xFFC2C8D6)); cell(u, sx + 6, sy + 6, 2, 2, Color(0xFFC2C8D6)); cell(u, sx + 7, sy + 1, 1, 1, Color(0xFFC2C8D6))
    }
    // ภูเขาหินยอดหิมะ
    val farTop = (gh * 0.26).toInt(); val farBottom = (gh * 0.52).toInt()
    for (x in 0 until gw) {
        val top = farBottom - (peaks(x) * (farBottom - farTop)).toInt()
        cell(u, x, top, 1, skyH + 2 - top, pal.far)
        // ด้านที่โดนแสง (ทางซ้ายของยอด) สว่างกว่า
        if (peaks(x + 1) > peaks(x)) cell(u, x, top, 1, ((skyH - top) * 0.35).toInt(), pal.farLight)
        val snowLine = farBottom - (farBottom - farTop) * 0.58
        // หิมะเฉพาะยอดที่สูงทั้งก้อน (ไม่ใช่ยอดแหลมคอลัมน์เดียว)
        if (peaks(x - 1) > 0.58 && peaks(x) > 0.58 && peaks(x + 1) > 0.58 && top < snowLine) cell(u, x, top, 1, 2 + (x % 3), pal.snow)
    }
    // ป่าสน: เนินเตี้ยๆ + ต้นสนสามเหลี่ยมขั้นบันได
    val forestBase = (gh * 0.56).toInt()
    val hillTop = IntArray(gw)
    for (x in 0 until gw) {
        hillTop[x] = forestBase + ((1 - ridge(x, 3.1, 1.3)) * gh * 0.06).toInt()
        cell(u, x, hillTop[x], 1, skyH + 2 - hillTop[x], pal.forest)
    }
    val rnd = java.util.Random(21)
    var x = 0
    while (x < gw) {
        val h = 6 + rnd.nextInt(7)
        val base = hillTop[x.coerceIn(0, gw - 1)] + 1
        for (k in 0 until h) {
            val half = (k + 1) / 2
            cell(u, x - half, base - h + k, half * 2 + 1, 1, pal.forest)
            if (k % 3 == 1) cell(u, x - half, base - h + k, 1, 1, pal.forestLight)
        }
        x += 3 + rnd.nextInt(5)
    }
}

private class Cloud(val x: Int, val y: Float, val w: Int, val speed: Int, val near: Boolean)

private val CLOUDS = listOf(
    Cloud(10, 0.10f, 26, 3, true), Cloud(70, 0.20f, 16, 5, false), Cloud(120, 0.06f, 34, 2, true),
    Cloud(190, 0.24f, 12, 6, false), Cloud(240, 0.14f, 22, 3, true), Cloud(300, 0.30f, 14, 5, false),
)

private fun DrawScope.drawSkyLife(pal: ScenePalette, time: SkyTime, tick: Int) {
    val u = unit()
    val gw = (size.width / u).toInt() + 2
    val gh = (size.height / u).toInt() + 2
    if (time == SkyTime.NIGHT) {
        val r = java.util.Random(5)
        repeat(110) { i ->
            val sx = r.nextInt(gw); val sy = r.nextInt((gh * 0.42).toInt().coerceAtLeast(1))
            val big = r.nextInt(7) == 0
            if ((tick / 4 + i * 7) % 31 != 0) {
                val c = if (big) Color(0xFFF4F1D6) else Color(0xFF9FA8C2)
                cell(u, sx, sy, 1, 1, c)
                if (big && (tick / 6 + i) % 4 != 0) {
                    cell(u, sx - 1, sy, 1, 1, c.copy(alpha = 0.45f)); cell(u, sx + 1, sy, 1, 1, c.copy(alpha = 0.45f))
                    cell(u, sx, sy - 1, 1, 1, c.copy(alpha = 0.45f)); cell(u, sx, sy + 1, 1, 1, c.copy(alpha = 0.45f))
                }
            }
        }
    }
    val span = gw + 80
    CLOUDS.forEach { c ->
        val cx = ((c.x + tick / c.speed) % span) - 40
        val cy = (gh * c.y).toInt()
        val col = if (c.near) pal.cloud else pal.cloud.copy(alpha = 0.7f)
        cell(u, cx, cy + 2, c.w, 3, col)
        cell(u, cx + c.w / 5, cy + 1, c.w * 3 / 5, 1, col)
        cell(u, cx + c.w / 3, cy, c.w / 3, 1, col)
        if (c.near) cell(u, cx + 1, cy + 5, c.w - 2, 1, pal.cloudShade)
    }
}

/** สีพิกเซลของบล็อกหญ้า/ดิน (ไล่ตามลายเดิมเสมอ) */
private val GRASS = hex(0xFF5CA03C, 0xFF6DB646, 0xFF4E8B33, 0xFF7BC452)
private val DIRT = hex(0xFF79553A, 0xFF6A4A32, 0xFF8A6446, 0xFF5B3F2A)

private fun DrawScope.drawFront(pal: ScenePalette, time: SkyTime) {
    val u = unit()
    val gw = (size.width / u).toInt() + 2
    val gh = (size.height / u).toInt() + 2
    // ทะเลสาบ: สองชั้นสี + เส้นขอบฝั่ง
    val wy = (gh * WATER_Y).toInt(); val gy = (gh * GROUND_Y).toInt()
    cell(u, 0, wy, gw, gy - wy + 1, pal.water)
    cell(u, 0, wy + (gy - wy) * 2 / 3, gw, gy - wy, pal.waterDeep)
    for (x in 0 until gw) if (x % 2 == 0) cell(u, x, wy + (gy - wy) * 2 / 3 - 1, 1, 1, pal.waterDeep)
    cell(u, 0, wy, gw, 1, pal.forest)

    // พื้นบล็อกหญ้า: บล็อกละ 16x16 พิกเซล แถวบนเป็นหญ้า แถวล่างเป็นดิน
    val top = size.height * GROUND_Y
    val b = (size.height - top) / 2f
    val p = b / 16f
    val rnd = java.util.Random(13)
    val dark = time == SkyTime.NIGHT
    val dim = if (dark) 0.45f else if (time == SkyTime.DUSK) 0.78f else 1f
    fun shade(c: Color) = Color(c.red * dim, c.green * dim, c.blue * dim, 1f)
    val cols = (size.width / p).toInt() + 1
    for (row in 0 until 32) for (cx in 0 until cols) {
        val grassDepth = 3 + (if ((cx * 7 + 3) % 5 == 0) 1 else 0)
        val pal2 = if (row < grassDepth) GRASS else DIRT
        val x0 = floor(cx * p); val y0 = floor(top + row * p)
        drawRect(shade(pal2[rnd.nextInt(4)]), Offset(x0, y0), Size(floor((cx + 1) * p) - x0, floor(top + (row + 1) * p) - y0))
    }
    // หญ้าสูงกับดอกไม้บนพื้น
    var tx = 3
    val r2 = java.util.Random(4)
    while (tx < cols) {
        val kind = r2.nextInt(5)
        fun px(ix: Int, iy: Int, c: Color, w: Int = 1, h: Int = 1) =
            drawRect(shade(c), Offset(floor((tx + ix) * p), floor(top + iy * p)), Size(w * p + 0.5f, h * p + 0.5f))
        when (kind) {
            0 -> { px(0, -4, Color(0xFF3F7A34), 1, 4); px(-1, -6, Color(0xFFD23B30), 3, 2); px(0, -7, Color(0xFFE8564A)) }
            1 -> { px(0, -4, Color(0xFF3F7A34), 1, 4); px(-1, -6, Color(0xFFF4D03A), 3, 2) }
            else -> { px(0, -3, Color(0xFF4E8B33), 1, 3); px(1, -2, Color(0xFF5CA03C), 1, 2); px(-1, -2, Color(0xFF5CA03C), 1, 2) }
        }
        tx += 6 + r2.nextInt(14)
    }
}

private fun DrawScope.drawGroundLife(pal: ScenePalette, time: SkyTime, tick: Int) {
    val u = unit()
    val gw = (size.width / u).toInt() + 2
    val gh = (size.height / u).toInt() + 2
    val wy = (gh * WATER_Y).toInt(); val gy = (gh * GROUND_Y).toInt()
    // แสงระยิบบนน้ำ: เส้นสั้นๆ เลื่อนช้าๆ หนาแน่นใต้ดวงอาทิตย์/ดวงจันทร์
    val r = java.util.Random(9)
    val sunX = (gw * 0.60).toInt() + 6
    repeat(46) { i ->
        val y = wy + 2 + r.nextInt((gy - wy - 3).coerceAtLeast(1))
        val nearSun = i < 18
        val x0 = if (nearSun) sunX - 10 + r.nextInt(20) else r.nextInt(gw)
        val len = 2 + r.nextInt(5)
        val shift = ((tick / 3 + i * 5) % 7) - 3
        if ((tick / 5 + i) % 6 != 0) cell(u, x0 + shift, y, len, 1, pal.shimmer.copy(alpha = if (nearSun) 0.85f else 0.45f))
    }
    if (time == SkyTime.NIGHT) {
        val f = java.util.Random(17)
        repeat(14) { i ->
            val bx = f.nextInt(gw); val by = wy - 6 + f.nextInt(gy - wy + 4)
            val dx = ((sin((tick + i * 13) * 0.08) * 3).toInt()); val dy = ((sin((tick + i * 7) * 0.05) * 2).toInt())
            if ((tick / 4 + i * 3) % 9 < 6) cell(u, bx + dx, by + dy, 1, 1, Color(0xFFE6F27A))
        }
    }
}
