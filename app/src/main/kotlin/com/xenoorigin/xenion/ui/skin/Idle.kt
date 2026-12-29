package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.floor
import kotlin.math.sin

/**
 * What a person does while standing: breathes, shifts weight from one leg to the other, looks at
 * something, looks back. Laid over whatever stand the player holds, so the stand itself stays as it
 * was made. Everything follows from the time alone and never repeats as a loop.
 */
object Idle {
    /** How much of it shows at time [t]: none while a move plays, easing out and back in. */
    fun amount(t: Double, action: Action?, start: Double?): Float {
        if (action == null || start == null) return 1f
        val tw = t - start
        if (tw < 0 || tw > action.seconds) return 1f
        return (1 - minOf(ease(tw / 0.5), ease((action.seconds - tw) / 0.5))).toFloat()
    }

    /** The whole body: over which leg the weight is ([Root.side]) and a slow turn after the head. */
    fun root(t: Double, amount: Float = 1f): Root {
        if (amount <= 0f) return Root()
        return Root(side = (weight(t) * 0.75 * amount).toFloat(), yaw = ((look(t - 0.35, 1.5, 0) * 0.16 + 1.6 * drift(t * 0.13, 4)) * amount).toFloat())
    }

    /** [pose] with the idle motion added. */
    fun over(pose: Map<PartName, Rot>, t: Double, amount: Float = 1f): Map<PartName, Rot> {
        if (amount <= 0f) return pose
        val breath = breath(t); val side = weight(t); val r = root(t, 1f)
        // legs lean back under the hips so the feet stay where they are
        val leg = -Math.toDegrees(asin(r.side / 12.0))
        fun add(p: PartName, x: Double, y: Double, z: Double) = pose.getValue(p).let { Rot(it.x + (x * amount).toFloat(), it.y + (y * amount).toFloat(), it.z + (z * amount).toFloat()) }
        return mapOf(
            PartName.HEAD to add(PartName.HEAD, look(t, 0.9, 1) - 0.8 * breath + 0.7 * drift(t * 0.5, 7), look(t, 0.9, 0) + 0.9 * drift(t * 0.4, 8), -1.5 * side + 1.1 * drift(t * 0.21, 9)),
            PartName.BODY to add(PartName.BODY, 0.55 * breath + 0.5 * drift(t * 0.19, 10), 0.0, 1.3 * side),
            // arms hang from the shoulders: they follow the body late, and lift a little with each breath
            PartName.RIGHT_ARM to add(PartName.RIGHT_ARM, 2.6 * drift(t * 0.33, 11) + 1.2 * weight(t - 0.3), 0.0, -1.3 * breath - 1.0 - 1.4 * weight(t - 0.25)),
            PartName.LEFT_ARM to add(PartName.LEFT_ARM, 2.6 * drift(t * 0.30, 12) - 1.2 * weight(t - 0.3), 0.0, 1.3 * breath + 1.0 - 1.4 * weight(t - 0.25)),
            PartName.RIGHT_LEG to add(PartName.RIGHT_LEG, 0.9 * drift(t * 0.17, 13), -r.yaw.toDouble(), leg),
            PartName.LEFT_LEG to add(PartName.LEFT_LEG, 0.9 * drift(t * 0.15, 14), -r.yaw.toDouble(), leg),
        )
    }

    /** In is quicker than out, and no two breaths are quite as deep. */
    private fun breath(t: Double): Double { val a = t * 2 * PI / 3.9; return sin(a + 0.45 * sin(a)) * (1 + 0.25 * drift(t * 0.11, 3)) }

    /** -1..1: which leg carries the weight. Held for some seconds, then moved over. */
    private fun weight(t: Double): Double = held(t, 7.3, 1.7, 2) { n -> (if (n % 2 == 0L) 1 else -1) * (0.45 + 0.55 * dice(n, 21)) }

    /** Where the head looks (degrees; [axis] 0 = sideways, 1 = up and down), turning over [over] seconds. */
    private fun look(t: Double, over: Double, axis: Int): Double = held(t, 3.4, over, 5) { n ->
        val away = dice(n, 31) > 0.52
        if (axis == 0) (dice(n, 32) * 2 - 1).let { if (away) (if (it < 0) -1 else 1) * (11 + 11 * kotlin.math.abs(it)) else it * 4 }
        else (dice(n, 33) * 2 - 1) * (if (away) 5.0 else 2.0)
    }

    /** A value that keeps still, then eases to the next one: a new [value] about every [each] seconds, moving for [move]. */
    private fun held(t: Double, each: Double, move: Double, seed: Int, value: (Long) -> Double): Double {
        // changes come early or late in their slot, so there is no beat to them
        fun begin(n: Long) = n * each + dice(n, 40 + seed) * (each * 0.45)
        var n = floor(t / each).toLong()
        if (t < begin(n)) n--
        return value(n - 1) + (value(n) - value(n - 1)) * ease((t - begin(n)) / move)
    }

    /** Slow smooth noise, about -1..1. */
    private fun drift(x: Double, seed: Int): Double {
        val n = floor(x).toLong(); val f = x - n
        val a = dice(n, seed) * 2 - 1; val b = dice(n + 1, seed) * 2 - 1
        return a + (b - a) * (f * f * f * (f * (f * 6 - 15) + 10))
    }

    /** The same 0..1 for the same [n] and [seed]. */
    private fun dice(n: Long, seed: Int): Double {
        var h = n * -7046029254386353131L + seed * 1609587929392839161L
        h = (h xor (h ushr 32)) * -4417276706812531889L; h = h xor (h ushr 29)
        return (h and 0xFFFFFF).toDouble() / 0xFFFFFF
    }

    private fun ease(x: Double): Double { val c = x.coerceIn(0.0, 1.0); return c * c * (3 - 2 * c) }
}
