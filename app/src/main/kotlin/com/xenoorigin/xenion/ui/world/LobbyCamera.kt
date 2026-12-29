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

    /**
     * A camera place: looking at (tx, ty, tz) from [dist] away, turned [yaw] round and [pitch] down.
     * [shift]: moves the whole picture sideways (-0.4 puts the middle at 30% of the width), for room beside you.
     */
    data class Shot(val tx: Float, val ty: Float, val tz: Float, val yaw: Float, val pitch: Float, val dist: Float, val shift: Float = 0f)

    /** Opening the app: the whole island from far up, before the camera comes down to you. */
    val OPENING = Shot(Grove.FEET[0], Grove.FEET_Y - 6f, Grove.FEET[2], yaw = -112f, pitch = 40f, dist = 760f)

    /** Home: high up in front of you and a little to the side, the island and its trees all round. */
    val HOME = Shot(Grove.FEET[0], Grove.FEET_Y + 20f, Grove.FEET[2], yaw = -22f, pitch = 28f, dist = 330f)

    /** Up close, for the pages about you: at eye level, you on the left third, the page on the right. */
    val CLOSE = Shot(Grove.FEET[0], Grove.FEET_Y + 17f, Grove.FEET[2], yaw = -30f, pitch = 7f, dist = 100f, shift = -0.42f)

    /** The other pages: the same island from other sides, each a little further or higher than the next. */
    val SHOP = Shot(Grove.FEET[0], Grove.FEET_Y + 16f, Grove.FEET[2], yaw = 24f, pitch = 5f, dist = 92f)
    val VERSIONS = Shot(Grove.FEET[0], Grove.FEET_Y + 22f, Grove.FEET[2], yaw = 22f, pitch = 15f, dist = 190f)
    val MODS = Shot(Grove.FEET[0], Grove.FEET_Y + 20f, Grove.FEET[2], yaw = -62f, pitch = 11f, dist = 150f)
    val FRIENDS = Shot(Grove.FEET[0], Grove.FEET_Y + 18f, Grove.FEET[2], yaw = -10f, pitch = 9f, dist = 165f)
    val NEWS = Shot(Grove.FEET[0], Grove.FEET_Y + 24f, Grove.FEET[2], yaw = 58f, pitch = 20f, dist = 235f)
    val SETTINGS = Shot(Grove.FEET[0], Grove.FEET_Y + 20f, Grove.FEET[2], yaw = -98f, pitch = 13f, dist = 170f)

    /** How long the camera takes to fly between pages, and down to you when the app opens. */
    const val FLY_SECONDS = 1.05
    const val OPENING_SECONDS = 2.9

    /** How long a flight from [a] to [b] takes: the opening is long, turning far round takes a little more. */
    fun seconds(a: Shot, b: Shot): Double =
        if (a.dist > 600f) OPENING_SECONDS else FLY_SECONDS + (kotlin.math.abs(a.yaw - b.yaw) / 360.0).coerceAtMost(0.5)

    fun lens(aspect: Float, shift: Float = 0f): Mat4 = Mat4.translate(shift, 0f, 0f) * Mat4.perspective(FOV, aspect, NEAR, FAR)

    /** Eases in and out (slow start, slow stop), 0..1 to 0..1. */
    fun ease(p: Float): Float { val x = p.coerceIn(0f, 1f); return x * x * x * (x * (x * 6f - 15f) + 10f) }

    /** The camera part way from [a] to [b] ([e] 0..1). The distance moves in steps that feel even. */
    fun between(a: Shot, b: Shot, e: Float): Shot {
        if (e <= 0f) return a
        if (e >= 1f) return b
        fun mix(x: Float, y: Float) = x + (y - x) * e
        val dist = (kotlin.math.ln(a.dist) + (kotlin.math.ln(b.dist) - kotlin.math.ln(a.dist)) * e).let { kotlin.math.exp(it) }
        return Shot(mix(a.tx, b.tx), mix(a.ty, b.ty), mix(a.tz, b.tz), mix(a.yaw, b.yaw), mix(a.pitch, b.pitch), dist, mix(a.shift, b.shift))
    }

    fun view(s: Shot): Mat4 =
        Mat4.translate(0f, 0f, -s.dist) * Mat4.rotX(s.pitch) * Mat4.rotY(s.yaw) * Mat4.translate(-s.tx, -s.ty, -s.tz)

    /** How the player turns to face this camera (they face +z before turning). */
    fun facing(s: Shot): Float = -s.yaw

    /**
     * Where a world point lands on screen, as a fraction of the width and height (0,0 = top left);
     * null when it is behind the camera.
     */
    fun onScreen(s: Shot, aspect: Float, x: Float, y: Float, z: Float): Pair<Float, Float>? {
        val c = (lens(aspect, s.shift) * view(s)).transform(Vec3(x, y, z))
        if (c[3] <= 0f) return null
        return (c[0] / c[3] + 1f) / 2f to (1f - c[1] / c[3]) / 2f
    }
}
