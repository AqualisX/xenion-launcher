package com.xenoorigin.xenion.ui.world

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The gallery's halls, one for each kind of thing to install. What is in one has the same shape. */
enum class Hall(val shape: Exhibit.Shape) {
    MODS(Exhibit.Shape.CUBE), TEXTURES(Exhibit.Shape.FRAME), SHADERS(Exhibit.Shape.LENS), PACKS(Exhibit.Shape.CRATE)
}

/** Something on show in a hall. [picture] goes on its sides; null until it is loaded. [shape]: another one than its hall's. */
class Exhibit(val id: String, val picture: android.graphics.Bitmap?, val shape: Shape? = null) {
    enum class Shape { CUBE, FRAME, LENS, CRATE }
}

/**
 * The gallery: things you can install floating one behind the other above the clouds, each over its own
 * bit of ground. Every kind has a hall, a row beside the others with its own plants. Going to the next
 * thing glides the camera on along the row (see [Glide]); another kind is a flight across to its row.
 */
object Gallery {
    /** The way the rows run and the camera looks (degrees): away from the island. */
    const val YAW = -30f
    private const val X = -1500f
    private const val Y = 120f
    private const val Z = -700f
    /** From one thing to the next: on, and to the side so it is seen past the one in front. */
    const val STEP = 150f
    private const val ASIDE = 60f
    /** From one hall to the next. */
    private const val APART = 640f
    private val HIGH = floatArrayOf(0f, 74f, -38f, 52f)
    /** The ground's top is this far under the middle of what hovers over it. */
    const val HOVER = 22f

    fun place(h: Hall, i: Float): FloatArray {
        val a = Math.toRadians(YAW.toDouble()); val s = sin(a).toFloat(); val c = cos(a).toFloat()
        val on = i * STEP; val right = i * ASIDE - h.ordinal * APART
        return floatArrayOf(X + s * on + c * right, Y + HIGH[h.ordinal] + 9f * sin(i * 1.1f), Z - c * on + s * right)
    }

    fun shot(h: Hall, i: Float, shift: Float): LobbyCamera.Shot {
        val p = place(h, i)
        return LobbyCamera.Shot(p[0], p[1] - 8f, p[2], yaw = YAW, pitch = 9f, dist = 124f, shift = shift)
    }

    /** Whether the camera is anywhere it could see the gallery. */
    fun near(s: LobbyCamera.Shot): Boolean = s.tx < X * 0.25f

    /** The body (from the block pictures) and the sides that carry the exhibit's own picture. */
    fun shape(s: Exhibit.Shape): Pair<MeshBuilder, MeshBuilder> {
        val body = MeshBuilder(); val face = MeshBuilder()
        val all = floatArrayOf(0f, 0f, 16f, 16f); val edge = floatArrayOf(0f, 0f, 16f, 3f)
        when (s) {
            Exhibit.Shape.CUBE -> face.picture(-12f, -12f, -12f, 12f, 12f, 12f)
            Exhibit.Shape.FRAME -> {
                // a wide painting: planks round the picture
                val w = 22f; val h = 12f; val f = 3f
                for (y in floatArrayOf(-h - f, h)) for (x in floatArrayOf(-w - f, 0f)) body.box(x, y, -2f, x + w + f, y + f, 2f, Tile.PLANKS, edge, edge)
                for (x in floatArrayOf(-w - f, w)) body.box(x, -h, -2f, x + f, h, 2f, Tile.PLANKS, floatArrayOf(0f, 0f, 3f, 16f), edge)
                face.picture(-w, -h, -1f, w, h, 1f)
            }
            Exhibit.Shape.LENS -> {
                // a sheet of light held between two glowing bars
                val glow = floatArrayOf(1f, 4f, 5f, 7f)
                for (y in floatArrayOf(-15.5f, 13.5f)) for (x in floatArrayOf(-23f, 0f)) body.box(x, y, -1.5f, x + 23f, y + 2f, 1.5f, Tile.LANTERN, glow, glow, glow = true)
                face.picture(-22f, -12.5f, -0.6f, 22f, 12.5f, 0.6f)
            }
            Exhibit.Shape.CRATE -> {
                body.box(-13f, -13f, -13f, 13f, 5f, 13f, Tile.PLANKS, all, all)
                body.box(-14f, 5f, -14f, 14f, 12f, 14f, Tile.PLANKS, floatArrayOf(0f, 0f, 16f, 4f), all)
                for (x in floatArrayOf(-13.6f, 10.6f)) for (z in floatArrayOf(-13.6f, 10.6f)) body.box(x, -13.4f, z, x + 3f, 5f, z + 3f, Tile.OAK_LOG, floatArrayOf(0f, 0f, 3f, 16f), edge)
                face.picture(-9f, -11.5f, -13.5f, 9f, 6.5f, 14.4f)
            }
        }
        return body to face
    }

    class Ground(val mesh: Mesh, val lit: List<Lit>, val blocks: Map<Long, Block>, val lamps: List<FloatArray>)

    /** The bit of ground in [h]: a meadow, cherry blossom, mossy stone with lanterns, or autumn. +z is towards the camera. */
    fun ground(h: Hall): Ground {
        val blocks = HashMap<Long, Block>()
        val out = MeshBuilder()
        val (top, under) = if (h == Hall.SHADERS) Block.MOSS to Block.STONE else Block.GRASS to Block.DIRT
        for (x in -2..2) for (z in -2..2) {
            val d = abs(x) + abs(z)
            if (d < 4) blocks[key(x, 0, z)] = top
            if (d < 3) blocks[key(x, -1, z)] = under
            if (d < 2) blocks[key(x, -2, z)] = Block.STONE
        }
        blocks[key(0, -3, 0)] = Block.STONE
        val leaf = when (h) { Hall.MODS -> Block.OAK_LEAVES; Hall.TEXTURES -> Block.CHERRY_LEAVES; Hall.SHADERS -> null; Hall.PACKS -> Block.ORANGE_LEAVES }
        // a bush at the back, never in front of what is shown or over the middle
        if (leaf != null) for ((x, y, z) in listOf(Triple(-2, 1, -1), Triple(-1, 1, -2), Triple(-2, 2, -1), Triple(-2, 1, -2), Triple(-3, 1, -1))) blocks[key(x, y, z)] = leaf
        val lamps = ArrayList<FloatArray>()
        val plants = when (h) {
            Hall.MODS -> listOf(Triple(2, 0, Tile.DAISY), Triple(1, 2, Tile.DANDELION), Triple(-1, 2, Tile.SHORT_GRASS), Triple(-2, 1, Tile.POPPY), Triple(2, -1, Tile.SHORT_GRASS), Triple(1, -2, Tile.CORNFLOWER))
            Hall.TEXTURES -> listOf(Triple(2, 1, Tile.ALLIUM), Triple(-2, 1, Tile.SHORT_GRASS), Triple(1, -2, Tile.ALLIUM), Triple(-1, 2, Tile.BLUET))
            Hall.SHADERS -> listOf(Triple(-1, 2, Tile.FERN), Triple(2, 1, Tile.FERN), Triple(-1, -2, Tile.FERN))
            Hall.PACKS -> listOf(Triple(-2, 1, Tile.MUSHROOM), Triple(1, 2, Tile.SHORT_GRASS), Triple(1, -2, Tile.FERN))
        }
        when (h) {
            Hall.SHADERS -> {
                blocks[key(1, 0, 1)] = Block.DEEPSLATE; blocks[key(-1, 0, 0)] = Block.STONE; blocks[key(0, -1, 0)] = Block.DEEPSLATE
                blocks[key(-2, 1, -1)] = Block.AMETHYST; blocks[key(-1, 1, -2)] = Block.AMETHYST; blocks[key(-2, 2, -1)] = Block.AMETHYST
                for ((x, z) in listOf(-2 to 1, 2 to -1)) lamps += floatArrayOf(x + 0.5f, 2.45f, z + 0.5f)
            }
            Hall.PACKS -> blocks[key(2, 1, -1)] = Block.PUMPKIN
            else -> {}
        }
        Islands.shell(blocks, out)
        plants.forEachIndexed { i, (x, z, t) -> if (blocks[key(x, 0, z)] != null) out.cross(x, 1, z, t, (i * 37 % 10) / 10f) }
        val fallen = when (h) { Hall.TEXTURES -> Tile.PETALS; Hall.PACKS -> Tile.LEAF_LITTER; else -> null }
        if (fallen != null) for ((i, c) in listOf(1 to 1, -1 to 1, 0 to 2, 2 to 0, -1 to 0, 1 to -1).withIndex()) out.flat(c.first, 16f, c.second, fallen, i % 4)
        for (l in lamps) Islands.lantern(out, l)
        return Ground(out.mesh(), out.lit, blocks, lamps)
    }
}

/**
 * Where along a hall the camera is, counted in things: 2.5 is half way from the third to the fourth. It
 * moves to [aim] like on a soft spring, so taps on the way only carry it further and a finger can drag it.
 */
class Glide {
    @Volatile var aim = 0f
    /** A finger is moving it: follow closely. */
    @Volatile var held = false
    @Volatile var at = 0f; private set
    private var speed = 0f
    val moving get() = at != aim

    fun put(i: Float) { aim = i; at = i; speed = 0f }

    fun step(seconds: Float) {
        // small steps keep the spring steady however long a frame took
        var left = seconds.coerceIn(0f, 0.25f)
        while (left > 0f) {
            val dt = minOf(left, 1 / 120f); left -= dt
            val w = if (held) 30f else 8.5f
            speed += (w * w * (aim - at) - 2 * w * speed) * dt
            speed = speed.coerceIn(-FASTEST, FASTEST)
            at += speed * dt
        }
        if (abs(aim - at) < 0.0015f && abs(speed) < 0.02f) { at = aim; speed = 0f }
    }

    companion object { /** Things passed in a second at most, so a long way is a flight and not a blur. */ const val FASTEST = 14f }
}
