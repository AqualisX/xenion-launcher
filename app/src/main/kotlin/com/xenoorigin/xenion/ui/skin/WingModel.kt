package com.xenoorigin.xenion.ui.skin

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.sin

/**
 * The vampire wings from the Shop. Their shape comes from res/raw/vampire_wings.txt and their picture
 * from wings_vampire.png (1024×512); tools/make-vampire-wings.py writes both, and the same files for
 * the client mod (Wings.java), so the launcher and the game always match.
 *
 * The file has the curved skin and round bones as quads ("quad", with smooth normals), the glowing
 * rim ("glow") and points on the skin's edge where the aura's mist drips from ("edge").
 */
object WingModel {
    const val ITEM = "vampire_wings"
    const val TEX_W = 1024f
    const val TEX_H = 512f

    /** Floats per vertex in [Piece.solid] and [Piece.glow]: x y z (model px), u v (0..1), shade. */
    const val FLOATS = 6

    enum class Motion { FLAP_RIGHT, FLAP_LEFT }

    /**
     * One wing, in the body's model space (px, y up from the feet, front +z): two triangles a quad,
     * ready to draw; [pivot] is the point it swings round; [edges] where the mist drips from.
     */
    class Piece(val motion: Motion, val pivot: Vec3, val solid: FloatArray, val glow: FloatArray, val edges: List<Vec3>) {
        val solidCount get() = solid.size / FLOATS
        val glowCount get() = glow.size / FLOATS
    }

    /** Light from above, a little in front: both sides of the skin are lit the same (it's thin). */
    private val light = Vec3(0.25f, 0.85f, 0.46f).let { val l = sqrt(it.x * it.x + it.y * it.y + it.z * it.z); Vec3(it.x / l, it.y / l, it.z / l) }

    /** How bright a surface with normal [n] is: never darker than 0.45. */
    fun shade(n: Vec3): Float {
        val l = sqrt(n.x * n.x + n.y * n.y + n.z * n.z)
        if (l < 1e-6f) return 0.8f
        return 0.45f + 0.55f * abs((n.x * light.x + n.y * light.y + n.z * light.z) / l)
    }

    /** Reads vampire_wings.txt. Lines it doesn't know, and quads before the first piece, are skipped. */
    fun parse(text: String): List<Piece> {
        val out = ArrayList<Piece>()
        var motion: Motion? = null
        var pivot = Vec3(0f, 0f, 0f)
        var solid = ArrayList<Float>(); var glow = ArrayList<Float>(); var edges = ArrayList<Vec3>()
        fun finish() {
            motion?.let { out += Piece(it, pivot, solid.toFloatArray(), glow.toFloatArray(), edges) }
            solid = ArrayList(); glow = ArrayList(); edges = ArrayList()
        }
        for (line in text.lineSequence()) {
            val p = line.trim().split(Regex("\\s+"))
            val n = p.drop(1).map { it.toFloatOrNull() }
            when (p[0]) {
                "piece" -> {
                    finish()
                    motion = null
                    if (p.size < 9 || p[1] != ITEM) continue
                    motion = runCatching { Motion.valueOf(p[3]) }.getOrNull() ?: continue
                    pivot = Vec3(p[6].toFloat(), p[7].toFloat(), p[8].toFloat())
                }
                "quad", "glow" -> {
                    if (motion == null || p.size < 21 || n.take(20).any { it == null }) continue
                    val c = List(4) { Vec3(n[it * 3]!!, n[it * 3 + 1]!!, n[it * 3 + 2]!!) }
                    val uv = List(4) { n[12 + it * 2]!! / TEX_W to n[13 + it * 2]!! / TEX_H }
                    val glowing = p[0] == "glow"
                    val shades = if (glowing) List(4) { 1f }
                    else if (p.size >= 33 && n.subList(20, 32).none { it == null }) List(4) { shade(Vec3(n[20 + it * 3]!!, n[21 + it * 3]!!, n[22 + it * 3]!!)) }
                    else List(4) { shade(normal(c)) }
                    val to = if (glowing) glow else solid
                    for (k in intArrayOf(0, 1, 2, 0, 2, 3)) {
                        to += c[k].x; to += c[k].y; to += c[k].z; to += uv[k].first; to += uv[k].second; to += shades[k]
                    }
                }
                "edge" -> {
                    if (motion == null || p.size < 4 || n.take(3).any { it == null }) continue
                    edges += Vec3(n[0]!!, n[1]!!, n[2]!!)
                }
            }
        }
        finish()
        return out
    }

    private fun normal(c: List<Vec3>): Vec3 {
        val ax = c[2].x - c[0].x; val ay = c[2].y - c[0].y; val az = c[2].z - c[0].z
        val bx = c[3].x - c[1].x; val by = c[3].y - c[1].y; val bz = c[3].z - c[1].z
        return Vec3(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx)
    }

    /**
     * How far back the wing is swept (degrees): a slow beat of 22 ± 12, held at 22 with reduced motion.
     * The right wing turns one way round y and the left the other.
     */
    fun angle(m: Motion, t: Double, reduced: Boolean): Float {
        val a = 22f + if (reduced) 0f else 12f * sin(t * 2.2).toFloat()
        return if (m == Motion.FLAP_RIGHT) -a else a
    }

    /** The wing's own swing round its pivot at [t] seconds. */
    fun motion(p: Piece, t: Double, reduced: Boolean): Mat4 {
        val v = p.pivot
        return Mat4.translate(v.x, v.y, v.z) * Mat4.rotY(angle(p.motion, t, reduced)) * Mat4.translate(-v.x, -v.y, -v.z)
    }
}
