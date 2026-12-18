package com.xenoorigin.xenion.ui.skin

import kotlin.math.sin

/**
 * The vampire wings from the Shop. Their boxes come from res/raw/vampire_wings.txt and their colours
 * from wings_vampire.png (128×64, eight 32×32 swatches); tools/make-vampire-wings.py writes both, and
 * the same files for the client mod (Wings.java), so the launcher and the game always match.
 */
object WingModel {
    const val ITEM = "vampire_wings"
    const val TEX_W = 128f
    const val TEX_H = 64f

    enum class Motion { FLAP_RIGHT, FLAP_LEFT }

    /** One wing: its boxes as a [Part] following the body, and the point it swings round. */
    class Piece(val motion: Motion, val pivot: Vec3, val part: Part)

    /** Top-left of a swatch's box net (1 px inside the swatch). */
    fun uv(swatch: Int): Pair<Float, Float> = ((swatch % 4) * 32 + 1f) to ((swatch / 4) * 32 + 1f)

    /** Reads vampire_wings.txt. Lines it doesn't know, and boxes before the first piece, are skipped. */
    fun parse(text: String): List<Piece> {
        val bodyPivot = SkinModel.classic().parts.first { it.name == PartName.BODY }.pivot
        val out = ArrayList<Piece>()
        var motion: Motion? = null
        var pivot = Vec3(0f, 0f, 0f)
        val faces = ArrayList<Face>()
        fun finish() { motion?.let { out += Piece(it, pivot, Part(PartName.BODY, bodyPivot, ArrayList(faces), emptyList())) }; faces.clear() }
        for (line in text.lineSequence()) {
            val p = line.trim().split(Regex("\\s+"))
            val n = p.drop(1).map { it.toFloatOrNull() }
            when (p[0]) {
                "piece" -> {
                    if (p.size < 9 || p[1] != ITEM) continue
                    val m = runCatching { Motion.valueOf(p[3]) }.getOrNull() ?: continue
                    finish()
                    motion = m
                    pivot = Vec3(p[6].toFloat(), p[7].toFloat(), p[8].toFloat())
                }
                "box" -> {
                    if (motion == null || p.size < 8 || n.take(7).any { it == null }) continue
                    val (x, y, z) = Triple(n[0]!!, n[1]!!, n[2]!!)
                    faces += SkinModel.box(x, y, z, n[3]!!, n[4]!!, n[5]!!, uv(n[6]!!.toInt()), 0f)
                }
                "bone" -> {
                    if (motion == null || p.size < 9 || n.take(8).any { it == null }) continue
                    val len = n[3]!!; val t = n[4]!!; val d = n[5]!!
                    val m = Mat4.translate(n[0]!!, n[1]!!, n[2]!!) * Mat4.rotZ(n[6]!!)
                    faces += SkinModel.box(0f, -t / 2, 0f, len, t, d, uv(n[7]!!.toInt()), 0f).map { f ->
                        f.copy(corners = f.corners.map { c -> m.transform(c).let { Vec3(it[0], it[1], it[2]) } })
                    }
                }
            }
        }
        finish()
        return out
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
