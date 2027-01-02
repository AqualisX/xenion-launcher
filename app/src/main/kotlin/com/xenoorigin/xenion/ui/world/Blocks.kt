package com.xenoorigin.xenion.ui.world

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** How a grey picture from the game gets its colour: from the map ([Island.grass]…) or always the same. */
enum class Tint { NONE, GRASS, FOLIAGE, WATER, BIRCH, SPRUCE, RED, ORANGE, GOLD }

/**
 * The block pictures the 3D world uses, in their place in the atlas (8 × 8 tiles of 16 px).
 * [file] is the picture's name in the game's files; with "Game blocks" on, the world reads it from the
 * game installed on this phone. Otherwise (and for anything missing) our own smooth one is drawn.
 */
enum class Tile(val file: String, val tint: Tint = Tint.NONE) {
    GRASS_TOP("grass_block_top", Tint.GRASS), GRASS_SIDE("grass_block_side"), DIRT("dirt"), STONE("stone"),
    CHERRY_LOG("cherry_log"), CHERRY_LOG_TOP("cherry_log_top"), CHERRY_LEAVES("cherry_leaves"), PETALS("pink_petals"),
    SHORT_GRASS("short_grass", Tint.GRASS), DAISY("oxeye_daisy"), ALLIUM("allium"), DANDELION("dandelion"),
    BLUET("azure_bluet"), POPPY("poppy"), CORNFLOWER("cornflower"), WATER("water_still", Tint.WATER),
    OAK_LOG("oak_log"), OAK_LOG_TOP("oak_log_top"), OAK_LEAVES("oak_leaves", Tint.FOLIAGE), FERN("fern", Tint.GRASS),
    BIRCH_LOG("birch_log"), BIRCH_LOG_TOP("birch_log_top"), BIRCH_LEAVES("birch_leaves", Tint.BIRCH), DEAD_BUSH("dead_bush"),
    SPRUCE_LOG("spruce_log"), SPRUCE_LOG_TOP("spruce_log_top"), SPRUCE_LEAVES("spruce_leaves", Tint.SPRUCE), SNOW("snow"),
    GRASS_SNOW("grass_block_snow"), ICE("ice"), SAND("sand"), SANDSTONE("sandstone"),
    CACTUS("cactus_side"), CACTUS_TOP("cactus_top"), JUNGLE_LOG("jungle_log"), JUNGLE_LOG_TOP("jungle_log_top"),
    PALM_LEAVES("jungle_leaves", Tint.FOLIAGE), RED_LEAVES("oak_leaves", Tint.RED), ORANGE_LEAVES("oak_leaves", Tint.ORANGE), GOLD_LEAVES("birch_leaves", Tint.GOLD),
    PUMPKIN("pumpkin_side"), PUMPKIN_TOP("pumpkin_top"), LEAF_LITTER("leaf_litter", Tint.ORANGE), MUSHROOM("red_mushroom"),
    LILY("lily_pad", Tint.FOLIAGE), PLANKS("spruce_planks"), LANTERN("lantern"), MOSS("moss_block"),
    COBBLE("cobblestone"), GRAVEL("gravel"), DEEPSLATE("deepslate"), MAGMA("magma"),
    BLACKSTONE("blackstone"), END_STONE("end_stone"), AMETHYST("amethyst_block"), COPPER("oxidized_copper"),
    PATH("dirt_path_top"),
    ;

    val col get() = ordinal % Atlas.COLS
    val row get() = ordinal / Atlas.COLS
    /** The picture has holes you see through; the others are whole and can be drawn the quick way. */
    val holes get() = file.endsWith("_leaves") || file.startsWith("cactus") || this in PLANTS

    private companion object {
        val PLANTS = setOf(PETALS, SHORT_GRASS, DAISY, ALLIUM, DANDELION, BLUET, POPPY, CORNFLOWER, FERN, DEAD_BUSH, LEAF_LITTER, MUSHROOM, LILY, LANTERN)
    }
}

object Atlas {
    const val COLS = 8
    const val TILE = 16
    const val SIZE = COLS * TILE
    /** A hair inside each tile so the neighbour's edge never bleeds in. */
    private const val INSET = 0.02f / SIZE

    /** u0, v0, u1, v1 of [t] in the atlas (v down, like the picture). */
    fun uv(t: Tile): FloatArray {
        val s = 1f / COLS
        return floatArrayOf(t.col * s + INSET, t.row * s + INSET, (t.col + 1) * s - INSET, (t.row + 1) * s - INSET)
    }
}

/** Kinds of block that fill a whole cube. [leaf] blocks let some light by and move in the wind. */
enum class Block(val top: Tile, val side: Tile, val bottom: Tile, val leaf: Boolean = false, val glow: Boolean = false) {
    GRASS(Tile.GRASS_TOP, Tile.GRASS_SIDE, Tile.DIRT), DIRT(Tile.DIRT, Tile.DIRT, Tile.DIRT), STONE(Tile.STONE, Tile.STONE, Tile.STONE),
    MOSS(Tile.MOSS, Tile.MOSS, Tile.MOSS), COBBLE(Tile.COBBLE, Tile.COBBLE, Tile.COBBLE), GRAVEL(Tile.GRAVEL, Tile.GRAVEL, Tile.GRAVEL),
    SNOWY(Tile.SNOW, Tile.GRASS_SNOW, Tile.DIRT), SNOW(Tile.SNOW, Tile.SNOW, Tile.SNOW), ICE(Tile.ICE, Tile.ICE, Tile.ICE),
    SAND(Tile.SAND, Tile.SAND, Tile.SAND), SANDSTONE(Tile.SANDSTONE, Tile.SANDSTONE, Tile.SANDSTONE),
    CHERRY_LOG(Tile.CHERRY_LOG_TOP, Tile.CHERRY_LOG, Tile.CHERRY_LOG_TOP), CHERRY_LEAVES(Tile.CHERRY_LEAVES, Tile.CHERRY_LEAVES, Tile.CHERRY_LEAVES, leaf = true),
    OAK_LOG(Tile.OAK_LOG_TOP, Tile.OAK_LOG, Tile.OAK_LOG_TOP), OAK_LEAVES(Tile.OAK_LEAVES, Tile.OAK_LEAVES, Tile.OAK_LEAVES, leaf = true),
    BIRCH_LOG(Tile.BIRCH_LOG_TOP, Tile.BIRCH_LOG, Tile.BIRCH_LOG_TOP), BIRCH_LEAVES(Tile.BIRCH_LEAVES, Tile.BIRCH_LEAVES, Tile.BIRCH_LEAVES, leaf = true),
    SPRUCE_LOG(Tile.SPRUCE_LOG_TOP, Tile.SPRUCE_LOG, Tile.SPRUCE_LOG_TOP), SPRUCE_LEAVES(Tile.SPRUCE_LEAVES, Tile.SPRUCE_LEAVES, Tile.SPRUCE_LEAVES, leaf = true),
    SPRUCE_SNOWY(Tile.SNOW, Tile.SPRUCE_LEAVES, Tile.SPRUCE_LEAVES, leaf = true),
    JUNGLE_LOG(Tile.JUNGLE_LOG_TOP, Tile.JUNGLE_LOG, Tile.JUNGLE_LOG_TOP), PALM_LEAVES(Tile.PALM_LEAVES, Tile.PALM_LEAVES, Tile.PALM_LEAVES, leaf = true),
    RED_LEAVES(Tile.RED_LEAVES, Tile.RED_LEAVES, Tile.RED_LEAVES, leaf = true), ORANGE_LEAVES(Tile.ORANGE_LEAVES, Tile.ORANGE_LEAVES, Tile.ORANGE_LEAVES, leaf = true),
    GOLD_LEAVES(Tile.GOLD_LEAVES, Tile.GOLD_LEAVES, Tile.GOLD_LEAVES, leaf = true), PUMPKIN(Tile.PUMPKIN_TOP, Tile.PUMPKIN, Tile.PUMPKIN),
    CACTUS(Tile.CACTUS_TOP, Tile.CACTUS, Tile.CACTUS_TOP), DEEPSLATE(Tile.DEEPSLATE, Tile.DEEPSLATE, Tile.DEEPSLATE),
    BLACKSTONE(Tile.BLACKSTONE, Tile.BLACKSTONE, Tile.BLACKSTONE), MAGMA(Tile.MAGMA, Tile.MAGMA, Tile.MAGMA, glow = true),
    END_STONE(Tile.END_STONE, Tile.END_STONE, Tile.END_STONE), AMETHYST(Tile.AMETHYST, Tile.AMETHYST, Tile.AMETHYST),
    COPPER(Tile.COPPER, Tile.COPPER, Tile.COPPER), PATH(Tile.PATH, Tile.DIRT, Tile.DIRT),
    /** Grass on every side, for planets: there is no up on them. */
    TURF(Tile.GRASS_TOP, Tile.GRASS_TOP, Tile.GRASS_TOP), WATER(Tile.WATER, Tile.WATER, Tile.WATER),
    ;

    val opaque get() = !leaf
}

/**
 * A finished mesh: [FLOATS] floats a vertex, drawn as triangles: x y z, u v in the block pictures,
 * u v in the light map, which way it faces (0–5 up, down, south, north, east, west; 6 = a plant;
 * +8 = leaves, which light shines through; +16 = a loose bunch of leaves), and how much the wind moves it. The first [whole]
 * vertices are sides without holes, seen from the front only; what has holes comes after them.
 */
class Mesh(val data: FloatArray, val count: Int, val whole: Int) {
    companion object { const val FLOATS = 9 }
}

/** One lit surface: a corner, its two edges and which way it faces, in blocks. The light map keeps a small square for each. */
class Lit(val x: Float, val y: Float, val z: Float, val ux: Float, val uy: Float, val uz: Float, val vx: Float, val vy: Float, val vz: Float, val face: Int, val plant: Boolean = false, val glow: Boolean = false)

fun key(x: Int, y: Int, z: Int): Long = ((x + 512L) shl 40) or ((y + 512L) shl 20) or (z + 512L)
fun key2(x: Int, z: Int): Long = ((x + 512L) shl 20) or (z + 512L)
fun keyX(k: Long) = ((k ushr 40) - 512).toInt()
fun keyY(k: Long) = (((k ushr 20) and 0xFFFFF) - 512).toInt()
fun keyZ(k: Long) = ((k and 0xFFFFF) - 512).toInt()

/** The six ways a face can look. */
val FACES: Array<IntArray> = arrayOf(
    intArrayOf(0, 1, 0), intArrayOf(0, -1, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1), intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
)

/** Puts faces, plants and small boxes together into one [Mesh], and lists what the light map has to light. */
class MeshBuilder {
    private var data = FloatArray(1 shl 16)
    private var n = 0
    val lit = ArrayList<Lit>()
    /** For each side, whether its picture has holes. */
    private val holes = ArrayList<Boolean>()

    private fun put(x: Float, y: Float, z: Float, u: Float, v: Float, lu: Float, lv: Float, face: Float, sway: Float) {
        if (n + Mesh.FLOATS > data.size) data = data.copyOf(data.size * 2)
        data[n++] = x; data[n++] = y; data[n++] = z; data[n++] = u; data[n++] = v; data[n++] = lu; data[n++] = lv; data[n++] = face; data[n++] = sway
    }

    /**
     * Two triangles from four corners in order round the quad (left top, right top, right bottom, left
     * bottom), with their picture places. The light map place is worked out when the mesh is finished.
     */
    private fun quad(p: Array<FloatArray>, uv: Array<FloatArray>, face: Int, flag: Int, sway: FloatArray, l: Lit, open: Boolean) {
        val slot = lit.size; lit.add(l); holes.add(open)
        for (i in ORDER) put(p[i][0], p[i][1], p[i][2], uv[i][0], uv[i][1], (slot * 4 + i).toFloat(), 0f, (face + flag).toFloat(), sway[i])
    }

    private fun corners(t: FloatArray) = arrayOf(floatArrayOf(t[0], t[1]), floatArrayOf(t[2], t[1]), floatArrayOf(t[2], t[3]), floatArrayOf(t[0], t[3]))

    private fun side(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, dir: Int): Array<FloatArray> = when (dir) {
        0 -> arrayOf(floatArrayOf(x0, y1, z0), floatArrayOf(x1, y1, z0), floatArrayOf(x1, y1, z1), floatArrayOf(x0, y1, z1))
        1 -> arrayOf(floatArrayOf(x0, y0, z1), floatArrayOf(x1, y0, z1), floatArrayOf(x1, y0, z0), floatArrayOf(x0, y0, z0))
        2 -> arrayOf(floatArrayOf(x0, y1, z1), floatArrayOf(x1, y1, z1), floatArrayOf(x1, y0, z1), floatArrayOf(x0, y0, z1))
        3 -> arrayOf(floatArrayOf(x1, y1, z0), floatArrayOf(x0, y1, z0), floatArrayOf(x0, y0, z0), floatArrayOf(x1, y0, z0))
        4 -> arrayOf(floatArrayOf(x1, y1, z1), floatArrayOf(x1, y1, z0), floatArrayOf(x1, y0, z0), floatArrayOf(x1, y0, z1))
        else -> arrayOf(floatArrayOf(x0, y1, z0), floatArrayOf(x0, y1, z1), floatArrayOf(x0, y0, z1), floatArrayOf(x0, y0, z0))
    }

    private fun litOf(p: Array<FloatArray>, dir: Int, glow: Boolean = false) = Lit(
        p[0][0] / 16f, p[0][1] / 16f, p[0][2] / 16f,
        (p[1][0] - p[0][0]) / 16f, (p[1][1] - p[0][1]) / 16f, (p[1][2] - p[0][2]) / 16f,
        (p[3][0] - p[0][0]) / 16f, (p[3][1] - p[0][1]) / 16f, (p[3][2] - p[0][2]) / 16f, dir, glow = glow,
    )

    /** One side of the block at (x, y, z). [inset]: pulled in this far (cactus). */
    fun face(x: Int, y: Int, z: Int, dir: Int, b: Block) {
        val tile = when (dir) { 0 -> b.top; 1 -> b.bottom; else -> b.side }
        val i = if (b == Block.CACTUS && dir > 1) 1f else 0f
        val p = side(x * 16f + i, y * 16f, z * 16f + i, x * 16f + 16 - i, y * 16f + 16, z * 16f + 16 - i, dir)
        val leaf = b.leaf && tile != Tile.SNOW
        val sway = if (b.leaf) 0.5f else 0f
        quad(p, corners(Atlas.uv(tile)), dir, if (leaf) 8 else 0, FloatArray(4) { sway }, litOf(p, dir, b.glow), b.leaf || tile.holes)
    }

    /** Short grass or a flower: two crossed pictures; the tops sway in the wind. [tall]: times its usual height. */
    fun cross(x: Int, y: Int, z: Int, tile: Tile, jitter: Float, tall: Float = 1f) {
        val cx = x * 16f + 8 + (jitter - 0.5f) * 5; val cz = z * 16f + 8 + (jitter - 0.5f) * 4
        val y0 = y * 16f; val y1 = y0 + 16 * tall
        val r = 5.66f
        val uv = corners(Atlas.uv(tile))
        val sway = floatArrayOf(1.6f, 1.6f, 0f, 0f)
        val l = Lit(cx / 16f, y + 0.4f, cz / 16f, 0f, 0f, 0f, 0f, 0f, 0f, 0, plant = true)
        quad(arrayOf(floatArrayOf(cx - r, y1, cz - r), floatArrayOf(cx + r, y1, cz + r), floatArrayOf(cx + r, y0, cz + r), floatArrayOf(cx - r, y0, cz - r)), uv, 6, 0, sway, l, true)
        quad(arrayOf(floatArrayOf(cx - r, y1, cz + r), floatArrayOf(cx + r, y1, cz - r), floatArrayOf(cx + r, y0, cz - r), floatArrayOf(cx - r, y0, cz + r)), uv, 6, 0, sway, l, true)
    }

    /**
     * Leaves standing out of the leaf block at (x, y, z): two crossed bunches a little bigger than the
     * block, their edges cut ragged by the shader, so a tree is round and full and not a stack of cubes.
     * [dir]: the open side they are lit from.
     */
    fun bunch(x: Int, y: Int, z: Int, tile: Tile, dir: Int, turn: Float) {
        val d = FACES[dir]
        val cx = x * 16f + 8 + d[0] * 2.5f; val cy = y * 16f + 8 + d[1] * 2.5f; val cz = z * 16f + 8 + d[2] * 2.5f
        val uv = corners(Atlas.uv(tile)); val sway = FloatArray(4) { 0.8f }
        val l = Lit(cx / 16f, cy / 16f, cz / 16f, 0f, 0f, 0f, 0f, 0f, 0f, dir, plant = true)
        val lean = 3.5f * (turn - 0.5f)
        for (k in 0..1) {
            val a = (PI / 4 + k * PI / 2 + (turn - 0.5f) * 0.7).toFloat(); val s = sin(a) * 12.5f; val c = cos(a) * 12.5f
            quad(arrayOf(floatArrayOf(cx - c + lean, cy + 11.5f, cz - s), floatArrayOf(cx + c + lean, cy + 11.5f, cz + s), floatArrayOf(cx + c - lean, cy - 11.5f, cz + s), floatArrayOf(cx - c - lean, cy - 11.5f, cz - s)), uv, dir, 16, sway, l, true)
        }
    }

    /** Something lying flat on the block at height [h] (petals, fallen leaves, a lily pad), turned one of four ways. */
    fun flat(x: Int, h: Float, z: Int, tile: Tile, turn: Int) {
        val x0 = x * 16f; val z0 = z * 16f; val y = h + 0.15f
        val c = corners(Atlas.uv(tile))
        val p = arrayOf(floatArrayOf(x0, y, z0), floatArrayOf(x0 + 16, y, z0), floatArrayOf(x0 + 16, y, z0 + 16), floatArrayOf(x0, y, z0 + 16))
        quad(p, Array(4) { c[(it + turn) % 4] }, 0, 0, FloatArray(4), litOf(p, 0), true)
    }

    /** A box of any size in world units, each side showing the part of [tile] given in pixels (u0 v0 u1 v1). */
    fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, tile: Tile, sides: FloatArray, ends: FloatArray, glow: Boolean = false, skipBottom: Boolean = false) {
        val t = Atlas.uv(tile)
        fun part(a: FloatArray) = corners(floatArrayOf(t[0] + (t[2] - t[0]) * a[0] / 16f, t[1] + (t[3] - t[1]) * a[1] / 16f, t[0] + (t[2] - t[0]) * a[2] / 16f, t[1] + (t[3] - t[1]) * a[3] / 16f))
        for (d in 0..5) {
            if (d == 1 && skipBottom) continue
            val p = side(x0, y0, z0, x1, y1, z1, d)
            quad(p, part(if (d < 2) ends else sides), d, 0, FloatArray(4), litOf(p, d, glow), tile.holes)
        }
    }

    /** Water: the top at height [y] (world units). The shader moves it, so it needs no picture place. */
    fun water(x: Int, y: Float, z: Int) {
        val x0 = x * 16f; val z0 = z * 16f
        val p = arrayOf(floatArrayOf(x0, y, z0), floatArrayOf(x0 + 16, y, z0), floatArrayOf(x0 + 16, y, z0 + 16), floatArrayOf(x0, y, z0 + 16))
        quad(p, corners(floatArrayOf(0f, 0f, 1f, 1f)), 0, 0, FloatArray(4), litOf(p, 0), true)
    }

    /** Water falling down the side [dir] of column (x, z) from height [top], fading out at [bottom]. */
    fun fall(x: Int, z: Int, dir: Int, top: Float, bottom: Float) {
        val p = side(x * 16f, bottom, z * 16f, x * 16f + 16, top, z * 16f + 16, dir)
        quad(p, corners(floatArrayOf(0f, 0f, 1f, 1f)), dir, 0, floatArrayOf(0f, 0f, 1f, 1f), litOf(p, dir), true)
    }

    /** The mesh, with every surface's place in a light map [Bake.width] wide. */
    fun mesh(): Mesh {
        val h = Bake.height(lit.size).toFloat()
        val s = Mesh.FLOATS
        for (i in 0 until n / s) {
            val code = data[i * s + 5].toInt()
            val slot = code / 4; val c = code % 4
            val (u, v) = Bake.corner(slot, c)
            data[i * s + 5] = u / Bake.WIDTH; data[i * s + 6] = v / h
        }
        // the sides without holes first, each kind in the order it was added
        val side = 6 * s; val out = FloatArray(n); var o = 0
        for (open in booleanArrayOf(false, true)) for (q in holes.indices) if (holes[q] == open) { System.arraycopy(data, q * side, out, o, side); o += side }
        return Mesh(out, n / s, holes.count { !it } * 6)
    }

    private companion object { val ORDER = intArrayOf(0, 1, 2, 0, 2, 3) }
}
