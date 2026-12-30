package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.Vec3

/**
 * Where you choose the world to play: a small block sun out in space, your worlds (or servers) as
 * little square planets round it, and you beside them, looking on.
 */
object Orrery {
    /** Worlds shown at once; the rest are on the next pages. */
    const val SLOTS = 6
    /** Far to the side of the games' own planets. */
    val SUN = floatArrayOf(-3000f, Planets.HEIGHT + 340f, -900f)
    /** From a world's middle to its sides, and the sun's (world units). */
    const val HALF = 25f
    const val SUN_HALF = 27f
    const val PICKED = 1.24f
    /** Not all the same size: the [i]th from its middle to its sides. */
    fun size(i: Int) = HALF * SIZES[i % SIZES.size]
    /** From its middle to its corner on screen, about. */
    fun reach(i: Int) = size(i) * 1.5f
    private val SIZES = floatArrayOf(1.16f, 0.92f, 0.84f, 1.06f, 0.96f, 1f)

    /** Right, up and towards the camera from the sun. The first is nearest: the world played last. */
    private val PLACES = arrayOf(
        floatArrayOf(-130f, -18f, 70f), floatArrayOf(98f, 70f, -20f), floatArrayOf(-74f, 92f, -60f),
        floatArrayOf(136f, -52f, 40f), floatArrayOf(4f, -107f, 10f), floatArrayOf(-315f, 83f, -170f),
    )

    fun shot(left: Boolean) = LobbyCamera.Shot(SUN[0], SUN[1] - 12f, SUN[2], yaw = 26f, pitch = 7f, dist = 520f, shift = if (left) 0.17f else -0.17f)

    /** Whether the camera is close enough to see any of this. */
    fun near(s: LobbyCamera.Shot) = s.tx < SUN[0] * 0.45f

    private val turned = LobbyCamera.unturn(shot(false))

    /** Where the [i]th small world is on a screen this wide; while they fly out ([out] 0..1) somewhere on a curve from the sun. With you on the [left], all of it is the other way round. */
    fun place(i: Int, aspect: Float, left: Boolean, out: Float = 1f): FloatArray {
        val narrow = (aspect / 2.1f).coerceAtMost(1f) * if (left) -1f else 1f
        val p = PLACES[i].let { floatArrayOf(it[0] * narrow, it[1], it[2]) }
        val a = Math.toRadians((1f - out) * -130.0); val s = kotlin.math.sin(a).toFloat(); val c = kotlin.math.cos(a).toFloat()
        val v = turned.transform(Vec3((p[0] * c + p[2] * s) * out, p[1] * out, (p[2] * c - p[0] * s) * out))
        return floatArrayOf(SUN[0] + v[0], SUN[1] + v[1], SUN[2] + v[2])
    }

    /** Where you stand (your feet, off the bottom of the screen): close to the camera, half turned to look at the worlds. */
    fun you(left: Boolean, aspect: Float): Mat4 {
        val s = shot(left); val near = 52f; val side = if (left) -1f else 1f
        val half = near * kotlin.math.tan(Math.toRadians(LobbyCamera.FOV / 2.0)).toFloat()
        val x = side * (0.70f + kotlin.math.abs(s.shift)) * half * aspect
        return Mat4.translate(s.tx, s.ty, s.tz) * LobbyCamera.unturn(s) * Mat4.translate(x, -25f, s.dist - near) * Mat4.rotY(side * -148f)
    }

    /** A look for each of [ids] that stays the same while the list does, whatever order or page it is shown in. */
    fun looks(ids: Collection<String>): Map<String, PlanetKind> {
        val used = HashMap<PlanetKind, Int>(); val n = PlanetKind.entries.size
        return ids.distinct().sorted().associateWith { id ->
            val first = Math.floorMod(id.hashCode(), n)
            (0 until n).map { PlanetKind.entries[(first + it) % n] }.minBy { used[it] ?: 0 }.also { used[it] = (used[it] ?: 0) + 1 }
        }
    }
}
