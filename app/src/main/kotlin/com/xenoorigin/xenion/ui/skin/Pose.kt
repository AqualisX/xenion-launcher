package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.sin

/** มุมหมุน (องศา) รอบจุดหมุนของแต่ละส่วน ลำดับ: z แล้ว x แล้ว y */
data class Rot(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

object Pose {
    const val WAVE_SECONDS = 2.6
    private const val RAISE = 0.35

    private fun smooth(t: Double): Double { val c = t.coerceIn(0.0, 1.0); return c * c * (3 - 2 * c) }

    /** ท่าทางตอนเวลา t (วินาที); waveStart = เวลาที่เริ่มโบกมือ (null = ไม่โบก) */
    fun at(t: Double, waveStart: Double?, reduced: Boolean = false): Map<PartName, Rot> {
        // ลดการเคลื่อนไหว: ยืนนิ่ง (ไม่หายใจ ไม่แกว่ง) แต่ยังโบกได้เมื่อผู้ใช้สั่งเอง
        val breath = if (reduced) 0.0 else sin(t * 1.6)
        val sway = if (reduced) 0.0 else sin(t * 0.8)
        val idleRight = Rot(x = (2 * sway).toFloat(), z = (-(3 + 2 * breath)).toFloat())
        val idleLeft = Rot(x = (-2 * sway).toFloat(), z = (3 + 2 * breath).toFloat())

        var right = idleRight
        var headTilt = 0f
        if (waveStart != null) {
            val tw = t - waveStart
            if (tw in 0.0..WAVE_SECONDS) {
                // ยกแขนขึ้น ค้างไว้โบก แล้ววางลง (ค่อยๆ เข้าออกแบบนุ่ม)
                val e = minOf(smooth(tw / RAISE), smooth((WAVE_SECONDS - tw) / RAISE))
                val wave = 22 * sin(2 * PI * 1.6 * tw)
                right = Rot(
                    x = (idleRight.x * (1 - e) - 10 * e).toFloat(),
                    z = (idleRight.z * (1 - e) + (-150 + wave) * e).toFloat(),
                )
                headTilt = (5 * e).toFloat()
            }
        }
        return mapOf(
            PartName.HEAD to Rot(x = if (reduced) 0f else (3 * sin(t * 0.7)).toFloat(), y = if (reduced) 0f else (6 * sin(t * 0.4)).toFloat(), z = headTilt),
            PartName.BODY to Rot(),
            PartName.RIGHT_ARM to right,
            PartName.LEFT_ARM to idleLeft,
            PartName.RIGHT_LEG to Rot(),
            PartName.LEFT_LEG to Rot(),
        )
    }
}
