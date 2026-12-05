package com.xenoorigin.xenion.ui.pixel

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * อนุภาคพิกเซลตอนกดปุ่ม (§5.2): สี่เหลี่ยมคม 14 เม็ด แรงโน้มถ่วงแบบเกมตู้
 * ค่าความเร็วใน spec เป็น px/เฟรมของเว็บ (CSS px) จึงคูณ density และปรับตามเวลาเฟรมจริง
 * วนเฟรมเฉพาะตอนมีอนุภาค หมดแล้วหยุดเอง
 */
class ParticleField(private val random: Random = Random.Default) {
    internal class P(var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Float, val color: Color, var life: Float, val decay: Float)

    internal val ps = ArrayList<P>()
    /** เพิ่มทุกครั้งที่มีการระเบิด: ใช้ปลุกลูปเฟรม */
    var bursts by mutableIntStateOf(0)
        private set
    /** เปลี่ยนทุกเฟรมเพื่อให้ Canvas วาดใหม่ */
    var frame by mutableLongStateOf(0L)
        internal set

    fun burst(bounds: Rect, rim: Color, density: Float) {
        if (!PixelFx.particles || PixelFx.reducedMotion) return
        val n = 14
        for (i in 0 until n) {
            val angle = (2 * PI * i / n + (random.nextDouble() - 0.5) * 0.5).toFloat()
            val speed = (2.4f + random.nextFloat() * 4.2f) * density
            ps += P(
                x = bounds.center.x + (random.nextFloat() - 0.5f) * 0.6f * bounds.width,
                y = bounds.center.y + (random.nextFloat() - 0.5f) * 0.4f * bounds.height,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 2.2f * density,
                size = (if (random.nextFloat() > 0.45f) 5f else 3f) * density,
                color = if (random.nextFloat() < 0.75f) rim else Color.White,
                life = 1f,
                decay = 0.028f + random.nextFloat() * 0.02f,
            )
        }
        bursts++
    }

    /** เดินหนึ่งเฟรม (k = จำนวนเฟรม 60 Hz ที่ผ่านไป) */
    internal fun step(k: Float, density: Float) {
        val it = ps.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * k; p.y += p.vy * k
            p.vy += 0.22f * density * k
            p.vx *= Math.pow(0.97, k.toDouble()).toFloat()
            p.life -= p.decay * k
            if (p.life <= 0f) it.remove()
        }
    }

    internal val count get() = ps.size
}

val LocalParticles = staticCompositionLocalOf { ParticleField() }

/** ชั้นวาดอนุภาคบนสุดของแอป: ไม่รับการแตะ */
@Composable
fun ParticleOverlay(field: ParticleField, modifier: Modifier, density: Float) {
    LaunchedEffect(field.bursts) {
        var last = 0L
        while (field.count > 0) {
            withFrameNanos { now ->
                val k = if (last == 0L) 1f else ((now - last) / 16_666_667f).coerceIn(0.25f, 4f)
                last = now
                field.step(k, density)
                field.frame = now
            }
        }
        field.frame = 0L
    }
    Canvas(modifier) {
        field.frame // อ่านเพื่อให้วาดใหม่ทุกเฟรม
        for (p in field.ps) {
            drawRect(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), Offset(p.x.roundToInt().toFloat(), p.y.roundToInt().toFloat()), Size(p.size, p.size))
        }
    }
}
