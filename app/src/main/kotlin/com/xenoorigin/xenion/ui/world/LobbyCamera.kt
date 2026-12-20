package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.Vec3

/**
 * Where the lobby's camera looks from. It never pans on its own: on Home it holds one high view
 * of the island, with you standing in the middle.
 */
object LobbyCamera {
    const val FOV = 38f
    const val NEAR = 12f
    const val FAR = 1800f

    /** A camera place: looking at (tx, ty, tz) from [dist] away, turned [yaw] round and [pitch] down. */
    data class Shot(val tx: Float, val ty: Float, val tz: Float, val yaw: Float, val pitch: Float, val dist: Float)

    /** Home: high up in front of you and a little to the side, the island and its trees all round. */
    val HOME = Shot(Grove.FEET[0], Grove.FEET_Y + 20f, Grove.FEET[2], yaw = -22f, pitch = 28f, dist = 330f)

    fun lens(aspect: Float): Mat4 = Mat4.perspective(FOV, aspect, NEAR, FAR)

    fun view(s: Shot): Mat4 =
        Mat4.translate(0f, 0f, -s.dist) * Mat4.rotX(s.pitch) * Mat4.rotY(s.yaw) * Mat4.translate(-s.tx, -s.ty, -s.tz)

    /** How the player turns to face this camera (they face +z before turning). */
    fun facing(s: Shot): Float = -s.yaw

    /**
     * Where a world point lands on screen, as a fraction of the width and height (0,0 = top left);
     * null when it is behind the camera.
     */
    fun onScreen(s: Shot, aspect: Float, x: Float, y: Float, z: Float): Pair<Float, Float>? {
        val c = (lens(aspect) * view(s)).transform(Vec3(x, y, z))
        if (c[3] <= 0f) return null
        return (c[0] / c[3] + 1f) / 2f to (1f - c[1] / c[3]) / 2f
    }
}
