package com.xenoorigin.xenion.ui.world

import kotlin.math.cos
import kotlin.math.sin

/**
 * The gallery: things you can install (mods, texture packs, shaders, modpacks) floating one behind the
 * other above the clouds, each over its own bit of ground. Picking the next one flies the camera on
 * to it. Every kind of thing has its own shape.
 */
object Gallery {
    /** The way the row runs and the camera looks (degrees). */
    const val YAW = 30f
    private const val X = -1500f
    private const val Y = 120f
    private const val Z = -700f
    private const val STEP = 112f

    fun place(i: Int): FloatArray {
        val a = Math.toRadians(YAW.toDouble())
        val along = i * STEP; val side = i * 34f
        // forward for a camera turned YAW is (-sin, -cos) seen from above
        return floatArrayOf(X + sin(a).toFloat() * along + cos(a).toFloat() * side, Y + 9f * sin(i * 1.1f), Z - cos(a).toFloat() * along + sin(a).toFloat() * side)
    }

    fun shot(i: Int, shift: Float): LobbyCamera.Shot { val p = place(i); return LobbyCamera.Shot(p[0], p[1] - 3f, p[2], yaw = YAW, pitch = 13f, dist = 88f, shift = shift) }

    /** Whether the camera is anywhere it could see the gallery. */
    fun near(s: LobbyCamera.Shot): Boolean = s.tx < X * 0.25f

    /** The body (from the block pictures) and the sides that carry the exhibit's own picture. */
    fun shape(s: Exhibit.Shape): Pair<MeshBuilder, MeshBuilder> {
        val body = MeshBuilder(); val face = MeshBuilder()
        val all = floatArrayOf(0f, 0f, 16f, 16f)
        fun picture(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) = face.picture(x0, y0, z0, x1, y1, z1)
        when (s) {
            Exhibit.Shape.CUBE -> picture(-12f, -12f, -12f, 12f, 12f, 12f)
            Exhibit.Shape.FRAME -> {
                // a painting: planks round the picture
                val side = floatArrayOf(0f, 0f, 16f, 3f)
                for ((x0, y0, x1, y1) in listOf(floatArrayOf(-16f, 13f, 16f, 16f), floatArrayOf(-16f, -16f, 16f, -13f), floatArrayOf(-16f, -13f, -13f, 13f), floatArrayOf(13f, -13f, 16f, 13f))) body.box(x0, y0, -2f, x1, y1, 2f, Tile.PLANKS, side, side)
                picture(-13f, -13f, -1f, 13f, 13f, 1f)
            }
            Exhibit.Shape.LENS -> {
                // a thin picture held between two glowing bars
                for (y in listOf(-15.5f, 13.5f)) body.box(-15f, y, -3f, 15f, y + 2f, 3f, Tile.LANTERN, floatArrayOf(1f, 4f, 5f, 7f), floatArrayOf(1f, 4f, 5f, 7f), glow = true)
                picture(-13f, -13f, -0.8f, 13f, 13f, 0.8f)
            }
            Exhibit.Shape.CRATE -> {
                body.box(-13f, -13f, -13f, 13f, 5f, 13f, Tile.PLANKS, all, all)
                body.box(-14f, 6f, -14f, 14f, 13f, 14f, Tile.PLANKS, floatArrayOf(0f, 0f, 16f, 4f), all)
                picture(-8f, -10f, -13.6f, 8f, 4f, 13.6f)
            }
        }
        return body to face
    }

    /** The bit of ground under each exhibit, lit. */
    fun stand(): Pair<Mesh, LightMap> {
        val blocks = HashMap<Long, Block>()
        for (x in -1..1) for (z in -1..1) {
            blocks[key(x, 0, z)] = Block.GRASS
            if (x == 0 || z == 0) blocks[key(x, -1, z)] = Block.DIRT
        }
        blocks[key(0, -2, 0)] = Block.STONE
        val b = MeshBuilder()
        Islands.shell(blocks, b)
        return b.mesh() to Bake.light(Bake.Space(blocks), b.lit, null)
    }
}
