package com.xenoorigin.xenion.ui.skin

import com.xenoorigin.xenion.shared.AuraMath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The vampire gloves' aura: red and dark mist curling round each hand, a few rising sparks, and
 * small bats circling the player. Worked out from the time only (no state), so every frame is cheap
 * and the same seed always looks the same. With reduced motion everything holds still.
 *
 * Positions are model pixels: mist and sparks in the arm's own space (they turn with the hand),
 * bats around the body.
 */
object GloveAura {
    enum class Kind { MIST, SPARK, BAT }

    /** [arm] = which arm it follows (null = the body); [size] = half the width, in model pixels; [frame] = bat wings up (0) or down (1). */
    class Bit(val kind: Kind, val arm: PartName?, val at: Vec3, val size: Float,
              val r: Float, val g: Float, val b: Float, val a: Float, val frame: Int = 0)

    const val MIST = 26
    const val SPARKS = 7
    const val BATS = 3

    private class Seed(val angle: Float, val radius: Float, val y: Float, val spin: Float, val rise: Float, val size: Float, val dark: Boolean, val life: Float)

    private val seeds: List<Seed> = kotlin.random.Random(7).let { r ->
        List(2 * (MIST + SPARKS)) {
            Seed(r.nextFloat() * 2f * PI.toFloat(), 2.2f + r.nextFloat() * 2.4f, r.nextFloat() * 8f, 0.5f + r.nextFloat() * 0.7f,
                0.8f + r.nextFloat() * 0.9f, 0.9f + r.nextFloat() * 1.4f, r.nextFloat() < 0.3f, 2.5f + r.nextFloat() * 1.5f)
        }
    }

    /** Everything to draw at time [t] seconds. [aw] = arm width (4 or 3). */
    fun at(t: Double, aw: Float, reduced: Boolean): List<Bit> {
        val time = if (reduced) 0.0 else t
        val out = ArrayList<Bit>(BATS + 2 * (MIST + SPARKS))
        // bats first: they are solid and drawn before the see-through mist
        for (i in 0 until BATS) {
            val a = (time * (0.7 + 0.12 * i) + i * 2.1).toFloat()
            val r = 11.5f + 1.5f * i
            val y = 15f + 3f * i + 1.2f * sin((time * 2.3 + i).toFloat())
            val frame = if (reduced) 0 else floor(time * 8 + i).toInt() and 1
            out += Bit(Kind.BAT, null, Vec3(cos(a) * r, y, sin(a) * r), 1.5f - 0.2f * i, 1f, 1f, 1f, 1f, frame)
        }
        for ((side, arm) in listOf(-1f to PartName.RIGHT_ARM, 1f to PartName.LEFT_ARM)) {
            val cx = side * (4f + aw / 2f)
            val base = if (arm == PartName.RIGHT_ARM) 0 else MIST + SPARKS
            for (i in 0 until MIST + SPARKS) {
                val s = seeds[base + i]
                val spark = i >= MIST
                val a = s.angle + (time * s.spin).toFloat()
                val climb = ((s.y + time * s.rise * (if (spark) 2.2 else 1.0)) % 8.0).toFloat()   // 0..8 px up the hand, then again
                val fade = sin(PI.toFloat() * climb / 8f)                                         // soft in at the bottom, out at the top
                val p = Vec3(cx + cos(a) * s.radius, 10.5f + climb, sin(a) * s.radius)
                out += if (spark) Bit(Kind.SPARK, arm, p, 0.22f, 1f, if (s.dark) 0.55f else 0.24f, if (s.dark) 0.6f else 0.31f, 0.9f * fade)
                else if (s.dark) Bit(Kind.MIST, arm, p, s.size, 0.27f, 0f, 0.05f, 0.38f * fade)
                else Bit(Kind.MIST, arm, p, s.size, 0.75f, 0.05f, 0.14f, 0.34f * fade)
            }
        }
        return out
    }

    /** Floats per vertex in [vertices]: clip x y z w, u v, r g b a, kind. */
    const val FLOATS = 11

    /**
     * Writes each bit as two triangles that face the camera, ready to draw: [camera] takes model
     * pixels to the camera's space, [arms] does the same for each arm, [lens] is the projection.
     * Returns how many floats it wrote.
     */
    fun vertices(bits: List<Bit>, lens: Mat4, camera: Mat4, arms: Map<PartName, Mat4>, out: FloatArray): Int {
        var i = 0
        for (b in bits) {
            val c = (b.arm?.let { arms[it] } ?: camera).transform(b.at)
            val bat = b.kind == Kind.BAT
            val kind = when (b.kind) { Kind.MIST -> 0f; Kind.SPARK -> 1f; Kind.BAT -> 2f }
            // a bat is twice as wide as it is tall; its picture is one of two 16×8 frames in the gloves texture
            val hw = if (bat) b.size * 2f else b.size
            val hh = b.size
            val u0 = if (bat) b.frame * 16f / 64f else 0f
            val u1 = if (bat) (b.frame + 1) * 16f / 64f else 1f
            val v0 = if (bat) 20f / 32f else 0f
            val v1 = if (bat) 28f / 32f else 1f
            for (k in intArrayOf(0, 1, 2, 0, 2, 3)) {
                val sx = if (k == 0 || k == 3) -1f else 1f
                val sy = if (k == 0 || k == 1) 1f else -1f
                val p = lens.transform(Vec3(c[0] + sx * hw, c[1] + sy * hh, c[2]))
                out[i++] = p[0]; out[i++] = p[1]; out[i++] = p[2]; out[i++] = p[3]
                out[i++] = if (sx < 0) u0 else u1; out[i++] = if (sy > 0) v0 else v1
                out[i++] = b.r; out[i++] = b.g; out[i++] = b.b; out[i++] = b.a; out[i++] = kind
            }
        }
        return i
    }

    /** Like [vertices], for the [n] things of a Shop aura that [com.xenoorigin.xenion.shared.AuraMath] wrote into [bits]. */
    fun sprites(bits: FloatArray, n: Int, lens: Mat4, camera: Mat4, out: FloatArray): Int {
        var i = 0
        for (b in 0 until n) {
            val o = b * AuraMath.STRIDE
            val glow = bits[o].toInt() == AuraMath.GLOW
            val c = camera.transform(Vec3(bits[o + 1], bits[o + 2], bits[o + 3]))
            val hw = bits[o + 4]; val hh = bits[o + 5]; val co = cos(bits[o + 6]); val si = sin(bits[o + 6])
            val uv = if (glow) WHOLE else UV[bits[o].toInt()]
            for (k in CORNERS) {
                val sx = if (k == 0 || k == 3) -hw else hw
                val sy = if (k == 0 || k == 1) hh else -hh
                val p = lens.transform(Vec3(c[0] + sx * co - sy * si, c[1] + sx * si + sy * co, c[2]))
                out[i++] = p[0]; out[i++] = p[1]; out[i++] = p[2]; out[i++] = p[3]
                out[i++] = if (sx < 0) uv[0] else uv[2]; out[i++] = if (sy > 0) uv[1] else uv[3]
                for (x in 7..10) out[i++] = bits[o + x]
                out[i++] = if (glow) 0f else 3f
            }
        }
        return i
    }
    private val CORNERS = intArrayOf(0, 1, 2, 0, 2, 3)
    private val WHOLE = floatArrayOf(0f, 0f, 1f, 1f)
    private val UV = Array(AuraMath.FLY + 1) { AuraMath.uv(it) }
}
