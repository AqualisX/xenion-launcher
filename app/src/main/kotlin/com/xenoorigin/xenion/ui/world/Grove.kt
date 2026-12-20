package com.xenoorigin.xenion.ui.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The block pictures the lobby world uses, in their place in the atlas (4 × 4 tiles of 16 px).
 * [file] is the picture's name in the game's files; the world reads it from the game installed on
 * this phone, or draws a simple one of its own when there is none.
 */
enum class Tile(val file: String) {
    GRASS_TOP("grass_block_top"), GRASS_SIDE("grass_block_side"), DIRT("dirt"), STONE("stone"),
    LOG("cherry_log"), LOG_TOP("cherry_log_top"), LEAVES("cherry_leaves"), PETALS("pink_petals"),
    SHORT_GRASS("short_grass"), DAISY("oxeye_daisy"), ALLIUM("allium"), DANDELION("dandelion"),
    BLUET("azure_bluet"), WATER("water_still");

    val col get() = ordinal % Atlas.COLS
    val row get() = ordinal / Atlas.COLS

    companion object {
        val FLOWERS = listOf(DAISY, ALLIUM, DANDELION, BLUET)
    }
}

object Atlas {
    const val COLS = 4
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

/** A finished mesh: [FLOATS] floats a vertex (x y z, u v, shade, sway), drawn as triangles. */
class Mesh(val data: FloatArray, val count: Int) {
    companion object { const val FLOATS = 7 }
}

/**
 * The lobby's world: a small floating island in a cherry grove, built from blocks. It is the same
 * every time (a fixed seed), and only built once. One block is 16 units, the player's own scale,
 * and the player stands on the middle of block (0, 0) with feet at [FEET].
 */
object Grove {
    const val RADIUS = 12
    const val FEET_Y = 16f
    val FEET = floatArrayOf(8f, FEET_Y, 8f)

    /** Kinds of block that fill a whole cube. */
    enum class Block(val top: Tile, val side: Tile, val bottom: Tile, val opaque: Boolean = true) {
        GRASS(Tile.GRASS_TOP, Tile.GRASS_SIDE, Tile.DIRT), DIRT(Tile.DIRT, Tile.DIRT, Tile.DIRT),
        STONE(Tile.STONE, Tile.STONE, Tile.STONE), LOG(Tile.LOG_TOP, Tile.LOG, Tile.LOG_TOP),
        LEAVES(Tile.LEAVES, Tile.LEAVES, Tile.LEAVES, opaque = false),
    }

    data class Tree(val x: Int, val z: Int, val trunk: Int)

    /** Where the trees stand: round the back and the sides, never between the camera and you. */
    val TREES = listOf(Tree(-6, -6, 5), Tree(4, -8, 6), Tree(-9, 1, 4), Tree(8, -3, 5))
    /** The pond: middle and radius in blocks. */
    const val POND_X = 5.5f
    const val POND_Z = 4.5f
    const val POND_R = 2.2f

    class World(val blocks: Map<Long, Block>, val heights: Map<Long, Int>, val pond: Set<Long>, val canopy: List<FloatArray>)

    fun key(x: Int, y: Int, z: Int): Long = ((x + 512L) shl 40) or ((y + 512L) shl 20) or (z + 512L)
    fun key2(x: Int, z: Int): Long = ((x + 512L) shl 20) or (z + 512L)

    /** Smooth value noise in about -1..1, the same for the same place. */
    fun noise(x: Float, z: Float, seed: Int): Float {
        val x0 = floor(x).toInt(); val z0 = floor(z).toInt()
        val fx = x - x0; val fz = z - z0
        val sx = fx * fx * (3 - 2 * fx); val sz = fz * fz * (3 - 2 * fz)
        fun h(i: Int, j: Int): Float {
            var n = i * 374761393 + j * 668265263 + seed * 1442695041
            n = (n xor (n ushr 13)) * 1274126177
            return ((n xor (n ushr 16)) and 0xFFFF) / 32767.5f - 1f
        }
        val a = h(x0, z0) + (h(x0 + 1, z0) - h(x0, z0)) * sx
        val b = h(x0, z0 + 1) + (h(x0 + 1, z0 + 1) - h(x0, z0 + 1)) * sx
        return a + (b - a) * sz
    }

    fun inPond(x: Int, z: Int): Boolean {
        val dx = x + 0.5f - POND_X; val dz = z + 0.5f - POND_Z
        return dx * dx + dz * dz < POND_R * POND_R
    }

    /** Height of the grass at a column (the grass block's y); null = no island there. */
    fun height(x: Int, z: Int): Int? {
        val d = sqrt((x * x + z * z).toFloat()) + 1.6f * noise(x * 0.31f, z * 0.31f, 3)
        if (d > RADIUS) return null
        if (abs(x) <= 2 && abs(z) <= 2) return 0 // a flat place to stand
        if (inPond(x, z)) return -2
        val front = if (z > 1) 0.25f else 1f
        val hills = (1.4f * front * (noise(x * 0.18f, z * 0.18f, 11) + 0.35f)).coerceAtLeast(0f)
        val back = ((-z - 3) / 3.5f).coerceIn(0f, 2.2f)
        val edge = if (d > RADIUS - 1.5f) -0.6f else 0f
        return (hills + back + edge).toInt().coerceAtLeast(0)
    }

    fun build(): World {
        val blocks = HashMap<Long, Block>()
        val heights = HashMap<Long, Int>()
        val pond = HashSet<Long>()
        for (x in -RADIUS - 2..RADIUS + 2) for (z in -RADIUS - 2..RADIUS + 2) {
            val h = height(x, z) ?: continue
            heights[key2(x, z)] = h
            val d = sqrt((x * x + z * z).toFloat())
            // the underside: deep in the middle, thin at the edge, a little uneven
            val depth = (2.5f + (RADIUS - d).coerceAtLeast(0f) * 0.85f + 2f * noise(x * 0.4f, z * 0.4f, 21)).toInt().coerceAtLeast(2)
            val top = if (inPond(x, z)) { pond.add(key2(x, z)); -2 } else h
            for (y in (top - depth)..top) {
                blocks[key(x, y, z)] = when {
                    y == top && !inPond(x, z) -> Block.GRASS
                    y >= top - 2 -> Block.DIRT
                    else -> Block.STONE
                }
            }
        }
        val canopy = ArrayList<FloatArray>()
        val r = Random(7)
        for (t in TREES) {
            val base = (heights[key2(t.x, t.z)] ?: 0) + 1
            for (y in base until base + t.trunk) blocks[key(t.x, y, t.z)] = Block.LOG
            // one bent branch like a cherry tree's
            val bx = if (t.x < 0) 1 else -1
            blocks[key(t.x + bx, base + t.trunk - 2, t.z)] = Block.LOG
            val cy = base + t.trunk
            // a wide, flat crown with ragged edges, and a few leaves hanging under it
            for (dx in -4..4) for (dy in -1..2) for (dz in -4..4) {
                val e = (dx * dx) / 14f + (dy - 0.4f) * (dy - 0.4f) / 2.6f + (dz * dz) / 14f
                if (e > 1f + 0.35f * noise((t.x + dx) * 0.9f, (t.z + dz + dy * 7) * 0.9f, 5)) continue
                val k = key(t.x + dx, cy + dy, t.z + dz)
                if (blocks[k] == null) blocks[k] = Block.LEAVES
                if (dy == 2 || (abs(dx) + abs(dz) >= 4 && dy >= 0)) canopy.add(floatArrayOf((t.x + dx) * 16f + 8f, (cy + dy) * 16f, (t.z + dz) * 16f + 8f))
            }
            repeat(6) {
                val hx = t.x + r.nextInt(-3, 4); val hz = t.z + r.nextInt(-3, 4)
                if (blocks[key(hx, cy - 1, hz)] == Block.LEAVES && blocks[key(hx, cy - 2, hz)] == null) blocks[key(hx, cy - 2, hz)] = Block.LEAVES
            }
        }
        return World(blocks, heights, pond, canopy)
    }

    class Meshes(val solid: Mesh, val water: Mesh, val canopy: List<FloatArray>)

    /** The world as triangles: the solid blocks and plants, and the pond's water on its own. */
    fun meshes(w: World = build()): Meshes {
        val out = Builder()
        val dirs = arrayOf(
            intArrayOf(0, 1, 0), intArrayOf(0, -1, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1), intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
        )
        for ((k, b) in w.blocks) {
            val x = ((k ushr 40) - 512).toInt(); val y = (((k ushr 20) and 0xFFFFF) - 512).toInt(); val z = ((k and 0xFFFFF) - 512).toInt()
            for ((i, d) in dirs.withIndex()) {
                val n = w.blocks[key(x + d[0], y + d[1], z + d[2])]
                if (!visible(b, n)) continue
                val tile = when (i) { 0 -> b.top; 1 -> b.bottom; else -> b.side }
                out.face(x, y, z, i, tile, if (b == Block.LEAVES) 0.5f else 0f, if (i == 0 && b.opaque) ao(w, x, y, z) else null)
            }
        }
        // plants and petals on the grass
        val r = Random(42)
        for ((k2, h) in w.heights) {
            val x = ((k2 ushr 20) - 512).toInt(); val z = ((k2 and 0xFFFFF) - 512).toInt()
            if (k2 in w.pond) continue
            if (w.blocks[key(x, h + 1, z)] != null) continue
            val nearTree = TREES.minOf { (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) }
            val roll = r.nextFloat()
            val pick = r.nextInt(4)
            val stand = abs(x) <= 1 && abs(z) <= 1
            val petals = if (nearTree < 18) 0.5f else 0.14f
            if (r.nextFloat() < petals) out.petals(x, h, z, pick)
            if (stand || abs(x) + abs(z) > RADIUS - 1) continue
            when {
                roll < 0.14f -> out.cross(x, h + 1, z, Tile.SHORT_GRASS, r.nextFloat())
                roll < 0.19f -> out.cross(x, h + 1, z, Tile.FLOWERS[pick], r.nextFloat())
            }
        }
        val water = Builder()
        for (k2 in w.pond) {
            val x = ((k2 ushr 20) - 512).toInt(); val z = ((k2 and 0xFFFFF) - 512).toInt()
            water.water(x, z)
        }
        return Meshes(out.mesh(), water.mesh(), w.canopy)
    }

    /** A face shows unless a solid block covers it; leaves hide the leaves behind them too. */
    fun visible(self: Block, next: Block?): Boolean = when {
        next == null -> true
        next.opaque -> false
        else -> self != Block.LEAVES
    }

    /** Soft shadow in the corners of a top face where blocks rise round it (like smooth lighting). */
    private fun ao(w: World, x: Int, y: Int, z: Int): FloatArray {
        fun solid(dx: Int, dz: Int) = w.blocks[key(x + dx, y + 1, z + dz)]?.opaque == true
        // corners in face order: (0,0) (1,0) (1,1) (0,1) of x,z
        val c = arrayOf(intArrayOf(-1, -1), intArrayOf(1, -1), intArrayOf(1, 1), intArrayOf(-1, 1))
        return FloatArray(4) { i ->
            val (sx, sz) = c[i][0] to c[i][1]
            val a = solid(sx, 0); val b = solid(0, sz); val cc = solid(sx, sz)
            val n = if (a && b) 3 else listOf(a, b, cc).count { it }
            floatArrayOf(1f, 0.82f, 0.68f, 0.55f)[n]
        }
    }

    private class Builder {
        var data = FloatArray(1 shl 16)
        var n = 0
        fun put(x: Float, y: Float, z: Float, u: Float, v: Float, shade: Float, sway: Float) {
            if (n + Mesh.FLOATS > data.size) data = data.copyOf(data.size * 2)
            data[n++] = x; data[n++] = y; data[n++] = z; data[n++] = u; data[n++] = v; data[n++] = shade; data[n++] = sway
        }

        /** Two triangles from four corners given with their uv, in order round the quad. */
        fun quad(p: Array<FloatArray>, uv: Array<FloatArray>, shade: FloatArray, sway: FloatArray) {
            for (i in intArrayOf(0, 1, 2, 0, 2, 3)) put(p[i][0], p[i][1], p[i][2], uv[i][0], uv[i][1], shade[i], sway[i])
        }

        fun face(x: Int, y: Int, z: Int, dir: Int, tile: Tile, sway: Float, ao: FloatArray?) {
            val x0 = x * 16f; val y0 = y * 16f; val z0 = z * 16f; val x1 = x0 + 16; val y1 = y0 + 16; val z1 = z0 + 16
            val t = Atlas.uv(tile)
            val shade = when (dir) { 0 -> 1f; 1 -> 0.5f; 2, 3 -> 0.8f; else -> 0.62f }
            val p: Array<FloatArray> = when (dir) {
                0 -> arrayOf(floatArrayOf(x0, y1, z0), floatArrayOf(x1, y1, z0), floatArrayOf(x1, y1, z1), floatArrayOf(x0, y1, z1))
                1 -> arrayOf(floatArrayOf(x0, y0, z0), floatArrayOf(x1, y0, z0), floatArrayOf(x1, y0, z1), floatArrayOf(x0, y0, z1))
                2 -> arrayOf(floatArrayOf(x0, y1, z1), floatArrayOf(x1, y1, z1), floatArrayOf(x1, y0, z1), floatArrayOf(x0, y0, z1))
                3 -> arrayOf(floatArrayOf(x1, y1, z0), floatArrayOf(x0, y1, z0), floatArrayOf(x0, y0, z0), floatArrayOf(x1, y0, z0))
                4 -> arrayOf(floatArrayOf(x1, y1, z1), floatArrayOf(x1, y1, z0), floatArrayOf(x1, y0, z0), floatArrayOf(x1, y0, z1))
                else -> arrayOf(floatArrayOf(x0, y1, z0), floatArrayOf(x0, y1, z1), floatArrayOf(x0, y0, z1), floatArrayOf(x0, y0, z0))
            }
            val uv = arrayOf(floatArrayOf(t[0], t[1]), floatArrayOf(t[2], t[1]), floatArrayOf(t[2], t[3]), floatArrayOf(t[0], t[3]))
            val s = FloatArray(4) { shade * (ao?.get(it) ?: 1f) }
            quad(p, uv, s, FloatArray(4) { sway })
        }

        /** Short grass or a flower: two crossed pictures; the tops sway in the wind. */
        fun cross(x: Int, y: Int, z: Int, tile: Tile, jitter: Float) {
            val cx = x * 16f + 8 + (jitter - 0.5f) * 5; val cz = z * 16f + 8 + (jitter - 0.5f) * 4
            val y0 = y * 16f; val y1 = y0 + 16
            val t = Atlas.uv(tile)
            val r = 5.66f
            val uv = arrayOf(floatArrayOf(t[0], t[1]), floatArrayOf(t[2], t[1]), floatArrayOf(t[2], t[3]), floatArrayOf(t[0], t[3]))
            val sway = floatArrayOf(1.6f, 1.6f, 0f, 0f)
            val shade = floatArrayOf(0.95f, 0.95f, 0.8f, 0.8f)
            quad(arrayOf(floatArrayOf(cx - r, y1, cz - r), floatArrayOf(cx + r, y1, cz + r), floatArrayOf(cx + r, y0, cz + r), floatArrayOf(cx - r, y0, cz - r)), uv, shade, sway)
            quad(arrayOf(floatArrayOf(cx - r, y1, cz + r), floatArrayOf(cx + r, y1, cz - r), floatArrayOf(cx + r, y0, cz - r), floatArrayOf(cx - r, y0, cz + r)), uv, shade, sway)
        }

        /** Fallen petals lying flat on the grass, turned one of four ways. */
        fun petals(x: Int, h: Int, z: Int, turn: Int) {
            val x0 = x * 16f; val z0 = z * 16f; val y = (h + 1) * 16f + 0.15f
            val t = Atlas.uv(Tile.PETALS)
            val c = arrayOf(floatArrayOf(t[0], t[1]), floatArrayOf(t[2], t[1]), floatArrayOf(t[2], t[3]), floatArrayOf(t[0], t[3]))
            val uv = Array(4) { c[(it + turn) % 4] }
            quad(arrayOf(floatArrayOf(x0, y, z0), floatArrayOf(x0 + 16, y, z0), floatArrayOf(x0 + 16, y, z0 + 16), floatArrayOf(x0, y, z0 + 16)), uv, FloatArray(4) { 1f }, FloatArray(4))
        }

        /** The pond's surface, a little under the grass; uv 0..1 a block (the water picture moves on its own). */
        fun water(x: Int, z: Int) {
            val x0 = x * 16f; val z0 = z * 16f; val y = Grove.FEET_Y - 2f
            val uv = arrayOf(floatArrayOf(0f, 0f), floatArrayOf(1f, 0f), floatArrayOf(1f, 1f), floatArrayOf(0f, 1f))
            quad(arrayOf(floatArrayOf(x0, y, z0), floatArrayOf(x0 + 16, y, z0), floatArrayOf(x0 + 16, y, z0 + 16), floatArrayOf(x0, y, z0 + 16)), uv, FloatArray(4) { 1f }, FloatArray(4))
        }

        fun mesh() = Mesh(data.copyOf(n), n / Mesh.FLOATS)
    }
}

/**
 * Cherry petals drifting down from the trees: each starts somewhere in a crown, falls slowly,
 * swings side to side and turns, and fades out near the ground before starting again.
 */
object Petals {
    const val COUNT = 40
    /** x y z, angle, alpha for each petal at time [t] (seconds). */
    fun at(t: Double, canopy: List<FloatArray>, out: FloatArray = FloatArray(COUNT * 5)): FloatArray {
        if (canopy.isEmpty()) return out
        for (i in 0 until COUNT) {
            val life = 9.0 + (i * 37 % 11) * 0.5
            val phase = (i * 0.618 * life) % life
            val cycle = ((t + phase) / life).toLong()
            val age = ((t + phase) % life).toFloat()
            val from = canopy[((i * 131 + cycle * 17) % canopy.size).toInt()]
            val fall = age * (9f + (i % 5))
            val swing = sin(age * 1.7f + i).toFloat()
            out[i * 5] = from[0] + age * 6f + swing * 7f
            out[i * 5 + 1] = from[1] - fall
            out[i * 5 + 2] = from[2] + cos(age * 1.3f + i * 2f) * 6f
            out[i * 5 + 3] = age * (1.5f + (i % 3)) + i
            out[i * 5 + 4] = (age / 0.8f).coerceAtMost(1f) * ((life.toFloat() - age) / 1.5f).coerceIn(0f, 1f)
        }
        return out
    }
}
