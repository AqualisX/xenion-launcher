package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** มุมหมุน (องศา) รอบจุดหมุนของแต่ละส่วน ลำดับ: z แล้ว x แล้ว y */
data class Rot(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

/** The whole body: lifted and moved sideways (model pixels), and turned (degrees). */
data class Root(val lift: Float = 0f, val yaw: Float = 0f, val side: Float = 0f)

/**
 * The standing pose, as made in the pose editor (tools/pose-editor) and saved as aqualis-pose.json:
 * each part's angle at rest (degrees, same order as [Rot]), the whole body's turn, and how much the
 * idle motion moves (degrees): breath = arms in and out, sway = arms forward and back,
 * headNod / headTurn = the head.
 */
data class Stand(
    val head: Rot = Rot(), val body: Rot = Rot(),
    val rightArm: Rot = Rot(), val leftArm: Rot = Rot(),
    val rightLeg: Rot = Rot(), val leftLeg: Rot = Rot(),
    val turn: Float = 0f,
    val breath: Float = 2f, val sway: Float = 3f, val headNod: Float = 3f, val headTurn: Float = 6f,
)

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
    /** The main stand (aqualis-pose_1_1.json, Dec 2026): standing straight, arms close to the sides, held still. */
    val STAND = Stand(
        head = Rot(x = 5f, y = 0f, z = 0f),
        rightArm = Rot(x = 1f, y = -43f, z = -5f),
        leftArm = Rot(x = 1f, y = 43f, z = 5f),
        rightLeg = Rot(x = 0f, y = -24.5f, z = -1f),
        leftLeg = Rot(x = 0f, y = 24.5f, z = 1f),
        breath = 0f, sway = 0f, headNod = 0f, headTurn = 0f,
    )
    /** The second stand (aqualis-pose_1.json, Dec 2026): left arm raised, head tilted. */
    val STAND_2 = Stand(
        head = Rot(x = 7.7f, y = 25.5f, z = 0f),
        body = Rot(x = 0.1f, y = 0f, z = -1.2f),
        rightArm = Rot(x = -10f, y = -144f, z = 10f),
        leftArm = Rot(x = -117.8f, y = 22f, z = -63.2f),
        rightLeg = Rot(x = 4.5f, y = -27f, z = -12.4f),
        leftLeg = Rot(x = 0.8f, y = 17f, z = 6.2f),
        turn = -18f,
        breath = 1f, sway = 3f, headNod = 3f, headTurn = 6f,
    )
    /** Stands 3 and 4 (aqualis-pose_1_2, _1_3.json): held still, without breathing or sway. */
    private val STILL = Stand(rightLeg = Rot(1f, -24.5f, -1f), leftLeg = Rot(1f, 24.5f, 1f), breath = 0f, sway = 0f, headNod = 0f, headTurn = 0f)
    /** Hands behind the back, looking down. */
    val STAND_3 = STILL.copy(head = Rot(27f, 0f, 0f), rightArm = Rot(41.5f, -43f, -5f), leftArm = Rot(41.5f, 43f, 5f))
    /** Hands behind the back, the left hand out and a look to the side. */
    val STAND_4 = STILL.copy(head = Rot(16.4f, 22.8f, 0f), rightArm = Rot(41.5f, -43f, -5f), leftArm = Rot(10f, 49.5f, 32.5f))
    /** The stands to pick from in Cosmetics, or to switch between at random (see [StandCycle]). */
    val STANDS = listOf(STAND, STAND_2, STAND_3, STAND_4)

    /** Part of the way from stand [a] to stand [b] (k = 0 → a, 1 → b). */
    fun blend(a: Stand, b: Stand, k: Float): Stand {
        if (k <= 0f) return a
        if (k >= 1f) return b
        fun f(x: Float, y: Float) = x + (y - x) * k
        fun r(x: Rot, y: Rot) = Rot(f(x.x, y.x), f(x.y, y.y), f(x.z, y.z))
        return Stand(
            r(a.head, b.head), r(a.body, b.body), r(a.rightArm, b.rightArm), r(a.leftArm, b.leftArm),
            r(a.rightLeg, b.rightLeg), r(a.leftLeg, b.leftLeg), f(a.turn, b.turn),
            f(a.breath, b.breath), f(a.sway, b.sway), f(a.headNod, b.headNod), f(a.headTurn, b.headTurn),
        )
    }

    /** How far the cape hangs out from the back when standing still (degrees). */
    const val CAPE_REST = 7.0

    /** ท่าที่ให้เลือกในหน้า Home (ตามลำดับที่แสดง) */
    val PICKABLE = listOf(Action.WAVE, Action.DANCE, Action.SIT, Action.SWORD, Action.STRETCH, Action.LOOK, Action.CHEER)
    /** Moves never start on their own on Home (the user asked): only a tap or a button plays one. */
    const val AUTO_MOVES = false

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

    fun at(t: Double, action: Action?, start: Double?, reduced: Boolean = false, stand: Stand = STAND): Map<PartName, Rot> {
        // ลดการเคลื่อนไหว: ยืนนิ่ง (ไม่หายใจ ไม่แกว่ง) แต่ยังทำท่าได้เมื่อผู้ใช้แตะเอง
        val breath = if (reduced) 0.0 else stand.breath * sin(t * 1.6)
        val sway = if (reduced) 0.0 else stand.sway * sin(t * 0.8)
        val idleRight = stand.rightArm.let { Rot(x = (it.x + sway).toFloat(), y = it.y, z = (it.z - breath).toFloat()) }
        val idleLeft = stand.leftArm.let { Rot(x = (it.x - sway).toFloat(), y = it.y, z = (it.z + breath).toFloat()) }

        var right = idleRight
        var left = idleLeft
        var headX = if (reduced) 0.0 else stand.headNod * sin(t * 0.7)
        var headY = if (reduced) 0.0 else stand.headTurn * sin(t * 0.4)
        var headTilt = 0.0
        var legR = Rot(); var legL = Rot()
        // how far the move has taken over (0 = standing, 1 = fully in the move)
        var e = 0.0
        var movesRight = false; var movesLeft = false; var movesLegs = false
        val tw = if (action != null && start != null) t - start else -1.0
        if (action != null && tw in 0.0..action.seconds) {
            e = envelope(action, tw)
            movesRight = action != Action.LOOK
            movesLeft = action != Action.LOOK && action != Action.WAVE
            movesLegs = action in setOf(Action.HOP, Action.DANCE, Action.SIT, Action.SWORD, Action.CHEER)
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
                    right = Rot(x = lerp(idleRight.x.toDouble(), -10.0, e).toFloat(), z = (lerp(idleRight.z.toDouble(), -(20 + 130 * max(0.0, s)), e)).toFloat())
                    left = Rot(x = lerp(idleLeft.x.toDouble(), -10.0, e).toFloat(), z = (lerp(idleLeft.z.toDouble(), 20 + 130 * max(0.0, -s), e)).toFloat())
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
                    left = Rot(x = lerp(idleLeft.x.toDouble(), 14.0, e).toFloat(), z = (idleLeft.z * (1 - e) + 12 * e).toFloat())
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
        // a limb the move uses lets go of its stand twist; legs ease from the stand into the move
        val k = (1 - e).toFloat()
        if (movesRight) right = right.copy(y = idleRight.y * k)
        if (movesLeft) left = left.copy(y = idleLeft.y * k)
        fun leg(move: Rot, rest: Rot) = if (movesLegs) Rot(move.x + rest.x * k, move.y + rest.y * k, move.z + rest.z * k) else rest
        val h = stand.head
        return mapOf(
            PartName.HEAD to Rot(x = h.x + headX.toFloat(), y = h.y + headY.toFloat(), z = h.z + headTilt.toFloat()),
            PartName.BODY to stand.body,
            PartName.RIGHT_ARM to right,
            PartName.LEFT_ARM to left,
            PartName.RIGHT_LEG to leg(legR, stand.rightLeg),
            PartName.LEFT_LEG to leg(legL, stand.leftLeg),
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
    fun root(t: Double, action: Action?, start: Double?, stand: Stand = STAND): Root {
        val m = move(t, action, start)
        return m.copy(yaw = m.yaw + stand.turn)
    }

    private fun move(t: Double, action: Action?, start: Double?): Root {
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

/**
 * Picks which stand the Home figure holds: one at random to start, kept for HOLD_MIN..HOLD_MAX
 * seconds, then an easy SWITCH-second blend into a different one. It waits while a move plays
 * ([busy]) and never changes with reduced motion on. A [pinned] stand (picked in Cosmetics)
 * replaces the random switching. Call [at] from one thread only.
 */
class StandCycle(private val random: Random, private val stands: List<Stand> = Pose.STANDS) {
    private var current = random.nextInt(stands.size)
    private var next = current
    private var holdUntil = Double.NaN
    private var switchStart = Double.NaN

    fun at(t: Double, busy: Boolean = false, reduced: Boolean = false, pinned: Int? = null): Stand {
        val pin = pinned?.takeIf { it in stands.indices }
        if (holdUntil.isNaN()) holdUntil = t + hold()
        // a stand the user picked: ease into it now (after any blend already under way), then keep it
        if (pin != null && switchStart.isNaN() && current != pin) { next = pin; switchStart = t }
        if (!switchStart.isNaN()) {
            val x = ((t - switchStart) / SWITCH).coerceIn(0.0, 1.0)
            if (x >= 1.0) {
                current = next; switchStart = Double.NaN; holdUntil = t + hold()
            } else {
                return Pose.blend(stands[current], stands[next], (x * x * (3 - 2 * x)).toFloat())
            }
        }
        if (pin == null && stands.size > 1 && !busy && !reduced && t >= holdUntil) {
            next = (current + 1 + random.nextInt(stands.size - 1)) % stands.size
            switchStart = t
        }
        if (busy || reduced) holdUntil = maxOf(holdUntil, t + HOLD_MIN / 2)
        return stands[current]
    }

    private fun hold() = HOLD_MIN + random.nextDouble() * (HOLD_MAX - HOLD_MIN)

    companion object {
        const val HOLD_MIN = 10.0
        const val HOLD_MAX = 20.0
        const val SWITCH = 1.8
    }
}
