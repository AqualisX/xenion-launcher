package com.xenoorigin.xenion.ui.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** What drifts through the air on an island. */
enum class Drift { PETALS, LEAVES, SNOW, POLLEN }

/**
 * The places to stand in, all small floating islands of blocks and all nature. [label] is saved in
 * the settings and shown in Appearance, so it never changes. Colours are for the pictures the game
 * colours by biome.
 */
enum class Island(val label: String, val grass: Int, val foliage: Int, val water: Int, val drift: Drift) {
    CHERRY("Cherry grove", 0x9CCB57, 0x9CCB57, 0x5DB7EF, Drift.PETALS),
    MEADOW("Flower meadow", 0x79B556, 0x5FA544, 0x3F8FE0, Drift.POLLEN),
    AUTUMN("Autumn woods", 0xAFA24A, 0xC9A23B, 0x4A8FBF, Drift.LEAVES),
    PINES("Snowy pines", 0x80B497, 0x60A17B, 0x3D57D6, Drift.SNOW),
    OASIS("Oasis", 0xBFB755, 0x79A83A, 0x2FB6C6, Drift.POLLEN);

    /** What its ground sends back of the sunlight. */
    val ground: FloatArray get() = when (this) {
        PINES -> floatArrayOf(0.62f, 0.66f, 0.72f)
        OASIS -> floatArrayOf(0.70f, 0.58f, 0.38f)
        else -> FloatArray(3) { val c = ((grass shr (16 - 8 * it)) and 255) / 255f; c * c * 0.75f + 0.06f }
    }

    companion object {
        fun of(label: String?): Island = entries.firstOrNull { it.label == label } ?: CHERRY
    }
}

/**
 * Builds the islands. Each is the same every time (fixed seeds). One block is 16 units, the player's
 * own scale; the player stands on the middle of block (0, 0) with feet at [FEET], on a flat place
 * kept clear, whatever the island.
 */
object Islands {
    const val RADIUS = 14
    const val FEET_Y = 16f
    val FEET = floatArrayOf(8f, FEET_Y, 8f)

    /** One built place. [canopy]: where leaves can fall from. [lamps]: lantern middles, in blocks. */
    class World(
        val island: Island, val blocks: Map<Long, Block>, val heights: Map<Long, Int>, val water: Map<Long, Int>,
        val canopy: List<FloatArray>, val lamps: List<FloatArray>, val falls: List<IntArray>, val trees: List<IntArray>,
    )

    class Meshes(val world: World, val solid: Mesh, val water: Mesh, val solidLit: List<Lit>, val waterLit: List<Lit>)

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

    /** The pond: middle and radius in blocks, a little uneven round its edge. */
    private fun pondAt(i: Island): FloatArray = when (i) {
        Island.CHERRY -> floatArrayOf(6.5f, 4.5f, 2.9f)
        Island.MEADOW -> floatArrayOf(-7.5f, 2.5f, 2.8f)
        Island.AUTUMN -> floatArrayOf(6.5f, 5f, 2.5f)
        Island.PINES -> floatArrayOf(-6.5f, 4.5f, 3f)
        Island.OASIS -> floatArrayOf(6.8f, 2.4f, 4f)
    }

    fun inWater(i: Island, x: Int, z: Int): Boolean {
        if (abs(x) <= 2 && abs(z) <= 2) return false
        val p = pondAt(i)
        val dx = x + 0.5f - p[0]; val dz = z + 0.5f - p[1]
        if (sqrt(dx * dx + dz * dz) + 0.5f * noise(x * 0.7f, z * 0.7f, 31) < p[2]) return true
        // the meadow's stream: from the pond to the edge, where it falls off the island
        if (i == Island.MEADOW && x < -7) return abs(z + 0.5f - (2.5f + 0.9f * sin((x + 7) * 0.5f))) < 1.1f
        return false
    }

    /** Height of the ground at a column (the top block's y); null = no island there. */
    fun height(i: Island, x: Int, z: Int): Int? {
        val seed = 3 + i.ordinal * 17
        val d = sqrt((x * x + z * z).toFloat()) + 1.8f * noise(x * 0.28f, z * 0.28f, seed)
        if (d > RADIUS) return null
        if (abs(x) <= 2 && abs(z) <= 2) return 0 // a flat place to stand
        val near = pondAt(i).let { sqrt((x + 0.5f - it[0]) * (x + 0.5f - it[0]) + (z + 0.5f - it[1]) * (z + 0.5f - it[1])) - it[2] }
        if (inWater(i, x, z)) return 0
        if (abs(x) <= 4 && abs(z) <= 4) return 0 // and for friends round you
        val front = if (z > 1) 0.25f else 1f
        val wave = noise(x * 0.17f, z * 0.17f, seed + 8) + 0.35f
        val back = ((-z - 3) / 3.5f).coerceIn(0f, 2.4f)
        val raw = when (i) {
            Island.CHERRY, Island.AUTUMN -> 1.5f * front * wave.coerceAtLeast(0f) + back
            Island.MEADOW -> 1.1f * front * wave.coerceAtLeast(0f) + back * 0.55f
            // a rocky ridge behind you
            Island.PINES -> 1.2f * front * wave.coerceAtLeast(0f) + back + (6.5f - abs(x - 3) * 0.75f - abs(z + 10.5f) * 1.1f).coerceAtLeast(0f)
            Island.OASIS -> 1.8f * front * (0.5f + 0.5f * sin(x * 0.42f + z * 0.7f + noise(x * 0.2f, z * 0.2f, 9))) * ((near + 0.5f) / 4f).coerceIn(0f, 1f) + back * 0.6f
        }
        val edge = if (d > RADIUS - 1.5f) -0.7f else 0f
        val low = if (near < 1.6f) 0f else raw + edge
        return low.toInt().coerceAtLeast(0)
    }

    /** A trodden path that winds from where you stand up to the back of the island. */
    fun onPath(i: Island, x: Int, z: Int): Boolean {
        if (z > 3 || z < -RADIUS + 2 || inWaterNear(i, x, z)) return false
        val turn = if (i == Island.MEADOW || i == Island.PINES) -1f else 1f
        val mid = turn * (1.5f * sin((z - 2) * 0.42f) - z * 0.12f)
        return abs(x - mid) < 1.05f + 0.35f * noise(x * 0.9f, z * 0.9f, 61)
    }

    private fun path(i: Island, n: Int): Block = when (i) {
        Island.PINES -> if (n == 0) Block.COBBLE else Block.GRAVEL
        Island.OASIS -> if (n < 6) Block.SANDSTONE else Block.SAND
        else -> if (n == 0) Block.GRAVEL else Block.PATH
    }

    private fun ground(i: Island, x: Int, z: Int, h: Int, r: Random): Block = when (i) {
        Island.CHERRY, Island.MEADOW -> if (inWaterNear(i, x, z) && r.nextFloat() < 0.35f) Block.GRAVEL else Block.GRASS
        Island.AUTUMN -> if (noise(x * 0.5f, z * 0.5f, 77) > 0.5f) Block.MOSS else Block.GRASS
        Island.PINES -> if (h >= 5) (if (r.nextFloat() < 0.6f) Block.SNOW else Block.STONE) else Block.SNOWY
        Island.OASIS -> if (inWaterNear(i, x, z)) Block.GRASS else Block.SAND
    }

    internal fun inWaterNear(i: Island, x: Int, z: Int): Boolean {
        for (dx in -1..1) for (dz in -1..1) if (inWater(i, x + dx, z + dz)) return true
        return false
    }

    /** x, z, trunk height, kind (the tree builders below know what each number means). */
    private fun treesOf(i: Island): List<IntArray> = when (i) {
        Island.CHERRY -> listOf(intArrayOf(-7, -6, 5, 0), intArrayOf(4, -9, 6, 0), intArrayOf(-11, 1, 4, 0), intArrayOf(10, -3, 5, 0))
        Island.MEADOW -> listOf(intArrayOf(-6, -8, 5, 1), intArrayOf(2, -10, 7, 2), intArrayOf(9, -5, 5, 1), intArrayOf(6, -9, 6, 2), intArrayOf(-11, -3, 6, 2))
        Island.AUTUMN -> listOf(intArrayOf(-6, -7, 5, 3), intArrayOf(3, -9, 6, 4), intArrayOf(-11, -1, 5, 4), intArrayOf(9, -4, 5, 5), intArrayOf(-2, -12, 7, 5), intArrayOf(-10, 5, 4, 3))
        Island.PINES -> listOf(intArrayOf(-7, -7, 9, 6), intArrayOf(-3, -9, 7, 6), intArrayOf(10, -6, 8, 6), intArrayOf(-11, -2, 7, 6), intArrayOf(6, -12, 6, 6))
        Island.OASIS -> listOf(intArrayOf(9, -3, 7, 7), intArrayOf(3, -5, 6, 7), intArrayOf(11, 4, 5, 7), intArrayOf(-8, -7, 6, 7))
    }

    fun build(i: Island): World {
        val blocks = HashMap<Long, Block>()
        val heights = HashMap<Long, Int>()
        val water = HashMap<Long, Int>()
        val r = Random(7 + i.ordinal)
        val deep = if (i == Island.OASIS) Block.SANDSTONE else Block.STONE
        val under = when (i) { Island.OASIS -> Block.SAND; else -> Block.DIRT }
        for (x in -RADIUS - 2..RADIUS + 2) for (z in -RADIUS - 2..RADIUS + 2) {
            val h = height(i, x, z) ?: continue
            val d = sqrt((x * x + z * z).toFloat())
            // the underside: deep in the middle, thin at the edge, a little uneven
            val depth = (2.5f + (RADIUS - d).coerceAtLeast(0f) * 0.85f + 2.2f * noise(x * 0.4f, z * 0.4f, 21)).toInt().coerceAtLeast(2)
            val wet = inWater(i, x, z)
            val top = if (wet) -2 else h
            if (wet) water[key2(x, z)] = 0 else heights[key2(x, z)] = h
            for (y in (minOf(top, 0) - depth)..top) blocks[key(x, y, z)] = when {
                y == top && wet -> if (r.nextInt(3) == 0) Block.GRAVEL else if (i == Island.OASIS) Block.SAND else Block.DIRT
                y == top -> ground(i, x, z, h, r).let { if (h == 0 && onPath(i, x, z)) path(i, Math.floorMod(x * 7 + z * 13 + x * z, 9)) else it }
                y >= top - 2 -> if (i == Island.PINES && h >= 4) Block.STONE else under
                else -> if (r.nextInt(7) == 0) Block.COBBLE else deep
            }
        }
        // where the stream leaves the island it falls: the open side of each edge column of water
        val falls = ArrayList<IntArray>()
        if (i == Island.MEADOW) for (k in water.keys) {
            val x = (k ushr 20).toInt() - 512; val z = (k and 0xFFFFF).toInt() - 512
            if (x < -9 && height(i, x - 1, z) == null) falls.add(intArrayOf(x, z, 5))
        }
        val canopy = ArrayList<FloatArray>()
        val trees = treesOf(i)
        for (t in trees) tree(blocks, t, (heights[key2(t[0], t[1])] ?: 0) + 1, r)
        for ((k, b) in blocks) if (b.leaf && blocks[k + (1L shl 20)] == null) canopy.add(floatArrayOf(keyX(k) * 16f + 8, keyY(k) * 16f, keyZ(k) * 16f + 8))
        canopy.sortWith(compareBy({ it[0] }, { it[2] }, { it[1] }))
        // small rocks floating further out, to give the sky some depth
        for ((n, c) in listOf(intArrayOf(-25, 3, -17, 3), intArrayOf(24, 6, -21, 3), intArrayOf(19, -6, 17, 2), intArrayOf(-22, -4, 14, 2), intArrayOf(3, 8, -31, 4)).withIndex()) {
            val rad = c[3]
            for (dx in -rad..rad) for (dz in -rad..rad) {
                val d = sqrt((dx * dx + dz * dz).toFloat()) + 0.7f * noise(dx * 0.8f + n * 9, dz * 0.8f, 55)
                if (d > rad) continue
                val dep = ((rad - d) * 1.3f + 1f).toInt()
                for (y in -dep..0) blocks[key(c[0] + dx, c[1] + y, c[2] + dz)] = if (y == 0) (if (i == Island.OASIS) Block.SAND else if (i == Island.PINES) Block.SNOWY else Block.GRASS) else if (y > -2) under else deep
            }
            if (rad >= 3) tree(blocks, intArrayOf(c[0], c[2], 3 + n % 2, trees[n % trees.size][3]), c[1] + 1, r)
        }
        // odds and ends
        when (i) {
            Island.AUTUMN -> for ((x, z) in listOf(-4 to -4, 5 to -4, 6 to -3)) heights[key2(x, z)]?.let { blocks[key(x, it + 1, z)] = Block.PUMPKIN }
            Island.OASIS -> for ((x, z, n) in listOf(Triple(-6, -3, 3), Triple(-10, 3, 2), Triple(0, -9, 3))) heights[key2(x, z)]?.let { h -> for (y in 1..n) blocks[key(x, h + y, z)] = Block.CACTUS }
            Island.CHERRY, Island.MEADOW -> for ((x, z) in listOf(-4 to -9, 7 to -7)) heights[key2(x, z)]?.let { if (blocks[key(x, it + 1, z)] == null) blocks[key(x, it + 1, z)] = Block.MOSS }
            Island.PINES -> {}
        }
        val lamps = lampsOf(i).mapNotNull { (x, z) -> heights[key2(x, z)]?.takeIf { blocks[key(x, it + 1, z)] == null }?.let { floatArrayOf(x + 0.5f, it + 2.45f, z + 0.5f) } }
        return World(i, blocks, heights, water, canopy, lamps, falls, trees)
    }

    /** Lantern posts: one near you, one further back. */
    private fun lampsOf(i: Island): List<Pair<Int, Int>> = when (i) {
        Island.CHERRY -> listOf(-3 to -2, 6 to -5)
        Island.MEADOW -> listOf(3 to -3, -4 to -5)
        Island.AUTUMN -> listOf(-3 to -3, 4 to -6)
        Island.PINES -> listOf(3 to -2, -5 to -3)
        Island.OASIS -> listOf(-3 to -3, 2 to -7)
    }

    private fun tree(blocks: HashMap<Long, Block>, t: IntArray, base: Int, r: Random) {
        val (x, z, trunk, kind) = t
        fun log(px: Int, y: Int, pz: Int, b: Block) { blocks[key(px, y, pz)] = b }
        fun leaf(px: Int, y: Int, pz: Int, b: Block) { val k = key(px, y, pz); if (blocks[k] == null) blocks[k] = b }
        when (kind) {
            0 -> { // cherry: a bent branch, and a wide flat crown with a few leaves hanging under it
                for (y in base until base + trunk) log(x, y, z, Block.CHERRY_LOG)
                val bx = if (x < 0) 1 else -1
                log(x + bx, base + trunk - 2, z, Block.CHERRY_LOG)
                val cy = base + trunk
                for (dx in -4..4) for (dy in -1..2) for (dz in -4..4) {
                    val e = (dx * dx) / 14f + (dy - 0.4f) * (dy - 0.4f) / 2.6f + (dz * dz) / 14f
                    if (e > 1f + 0.35f * noise((x + dx) * 0.9f, (z + dz + dy * 7) * 0.9f, 5)) continue
                    leaf(x + dx, cy + dy, z + dz, Block.CHERRY_LEAVES)
                }
                repeat(8) {
                    val hx = x + r.nextInt(-3, 4); val hz = z + r.nextInt(-3, 4)
                    if (blocks[key(hx, cy - 1, hz)] == Block.CHERRY_LEAVES && blocks[key(hx, cy - 2, hz)] == null) blocks[key(hx, cy - 2, hz)] = Block.CHERRY_LEAVES
                }
            }
            1, 3, 4, 5, 2 -> { // round crowns: oak, birch (tall and narrow) and the autumn colours
                val birch = kind == 2 || kind == 5
                val wood = if (birch) Block.BIRCH_LOG else Block.OAK_LOG
                val green = when (kind) { 1 -> Block.OAK_LEAVES; 2 -> Block.BIRCH_LEAVES; 3 -> Block.RED_LEAVES; 4 -> Block.ORANGE_LEAVES; else -> Block.GOLD_LEAVES }
                for (y in base until base + trunk) log(x, y, z, wood)
                val wide = if (birch) 2.3f else 3.1f; val tall = if (birch) 3f else 2.4f
                val cy = base + trunk - 0.4f
                for (dx in -4..4) for (dy in -4..4) for (dz in -4..4) {
                    val y = cy.toInt() + dy
                    val e = (dx * dx + dz * dz) / (wide * wide) + (y - cy) * (y - cy) / (tall * tall)
                    if (e > 1f + 0.4f * noise((x + dx) * 0.8f + dy, (z + dz) * 0.8f + dy * 3, 6 + kind)) continue
                    leaf(x + dx, y, z + dz, green)
                }
            }
            6 -> { // spruce: rings that get smaller upwards, snow on every top
                for (y in base until base + trunk) log(x, y, z, Block.SPRUCE_LOG)
                val top = base + trunk
                leaf(x, top, z, Block.SPRUCE_LEAVES); leaf(x, top + 1, z, Block.SPRUCE_LEAVES)
                for (y in base + 2 until top) {
                    val down = top - y
                    val rad = minOf(3, if (down % 2 == 1) down / 3 + 1 else down / 3)
                    for (dx in -rad..rad) for (dz in -rad..rad) if (dx * dx + dz * dz <= rad * rad + 0.5f) leaf(x + dx, y, z + dz, Block.SPRUCE_LEAVES)
                }
                for (dx in -4..4) for (dz in -4..4) for (y in base..top + 1) {
                    val k = key(x + dx, y, z + dz)
                    if (blocks[k] == Block.SPRUCE_LEAVES && blocks[key(x + dx, y + 1, z + dz)] == null) blocks[k] = Block.SPRUCE_SNOWY
                }
            }
            7 -> { // palm: a leaning trunk with long leaves hanging over
                val lean = if (x > 4) -1 else 1
                var px = x
                for (n in 0 until trunk) { if (n == trunk / 2 || n == trunk - 1) { log(px, base + n, z, Block.JUNGLE_LOG); px += lean }; log(px, base + n, z, Block.JUNGLE_LOG) }
                val y = base + trunk
                leaf(px, y, z, Block.PALM_LEAVES)
                for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) { leaf(px + dx, y, z + dz, Block.PALM_LEAVES); leaf(px + 2 * dx, y, z + 2 * dz, Block.PALM_LEAVES); leaf(px + 3 * dx, y, z + 3 * dz, Block.PALM_LEAVES); leaf(px + 3 * dx, y - 1, z + 3 * dz, Block.PALM_LEAVES); leaf(px + 4 * dx, y - 1, z + 4 * dz, Block.PALM_LEAVES); leaf(px + 4 * dx, y - 2, z + 4 * dz, Block.PALM_LEAVES) }
                for ((dx, dz) in listOf(1 to 1, -1 to 1, 1 to -1, -1 to -1)) { leaf(px + dx, y, z + dz, Block.PALM_LEAVES); leaf(px + 2 * dx, y - 1, z + dz, Block.PALM_LEAVES); leaf(px + dx, y - 1, z + dz, Block.PALM_LEAVES) }
            }
        }
    }

    /** A face shows unless a solid block covers it; leaves hide the leaves behind them too. */
    fun visible(self: Block, next: Block?): Boolean = when {
        next == null -> true
        next == Block.CACTUS -> self != Block.CACTUS
        next.opaque -> false
        else -> !self.leaf
    }

    /** The faces of [blocks] that can be seen, added to [out] in a fixed order. */
    fun shell(blocks: Map<Long, Block>, out: MeshBuilder) {
        for (k in blocks.keys.sorted()) {
            val b = blocks.getValue(k)
            val x = keyX(k); val y = keyY(k); val z = keyZ(k)
            val open = FACES.indices.filter { i -> val d = FACES[i]; visible(b, blocks[key(x + d[0], y + d[1], z + d[2])]) }
            for (i in open) out.face(x, y, z, i, b)
            // not every one, so the crown keeps some of its blocks' edges
            if (b.leaf && open.isNotEmpty()) { val n = Math.floorMod(x * 31 + y * 17 + z * 47, 7); if (n < 6) out.bunch(x, y, z, b.side, open[n % open.size], n / 6f) }
        }
    }

    /** The island as triangles: blocks, plants and lanterns, and the water on its own. */
    fun meshes(w: World): Meshes {
        val out = MeshBuilder()
        shell(w.blocks, out)
        plants(w, out)
        for (p in w.lamps) lantern(out, p)
        val water = MeshBuilder()
        for (k in w.water.keys.sorted()) water.water((k ushr 20).toInt() - 512, FEET_Y - 2f, (k and 0xFFFFF).toInt() - 512)
        for (f in w.falls) water.fall(f[0], f[1], f[2], FEET_Y - 2f, -150f)
        return Meshes(w, out.mesh(), water.mesh(), out.lit, water.lit)
    }

    /** A wooden post with a lantern on it; [p] is the lantern's middle in blocks. */
    internal fun lantern(out: MeshBuilder, p: FloatArray) {
        val x = p[0] * 16; val y = p[1] * 16; val z = p[2] * 16
        out.box(x - 2, y - 7.2f - 16, z - 2, x + 2, y - 4.2f, z + 2, Tile.PLANKS, floatArrayOf(6f, 0f, 10f, 16f), floatArrayOf(6f, 6f, 10f, 10f))
        out.box(x - 3, y - 4.2f, z - 3, x + 3, y + 2.8f, z + 3, Tile.LANTERN, floatArrayOf(0f, 2f, 6f, 9f), floatArrayOf(0f, 9f, 6f, 15f), glow = true)
        out.box(x - 2, y + 2.8f, z - 2, x + 2, y + 4.8f, z + 2, Tile.LANTERN, floatArrayOf(1f, 0f, 5f, 2f), floatArrayOf(1f, 10f, 5f, 14f), skipBottom = true)
    }

    private fun plants(w: World, out: MeshBuilder) {
        val r = Random(42)
        val i = w.island
        for (k2 in w.heights.keys.sorted()) {
            val h = w.heights.getValue(k2)
            val x = (k2 ushr 20).toInt() - 512; val z = (k2 and 0xFFFFF).toInt() - 512
            // the same dice for every column, so clearing one never moves the others
            val roll = r.nextFloat(); val pick = r.nextInt(4); val jitter = r.nextFloat(); val lie = r.nextFloat()
            if (w.blocks[key(x, h + 1, z)] != null || w.lamps.any { floor(it[0]).toInt() == x && floor(it[2]).toInt() == z }) continue
            val nearTree = w.trees.minOf { (it[0] - x) * (it[0] - x) + (it[1] - z) * (it[1] - z) }
            val soil = w.blocks[key(x, h, z)]
            if (soil == Block.GRASS || soil == Block.MOSS) when (i) {
                Island.CHERRY -> if (lie < if (nearTree < 22) 0.5f else 0.12f) out.flat(x, (h + 1) * 16f, z, Tile.PETALS, pick)
                Island.AUTUMN -> if (lie < if (nearTree < 22) 0.55f else 0.2f) out.flat(x, (h + 1) * 16f, z, Tile.LEAF_LITTER, pick)
                else -> {}
            }
            val stand = (abs(x) <= 1 && abs(z) <= 1) || onPath(i, x, z)
            if (stand || abs(x) + abs(z) > RADIUS + 3 || inView(x, z)) continue
            val tile: Tile? = when (i) {
                Island.CHERRY -> if (roll < 0.22f) Tile.SHORT_GRASS else if (roll < 0.30f) listOf(Tile.DAISY, Tile.ALLIUM, Tile.DANDELION, Tile.BLUET)[pick] else null
                Island.MEADOW -> if (roll < 0.24f) Tile.SHORT_GRASS else if (roll < 0.42f) {
                    // flowers grow in patches of one kind
                    val p = noise(x * 0.22f, z * 0.22f, 91)
                    if (p < -0.35f) Tile.POPPY else if (p < 0f) Tile.CORNFLOWER else if (p < 0.35f) Tile.DAISY else Tile.DANDELION
                } else null
                Island.AUTUMN -> if (roll < 0.12f) Tile.SHORT_GRASS else if (roll < 0.17f) Tile.FERN else if (roll < 0.2f) Tile.MUSHROOM else null
                Island.PINES -> if (h < 4 && roll < 0.05f) Tile.FERN else null
                Island.OASIS -> if (soil == Block.GRASS) (if (roll < 0.4f) Tile.SHORT_GRASS else if (roll < 0.5f) Tile.FERN else null) else if (roll < 0.03f) Tile.DEAD_BUSH else null
            }
            if (tile != null) out.cross(x, h + 1, z, tile, jitter, if (tile == Tile.SHORT_GRASS || tile == Tile.FERN) 0.7f + 0.75f * lie else 0.85f + 0.3f * lie)
        }
        if (i == Island.MEADOW || i == Island.OASIS) for (k2 in w.water.keys.sorted()) if (r.nextInt(6) == 0) out.flat((k2 ushr 20).toInt() - 512, FEET_Y - 1.8f, (k2 and 0xFFFFF).toInt() - 512, Tile.LILY, r.nextInt(4))
    }

    /** Between you and one of the close cameras: kept clear of tall plants so nothing hides you. */
    fun inView(x: Int, z: Int): Boolean = LobbyCamera.CLOSE_ONES.any { s ->
        val a = Math.toRadians(-s.yaw.toDouble())
        val dx = sin(a).toFloat(); val dz = cos(a).toFloat()
        val px = x + 0.5f - FEET[0] / 16f; val pz = z + 0.5f - FEET[2] / 16f
        val along = px * dx + pz * dz
        abs(px * dz - pz * dx) < 1.9f && along > -0.5f && along < s.dist / 16f + 1.5f
    }
}

/**
 * What drifts through the air: each bit starts somewhere (in a crown for petals and leaves), moves
 * slowly, and fades out before starting again. Nothing is remembered between frames.
 */
object Drifting {
    const val COUNT = 56
    /** Floats for one bit: x y z, angle, how clear, size. */
    const val STEP = 6

    fun at(kind: Drift, t: Double, canopy: List<FloatArray>, out: FloatArray = FloatArray(COUNT * STEP)): FloatArray {
        for (i in 0 until COUNT) {
            val o = i * STEP
            val life = 9.0 + (i * 37 % 11) * 0.5
            val phase = (i * 0.618 * life) % life
            val cycle = ((t + phase) / life).toLong()
            val age = ((t + phase) % life).toFloat()
            fun dice(n: Int): Float { var h = (i * 7919 + (cycle % 100_000).toInt() * 104729 + n * 1299709); h = (h xor (h ushr 13)) * 1274126177; return ((h ushr 12) and 0xFFFF) / 65535f }
            val falling = kind == Drift.PETALS || kind == Drift.LEAVES
            val from = if (falling && canopy.isNotEmpty()) canopy[(dice(1) * (canopy.size - 1)).toInt()] else null
            val swing = sin(age * 1.7f + i)
            when {
                kind == Drift.SNOW -> {
                    out[o] = (dice(1) - 0.5f) * 460f + age * 7f + swing * 5f; out[o + 1] = 190f - age * (17f + i % 7); out[o + 2] = (dice(2) - 0.5f) * 460f + cos(age * 1.1f + i) * 6f
                    out[o + 5] = 1f + (i % 3) * 0.35f
                }
                from == null -> {
                    out[o] = (dice(1) - 0.5f) * 400f + swing * 9f; out[o + 1] = 18f + dice(3) * 90f + sin(age * 0.8f + i * 2f) * 7f; out[o + 2] = (dice(2) - 0.5f) * 400f + cos(age * 0.6f + i) * 10f
                    out[o + 5] = 0.8f + (i % 3) * 0.25f
                }
                else -> {
                    out[o] = from[0] + age * 6f + swing * 7f; out[o + 1] = from[1] - age * (if (kind == Drift.LEAVES) 13f + i % 5 else 9f + i % 5); out[o + 2] = from[2] + cos(age * 1.3f + i * 2f) * 6f
                    out[o + 5] = if (kind == Drift.LEAVES) 1.9f else 1.3f
                }
            }
            out[o + 3] = age * (1.5f + i % 3) + i
            out[o + 4] = (age / 0.8f).coerceAtMost(1f) * ((life.toFloat() - age) / 1.5f).coerceIn(0f, 1f)
        }
        return out
    }
}
