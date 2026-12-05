package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** มุมหมุน (องศา) รอบจุดหมุนของแต่ละส่วน ลำดับ: z แล้ว x แล้ว y */
data class Rot(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

/** ท่าที่ Steve เล่นเองเป็นรอบๆ หรือเมื่อถูกแตะ */
enum class Action(val seconds: Double) {
    WAVE(2.6),   // ยกแขนขวาโบก
    LOOK(3.2),   // หันหัวมองซ้ายทีขวาที
    HOP(1.2),    // กระโดดเบาๆ สองที แกว่งแขนขึ้น
}

object Pose {
    const val WAVE_SECONDS = 2.6
    private const val RAISE = 0.35

    /** ลำดับท่าที่เล่นเองทุก AUTO_EVERY วินาที */
    val AUTO_CYCLE = listOf(Action.LOOK, Action.HOP, Action.WAVE)
    const val AUTO_EVERY = 7.0

    private fun smooth(t: Double): Double { val c = t.coerceIn(0.0, 1.0); return c * c * (3 - 2 * c) }

    /** ท่าทางตอนเวลา t (วินาที); waveStart = เวลาที่เริ่มโบกมือ (null = ไม่โบก) */
    fun at(t: Double, waveStart: Double?, reduced: Boolean = false): Map<PartName, Rot> =
        at(t, if (waveStart != null) Action.WAVE else null, waveStart, reduced)

    fun at(t: Double, action: Action?, start: Double?, reduced: Boolean = false): Map<PartName, Rot> {
        // ลดการเคลื่อนไหว: ยืนนิ่ง (ไม่หายใจ ไม่แกว่ง) แต่ยังทำท่าได้เมื่อผู้ใช้แตะเอง
        val breath = if (reduced) 0.0 else sin(t * 1.6)
        val sway = if (reduced) 0.0 else sin(t * 0.8)
        val idleRight = Rot(x = (3 * sway).toFloat(), z = (-(3 + 2 * breath)).toFloat())
        val idleLeft = Rot(x = (-3 * sway).toFloat(), z = (3 + 2 * breath).toFloat())

        var right = idleRight
        var left = idleLeft
        var headX = if (reduced) 0.0 else 3 * sin(t * 0.7)
        var headY = if (reduced) 0.0 else 6 * sin(t * 0.4)
        var headTilt = 0.0
        var legR = Rot(); var legL = Rot()
        val tw = if (action != null && start != null) t - start else -1.0
        if (action != null && tw in 0.0..action.seconds) {
            val e = minOf(smooth(tw / RAISE), smooth((action.seconds - tw) / RAISE))
            when (action) {
                Action.WAVE -> {
                    // ยกแขนขึ้น ค้างไว้โบก แล้ววางลง (ค่อยๆ เข้าออกแบบนุ่ม)
                    val wave = 22 * sin(2 * PI * 1.6 * tw)
                    right = Rot(
                        x = (idleRight.x * (1 - e) - 10 * e).toFloat(),
                        z = (idleRight.z * (1 - e) + (-150 + wave) * e).toFloat(),
                    )
                    headTilt = 5 * e
                }
                Action.LOOK -> {
                    headY = headY * (1 - e) + 40 * sin(2 * PI * tw / action.seconds) * e
                    headX = headX * (1 - e) + 6 * e
                }
                Action.HOP -> {
                    val h = hopHeight(tw)
                    right = Rot(x = idleRight.x, z = (idleRight.z - 28 * h).toFloat())
                    left = Rot(x = idleLeft.x, z = (idleLeft.z + 28 * h).toFloat())
                    legR = Rot(x = (-10 * h).toFloat()); legL = Rot(x = (10 * h).toFloat())
                }
            }
        }
        return mapOf(
            PartName.HEAD to Rot(x = headX.toFloat(), y = headY.toFloat(), z = headTilt.toFloat()),
            PartName.BODY to Rot(),
            PartName.RIGHT_ARM to right,
            PartName.LEFT_ARM to left,
            PartName.RIGHT_LEG to legR,
            PartName.LEFT_LEG to legL,
        )
    }

    /** ความสูงของการกระโดด 0..1 (สองโค้งใน 1.2 วิ) */
    private fun hopHeight(tw: Double) = abs(sin(PI * tw / 0.6)).coerceIn(0.0, 1.0)

    /** ยกทั้งตัวขึ้น (หน่วยพิกเซลของโมเดล) ตอนกระโดด */
    fun lift(t: Double, action: Action?, start: Double?): Float {
        if (action != Action.HOP || start == null) return 0f
        val tw = t - start
        return if (tw in 0.0..action.seconds) (3.5 * hopHeight(tw)).toFloat() else 0f
    }
}
