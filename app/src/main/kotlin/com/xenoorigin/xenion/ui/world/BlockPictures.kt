package com.xenoorigin.xenion.ui.world

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** A picture as ARGB pixels (row by row), so it can be put together without Android. */
class Pixels(val w: Int, val h: Int, val argb: IntArray = IntArray(w * h)) {
    operator fun get(x: Int, y: Int) = argb[y * w + x]
    operator fun set(x: Int, y: Int, c: Int) { argb[y * w + x] = c }
}

/**
 * The 3D world's block pictures. By default they are our own: calm, nearly flat ones, so the light
 * does the work. With "Game blocks" they come from the game installed on the phone (we never ship the
 * game's files), and ours fill in for anything missing. Grey game pictures get the island's colours.
 */
object BlockPictures {
    fun path(name: String) = "assets/minecraft/textures/block/$name.png"

    /**
     * The newest game version among [ids] by its number (26.3 is newer than 1.21.11), so the
     * world shows the newest block pictures the phone has. Names without a number come last.
     */
    fun newest(ids: List<String>): String? = ids.maxWithOrNull { a, b -> compareVersions(a, b) }

    fun compareVersions(a: String, b: String): Int {
        fun parts(s: String) = Regex("\\d+(?:\\.\\d+)*").find(s)?.value?.split('.')?.map { it.toIntOrNull() ?: 0 } ?: emptyList()
        val x = parts(a); val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = (x.getOrElse(i) { -1 }).compareTo(y.getOrElse(i) { -1 })
            if (c != 0) return c
        }
        return 0
    }

    /** Every picture to look for in the game's files. */
    val FILES: List<String> = (Tile.entries.map { it.file } + "grass_block_side_overlay").distinct()

    /** The atlas for [island]: each tile from [found] (by file name) when it is a 16 px picture, else our own. */
    fun atlas(found: Map<String, Pixels>, island: Island = Island.CHERRY): Pixels {
        val out = Pixels(Atlas.SIZE, Atlas.SIZE)
        for (t in Tile.entries) {
            val tile = fromGame(t, found, island) ?: own(t, island)
            for (y in 0 until 16) for (x in 0 until 16) out[t.col * 16 + x, t.row * 16 + y] = tile[x, y]
        }
        return out
    }

    /**
     * Smaller and smaller copies of the atlas for far away. Each tile is shrunk on its own, so
     * neighbours never mix, and see-through edges keep their colour.
     */
    fun smaller(p: Pixels): List<Pixels> {
        val out = ArrayList<Pixels>()
        var a = p
        while (a.w > 1) {
            val b = Pixels(a.w / 2, a.h / 2)
            for (y in 0 until b.h) for (x in 0 until b.w) {
                var r = 0; var g = 0; var bl = 0; var al = 0; var n = 0
                for (k in 0..3) {
                    val c = a[x * 2 + (k and 1), y * 2 + (k shr 1)]; val o = c ushr 24
                    al += o
                    if (o > 8) { r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; bl += c and 0xFF; n++ }
                }
                // leaves keep their fullness instead of thinning out with distance
                val alpha = (al / 4 * 5 / 4).coerceAtMost(255)
                b[x, y] = if (n == 0) 0 else (alpha shl 24) or (r / n shl 16) or (g / n shl 8) or (bl / n)
            }
            out.add(b); a = b
        }
        return out
    }

    private fun colour(t: Tint, i: Island): Int = when (t) {
        Tint.NONE -> 0xFFFFFF; Tint.GRASS -> i.grass; Tint.FOLIAGE -> i.foliage; Tint.WATER -> i.water
        Tint.BIRCH -> 0x80A755; Tint.SPRUCE -> 0x619961; Tint.RED -> 0xE0503A; Tint.ORANGE -> 0xF08A2E; Tint.GOLD -> 0xF2C23C
    }

    private fun fromGame(t: Tile, found: Map<String, Pixels>, i: Island): Pixels? {
        val src = found[t.file]?.takeIf { it.w == 16 && it.h >= 16 } ?: return null
        val p = crop(src, 0)
        return when {
            t == Tile.GRASS_SIDE -> found["grass_block_side_overlay"]?.takeIf { it.w == 16 && it.h >= 16 }?.let { over(p, tint(crop(it, 0), i.grass)) } ?: p
            t.tint != Tint.NONE -> tint(p, colour(t.tint, i))
            else -> p
        }
    }

    /** The top 16 × 16 of a picture (the first frame of a moving one) starting at row [y0]. */
    fun crop(p: Pixels, y0: Int): Pixels = Pixels(16, 16).also { o -> for (y in 0 until 16) for (x in 0 until 16) o[x, y] = p[x, y0 + y] }

    /** Multiplies a grey picture by [rgb], keeping its alpha. */
    fun tint(p: Pixels, rgb: Int): Pixels {
        val r = (rgb shr 16) and 0xFF; val g = (rgb shr 8) and 0xFF; val b = rgb and 0xFF
        return Pixels(p.w, p.h, IntArray(p.argb.size) { i ->
            val c = p.argb[i]
            (c and 0xFF000000.toInt()) or ((((c shr 16) and 0xFF) * r / 255) shl 16) or ((((c shr 8) and 0xFF) * g / 255) shl 8) or ((c and 0xFF) * b / 255)
        })
    }

    /** [top] drawn over [under] wherever [top] isn't see-through. */
    fun over(under: Pixels, top: Pixels): Pixels = Pixels(under.w, under.h, IntArray(under.argb.size) { i ->
        if ((top.argb[i] ushr 24) >= 128) top.argb[i] else under.argb[i]
    })

    // ------------------------------------------------------------------ our own calm pictures

    private fun shade(c: Int, k: Float): Int {
        fun ch(s: Int) = (((c shr s) and 0xFF) * k).toInt().coerceIn(0, 255)
        return 0xFF000000.toInt() or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** One flat colour with a few soft patches a little lighter or darker; patches wrap round the edges. */
    private fun calm(base: Int, seed: Int, patches: Int = 5, step: Float = 0.05f): Pixels {
        val r = Random(seed)
        val p = Pixels(16, 16, IntArray(256) { shade(base, 1f) })
        repeat(patches) { n ->
            val x0 = r.nextInt(16); val y0 = r.nextInt(16); val w = r.nextInt(2, 5); val h = r.nextInt(1, 3)
            val c = shade(base, if (n % 2 == 0) 1f + step else 1f - step)
            for (y in 0 until h) for (x in 0 until w) p[(x0 + x + (if (y == 1) 1 else 0)) % 16, (y0 + y) % 16] = c
        }
        return p
    }

    /** Grass from above: soft patches, and short blades a little lighter or darker all over it. */
    private fun tufts(base: Int): Pixels {
        val p = calm(base, 1, 8, 0.05f); val r = Random(18)
        repeat(20) { n ->
            val x = r.nextInt(16); val y = r.nextInt(16); val c = shade(base, if (n % 3 == 0) 0.88f else if (n % 3 == 1) 1.09f else 0.95f)
            p[x, y] = c; if (n % 2 == 0) p[x, (y + 1) % 16] = c
        }
        return p
    }

    private fun bark(base: Int, seed: Int): Pixels {
        val r = Random(seed)
        val p = Pixels(16, 16, IntArray(256) { shade(base, 1f) })
        for (x in listOf(1, 4, 7, 10, 13)) {
            val y0 = r.nextInt(16); val n = r.nextInt(6, 12); val c = shade(base, if (x % 2 == 0) 1.12f else 0.84f)
            for (y in 0 until n) p[x + (if (y > n / 2) 1 else 0), (y0 + y) % 16] = c
        }
        return p
    }

    private fun rings(bark: Int, wood: Int) = Pixels(16, 16).also { p ->
        for (y in 0 until 16) for (x in 0 until 16) {
            val ring = maxOf(abs(x - 7.5f), abs(y - 7.5f)).toInt()
            p[x, y] = if (ring >= 7) shade(bark, 1f) else shade(wood, if (ring % 3 == 2) 0.88f else 1f)
        }
    }

    /** Leaves: soft bunches with small gaps between them. */
    private fun leaves(base: Int, seed: Int, gaps: Int = 13): Pixels {
        val r = Random(seed)
        val p = Pixels(16, 16, IntArray(256) { shade(base, 0.93f) })
        // a few darker hollows first, then bunches over them
        repeat(gaps / 2) { val x = r.nextInt(16); val y = r.nextInt(16); for (k in 0..2) p[(x + k) % 16, y] = shade(base, 0.78f); p[(x + 1) % 16, (y + 1) % 16] = shade(base, 0.78f) }
        repeat(9) {
            val x0 = r.nextInt(16); val y0 = r.nextInt(16); val c = shade(base, 0.98f + r.nextFloat() * 0.10f)
            for (y in 0..2) for (x in 0..3) if (!((y == 0 || y == 2) && (x == 0 || x == 3))) p[(x0 + x) % 16, (y0 + y) % 16] = c
        }
        repeat(gaps / 4) { val x = r.nextInt(16); val y = r.nextInt(16); p[x, y] = 0; p[(x + 1) % 16, y] = 0 }
        return p
    }

    /** A flower: a stem with two leaves and a round head with a middle. */
    private fun flower(head: Int, middle: Int, wide: Float, top: Int) = Pixels(16, 16).also { p ->
        for (y in top + 2 until 16) p[7, y] = shade(0x5C9A3A, 1f)
        for ((x, y) in listOf(6 to 12, 5 to 11, 8 to 13, 9 to 12)) p[x, y] = shade(0x5C9A3A, 1.1f)
        for (y in 0 until 16) for (x in 0 until 16) { val d = hypot(x - 7f, (y - top - 1f)); if (d < wide) p[x, y] = shade(head, if (d < wide - 1.1f) 1f else 0.9f) }
        p[7, top + 1] = shade(middle, 1f); p[7, top] = shade(middle, 1.05f)
    }

    private fun blades(base: Int, seed: Int, wide: Boolean = false) = Pixels(16, 16).also { p ->
        val r = Random(seed)
        for (x in 1 until 15) {
            if (r.nextInt(3) == 0 && !wide) continue
            val top = 5 + r.nextInt(7); val bend = if (x < 8) -1 else 1
            for (y in top until 16) p[(x + if (y < top + 3) bend else 0).coerceIn(0, 15), y] = shade(base, 1.06f - (y - top) * 0.035f)
        }
    }

    fun own(t: Tile, i: Island): Pixels = when (t) {
        Tile.GRASS_TOP -> tufts(i.grass)
        Tile.DIRT -> calm(0x96694A, 2, 6)
        Tile.PATH -> calm(0x9C7C50, 17, 9, 0.07f)
        Tile.STONE -> calm(0x8E8F94, 3, 5, 0.06f)
        Tile.COBBLE -> calm(0x85868B, 4, 9, 0.12f)
        Tile.GRAVEL -> calm(0x9A9490, 5, 10, 0.08f)
        Tile.DEEPSLATE -> calm(0x4C4C54, 6, 6, 0.10f)
        Tile.MOSS -> calm(0x66803A, 7, 7, 0.07f)
        Tile.SNOW -> calm(0xDDE6EF, 8, 3, 0.02f)
        Tile.ICE -> calm(0x9CC4F2, 9, 4, 0.06f)
        Tile.SAND -> calm(0xE6D6A2, 10, 6, 0.035f)
        Tile.SANDSTONE -> calm(0xDCCB94, 11, 4, 0.05f).also { p -> for (x in 0 until 16) { p[x, 5] = shade(0xDCCB94, 0.88f); p[x, 11] = shade(0xDCCB94, 0.92f) } }
        Tile.BLACKSTONE -> calm(0x322C36, 12, 7, 0.16f)
        Tile.END_STONE -> calm(0xE0E2A6, 13, 6, 0.06f)
        Tile.AMETHYST -> calm(0x9068CC, 14, 8, 0.12f)
        Tile.COPPER -> calm(0x5AA68C, 15, 6, 0.08f)
        Tile.MAGMA -> calm(0x4A1E14, 16, 5, 0.12f).also { p ->
            val r = Random(16)
            repeat(5) { var x = r.nextInt(16); var y = r.nextInt(16); repeat(7) { p[x, y] = shade(0xFF8A24, 1f); p[(x + 1) % 16, y] = shade(0xFFB53C, 1f); if (r.nextBoolean()) x = (x + 1) % 16 else y = (y + 1) % 16 } }
        }
        Tile.GRASS_SIDE -> edge(calm(0x96694A, 2, 6), i.grass, 4)
        Tile.GRASS_SNOW -> edge(calm(0x96694A, 2, 6), 0xDDE6EF, 5)
        Tile.CHERRY_LOG -> bark(0x4B2E3B, 20); Tile.CHERRY_LOG_TOP -> rings(0x4B2E3B, 0xE7B4AE)
        Tile.OAK_LOG -> bark(0x7A5F3B, 21); Tile.OAK_LOG_TOP -> rings(0x7A5F3B, 0xC2A067)
        Tile.SPRUCE_LOG -> bark(0x4E3820, 22); Tile.SPRUCE_LOG_TOP -> rings(0x4E3820, 0x8A673C)
        Tile.JUNGLE_LOG -> bark(0x7C6238, 23); Tile.JUNGLE_LOG_TOP -> rings(0x7C6238, 0xBE8F66)
        Tile.BIRCH_LOG_TOP -> rings(0xE9E8E0, 0xD8C68F)
        Tile.BIRCH_LOG -> Pixels(16, 16, IntArray(256) { shade(0xECEBE4, 1f) }).also { p ->
            for ((x, y, n) in listOf(Triple(1, 2, 4), Triple(9, 5, 5), Triple(3, 9, 3), Triple(12, 11, 3), Triple(6, 14, 5))) for (k in 0 until n) p[(x + k) % 16, y] = shade(0x3B3A38, 1f)
        }
        Tile.CHERRY_LEAVES -> leaves(0xF7BBD6, 30, 10)
        Tile.OAK_LEAVES -> leaves(i.foliage, 31); Tile.BIRCH_LEAVES -> leaves(0x8DB55C, 32); Tile.SPRUCE_LEAVES -> leaves(0x4F7F55, 33, 9)
        Tile.PALM_LEAVES -> leaves(i.foliage, 34, 9)
        Tile.RED_LEAVES -> leaves(0xD24A35, 35); Tile.ORANGE_LEAVES -> leaves(0xEC8430, 36); Tile.GOLD_LEAVES -> leaves(0xF0BE3F, 37)
        Tile.PETALS -> scatter(0xF9C4DC, 40, 9); Tile.LEAF_LITTER -> scatter(0xDB7A33, 41, 9)
        Tile.SHORT_GRASS -> blades(i.grass, 42); Tile.FERN -> blades(shade(i.grass, 0.82f), 43, wide = true)
        Tile.DAISY -> flower(0xF7F6F1, 0xF4C534, 2.6f, 4); Tile.DANDELION -> flower(0xF8D53A, 0xF0B021, 2.2f, 7)
        Tile.POPPY -> flower(0xE23B31, 0x3B1A1A, 2.9f, 5); Tile.CORNFLOWER -> flower(0x5B85EA, 0x3454B8, 2.6f, 4)
        Tile.ALLIUM -> flower(0xBC7AE8, 0xD5A2F6, 3.1f, 2); Tile.BLUET -> flower(0xE9F1FA, 0xF1DC6A, 2.0f, 8)
        Tile.MUSHROOM -> Pixels(16, 16).also { p ->
            for (y in 11 until 16) { p[7, y] = shade(0xEADFCB, 1f); p[8, y] = shade(0xEADFCB, 0.92f) }
            for (y in 7..10) for (x in 4..11) if (!(y == 7 && (x < 6 || x > 9))) p[x, y] = shade(0xD8362F, if (y == 10) 0.86f else 1f)
            p[6, 8] = shade(0xFFFFFF, 1f); p[9, 9] = shade(0xFFFFFF, 1f)
        }
        Tile.DEAD_BUSH -> Pixels(16, 16).also { p ->
            for (y in 9 until 16) p[7, y] = shade(0x8A6238, 1f)
            for ((x, y) in listOf(6 to 10, 5 to 9, 4 to 8, 3 to 7, 8 to 9, 9 to 8, 10 to 7, 11 to 6, 7 to 8, 7 to 7, 6 to 6, 5 to 12, 4 to 11, 9 to 12, 10 to 11, 12 to 5)) p[x, y] = shade(0x9B7142, 1f)
        }
        Tile.CACTUS -> Pixels(16, 16, IntArray(256) { shade(0x5E9A3F, if (it % 16 % 5 == 2) 0.82f else 1f) }).also { p -> for (y in 1 until 16 step 4) for (x in listOf(4, 9, 14)) p[x, y] = shade(0xE8E6B8, 1f) }
        Tile.CACTUS_TOP -> rings(0x5E9A3F, 0x7DB457)
        Tile.PUMPKIN -> Pixels(16, 16, IntArray(256) { shade(0xE58420, if (it % 16 % 5 == 0) 0.86f else 1f) })
        Tile.PUMPKIN_TOP -> Pixels(16, 16, IntArray(256) { shade(0xE58420, if (it % 16 % 5 == 0) 0.9f else 1f) }).also { p -> for (y in 6..9) for (x in 6..9) p[x, y] = shade(0x6F7A2C, 1f) }
        Tile.LILY -> Pixels(16, 16).also { p -> for (y in 0 until 16) for (x in 0 until 16) { val d = hypot(x - 7.5f, y - 7.5f); if (d < 7f && !(y < 7 && abs(x - 7.5f) < (7 - y) * 0.4f)) p[x, y] = shade(0x3F8A3A, if (d > 5.6f) 0.88f else 1f) } }
        Tile.PLANKS -> Pixels(16, 16, IntArray(256) { shade(0x8A673C, if (it / 16 % 4 == 3) 0.8f else 1f) })
        Tile.LANTERN -> Pixels(16, 16).also { p ->
            // same places as the game's picture: sides 0,2–6,9, ends 0,9–6,15, the cap 1,0–5,2
            for (y in 0 until 15) for (x in 0 until 6) p[x, y] = shade(0x4A4E5C, 1f)
            for (y in 3..7) for (x in 1..4) p[x, y] = shade(if (y == 3 || y == 7) 0xFFB044 else 0xFFE59A, 1f)
        }
        Tile.WATER -> calm(i.water, 44, 4, 0.05f)
    }

    /** Dirt with [top] hanging down over its upper edge in soft steps. */
    private fun edge(p: Pixels, top: Int, deep: Int): Pixels {
        val steps = intArrayOf(0, 0, 1, 1, 1, 0, 0, -1, -1, 0, 0, 1, 1, 0, 0, 0)
        for (x in 0 until 16) for (y in 0 until deep + steps[x]) p[x, y] = shade(top, if (y == deep + steps[x] - 1) 0.92f else 1f)
        return p
    }

    private fun scatter(c: Int, seed: Int, n: Int) = Pixels(16, 16).also { p ->
        val r = Random(seed)
        repeat(n) { k -> val x = r.nextInt(15); val y = r.nextInt(15); val q = shade(c, 0.94f + r.nextFloat() * 0.12f); p[x, y] = q; p[x + 1, y] = q; p[x, y + 1] = q; if (k % 3 == 0) p[x + 1, y + 1] = q }
    }

    /** Soft cloud shapes that repeat without a seam, one grey value a pixel (for the sky's clouds). */
    fun clouds(size: Int = 256): ByteArray {
        val out = FloatArray(size * size)
        var amount = 0.5f; var cells = 4
        repeat(5) { o ->
            val r = Random(900 + o); val g = FloatArray(cells * cells) { r.nextFloat() }
            for (y in 0 until size) for (x in 0 until size) {
                val fx = x * cells / size.toFloat(); val fy = y * cells / size.toFloat()
                val x0 = fx.toInt(); val y0 = fy.toInt(); val ax = fx - x0; val ay = fy - y0
                val sx = ax * ax * (3 - 2 * ax); val sy = ay * ay * (3 - 2 * ay)
                fun v(i: Int, j: Int) = g[(j % cells) * cells + i % cells]
                val a = v(x0, y0) + (v(x0 + 1, y0) - v(x0, y0)) * sx; val b = v(x0, y0 + 1) + (v(x0 + 1, y0 + 1) - v(x0, y0 + 1)) * sx
                out[y * size + x] += (a + (b - a) * sy) * amount
            }
            amount *= 0.5f; cells *= 2
        }
        return ByteArray(size * size) { (out[it] / 0.97f * 255f).toInt().coerceIn(0, 255).toByte() }
    }

}
