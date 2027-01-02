package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.Vec3

/**
 * Where the lobby's camera looks from. It never pans on its own: on Home it stands low and near
 * in front of you, with the island rising behind.
 */
object LobbyCamera {
    const val FOV = 38f
    const val NEAR = 12f
    const val FAR = 9000f

    /**
     * A camera place: looking at (tx, ty, tz) from [dist] away, turned [yaw] round and [pitch] down.
     * [shift]: moves the whole picture sideways (-0.4 puts the middle at 30% of the width), for room beside you.
     */
    data class Shot(val tx: Float, val ty: Float, val tz: Float, val yaw: Float, val pitch: Float, val dist: Float, val shift: Float = 0f)

    /** Opening the app: the whole island from far up, before the camera comes down to you. */
    val OPENING = Shot(Islands.FEET[0], Islands.FEET_Y - 6f, Islands.FEET[2], yaw = -112f, pitch = 40f, dist = 760f)

    /** Home: near you and hardly higher than your eyes, the path, the trees and the hill behind you. */
    val HOME = Shot(Islands.FEET[0], Islands.FEET_Y + 19f, Islands.FEET[2], yaw = -30f, pitch = 5f, dist = 98f)

    /** Home with friends beside you: a few steps back, so everyone's face and name has room. */
    val PARTY = HOME.copy(ty = Islands.FEET_Y + 20f, yaw = -22f, pitch = 6f, dist = 150f)

    /** Up close, for the pages about you: at eye level, you on the left third, the page on the right. */
    val CLOSE = Shot(Islands.FEET[0], Islands.FEET_Y + 17f, Islands.FEET[2], yaw = -30f, pitch = 7f, dist = 100f, shift = -0.42f)

    /** The other pages: the same island from other sides, each a little further or higher than the next. */
    val SHOP = Shot(Islands.FEET[0], Islands.FEET_Y + 14f, Islands.FEET[2], yaw = 38f, pitch = 5f, dist = 92f)
    val PROFILE = Shot(Islands.FEET[0], Islands.FEET_Y + 20f, Islands.FEET[2], yaw = -62f, pitch = 11f, dist = 150f)
    val FRIENDS = Shot(Islands.FEET[0], Islands.FEET_Y + 18f, Islands.FEET[2], yaw = -10f, pitch = 9f, dist = 165f)
    val NEWS = Shot(Islands.FEET[0], Islands.FEET_Y + 24f, Islands.FEET[2], yaw = 58f, pitch = 20f, dist = 235f)
    val SETTINGS = Shot(Islands.FEET[0], Islands.FEET_Y + 20f, Islands.FEET[2], yaw = -98f, pitch = 13f, dist = 170f)

    /**
     * Choosing a world: you stand in it on the right, its name and Play go on the left. The camera looks past you instead of
     * being shifted, so that a still picture from here fits every screen once it is cut to its width.
     */
    val CHOOSE = Mat4.rotY(34f).transform(Vec3(-49f, 0f, 0f)).let { Shot(Islands.FEET[0] + it[0], Islands.FEET_Y + 25f, Islands.FEET[2] + it[2], yaw = -34f, pitch = 8f, dist = 150f) }

    /** The Mods page: right before you, in the middle, with room for a card on each side. */
    val MODS = Shot(Islands.FEET[0], Islands.FEET_Y + 18.5f, Islands.FEET[2], yaw = -14f, pitch = 5f, dist = 74f)

    /** Behind the game's own title screen: you stand left of the middle, the buttons go on the right. */
    fun menu(island: Island) = Shot(Islands.FEET[0], Islands.FEET_Y + 21f, Islands.FEET[2], yaw = if (island == Island.OASIS) -58f else -36f, pitch = 9f, dist = 140f, shift = -0.36f)

    /** In space, looking at planet [i], with room for its details beside it and for the row of games under it. */
    fun planet(i: Int, shift: Float = -0.42f): Shot { val p = Planets.place(i); return Shot(p[0], p[1] - 8f, p[2], yaw = 0f, pitch = 7f, dist = 530f, shift = shift) }

    /** In space behind the row of games: planet [i] looks over the cards. */
    fun overRow(i: Int): Shot { val p = Planets.place(i); return Shot(p[0], p[1] - 62f, p[2], yaw = -16f, pitch = 11f, dist = 430f, shift = 0.16f) }

    /** The planets at once (the first six), from further off, while you choose what to add. */
    fun fleet(n: Int, shift: Float = -0.42f): Shot {
        val m = n.coerceIn(2, 6); val last = Planets.place(m - 1); val first = Planets.place(0)
        val (yaw, pitch, dist) = FLEET[m - 2]
        val k = if (m == 2) 0.35f else 0.25f
        return Shot(first[0] + (last[0] - first[0]) * k, first[1] + (last[1] - first[1]) * k, first[2] + (last[2] - first[2]) * k, yaw, pitch, dist, shift)
    }
    /** yaw, pitch and distance that fit 2, 3, 4, 5 and 6 planets beside the panel without one hiding another */
    private val FLEET = listOf(Triple(-38f, 22f, 1180f), Triple(-18f, 10f, 1430f), Triple(-14f, 6f, 1700f), Triple(-14f, 14f, 2200f), Triple(-14f, 14f, 2800f))

    /** Cameras near the player: nothing tall may grow between them and you. */
    val CLOSE_ONES get() = listOf(HOME, PARTY, CLOSE, SHOP, PROFILE, FRIENDS, SETTINGS, MODS, CHOOSE)

    /** How long the camera takes to fly between pages, and down to you when the app opens. */
    const val FLY_SECONDS = 1.05
    const val OPENING_SECONDS = 2.9
    /** Up to the planets and back. */
    const val SPACE_SECONDS = 2.2
    /** From one planet to the next: slow enough to see yourself cross over. */
    const val HOP_SECONDS = 1.45

    /** How long a flight from [a] to [b] takes: the opening is long, turning far round takes a little more. */
    fun seconds(a: Shot, b: Shot): Double =
        if (Meteor.near(a) != Meteor.near(b)) Meteor.FLY_SECONDS else if (a.dist > 600f) OPENING_SECONDS else if (kotlin.math.abs(a.ty - b.ty) > 1000f) SPACE_SECONDS else if (a.ty > 1000f && b.ty > 1000f) HOP_SECONDS else FLY_SECONDS + (kotlin.math.abs(a.yaw - b.yaw) / 360.0).coerceAtMost(0.5)

    fun lens(aspect: Float, shift: Float = 0f): Mat4 = Mat4.translate(shift, 0f, 0f) * Mat4.perspective(FOV, aspect, NEAR, FAR)

    /** Eases in and out (slow start, slow stop), 0..1 to 0..1. */
    fun ease(p: Float): Float { val x = p.coerceIn(0f, 1f); return x * x * x * (x * (x * 6f - 15f) + 10f) }

    private fun hop(a: Shot, b: Shot): Float { val x = a.tx - b.tx; val y = a.ty - b.ty; val z = a.tz - b.tz; return kotlin.math.sqrt(x * x + y * y + z * z) }

    /**
     * The camera part way from [a] to [b] ([e] 0..1). The distance moves in steps that feel even, and on a
     * longer hop it draws back a little on the way, so you see where you are going.
     */
    fun between(a: Shot, b: Shot, e: Float): Shot {
        if (e <= 0f) return a
        if (e >= 1f) return b
        fun mix(x: Float, y: Float) = x + (y - x) * e
        val dist = (kotlin.math.ln(a.dist) + (kotlin.math.ln(b.dist) - kotlin.math.ln(a.dist)) * e).let { kotlin.math.exp(it) } +
            (hop(a, b) - 60f).coerceIn(0f, 700f) * 0.24f * kotlin.math.sin(Math.PI * e).toFloat()
        return Shot(mix(a.tx, b.tx), mix(a.ty, b.ty), mix(a.tz, b.tz), mix(a.yaw, b.yaw), mix(a.pitch, b.pitch), dist, mix(a.shift, b.shift))
    }

    fun view(s: Shot): Mat4 =
        Mat4.translate(0f, 0f, -s.dist) * Mat4.rotX(s.pitch) * Mat4.rotY(s.yaw) * Mat4.translate(-s.tx, -s.ty, -s.tz)

    /** Where the camera itself is. */
    fun eye(s: Shot): Vec3 { val p = unturn(s).transform(Vec3(0f, 0f, s.dist)); return Vec3(p[0] + s.tx, p[1] + s.ty, p[2] + s.tz) }

    /** The camera's directions turned back into the world's. */
    fun unturn(s: Shot): Mat4 = Mat4.rotY(-s.yaw) * Mat4.rotX(-s.pitch)

    /** A friend's place on the ground beside you, and which way they are turned. */
    class Spot(val x: Float, val z: Float, val turn: Float)
    /** Three of them, each in their own corner of the flat place round you as [PARTY] sees it: left, right and behind, turned a little towards you. */
    val SPOTS: List<Spot> = listOf(Triple(-50f, 8f, 16f), Triple(50f, 8f, -32f), Triple(-34f, -42f, 4f)).map { (side, near, turn) ->
        val r = Mat4.rotY(-PARTY.yaw).transform(Vec3(side, 0f, near))
        Spot(Islands.FEET[0] + r[0], Islands.FEET[2] + r[2], facing(PARTY) + turn)
    }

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
