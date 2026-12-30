package com.xenoorigin.xenion.ui.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** The little block planets in space, one for each game to play. */
enum class PlanetKind(val island: Island, val halo: FloatArray) {
    GREEN(Island.MEADOW, floatArrayOf(0.35f, 0.62f, 1f)), BLOSSOM(Island.CHERRY, floatArrayOf(1f, 0.55f, 0.75f)),
    DESERT(Island.OASIS, floatArrayOf(1f, 0.72f, 0.40f)), FROST(Island.PINES, floatArrayOf(0.62f, 0.82f, 1f)),
    EMBER(Island.AUTUMN, floatArrayOf(1f, 0.30f, 0.12f)), CRYSTAL(Island.CHERRY, floatArrayOf(0.72f, 0.48f, 1f)),
    COPPER(Island.MEADOW, floatArrayOf(0.35f, 0.95f, 0.78f)), END(Island.OASIS, floatArrayOf(0.80f, 0.62f, 1f)),
    /** The burning rock shown while the game loads. */
    METEOR(Island.AUTUMN, floatArrayOf(1f, 0.42f, 0.14f));

    companion object {
        /** The ones a game can be. */
        val PICKS get() = entries - METEOR

        /** A planet for the [n]th game, never the meteor. */
        fun nth(n: Int): PlanetKind = entries[Math.floorMod(n, entries.size - 1)]
    }
}

object Planets {
    const val RADIUS = 10
    /** Planet blocks are smaller than the island's. */
    const val SCALE = 0.62f
    /** How far out a planet's air reaches (world units). */
    const val AIR = 152f
    /** Far above the island; the camera flies up here from Home. */
    const val HEIGHT = 2600f
    
    /** Where planet [i] floats: each a little further off, to the side and up, so the next ones are seen behind it. */
    fun place(i: Int): FloatArray = floatArrayOf(i * 235f, HEIGHT + i * 62f, i * -520f)

    class Built(val kind: PlanetKind, val mesh: Mesh, val lit: List<Lit>, val blocks: Map<Long, Block>)

    /** How far a small world's sides are from its middle, in blocks. */
    const val SMALL = 6

    /** [small]: one of your worlds, a rounded cube you can tell from the round planets that games are. */
    fun build(kind: PlanetKind, small: Boolean = false): Built {
        val blocks = HashMap<Long, Block>()
        val seed = 100 + kind.ordinal * 13
        val r = Random(seed)
        val size = if (small) SMALL else RADIUS
        val n = size + if (small) 2 else 3
        for (x in -n..n) for (y in -n..n) for (z in -n..n) {
            val d = if (small) cube(x, y, z) else sqrt((x * x + y * y + z * z).toFloat())
            if (d > n) continue
            val s = if (small) 0.27f else 0.21f
            val hill = (noise(x * s, y * s, z * s, seed) + 0.5f * noise(x * s * 2, y * s * 2, z * s * 2, seed + 1)) * 1.15f
            val squash = if (kind == PlanetKind.METEOR) 1f + 0.16f * hill - 0.05f * abs(y) / n else 1f
            val top = if (small) size + 0.95f * hill else RADIUS * squash + when (kind) { PlanetKind.METEOR -> 2.6f * hill; PlanetKind.DESERT, PlanetKind.END -> 1.2f * hill; else -> 1.8f * hill }
            val sea = size - 0.25f
            if (d <= top) blocks[key(x, y, z)] = surface(kind, d > top - 1.6f, top < sea + 0.42f, if (small) 0f else abs(y) / RADIUS.toFloat(), hill, r)
            else if (d <= sea && wet(kind)) blocks[key(x, y, z)] = if (kind == PlanetKind.FROST) Block.ICE else Block.WATER
        }
        // little trees standing straight out from the six sides
        val (wood, leaf) = when (kind) {
            PlanetKind.GREEN -> Block.OAK_LOG to Block.OAK_LEAVES
            PlanetKind.BLOSSOM -> Block.CHERRY_LOG to Block.CHERRY_LEAVES
            PlanetKind.FROST -> Block.SPRUCE_LOG to Block.SPRUCE_SNOWY
            PlanetKind.DESERT -> Block.CACTUS to null
            PlanetKind.CRYSTAL -> Block.AMETHYST to null
            PlanetKind.COPPER -> Block.OAK_LOG to Block.BIRCH_LEAVES
            PlanetKind.EMBER, PlanetKind.END, PlanetKind.METEOR -> null to null
        }
        val spread = if (small) 4 else 6
        if (wood != null) for (f in FACES) repeat(if (small) 3 else 6) {
            val a = r.nextInt(-spread, spread + 1); val b = r.nextInt(-spread, spread + 1)
            val u = if (f[0] != 0) intArrayOf(0, 1, 0) else intArrayOf(1, 0, 0)
            val v = if (f[2] != 0) intArrayOf(0, 1, 0) else intArrayOf(0, 0, 1)
            fun at(h: Int, p: Int, q: Int) = key(f[0] * h + u[0] * p + v[0] * q, f[1] * h + u[1] * p + v[1] * q, f[2] * h + u[2] * p + v[2] * q)
            val h = (n + 1 downTo 1).firstOrNull { blocks[at(it, a, b)] != null } ?: return@repeat
            if (blocks[at(h, a, b)] == Block.WATER || blocks[at(h, a, b)] == Block.ICE || h < size - 1) return@repeat
            val tall = if (small) 1 else 2
            for (k in 1..tall) blocks[at(h + k, a, b)] = wood
            if (leaf != null) for (dp in -1..1) for (dq in -1..1) for (k in 0..1) if (k == 0 || dp == 0 || dq == 0) blocks.putIfAbsent(at(h + tall + k, a + dp, b + dq), leaf)
        }
        val out = MeshBuilder()
        Islands.shell(blocks, out)
        if (!small && (kind == PlanetKind.DESERT || kind == PlanetKind.CRYSTAL || kind == PlanetKind.END)) ring(kind, out, r)
        return Built(kind, out.mesh(), out.lit, blocks)
    }

    /** Distance from the middle measured so that everything as far out as a side is a cube with soft corners. */
    private fun cube(x: Int, y: Int, z: Int): Float {
        fun p(v: Int): Double { val a = (v * v).toDouble(); return a * a * a * a }
        return Math.pow(p(x) + p(y) + p(z), 0.125).toFloat()
    }

    /** Smooth noise in space, about -1..1. */
    private fun noise(x: Float, y: Float, z: Float, seed: Int): Float {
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

    private fun wet(k: PlanetKind) = k == PlanetKind.GREEN || k == PlanetKind.BLOSSOM || k == PlanetKind.FROST || k == PlanetKind.COPPER

    private fun surface(k: PlanetKind, skin: Boolean, low: Boolean, pole: Float, hill: Float, r: Random): Block = when (k) {
        PlanetKind.GREEN -> if (!skin) Block.STONE else if (pole > 0.86f) Block.SNOW else if (low) Block.SAND else if (hill > 0.75f) Block.STONE else (if (hill > 0.28f) Block.MOSS else Block.TURF)
        PlanetKind.BLOSSOM -> if (!skin) Block.STONE else if (low) Block.SAND else if (hill > 0.7f) Block.STONE else Block.MOSS
        PlanetKind.DESERT -> if (!skin || hill < -0.35f) Block.SANDSTONE else Block.SAND
        PlanetKind.FROST -> if (!skin || hill > 0.6f) Block.STONE else Block.SNOW
        PlanetKind.EMBER -> if (hill < -0.3f) Block.MAGMA else if (r.nextInt(4) == 0) Block.DEEPSLATE else Block.BLACKSTONE
        PlanetKind.CRYSTAL -> if (hill > 0.25f) Block.AMETHYST else if (r.nextInt(3) == 0) Block.STONE else Block.DEEPSLATE
        PlanetKind.COPPER -> if (!skin) Block.STONE else if (hill > 0.3f) Block.COPPER else if (low) Block.GRAVEL else Block.MOSS
        PlanetKind.END -> if (hill > 0.6f) Block.AMETHYST else Block.END_STONE
        PlanetKind.METEOR -> if (hill < -0.22f || (skin && r.nextInt(9) == 0)) Block.MAGMA else if (r.nextInt(3) == 0) Block.DEEPSLATE else Block.BLACKSTONE
    }

    /** A ring of small stones round the planet. */
    private fun ring(k: PlanetKind, out: MeshBuilder, r: Random) {
        val tile = when (k) { PlanetKind.DESERT -> Tile.SANDSTONE; PlanetKind.CRYSTAL -> Tile.AMETHYST; else -> Tile.END_STONE }
        val side = floatArrayOf(2f, 2f, 9f, 9f)
        repeat(110) { i ->
            val a = (2 * PI * i / 110 + r.nextFloat() * 0.06).toFloat(); val d = 16f * (RADIUS + 5.2f + r.nextFloat() * 1.9f); val s = 1.5f + r.nextFloat() * 3.2f
            val x = cos(a) * d + 8f; val z = sin(a) * d + 8f; val y = 8f + z * 0.22f + (r.nextFloat() - 0.5f) * 3f
            out.box(x - s, y - s * 0.7f, z - s, x + s, y + s * 0.7f, z + s, tile, side, side)
        }
    }
}
