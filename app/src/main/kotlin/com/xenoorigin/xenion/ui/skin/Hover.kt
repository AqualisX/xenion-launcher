package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * How a player in the air is doing (see [com.xenoorigin.xenion.ui.world.Flyer]): [air] 0 on the ground to 1 floating,
 * [rush] how hard they fly head first, [lift] 1 while they shoot up and -1 while they come down, [lean] forward and
 * [roll] sideways (degrees, round the middle of the body), [squash] how tall they are for a moment (1 = as always).
 */
class Air(val air: Float, val rush: Float = 0f, val lift: Float = 0f, val lean: Float = 0f, val roll: Float = 0f, val squash: Float = 1f)

/**
 * What a body does with nothing under its feet. Nothing in it moves together: the trunk drifts first, arms and legs
 * follow late, each at a pace of its own, and now and then the legs paddle a little. Worked out from the time alone.
 */
object Hover {
    /** The middle of the body above the feet: what a floating player turns round. */
    const val MIDDLE = 17f

    /** The trunk: up and down and a little sideways (model pixels), and turned (degrees). */
    class Sway(val x: Float, val y: Float, val lean: Float, val yaw: Float, val roll: Float)

    fun sway(t: Double, a: Air): Sway {
        val k = a.air * (1f - 0.75f * a.rush)
        return Sway(
            (1.3 * drift(t * 0.27, 1) * k).toFloat(), ((1.5 * sin(t * 1.15) + 0.9 * drift(t * 0.41, 2)) * k).toFloat(),
            ((-7.0 + 6.0 * drift(t * 0.31, 3) + 2.0 * sin(t * 1.15 - 0.9)) * k).toFloat(), (7.0 * drift(t * 0.23, 4) * k).toFloat(), (5.5 * drift(t * 0.29, 5) * k).toFloat(),
        )
    }

    /** [ground] on the ground, floating in the air, stretched out while rushing, and everything between. */
    fun over(ground: Map<PartName, Rot>, t: Double, a: Air): Map<PartName, Rot> {
        if (a.air <= 0f) return ground
        val float = floating(t, a.lift); val fly = if (a.rush > 0f) flying(t) else float
        return ground.mapValues { (p, g) -> mix(g, mix(float.getValue(p), fly.getValue(p), a.rush), a.air) }
    }

    private fun floating(t: Double, lift: Float): Map<PartName, Rot> {
        // the legs paddle for a while, then hang still again
        val paddle = (0.35 + 0.65 * smooth(0.5 + 0.9 * drift(t * 0.17, 6))) * 11 * sin(t * 1.9 + 0.5 * drift(t * 0.3, 7))
        val up = maxOf(0f, lift).toDouble(); val down = maxOf(0f, -lift).toDouble()
        // going up the arms are pressed to the sides, coming down they float up
        val open = 24 - 14 * up + 58 * down
        return mapOf(
            PartName.HEAD to rot(-3 + 5 * drift(t * 0.33, 8) - 20 * up + 22 * down, 11 * drift(t * 0.26, 9), 4 * drift(t * 0.22, 10)),
            PartName.BODY to rot(1.5 * drift(t * 0.3, 11), 0.0, 0.0),
            PartName.RIGHT_ARM to rot(-9 + 11 * drift(t * 0.37, 12) + 4 * sin(t * 1.15 - 1.3) + 22 * up, 0.0, -(open + 7 * sin(t * 1.15 - 1.0) + 7 * drift(t * 0.31, 13))),
            PartName.LEFT_ARM to rot(-13 + 11 * drift(t * 0.34, 14) + 4 * sin(t * 1.15 - 1.7) + 22 * up, 0.0, open + 3 + 7 * sin(t * 1.15 - 1.4) + 7 * drift(t * 0.28, 15)),
            PartName.RIGHT_LEG to rot(-26 + paddle * (1 - up) + 4 * drift(t * 0.4, 16) + 22 * up, 0.0, -(4.5 + 2 * drift(t * 0.25, 17))),
            PartName.LEFT_LEG to rot(9 - paddle * (1 - up) + 4 * drift(t * 0.36, 18) - 3 * up, 0.0, 4.5 + 2 * drift(t * 0.21, 19)),
        )
    }

    /** Head first, one fist out in front, the other arm along the side, the legs trailing behind. */
    private fun flying(t: Double): Map<PartName, Rot> {
        val shake = sin(t * 23.0)
        return mapOf(
            PartName.HEAD to rot(-52.0, 0.0, 0.0), PartName.BODY to rot(0.0, 0.0, 0.0),
            PartName.RIGHT_ARM to rot(-172 + 1.5 * shake, 0.0, 4.0), PartName.LEFT_ARM to rot(16 - 2 * shake, 0.0, 9.0),
            PartName.RIGHT_LEG to rot(9 + 4 * sin(t * 14.0), 0.0, -2.0), PartName.LEFT_LEG to rot(3 - 4 * sin(t * 14.0), 0.0, 2.0),
        )
    }

    /** How the cape hangs in the air: it wafts, streams behind while rushing, is pressed down going up and blown up coming down. */
    fun cape(ground: Rot, t: Double, a: Air): Rot {
        if (a.air <= 0f) return ground
        val waft = rot(20 + 7 * sin(t * 0.95) + 6 * drift(t * 0.43, 20), 0.0, 4 * drift(t * 0.31, 21))
        val stream = rot(9 + 4 * sin(t * 17.0) + 2 * sin(t * 29.0), 0.0, 1.5 * sin(t * 11.0))
        val up = rot(5 + 2 * abs(sin(t * 12.0)), 0.0, 0.0); val down = rot(74 + 7 * sin(t * 13.0), 0.0, 3 * sin(t * 7.0))
        val air = mix(mix(waft, up, maxOf(0f, a.lift)), down, maxOf(0f, -a.lift))
        return mix(ground, mix(air, stream, a.rush), a.air)
    }

    private fun rot(x: Double, y: Double, z: Double) = Rot(x.toFloat(), y.toFloat(), z.toFloat())
    private fun mix(a: Rot, b: Rot, k: Float) = if (k <= 0f) a else if (k >= 1f) b else Rot(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k, a.z + (b.z - a.z) * k)
    private fun smooth(x: Double): Double { val c = x.coerceIn(0.0, 1.0); return c * c * (3 - 2 * c) }

    /** Slow smooth noise, about -1..1: never the same twice, and without a beat. */
    private fun drift(x: Double, seed: Int): Double {
        val n = floor(x * PI).toLong(); val f = x * PI - n
        val a = dice(n, seed) * 2 - 1; val b = dice(n + 1, seed) * 2 - 1
        return a + (b - a) * (f * f * f * (f * (f * 6 - 15) + 10))
    }
    private fun dice(n: Long, seed: Int): Double {
        var h = n * -7046029254386353131L + (seed + 50) * 1609587929392839161L
        h = (h xor (h ushr 32)) * -4417276706812531889L; h = h xor (h ushr 29)
        return (h and 0xFFFFFF).toDouble() / 0xFFFFFF
    }
}
