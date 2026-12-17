package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** มุมหมุน (องศา) รอบจุดหมุนของแต่ละส่วน ลำดับ: z แล้ว x แล้ว y */
data class Rot(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

/** การขยับทั้งตัว: ยกขึ้น/ลง (พิกเซลของโมเดล) และหมุนรอบแกนตั้ง (องศา) */
data class Root(val lift: Float = 0f, val yaw: Float = 0f)

/** ท่าที่ผู้เล่นใน Lobby เล่นเอง (สุ่ม) หรือเมื่อถูกแตะ/เลือก */
enum class Action(val seconds: Double, val label: String) {
    WAVE(2.6, "Wave"),       // ยกแขนขวาโบก
    LOOK(3.2, "Look around"), // หันหัวมองซ้ายทีขวาที
    HOP(1.2, "Hop"),         // กระโดดเบาๆ สองที แกว่งแขนขึ้น
    DANCE(4.0, "Dance"),     // ชี้ขึ้นสลับแขน ก้าวขา โยกตัว
    SIT(5.0, "Sit"),         // นั่งลงกับพื้น มองรอบๆ แล้วลุก
    SWORD(1.5, "Sword swing"), // ง้างแขนแล้วฟันลง
    STRETCH(3.0, "Stretch"), // ยืดแขนขึ้นฟ้า เขย่ง
    CHEER(1.8, "Cheer"),     // กระโดดสองทีพร้อมชูสองแขน
}

object Pose {
    const val WAVE_SECONDS = 2.6
    private const val RAISE = 0.35
    private const val SIT_EASE = 0.7
    /** Standing: how far each arm is held out from the side (degrees), an easy A shape instead of straight down. */
    const val ARM_REST = 32.0
    /** Standing: arms a little in front of the body (degrees). */
    const val ARM_FORWARD = 10.0
    /** Standing: feet almost together, just off straight (degrees each leg). */
    const val LEG_REST = 1.5
    /** How far the cape hangs out from the back when standing still (degrees). */
    const val CAPE_REST = 7.0

    /** ท่าที่ให้เลือกในหน้า Home (ตามลำดับที่แสดง) */
    val PICKABLE = listOf(Action.WAVE, Action.DANCE, Action.SIT, Action.SWORD, Action.STRETCH, Action.LOOK, Action.CHEER)
    /** เล่นท่าสุ่มเองทุก AUTO_EVERY วินาที */
    const val AUTO_EVERY = 7.0

    /** ท่าสุ่มถัดไป ไม่ซ้ำท่าเดิม */
    fun next(random: Random, last: Action?): Action {
        val pool = Action.entries.filter { it != last }
        return pool[random.nextInt(pool.size)]
    }

    private fun smooth(t: Double): Double { val c = t.coerceIn(0.0, 1.0); return c * c * (3 - 2 * c) }
    private fun lerp(a: Double, b: Double, k: Double) = a + (b - a) * k

    /** ท่าทางตอนเวลา t (วินาที); waveStart = เวลาที่เริ่มโบกมือ (null = ไม่โบก) */
    fun at(t: Double, waveStart: Double?, reduced: Boolean = false): Map<PartName, Rot> =
        at(t, if (waveStart != null) Action.WAVE else null, waveStart, reduced)

    /** ค่าค่อยๆ เข้า-ออกของท่า 0..1 */
    private fun envelope(a: Action, tw: Double): Double {
        val ease = if (a == Action.SIT) SIT_EASE else RAISE
        return minOf(smooth(tw / ease), smooth((a.seconds - tw) / ease))
    }

    fun at(t: Double, action: Action?, start: Double?, reduced: Boolean = false): Map<PartName, Rot> {
        // ลดการเคลื่อนไหว: ยืนนิ่ง (ไม่หายใจ ไม่แกว่ง) แต่ยังทำท่าได้เมื่อผู้ใช้แตะเอง
        val breath = if (reduced) 0.0 else sin(t * 1.6)
        val sway = if (reduced) 0.0 else sin(t * 0.8)
        val idleRight = Rot(x = (-ARM_FORWARD + 3 * sway).toFloat(), z = (-(ARM_REST + 2 * breath)).toFloat())
        val idleLeft = Rot(x = (-ARM_FORWARD - 3 * sway).toFloat(), z = (ARM_REST + 2 * breath).toFloat())

        var right = idleRight
        var left = idleLeft
        var headX = if (reduced) 0.0 else 3 * sin(t * 0.7)
        var headY = if (reduced) 0.0 else 6 * sin(t * 0.4)
        var headTilt = 0.0
        var legR = Rot(); var legL = Rot()
        val tw = if (action != null && start != null) t - start else -1.0
        if (action != null && tw in 0.0..action.seconds) {
            val e = envelope(action, tw)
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
                    val h = hopHeight(tw, 0.6)
                    right = Rot(x = idleRight.x, z = (idleRight.z - 28 * h).toFloat())
                    left = Rot(x = idleLeft.x, z = (idleLeft.z + 28 * h).toFloat())
                    legR = Rot(x = (-10 * h).toFloat()); legL = Rot(x = (10 * h).toFloat())
                }
                Action.DANCE -> {
                    // แขนชี้ขึ้นสลับข้างทุกครึ่งวินาที ขาก้าวตามจังหวะ หัวพยักตามบีต
                    val s = sin(2 * PI * tw)
                    right = Rot(x = (-10 * e).toFloat(), z = (lerp(idleRight.z.toDouble(), -(20 + 130 * max(0.0, s)), e)).toFloat())
                    left = Rot(x = (-10 * e).toFloat(), z = (lerp(idleLeft.z.toDouble(), 20 + 130 * max(0.0, -s), e)).toFloat())
                    legR = Rot(x = (14 * s * e).toFloat()); legL = Rot(x = (-14 * s * e).toFloat())
                    headX = lerp(headX, 10 * abs(sin(2 * PI * 2 * tw)), e)
                    headTilt = 8 * s * e
                }
                Action.SIT -> {
                    // ขาเหยียดไปข้างหน้า มือวางบนเข่า หัวมองรอบๆ
                    legR = Rot(x = (-88 * e).toFloat(), y = (8 * e).toFloat())
                    legL = Rot(x = (-88 * e).toFloat(), y = (-8 * e).toFloat())
                    right = Rot(x = (lerp(idleRight.x.toDouble(), -42.0, e)).toFloat(), z = (idleRight.z * (1 - e) - 6 * e).toFloat())
                    left = Rot(x = (lerp(idleLeft.x.toDouble(), -42.0, e)).toFloat(), z = (idleLeft.z * (1 - e) + 6 * e).toFloat())
                    headY = lerp(headY, 28 * sin(2 * PI * tw / 2.6), e)
                    headX = lerp(headX, 4.0, e)
                }
                Action.SWORD -> {
                    // ง้าง (0–0.4) → ฟันลงเร็ว (0.4–0.6) → ค้าง → กลับ
                    val x = when {
                        tw < 0.4 -> lerp(idleRight.x.toDouble(), -165.0, smooth(tw / 0.4))
                        tw < 0.6 -> lerp(-165.0, -25.0, smooth((tw - 0.4) / 0.2))
                        tw < 1.1 -> -25.0
                        else -> lerp(-25.0, idleRight.x.toDouble(), smooth((tw - 1.1) / 0.4))
                    }
                    right = Rot(x = x.toFloat(), z = (idleRight.z * (1 - e) - 8 * e).toFloat())
                    left = Rot(x = (14 * e).toFloat(), z = (idleLeft.z * (1 - e) + 12 * e).toFloat())
                    val k = strike(tw)
                    legR = Rot(x = (-16 * k).toFloat()); legL = Rot(x = (14 * k).toFloat())
                    headX = lerp(headX, 8 * k, e)
                }
                Action.STRETCH -> {
                    val w = 5 * sin(2 * PI * 0.8 * tw)
                    right = Rot(x = (idleRight.x * (1 - e)).toFloat(), z = (lerp(idleRight.z.toDouble(), -168 + w, e)).toFloat())
                    left = Rot(x = (idleLeft.x * (1 - e)).toFloat(), z = (lerp(idleLeft.z.toDouble(), 168 + w, e)).toFloat())
                    headX = lerp(headX, -16.0, e)
                    headTilt = w * e
                }
                Action.CHEER -> {
                    val h = hopHeight(tw, 0.9)
                    val w = 12 * sin(2 * PI * 3 * tw)
                    right = Rot(x = (idleRight.x * (1 - e)).toFloat(), z = (lerp(idleRight.z.toDouble(), -150 + w, e)).toFloat())
                    left = Rot(x = (idleLeft.x * (1 - e)).toFloat(), z = (lerp(idleLeft.z.toDouble(), 150 - w, e)).toFloat())
                    legR = Rot(x = (-12 * h).toFloat()); legL = Rot(x = (12 * h).toFloat())
                    headX = lerp(headX, -12.0, e)
                }
            }
        }
        return mapOf(
            PartName.HEAD to Rot(x = headX.toFloat(), y = headY.toFloat(), z = headTilt.toFloat()),
            PartName.BODY to Rot(),
            PartName.RIGHT_ARM to right,
            PartName.LEFT_ARM to left,
            // feet stay a little apart through every move
            PartName.RIGHT_LEG to legR.copy(z = (legR.z - LEG_REST).toFloat()),
            PartName.LEFT_LEG to legL.copy(z = (legL.z + LEG_REST).toFloat()),
        )
    }

    /**
     * The cape's swing at time t: x = how far it lifts away from the back (degrees, more = further out),
     * z = a small side-to-side sway. Standing it hangs a little out and breathes; hops and cheers
     * flick it up, dancing swings it, sitting lays it back.
     */
    fun cape(t: Double, action: Action?, start: Double?, reduced: Boolean = false): Rot {
        val idle = if (reduced) 0.0 else 2.5 * sin(t * 1.1) + 1.2 * sin(t * 2.3)
        var x = CAPE_REST + idle
        var z = if (reduced) 0.0 else 1.5 * sin(t * 0.8)
        val tw = if (action != null && start != null) t - start else -1.0
        if (action != null && tw in 0.0..action.seconds) {
            val e = envelope(action, tw)
            when (action) {
                Action.HOP -> x += 22 * hopHeight(tw, 0.6)
                Action.CHEER -> x += 26 * hopHeight(tw, 0.9)
                Action.DANCE -> { x += 10 * e + 8 * abs(sin(2 * PI * 2 * tw)) * e; z += 9 * sin(PI * tw) * e }
                Action.SIT -> x = lerp(x, 34.0, e)
                Action.SWORD -> x += 14 * strike(tw)
                Action.STRETCH -> x += 4 * e
                Action.WAVE, Action.LOOK -> {}
            }
        }
        return Rot(x = x.toFloat(), z = z.toFloat())
    }

    /** ความสูงของการกระโดด 0..1 (โค้งละ period วินาที) */
    private fun hopHeight(tw: Double, period: Double) = abs(sin(PI * tw / period)).coerceIn(0.0, 1.0)

    /** แรงฟันดาบ 0..1: สูงสุดตอนฟันลง */
    private fun strike(tw: Double) = when {
        tw < 0.4 -> 0.0
        tw < 0.6 -> smooth((tw - 0.4) / 0.2)
        tw < 1.1 -> 1.0
        else -> 1 - smooth((tw - 1.1) / 0.4)
    }

    /** ยกทั้งตัวขึ้น (หน่วยพิกเซลของโมเดล) ตอนกระโดด/นั่ง */
    fun lift(t: Double, action: Action?, start: Double?): Float = root(t, action, start).lift

    /** การขยับทั้งตัวตอนเวลา t */
    fun root(t: Double, action: Action?, start: Double?): Root {
        if (action == null || start == null) return Root()
        val tw = t - start
        if (tw !in 0.0..action.seconds) return Root()
        val e = envelope(action, tw)
        return when (action) {
            Action.HOP -> Root(lift = (3.5 * hopHeight(tw, 0.6)).toFloat())
            Action.CHEER -> Root(lift = (4.0 * hopHeight(tw, 0.9)).toFloat())
            Action.DANCE -> Root(lift = (1.2 * abs(sin(2 * PI * 2 * tw)) * e).toFloat(), yaw = (16 * sin(PI * tw) * e).toFloat())
            Action.SIT -> Root(lift = (-10 * e).toFloat())
            Action.STRETCH -> Root(lift = (0.7 * e).toFloat())
            Action.SWORD -> Root(yaw = (when {
                tw < 0.4 -> -18 * smooth(tw / 0.4)
                tw < 0.6 -> lerp(-18.0, 22.0, smooth((tw - 0.4) / 0.2))
                tw < 1.1 -> 22.0
                else -> 22 * (1 - smooth((tw - 1.1) / 0.4))
            }).toFloat())
            else -> Root()
        }
    }
}
