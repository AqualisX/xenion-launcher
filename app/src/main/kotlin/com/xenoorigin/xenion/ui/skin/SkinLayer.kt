package com.xenoorigin.xenion.ui.skin

/**
 * The skin's outer layer (hair, hood, jacket, sleeves) as real little blocks: every drawn pixel stands
 * out from the body with sides of its own, so hair and clothes have depth when you are seen up close.
 */
object SkinLayer {
    /** How far the blocks stand out (model pixels): each a little different, so two that touch never share a plane. */
    private fun out(p: PartName) = when (p) { PartName.HEAD -> 0.95f; PartName.BODY -> 0.60f; PartName.RIGHT_ARM, PartName.LEFT_ARM -> 0.43f; else -> 0.48f }
    /** A block's own sides at the edge of a side of the body sit this much inside the next side's blocks. */
    private const val IN = 0.03f
    private const val INSET = 0.01f
    /** Floats for one corner: x y z, u v, which way it faces (see [SkinRenderer]). */
    const val FLOATS = 6

    /** True where the outer layer's picture has something at pixel (x, y). */
    fun interface Drawn { fun at(x: Int, y: Int): Boolean }

    /**
     * The blocks of [part]'s outer layer as triangles. [drawn] says which pixels of the 64 × 64 skin are
     * there; [code] turns a side into the number the shader reads. Null when nothing is drawn.
     */
    fun build(part: Part, drawn: Drawn, code: (Side) -> Float): FloatArray? {
        val out = out(part.name)
        var data = FloatArray(4096); var n = 0
        fun put(x: Float, y: Float, z: Float, u: Float, v: Float, c: Float) {
            if (n + FLOATS > data.size) data = data.copyOf(data.size * 2)
            data[n++] = x; data[n++] = y; data[n++] = z; data[n++] = u / 64f; data[n++] = v / 64f; data[n++] = c
        }
        fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, u: Float, v: Float, side: Side, u1: Float = u, v1: Float = v) {
            val k = code(side)
            put(a.x, a.y, a.z, u, v, k); put(b.x, b.y, b.z, u1, v, k); put(c.x, c.y, c.z, u1, v1, k)
            put(a.x, a.y, a.z, u, v, k); put(c.x, c.y, c.z, u1, v1, k); put(d.x, d.y, d.z, u, v1, k)
        }
        // each side of the outer layer lies over the same side of the body
        for ((i, f) in part.overlay.withIndex()) {
            val b = part.base[i].corners; val (u0, v0) = f.uv[0]; val (u1, v1) = f.uv[2]
            val w = (u1 - u0).toInt(); val h = (v1 - v0).toInt()
            val away = NORMAL.getValue(f.side)
            fun here(x: Int, y: Int) = x in 0 until w && y in 0 until h && drawn.at(u0.toInt() + x, v0.toInt() + y)
            // a point x across and y down this side, [far] in front of it
            fun at(x: Float, y: Float, far: Float): Vec3 {
                fun m(g: (Vec3) -> Float) = g(b[0]) + (g(b[1]) - g(b[0])) * x / w + (g(b[3]) - g(b[0])) * y / h
                return Vec3(m { it.x } + away.x * far, m { it.y } + away.y * far, m { it.z } + away.z * far)
            }
            // which way "across" and "down" look from outside, for the blocks' own sides
            val beside = across(b[0], b[1]); val down = across(b[0], b[3])
            // at the edge of a side a block reaches out as far as the next side's, so corners close
            val ax = out * w / span(b[0], b[1]); val ay = out * h / span(b[0], b[3])
            fun left(x: Int) = if (x == 0) -ax else x.toFloat()
            fun right(x: Int) = if (x == w - 1) w + ax else x + 1f
            fun top(y: Int) = if (y == 0) -ay else y.toFloat()
            fun low(y: Int) = if (y == h - 1) h + ay else y + 1f
            // the fronts, as few and as large as they can be
            val done = BooleanArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                if (done[y * w + x] || !here(x, y)) continue
                var x1 = x; while (x1 + 1 < w && !done[y * w + x1 + 1] && here(x1 + 1, y)) x1++
                var y1 = y; while (y1 + 1 < h && (x..x1).all { !done[(y1 + 1) * w + it] && here(it, y1 + 1) }) y1++
                for (j in y..y1) for (i2 in x..x1) done[j * w + i2] = true
                quad(at(left(x), top(y), out), at(right(x1), top(y), out), at(right(x1), low(y1), out), at(left(x), low(y1), out), u0 + x + INSET, v0 + y + INSET, f.side, u0 + x1 + 1 - INSET, v0 + y1 + 1 - INSET)
            }
            for (y in 0 until h) for (x in 0 until w) {
                if (!here(x, y)) continue
                val u = u0 + x + 0.5f; val v = v0 + y + 0.5f
                val x0 = left(x) + if (x == 0) IN else 0f; val x1 = right(x) - if (x == w - 1) IN else 0f
                val y0 = top(y) + if (y == 0) IN else 0f; val y1 = low(y) - if (y == h - 1) IN else 0f
                if (!here(x - 1, y)) quad(at(x0, y0, 0f), at(x0, y0, out), at(x0, y1, out), at(x0, y1, 0f), u, v, opposite(beside))
                if (!here(x + 1, y)) quad(at(x1, y0, out), at(x1, y0, 0f), at(x1, y1, 0f), at(x1, y1, out), u, v, beside)
                if (!here(x, y - 1)) quad(at(x0, y0, 0f), at(x1, y0, 0f), at(x1, y0, out), at(x0, y0, out), u, v, opposite(down))
                if (!here(x, y + 1)) quad(at(x0, y1, out), at(x1, y1, out), at(x1, y1, 0f), at(x0, y1, 0f), u, v, down)
            }
        }
        return if (n == 0) null else data.copyOf(n)
    }

    private val NORMAL = mapOf(
        Side.FRONT to Vec3(0f, 0f, 1f), Side.BACK to Vec3(0f, 0f, -1f), Side.RIGHT to Vec3(-1f, 0f, 0f),
        Side.LEFT to Vec3(1f, 0f, 0f), Side.TOP to Vec3(0f, 1f, 0f), Side.BOTTOM to Vec3(0f, -1f, 0f),
    )
    private fun span(a: Vec3, b: Vec3) = kotlin.math.abs(b.x - a.x) + kotlin.math.abs(b.y - a.y) + kotlin.math.abs(b.z - a.z)
    private fun across(a: Vec3, b: Vec3): Side = NORMAL.entries.maxByOrNull { (_, n) -> n.x * (b.x - a.x) + n.y * (b.y - a.y) + n.z * (b.z - a.z) }!!.key
    private fun opposite(s: Side) = when (s) { Side.FRONT -> Side.BACK; Side.BACK -> Side.FRONT; Side.RIGHT -> Side.LEFT; Side.LEFT -> Side.RIGHT; Side.TOP -> Side.BOTTOM; Side.BOTTOM -> Side.TOP }
}
