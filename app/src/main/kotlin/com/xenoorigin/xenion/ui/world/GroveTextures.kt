package com.xenoorigin.xenion.ui.world

import kotlin.random.Random

/** A picture as ARGB pixels (row by row), so it can be put together without Android. */
class Pixels(val w: Int, val h: Int, val argb: IntArray = IntArray(w * h)) {
    operator fun get(x: Int, y: Int) = argb[y * w + x]
    operator fun set(x: Int, y: Int, c: Int) { argb[y * w + x] = c }
}

/**
 * Puts the lobby's block pictures together. The pictures come from the game installed on the phone
 * (we never ship the game's own files); anything missing is drawn here instead, in a simple style of
 * our own. Grey pictures the game colours by biome (grass, water) get the cherry grove's colours.
 */
object GroveTextures {
    /** Cherry grove colours (the biome's own grass and water colours). */
    const val GRASS = 0xB6DB61
    const val WATER = 0x5DB7EF
    const val WATER_FRAMES = 16

    fun path(name: String) = "assets/minecraft/textures/block/$name.png"

    /**
     * The newest game version among [ids] by its number (26.3 is newer than 1.21.11), so the
     * lobby shows the newest block pictures the phone has. Names without a number come last.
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
    val FILES: List<String> = Tile.entries.map { it.file } + "grass_block_side_overlay"

    /** The atlas: each tile from [found] (by file name) when it is a 16 px picture, else our own. */
    fun atlas(found: Map<String, Pixels>): Pixels {
        val out = Pixels(Atlas.SIZE, Atlas.SIZE)
        for (t in Tile.entries) {
            val tile = tile(t, found) ?: fallback(t)
            for (y in 0 until 16) for (x in 0 until 16) out[t.col * 16 + x, t.row * 16 + y] = tile[x, y]
        }
        return out
    }

    /** The water as a strip of [WATER_FRAMES] frames, top to bottom, coloured for the grove. */
    fun water(found: Map<String, Pixels>): Pixels {
        val src = found[Tile.WATER.file]?.takeIf { it.w == 16 && it.h >= 16 && it.h % 16 == 0 }
        val out = Pixels(16, 16 * WATER_FRAMES)
        for (f in 0 until WATER_FRAMES) {
            val frame = if (src != null) crop(src, (f * (src.h / 16) / WATER_FRAMES) * 16) else fallbackWater(f)
            val tinted = if (src != null) tint(frame, WATER) else frame
            for (y in 0 until 16) for (x in 0 until 16) out[x, f * 16 + y] = tinted[x, y]
        }
        return out
    }

    private fun tile(t: Tile, found: Map<String, Pixels>): Pixels? {
        val src = found[t.file]?.takeIf { it.w == 16 && it.h >= 16 } ?: return null
        val p = crop(src, 0)
        return when (t) {
            Tile.GRASS_TOP, Tile.SHORT_GRASS -> tint(p, GRASS)
            Tile.GRASS_SIDE -> found["grass_block_side_overlay"]?.takeIf { it.w == 16 && it.h >= 16 }?.let { over(p, tint(crop(it, 0), GRASS)) } ?: p
            Tile.WATER -> tint(p, WATER)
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

    // ------------------------------------------------------------------ our own simple pictures

    private fun rgb(c: Int, k: Float): Int {
        fun ch(s: Int) = (((c shr s) and 0xFF) * k).toInt().coerceIn(0, 255)
        return 0xFF000000.toInt() or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** A noisy fill of [base] with lighter and darker specks. */
    private fun speckle(base: Int, seed: Int, spread: Float = 0.18f): Pixels {
        val r = Random(seed)
        return Pixels(16, 16, IntArray(256) { rgb(base, 1f - spread + r.nextFloat() * spread * 2) })
    }

    fun fallback(t: Tile): Pixels {
        val clear = 0
        return when (t) {
            Tile.GRASS_TOP -> speckle(0x8CC14F, 1)
            Tile.DIRT -> speckle(0x8A5E3B, 2, 0.22f)
            Tile.STONE -> speckle(0x8C8C8C, 3, 0.14f)
            Tile.GRASS_SIDE -> speckle(0x8A5E3B, 2, 0.22f).also { p ->
                val r = Random(4)
                for (x in 0 until 16) { val d = 3 + r.nextInt(3); for (y in 0 until d) p[x, y] = rgb(0x8CC14F, 0.85f + r.nextFloat() * 0.25f) }
            }
            Tile.LOG -> Pixels(16, 16).also { p ->
                val r = Random(5)
                for (y in 0 until 16) for (x in 0 until 16) p[x, y] = rgb(0x3E2530, if (x % 4 == 0) 0.75f else 0.95f + r.nextFloat() * 0.15f)
            }
            Tile.LOG_TOP -> Pixels(16, 16).also { p ->
                for (y in 0 until 16) for (x in 0 until 16) {
                    val ring = maxOf(kotlin.math.abs(x - 7.5f), kotlin.math.abs(y - 7.5f)).toInt()
                    p[x, y] = if (ring >= 7) rgb(0x3E2530, 1f) else rgb(0xD9A3A0, if (ring % 2 == 0) 0.9f else 1f)
                }
            }
            Tile.LEAVES -> Pixels(16, 16).also { p ->
                val r = Random(6)
                for (i in 0 until 256) p.argb[i] = if (r.nextFloat() < 0.22f) clear else rgb(0xF2B5CF, 0.85f + r.nextFloat() * 0.25f)
            }
            Tile.PETALS -> Pixels(16, 16).also { p ->
                val r = Random(8)
                repeat(14) { val x = r.nextInt(15); val y = r.nextInt(15); val c = rgb(0xF7C3D9, 0.9f + r.nextFloat() * 0.15f); p[x, y] = c; p[x + 1, y] = c; p[x, y + 1] = c }
            }
            Tile.SHORT_GRASS -> Pixels(16, 16).also { p ->
                val r = Random(9)
                for (x in 1 until 15 step 2) { val top = 3 + r.nextInt(8); for (y in top until 16) p[x, y] = rgb(0x7DB340, 0.8f + y / 60f) }
            }
            Tile.DAISY, Tile.ALLIUM, Tile.DANDELION, Tile.BLUET -> Pixels(16, 16).also { p ->
                val head = when (t) { Tile.DAISY -> 0xF4F4F0; Tile.ALLIUM -> 0xB76BE0; Tile.DANDELION -> 0xF7D52A; else -> 0xD8E6F7 }
                for (y in 8 until 16) p[7, y] = rgb(0x4F8A2B, 1f)
                p[6, 11] = rgb(0x4F8A2B, 1f); p[8, 13] = rgb(0x4F8A2B, 1f)
                for (y in 4..7) for (x in 5..9) if ((x - 7) * (x - 7) + (y - 5.5f) * (y - 5.5f) < 5f) p[x, y] = rgb(head, 1f)
                p[7, 5] = rgb(0xF2C02A, 1f)
            }
            Tile.WATER -> fallbackWater(0)
        }
    }

    /** Our own water: soft blue with light ripples that move from frame to frame. */
    fun fallbackWater(frame: Int): Pixels = Pixels(16, 16).also { p ->
        for (y in 0 until 16) for (x in 0 until 16) {
            val w = kotlin.math.sin((x + y * 0.5f + frame) * 0.8f) + kotlin.math.sin((y - frame * 0.5f) * 0.6f)
            p[x, y] = (0xC0 shl 24) or (rgb(0x4A9EE0, 0.9f + w * 0.06f) and 0xFFFFFF)
        }
    }
}
