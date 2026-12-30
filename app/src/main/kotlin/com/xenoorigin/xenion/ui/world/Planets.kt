package com.xenoorigin.xenion.ui.world

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

/** The square planets in space: one for each game to play, and one for each of your worlds. [halo]: its glow. */
enum class PlanetKind(val halo: FloatArray) {
    GREEN(floatArrayOf(0.35f, 0.62f, 1f)), BLOSSOM(floatArrayOf(1f, 0.55f, 0.75f)), DESERT(floatArrayOf(1f, 0.72f, 0.40f)), FROST(floatArrayOf(0.62f, 0.82f, 1f)),
    EMBER(floatArrayOf(1f, 0.30f, 0.12f)), CRYSTAL(floatArrayOf(0.72f, 0.48f, 1f)), COPPER(floatArrayOf(0.35f, 0.95f, 0.78f)), END(floatArrayOf(0.80f, 0.62f, 1f));

    companion object {
        /** A planet for the [n]th game. */
        fun nth(n: Int): PlanetKind = entries[Math.floorMod(n, entries.size)]
    }
}

/**
 * A planet is a cube with a map painted on it, the way a map in the game shows land from above: flat
 * squares of colour, a lighter one on the side of a hill that faces up the map, a darker one behind it.
 */
object Planets {
    /** From a game's planet's middle to its sides (world units). */
    const val HALF = 66f
    /** Far above the island; the camera flies up here from Home. */
    const val HEIGHT = 2600f
    /** Squares of the map along each edge. */
    const val SIDE = 32
    /** Pieces a side is made of, along each edge: a planet being downloaded comes together piece by piece. */
    const val PIECES = 8

    /** How see-through a colour of the map is says what is there: water shines, fire glows (less is brighter), the rest is ground. */
    const val WET = 191
    private const val GROUND = 255

    /** Where planet [i] floats: each a little further off, to the side and up, so the next ones are seen behind it. */
    fun place(i: Int): FloatArray = floatArrayOf(i * 268f, HEIGHT + i * 76f, i * -560f)

    // ------------------------------------------------------------------ the box

    /** x y z on side [f], [a] of the way along it and [b] down, seen from outside. 0-3 go round (front, right, back, left), 4 is the top, 5 the bottom. */
    fun point(f: Int, a: Float, b: Float): FloatArray {
        val u = a * 2 - 1; val v = 1 - b * 2
        return when (f) {
            0 -> floatArrayOf(u, v, 1f); 1 -> floatArrayOf(1f, v, -u); 2 -> floatArrayOf(-u, v, -1f); 3 -> floatArrayOf(-1f, v, u)
            4 -> floatArrayOf(u, 1f, -v); else -> floatArrayOf(u, -1f, v)
        }
    }

    /** Where square ([x], [y]) of side [f] is in the picture: the four sides next to each other, top and bottom under them. */
    fun cell(f: Int, x: Int, y: Int): Pair<Int, Int> = (f % 4) * SIDE + x to (f / 4) * SIDE + y

    /** Numbers a corner of [box]: x y z, place on its side in squares, which side's picture, which way it faces, and its piece's turn (0..1). */
    const val BOX = 11

    /** The cube as triangles, from -1 to 1. */
    fun box(): FloatArray {
        val out = FloatArray(6 * PIECES * PIECES * 6 * BOX); var o = 0
        for (f in 0 until 6) for (j in 0 until PIECES) for (i in 0 until PIECES) {
            val n = when (f) { 0 -> floatArrayOf(0f, 0f, 1f); 1 -> floatArrayOf(1f, 0f, 0f); 2 -> floatArrayOf(0f, 0f, -1f); 3 -> floatArrayOf(-1f, 0f, 0f); 4 -> floatArrayOf(0f, 1f, 0f); else -> floatArrayOf(0f, -1f, 0f) }
            val turn = dice(f * 97 + j * PIECES + i, 5)
            for (c in ORDER) {
                val a = (i + if (c == 1 || c == 2) 1 else 0) / PIECES.toFloat(); val b = (j + if (c >= 2) 1 else 0) / PIECES.toFloat()
                val p = point(f, a, b)
                for (k in 0..2) out[o++] = p[k]
                out[o++] = a * SIDE; out[o++] = b * SIDE; out[o++] = (f % 4) / 4f; out[o++] = (f / 4) / 4f
                for (k in 0..2) out[o++] = n[k]
                out[o++] = turn
            }
        }
        return out
    }
    private val ORDER = intArrayOf(0, 1, 2, 0, 2, 3)

    // ------------------------------------------------------------------ the maps

    /** The map of a whole planet, its six sides in one picture (see [cell]). */
    fun map(kind: PlanetKind): Pixels {
        val seed = 100 + kind.ordinal * 13
        fun high(p: FloatArray) = 0.95f * noise(p[0] * 1.35f, p[1] * 1.35f, p[2] * 1.35f, seed) + 0.5f * noise(p[0] * 2.9f, p[1] * 2.9f, p[2] * 2.9f, seed + 1) + 0.26f * noise(p[0] * 6.1f, p[1] * 6.1f, p[2] * 6.1f, seed + 2) + 0.12f * noise(p[0] * 12f, p[1] * 12f, p[2] * 12f, seed + 3)
        val out = Pixels(SIDE * 4, SIDE * 4)
        for (f in 0 until 6) for (y in 0 until SIDE) for (x in 0 until SIDE) {
            val p = point(f, (x + 0.5f) / SIDE, (y + 0.5f) / SIDE)
            val h = high(p); val up = high(point(f, (x + 0.5f) / SIDE, (y - 0.5f) / SIDE))
            val spot = Spot(h, noise(p[0] * 2.1f, p[1] * 2.1f, p[2] * 2.1f, seed + 7) + 0.35f * noise(p[0] * 7f, p[1] * 7f, p[2] * 7f, seed + 8), abs(p[1]), (x + y) and 1, dice(f * 4096 + y * SIDE + x, seed))
            val g = ground(kind, spot)
            // light from up the map: a step up is bright, a step down is in shade, every other square a little less
            val slope = (h - up) * 9f + if (spot.odd == 0) 0.22f else -0.22f
            val shade = if (g.kind != GROUND) 1f else if (slope > 0.62f) 1.09f else if (slope < -0.62f) 0.80f else 0.94f
            val (u, v) = cell(f, x, y)
            out[u, v] = (g.kind shl 24) or tint(g.colour, shade)
        }
        return out
    }

    /** The sun your worlds go round: all light. */
    fun sun(): Pixels = Pixels(SIDE * 4, SIDE * 4).also { out ->
        for (f in 0 until 6) for (y in 0 until SIDE) for (x in 0 until SIDE) {
            // bigger squares than a planet's
            val p = point(f, (x / 4 + 0.5f) / (SIDE / 4), (y / 4 + 0.5f) / (SIDE / 4))
            val h = noise(p[0] * 2.4f, p[1] * 2.4f, p[2] * 2.4f, 61) + 0.5f * noise(p[0] * 6f, p[1] * 6f, p[2] * 6f, 62)
            val (u, v) = cell(f, x, y); out[u, v] = (40 shl 24) or (if (h > 0.35f) 0xFFF0C4 else if (h > -0.25f) 0xFFDC92 else 0xFFC468)
        }
    }

    private class Spot(val high: Float, val damp: Float, val pole: Float, val odd: Int, val luck: Float)
    private class Ground(val colour: Int, val kind: Int = GROUND)

    private fun water(s: Spot, sea: Float, shallow: Int, middle: Int, deep: Int): Ground {
        val d = (sea - s.high) * 3.2f + if (s.odd == 0) 0.13f else -0.13f
        return Ground(if (d > 1.35f) deep else if (d > 0.55f) middle else shallow, WET)
    }
    /** [k] 0..1: how strongly it glows. */
    private fun fire(colour: Int, k: Float) = Ground(colour, (110 - 100 * k).toInt())

    private fun ground(k: PlanetKind, s: Spot): Ground {
        val h = s.high; val w = s.damp
        return when (k) {
            PlanetKind.GREEN -> if (h < -0.10f) water(s, -0.10f, 0x5E9AE0, 0x416FC4, 0x2F519E) else Ground(
                if (h < 0.0f) 0xE4D7A2 else if (h > 0.98f || s.pole > 0.97f && h > 0.35f) 0xF1F5F8 else if (h > 0.76f) 0x8F9096
                else if (w > 0.22f) (if (s.luck < 0.45f) 0x33642F else 0x427A39) else if (w > -0.35f) 0x76A84C else 0x93B95E)
            PlanetKind.BLOSSOM -> if (h < -0.24f) water(s, -0.24f, 0x7CC4EE, 0x55A0DE, 0x3C78BE) else Ground(
                if (h < -0.15f) 0xEDDDB4 else if (h > 0.95f) 0x9A9298 else if (w > -0.02f) (if (s.luck < 0.35f) 0xE98DB2 else if (s.luck < 0.8f) 0xF4AECB else 0xFAD0DF) else if (w > -0.45f) 0x94C660 else 0x79AF4E)
            PlanetKind.DESERT -> if (h < -0.62f) Ground(if (s.luck < 0.3f) 0x4FC7C0 else 0x36AFB6, WET) else Ground(
                if (h < -0.53f) 0x7FA548 else if (h > 0.80f) (if (s.odd == 0) 0x8F4527 else 0xA5522E) else if (h > 0.52f) 0xC9693A else if (h > 0.34f) 0xDB8B4E else if (w > 0.45f) 0xD9BC7E else 0xEBD59B)
            PlanetKind.FROST -> if (h < -0.30f) (if (h > -0.52f || w > 0.3f) Ground(if (s.luck < 0.25f) 0xBBDCF7 else 0x9CC6F0, WET) else water(s, -0.42f, 0x6E9EDC, 0x4672B8, 0x31528F)) else Ground(
                if (h > 0.72f) 0x8F98A4 else if (w > 0.30f) (if (s.luck < 0.5f) 0x2F5548 else 0x44705E) else if (w < -0.5f) 0xD9E8F4 else 0xF3F8FC)
            PlanetKind.EMBER -> {
                val crack = abs(w - 0.05f) + 0.12f * abs(h)
                if (h < -0.55f) fire(if (s.luck < 0.4f) 0xFFC45A else 0xFF9A2E, 0.9f) else if (crack < 0.055f) fire(0xFFA63A, 0.85f) else if (crack < 0.12f) fire(0xE2501A, 0.35f)
                else Ground(if (h < -0.42f) 0x6A2A1C else if (h > 0.70f) 0x5B5054 else if (h > 0.25f) (if (s.luck < 0.4f) 0x453B40 else 0x3A3136) else if (s.luck < 0.3f) 0x34292E else 0x2B2227)
            }
            PlanetKind.CRYSTAL -> if (h > 0.55f && s.luck > 0.80f) fire(0xE6CBFF, 0.55f) else if (h < -0.55f) fire(if (s.luck < 0.4f) 0xB98AFF else 0x9A63F0, 0.30f) else Ground(
                if (h > 0.62f) 0xB48BEA else if (h > 0.22f) (if (s.luck < 0.4f) 0x8E60CC else 0x7C50BA) else if (w > 0.4f) 0xD6D0DF else if (s.luck < 0.3f) 0x4C435E else 0x3C3550)
            PlanetKind.COPPER -> if (h < -0.28f) water(s, -0.28f, 0x5CC3BE, 0x3796A2, 0x276C80) else Ground(
                if (h < -0.18f) 0xD8C79C else if (w > 0.30f) (if (s.luck < 0.45f) 0x4FA98E else 0x63BFA2) else if (h > 0.42f) (if (s.luck < 0.4f) 0xD27B52 else 0xBE6843) else if (w > -0.1f) 0x9C8A62 else 0x769A4C)
            PlanetKind.END -> if (h < -0.36f) (if (s.luck > 0.965f) fire(0xF2E4FF, 0.8f) else Ground(if (h < -0.62f) 0x120B22 else 0x1E1434)) else Ground(
                if (h < -0.26f) 0xB9B283 else if (w > 0.42f) (if (s.luck < 0.4f) 0x9B6FA8 else 0x7C5288) else if (h > 0.6f) 0xF1EFC6 else 0xE0DDA6)
        }
    }

    private fun tint(c: Int, k: Float): Int {
        fun part(at: Int) = (((c shr at) and 255) * k).toInt().coerceIn(0, 255)
        return (part(16) shl 16) or (part(8) shl 8) or part(0)
    }

    /** 0..1 for each [n], the same every time. */
    private fun dice(n: Int, seed: Int): Float {
        var x = n * 374761393 + seed * 668265263; x = (x xor (x ushr 13)) * 1274126177
        return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
    }

    /** Smooth noise in space, about -1..1. */
    internal fun noise(x: Float, y: Float, z: Float, seed: Int): Float {
        val x0 = floor(x).toInt(); val y0 = floor(y).toInt(); val z0 = floor(z).toInt()
        fun s(f: Float) = f * f * (3 - 2 * f)
        val fx = s(x - x0); val fy = s(y - y0); val fz = s(z - z0)
        fun h(i: Int, j: Int, k: Int): Float {
            var n = i * 374761393 + j * 668265263 + k * 2147483629 + seed * 1442695041
            n = (n xor (n ushr 13)) * 1274126177
            return ((n xor (n ushr 16)) and 0xFFFF) / 32767.5f - 1f
        }
        fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
        fun flat(k: Int) = mix(mix(h(x0, y0, k), h(x0 + 1, y0, k), fx), mix(h(x0, y0 + 1, k), h(x0 + 1, y0 + 1, k), fx), fy)
        return mix(flat(z0), flat(z0 + 1), fz)
    }
}
