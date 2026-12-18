package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The vampire wings' aura, the same as in game (WingAura.java): red and dark mist dripping off the
 * skin's scalloped edges and drifting down, and two bats circling the wings. Drawn with the gloves'
 * aura shader (soft mist, bat pictures). Worked out from the time only; with reduced motion it holds still.
 *
 * Mist rides its wing (worked out with the wing's swing), bats circle the body; both are returned as
 * [GloveAura.Bit]s on the body, in model px.
 */
object WingAura {
    const val MIST = 18
    const val BATS = 2

    // the same seeds as the game: java.util.Random(23)
    private val seeds: List<FloatArray> = java.util.Random(23).let { r ->
        List(2 * MIST) {
            floatArrayOf(r.nextFloat(), r.nextFloat(), 0.22f + r.nextFloat() * 0.18f, 0.9f + r.nextFloat() * 1.1f,
                if (r.nextFloat() < 0.25f) 1f else 0f, r.nextFloat() * 2f - 1f)
        }
    }

    /** Everything to draw at [t] seconds; bats first. [swing] gives each wing's swing (see WingModel.motion). */
    fun at(t: Double, pieces: List<WingModel.Piece>, reduced: Boolean, swing: (WingModel.Piece) -> Mat4): List<GloveAura.Bit> {
        val time = if (reduced) 1.0 else t
        val out = ArrayList<GloveAura.Bit>(BATS + 2 * MIST)
        for (i in 0 until BATS) {
            val a = time * (0.85 + 0.2 * i) + i * PI
            val r = 0.95f + 0.2f * i
            // the game's numbers are blocks behind the back (y down): here model px, y up, back -z
            val x = cos(a).toFloat() * r * 16f
            val z = -(0.45f + sin(a).toFloat() * r * 0.75f) * 16f
            val y = 24f - (-0.15f - 0.2f * i + 0.08f * sin(time * 2.6 + i).toFloat()) * 16f
            val frame = floor(time * 8 + i).toInt() and 1
            out += GloveAura.Bit(GloveAura.Kind.BAT, PartName.BODY, Vec3(x, y, z), 1.4f - 0.15f * i, 1f, 1f, 1f, 1f, frame)
        }
        for ((w, piece) in pieces.take(2).withIndex()) {
            val e = piece.edges
            if (e.isEmpty()) continue
            val m = swing(piece)
            for (i in 0 until MIST) {
                val s = seeds[w * MIST + i]
                val life = ((s[1] + time * s[2]) % 1.0).toFloat()
                val k = minOf(e.size - 1, (s[0] * e.size).toInt())
                val fade = sin(PI * life).toFloat()
                val p = Vec3(e[k].x + s[5] * 1.28f * life, e[k].y - 6.08f * life, e[k].z - 1.6f * life)
                val c = m.transform(p).let { Vec3(it[0], it[1], it[2]) }
                val size = s[3] * (1.0f + 1.6f * life)
                out += if (s[4] > 0.5f) GloveAura.Bit(GloveAura.Kind.MIST, PartName.BODY, c, size, 0.35f, 0f, 0.06f, 0.42f * fade)
                else GloveAura.Bit(GloveAura.Kind.MIST, PartName.BODY, c, size, 0.95f, 0.08f, 0.20f, 0.45f * fade)
            }
        }
        return out
    }
}
