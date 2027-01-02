package com.xenoorigin.xenion.ui.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The world's light, worked out once by following rays through the blocks, so drawing it costs the
 * phone almost nothing. Every surface gets [SIDE] × [SIDE] points; each keeps:
 *   red   = how much of the sun reaches it (soft edges, spots of light through leaves),
 *   green = how much of the sky it sees (soft corners and shade under trees),
 *   blue  = light from lanterns near it,
 *   alpha = sunlight that comes back to it off the ground and walls round it.
 */
class LightMap(val w: Int, val h: Int, val rgba: ByteArray)

object Bake {
    const val SIDE = 8
    const val WIDTH = 1024
    private const val COLS = WIDTH / SIDE

    fun height(slots: Int) = maxOf(1, (slots + COLS - 1) / COLS) * SIDE
    /** Middle of the light point at corner [c] (left top, right top, right bottom, left bottom) of square [slot]. */
    fun corner(slot: Int, c: Int): Pair<Float, Float> {
        val x = (slot % COLS) * SIDE; val y = (slot / COLS) * SIDE
        val right = c == 1 || c == 2; val low = c >= 2
        return (x + if (right) SIDE - 0.5f else 0.5f) to (y + if (low) SIDE - 0.5f else 0.5f)
    }

    /** The blocks as a dense grid, for quick look-ups while following a ray. */
    class Space(blocks: Map<Long, Block>, val lamps: List<FloatArray> = emptyList()) {
        val x0: Int; val y0: Int; val z0: Int
        val sx: Int; val sy: Int; val sz: Int
        private val cells: ByteArray

        init {
            var minX = 0; var maxX = 0; var minY = 0; var maxY = 0; var minZ = 0; var maxZ = 0
            for (k in blocks.keys) {
                val x = keyX(k); val y = keyY(k); val z = keyZ(k)
                minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y); minZ = minOf(minZ, z); maxZ = maxOf(maxZ, z)
            }
            x0 = minX - 1; y0 = minY - 1; z0 = minZ - 1
            sx = maxX - minX + 3; sy = maxY - minY + 3; sz = maxZ - minZ + 3
            cells = ByteArray(sx * sy * sz)
            for ((k, b) in blocks) cells[((keyX(k) - x0) * sy + (keyY(k) - y0)) * sz + (keyZ(k) - z0)] = if (b == Block.WATER || b == Block.ICE) 0 else if (b.leaf) 2 else 1
        }

        /** 0 = open, 1 = a solid block, 2 = leaves. */
        fun at(x: Int, y: Int, z: Int): Int {
            val i = x - x0; val j = y - y0; val k = z - z0
            if (i < 0 || j < 0 || k < 0 || i >= sx || j >= sy || k >= sz) return 0
            return cells[(i * sy + j) * sz + k].toInt()
        }

        /**
         * Follows a ray from (px, py, pz) for [reach] blocks: 1 = nothing in the way, 0 = blocked.
         * [spots]: leaves have holes the light comes through (for the sun); otherwise each leaf block
         * takes away a part (for the sky).
         */
        fun clear(px: Float, py: Float, pz: Float, dx: Float, dy: Float, dz: Float, reach: Float, spots: Boolean): Float {
            var x = floor(px).toInt(); var y = floor(py).toInt(); var z = floor(pz).toInt()
            val stepX = if (dx > 0) 1 else -1; val stepY = if (dy > 0) 1 else -1; val stepZ = if (dz > 0) 1 else -1
            val tdx = if (dx == 0f) FAR else abs(1f / dx); val tdy = if (dy == 0f) FAR else abs(1f / dy); val tdz = if (dz == 0f) FAR else abs(1f / dz)
            var tx = if (dx == 0f) FAR else (if (dx > 0) x + 1 - px else px - x) * tdx
            var ty = if (dy == 0f) FAR else (if (dy > 0) y + 1 - py else py - y) * tdy
            var tz = if (dz == 0f) FAR else (if (dz > 0) z + 1 - pz else pz - z) * tdz
            var pass = 1f
            while (true) {
                val t: Float
                if (tx <= ty && tx <= tz) { t = tx; tx += tdx; x += stepX } else if (ty <= tz) { t = ty; ty += tdy; y += stepY } else { t = tz; tz += tdz; z += stepZ }
                if (t > reach) return pass
                val i = x - x0; val j = y - y0; val k = z - z0
                // out of the box on a side the ray is leaving by: open sky from here
                if ((i < 0 && stepX < 0) || (i >= sx && stepX > 0) || (j < 0 && stepY < 0) || (j >= sy && stepY > 0) || (k < 0 && stepZ < 0) || (k >= sz && stepZ > 0)) return pass
                if (i < 0 || j < 0 || k < 0 || i >= sx || j >= sy || k >= sz) continue
                when (cells[(i * sy + j) * sz + k].toInt()) {
                    1 -> return 0f
                    2 -> if (spots) {
                        // a hole or a leaf, by quarter blocks where the ray comes in
                        val hx = floor((px + dx * t) * 5f).toInt(); val hy = floor((py + dy * t) * 5f).toInt(); val hz = floor((pz + dz * t) * 5f).toInt()
                        var n = hx * 374761393 + hy * 668265263 + hz * 1442695041
                        n = (n xor (n ushr 13)) * 1274126177
                        if (((n ushr 16) and 0xFF) > 105) return 0f
                    } else { pass *= 0.62f; if (pass < 0.06f) return 0f }
                }
            }
        }
        /** How far a ray goes before it meets a block or leaves (blocks); 0 = nothing within [reach], or it starts inside one. */
        fun hit(px: Float, py: Float, pz: Float, dx: Float, dy: Float, dz: Float, reach: Float): Float {
            var x = floor(px).toInt(); var y = floor(py).toInt(); var z = floor(pz).toInt()
            val stepX = if (dx > 0) 1 else -1; val stepY = if (dy > 0) 1 else -1; val stepZ = if (dz > 0) 1 else -1
            val tdx = if (dx == 0f) FAR else abs(1f / dx); val tdy = if (dy == 0f) FAR else abs(1f / dy); val tdz = if (dz == 0f) FAR else abs(1f / dz)
            var tx = if (dx == 0f) FAR else (if (dx > 0) x + 1 - px else px - x) * tdx
            var ty = if (dy == 0f) FAR else (if (dy > 0) y + 1 - py else py - y) * tdy
            var tz = if (dz == 0f) FAR else (if (dz > 0) z + 1 - pz else pz - z) * tdz
            while (true) {
                val t: Float
                if (tx <= ty && tx <= tz) { t = tx; tx += tdx; x += stepX } else if (ty <= tz) { t = ty; ty += tdy; y += stepY } else { t = tz; tz += tdz; z += stepZ }
                if (t > reach) return 0f
                if (at(x, y, z) != 0) return t
            }
        }
        private companion object { const val FAR = 1e9f }
    }

    /** Directions spread evenly over a ball. */
    private fun ball(n: Int): Array<FloatArray> = Array(n) { i ->
        val y = 1f - 2f * (i + 0.5f) / n; val r = sqrt(1f - y * y); val a = (PI * (3.0 - sqrt(5.0)) * i).toFloat()
        floatArrayOf(cos(a) * r, y, sin(a) * r)
    }

    /** A few directions close round the sun, so shadows get softer further from what makes them. */
    private fun sunRays(sun: FloatArray, n: Int = 10, wide: Float = 0.055f): Array<FloatArray> {
        val up = if (abs(sun[1]) > 0.9f) floatArrayOf(1f, 0f, 0f) else floatArrayOf(0f, 1f, 0f)
        val a = norm(cross(up, sun)); val b = cross(sun, a)
        return Array(n) { i ->
            val r = wide * sqrt((i + 0.5f) / n); val t = 2.399963f * i
            norm(FloatArray(3) { sun[it] + a[it] * r * cos(t) + b[it] * r * sin(t) })
        }
    }

    fun cross(a: FloatArray, b: FloatArray) = floatArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    fun norm(v: FloatArray): FloatArray { val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); return floatArrayOf(v[0] / l, v[1] / l, v[2] / l) }

    /**
     * Lights every surface. [sun] points towards the sun; null leaves the sun out (planets turn, so
     * their sunny side is worked out as they are drawn). [threads]: how many to share the work between.
     */
    fun light(space: Space, lit: List<Lit>, sun: FloatArray?, threads: Int = 1): LightMap {
        val h = height(lit.size)
        val out = ByteArray(WIDTH * h * 4)
        val rays = sun?.let { sunRays(norm(it)) }
        val round = ball(30)
        fun work(from: Int, step: Int) {
            var s = from
            while (s < lit.size) { one(space, lit[s], s, sun, rays, round, out); s += step }
        }
        if (threads <= 1) work(0, 1)
        else (0 until threads).map { i -> Thread { work(i, threads) }.also { it.start() } }.forEach { it.join() }
        return LightMap(WIDTH, h, out)
    }

    private fun one(space: Space, l: Lit, slot: Int, sun: FloatArray?, rays: Array<FloatArray>?, round: Array<FloatArray>, out: ByteArray) {
        val ox = (slot % COLS) * SIDE; val oy = (slot / COLS) * SIDE
        val f = FACES[l.face]
        val facing = sun == null || l.plant || (f[0] * sun[0] + f[1] * sun[1] + f[2] * sun[2]) > 0f
        // light off other blocks is soft, so a few points of a side are enough
        val back = FloatArray(4)
        if (sun != null) for (c in 0..3) {
            val u = if (c % 2 == 0) 0.12f else 0.88f; val v = if (c < 2) 0.12f else 0.88f
            val k = if (l.plant) 0f else 0.02f
            val x = l.x + l.ux * u + l.vx * v + f[0] * k; val y = l.y + l.uy * u + l.vy * v + f[1] * k; val z = l.z + l.uz * u + l.vz * v + f[2] * k
            var sum = 0f; var all = 0f
            for (r in round) {
                val t = if (l.plant) 1f else f[0] * r[0] + f[1] * r[1] + f[2] * r[2]
                if (t <= 0.02f) continue
                all += t
                val far = space.hit(x, y, z, r[0], r[1], r[2], 12f)
                if (far <= 0f) continue
                val q = far - 0.03f; val hx = x + r[0] * q; val hy = y + r[1] * q; val hz = z + r[2] * q
                sum += t * space.clear(hx, hy, hz, sun[0], sun[1], sun[2], 40f, spots = true)
            }
            back[c] = if (all > 0f) sum / all else 0f
            if (l.plant) { back.fill(back[0]); break }
        }
        for (j in 0 until SIDE) for (i in 0 until SIDE) {
            val at = ((oy + j) * WIDTH + ox + i) * 4
            if (l.plant && (i > 0 || j > 0)) { val first = (oy * WIDTH + ox) * 4; for (c in 0..3) out[at + c] = out[first + c]; continue }
            // points sit right on the edges, so the next surface along starts with the same light
            val u = 0.004f + 0.992f * i / (SIDE - 1); val v = 0.004f + 0.992f * j / (SIDE - 1)
            val x = l.x + l.ux * u + l.vx * v + if (l.plant) 0f else f[0] * 0.02f
            val y = l.y + l.uy * u + l.vy * v + if (l.plant) 0f else f[1] * 0.02f
            val z = l.z + l.uz * u + l.vz * v + if (l.plant) 0f else f[2] * 0.02f
            var bright = 1f
            if (rays != null) {
                bright = 0f
                if (facing) { for (r in rays) bright += space.clear(x, y, z, r[0], r[1], r[2], 60f, spots = true); bright /= rays.size }
            }
            var seen = 0f; var all = 0f
            for (r in round) {
                val c = if (l.plant) max(0.15f, r[1]) else f[0] * r[0] + f[1] * r[1] + f[2] * r[2]
                if (c <= 0.02f) continue
                all += c
                seen += c * space.clear(x, y, z, r[0], r[1], r[2], 9f, spots = false)
            }
            var lamp = if (l.glow) 1f else 0f
            if (!l.glow) for (p in space.lamps) {
                val dx = p[0] - x; val dy = p[1] - y; val dz = p[2] - z
                val d = sqrt(dx * dx + dy * dy + dz * dz)
                if (d > 9f || d < 0.05f) continue
                val c = if (l.plant) 0.7f else max(0f, (f[0] * dx + f[1] * dy + f[2] * dz) / d)
                if (c <= 0f) continue
                val fall = (1f - d / 9f).let { it * it } * (1.5f / (1f + d * 0.6f))
                lamp += c * fall * space.clear(x, y, z, dx / d, dy / d, dz / d, d - 0.4f, spots = false)
            }
            fun b(k: Float) = (k.coerceIn(0f, 1f) * 255f + 0.5f).toInt().toByte()
            out[at] = b(bright); out[at + 1] = b(if (all > 0f) seen / all else 1f); out[at + 2] = b(lamp)
            val a = back[0] + (back[1] - back[0]) * u; val c = back[2] + (back[3] - back[2]) * u
            out[at + 3] = b(a + (c - a) * v)
        }
    }
}
