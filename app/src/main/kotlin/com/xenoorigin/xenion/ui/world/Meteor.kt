package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.ui.skin.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The burning block meteor you watch while the game loads. It hangs far out beyond the planets, so the
 * camera flies there when you press Launch; the stars, dust and embers rushing past make it fly.
 */
object Meteor {
    val PLACE = floatArrayOf(300f, Planets.HEIGHT + 2600f, 1700f)
    /** Its size on screen: planet blocks, a little smaller. */
    const val SCALE = Planets.SCALE * 0.94f
    /** From its middle to its edge, about. */
    const val EDGE = Planets.RADIUS * 16f * SCALE

    val SHOT = LobbyCamera.Shot(PLACE[0], PLACE[1], PLACE[2], yaw = 24f, pitch = 5f, dist = 640f, shift = 0.10f)

    private val turned = LobbyCamera.unturn(SHOT)
    /** A direction as [SHOT] sees it (right, up, towards you), in the world. */
    private fun way(x: Float, y: Float, z: Float): FloatArray { val n = sqrt(x * x + y * y + z * z); return turned.transform(Vec3(x / n, y / n, z / n)).copyOf(3) }

    /** Where it flies: down to the left and a little nearer; its tail goes back up to the right. */
    val WAY = way(-0.80f, -0.46f, 0.36f)
    /** Two directions across the way it flies, for things spread round its tail. */
    val SIDE = way(0.50f, -0.866f, 0f)
    val OVER = floatArrayOf(WAY[1] * SIDE[2] - WAY[2] * SIDE[1], WAY[2] * SIDE[0] - WAY[0] * SIDE[2], WAY[0] * SIDE[1] - WAY[1] * SIDE[0])

    /** Its own fire lights it from the front; far stars from above give the rest a cold edge. */
    val FIRE = way(-0.62f, -0.10f, 0.78f)

    /** Whether the camera is close enough to see it. */
    fun near(s: LobbyCamera.Shot) = away(s) < 3000f
    /** Whether it is all there is to see. */
    fun alone(s: LobbyCamera.Shot) = away(s) < 1100f
    private fun away(s: LobbyCamera.Shot): Float { val x = s.tx - PLACE[0]; val y = s.ty - PLACE[1]; val z = s.tz - PLACE[2]; return sqrt(x * x + y * y + z * z) }

    /** A point [back] behind its middle, [r] from the line it flies along, [a] of a turn round it. */
    fun behind(back: Float, r: Float, a: Float, out: FloatArray) {
        val s = r * cos(a * 2 * PI.toFloat()); val o = r * sin(a * 2 * PI.toFloat())
        for (i in 0..2) out[i] = PLACE[i] - WAY[i] * back + SIDE[i] * s + OVER[i] * o
    }

    /** The camera's flight there, and when the game's own screen may take over. */
    const val FLY_SECONDS = 1.9
    const val ARRIVE_MS = 2_000L
    /** How long it takes to rush past you when the game is ready. */
    const val LEAVE_SECONDS = 0.95f
}
