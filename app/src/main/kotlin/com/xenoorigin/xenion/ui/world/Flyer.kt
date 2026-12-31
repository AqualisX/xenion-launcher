package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.ui.skin.Air
import com.xenoorigin.xenion.ui.skin.Hover
import com.xenoorigin.xenion.ui.skin.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Takes you along when the camera leaves the island: you jump off and rise with it, float beside the planet of the
 * game being looked at, cross over to the other side when another one is picked, and shoot into the one you choose.
 *
 * Everything is kept as the camera sees it ([Moment]), so you never leave the picture however far the camera goes.
 */
class Flyer {
    /** What the camera looks at: the island, the games' planets, your worlds round their sun, or something you are not at. */
    enum class Where { GROUND, GAMES, WORLDS, AWAY }

    /** The middle of your body from the camera (right, up, towards it), how you are turned, and how you hold yourself. */
    class Moment(val x: Float, val y: Float, val z: Float, val pitch: Float, val yaw: Float, val air: Air, val here: Boolean = true)

    var now: Moment? = null; private set
    private var from: Moment? = null
    private var a = Where.GROUND; private var b = Where.GROUND
    private var start = 0.0
    /** How long the camera holds still first, while you jump off or shoot away. */
    var wait = 0.0; private set
    /** Which side of the planet you float on: -1 left, 1 right. */
    var side = -1f; private set
    private var fromSide = -1f
    /** You are on your way into something ([at]: it was asked where that is). */
    val dashing get() = dash
    private var dash = false

    fun settle(at: LobbyCamera.Shot) { a = where(at); b = a; now = null; from = null; dash = false; wait = 0.0; start = -100.0 }

    /** The camera is about to go from [old] to [new]. [into]: there is something to shoot into. Returns how long it should wait for you. */
    fun leave(t: Double, old: LobbyCamera.Shot, new: LobbyCamera.Shot, into: Boolean, still: Boolean): Double {
        val grounded = (now?.air?.air ?: if (b == Where.GROUND) 0f else 1f) < 0.05f
        a = b; b = where(new); from = now; start = t; fromSide = side
        if (a == Where.GAMES && b == Where.GAMES && abs(old.tx - new.tx) > 1f) side = -side
        val out = a == Where.GAMES && (b == Where.WORLDS || b == Where.AWAY) || a == Where.WORLDS && b == Where.AWAY
        dash = out && into && !still && from?.here != false
        wait = when { still -> 0.0; dash -> DASH; a == Where.GROUND && b != Where.GROUND && grounded -> TAKEOFF; else -> 0.0 }
        return wait
    }

    /**
     * Where you are at [t]. [p]: how far the camera's own flight is (0..1, below 0 while it waits); [shot] where it is, [after]
     * where it goes. [into]: the middle of what you shoot into (world). [left]: you stand left of your worlds.
     */
    fun at(t: Double, p: Float, shot: LobbyCamera.Shot, after: LobbyCamera.Shot, aspect: Float, left: Boolean, into: FloatArray?, still: Boolean): Moment {
        val m = moment((t - start).toFloat(), p, shot, after, aspect, left, into, still)
        now = m
        return m
    }

    private fun moment(s: Float, p: Float, shot: LobbyCamera.Shot, after: LobbyCamera.Shot, aspect: Float, left: Boolean, into: FloatArray?, still: Boolean): Moment {
        if (b == Where.GROUND && (a == Where.GROUND || still || from == null)) return ground(shot, 1f)
        val to = when (b) { Where.GROUND -> ground(after, 1f); Where.GAMES -> games(side, aspect); Where.WORLDS -> worlds(left, aspect); Where.AWAY -> above(aspect) }
        val was = from
        if (still || was == null) return to
        if (dash) {
            if (s < wait && into != null) return shootInto(was, LobbyCamera.view(shot).transform(Vec3(into[0], into[1], into[2])), s / wait.toFloat(), was.yaw)
            if (b != Where.WORLDS) return to
            // out of the other planet's sky and in from the side
            val k = 1f - (1f - ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)).let { it * it * it }
            val far = Moment(to.x * 2.1f, to.y + 15f, to.z - 34f, 0f, to.yaw, FLOAT)
            return mix(far, to, k, Air(1f, rush = 0.7f * (1f - k), lean = 46f * (1f - k), roll = (if (left) -1f else 1f) * 24f * (1f - k)), here = p > 0.45f)
        }
        val e = LobbyCamera.ease(p)
        if (a == Where.GROUND && was.air.air < 0.5f) {
            // down into the knees, off the ground, and up with the camera
            val jump = 30f * smooth((s - 0.17f) / 0.62f) * (1f - e); val up = smooth((s - 0.16f) / 0.34f) * (1f - smooth((p - 0.62f) / 0.33f))
            val air = Air(smooth((s - 0.17f) / 0.4f), lift = up, lean = -5f * up, squash = 1f - 0.15f * bump(s / 0.2f) + 0.09f * bump((s - 0.18f) / 0.34f))
            return mix(was, to, e, air, lift = jump, here = b != Where.AWAY || p < 0.55f)
        }
        if (a == Where.GAMES && b == Where.GAMES) {
            val way = if (side == fromSide) 0f else side; val go = bump(e)
            val air = Air(1f, rush = 0.62f * go, lean = 40f * go, roll = -way * 20f * go)
            return mix(was, to, e, air, lift = 9f * go, back = -34f * go, turn = way * 58f * go)
        }
        if (b == Where.GROUND) {
            // feet first, arms and cape blown up, soft in the knees at the end
            val down = smooth(p / 0.3f) * (1f - smooth((p - 0.8f) / 0.2f)); val since = s - (wait + LobbyCamera.SPACE_SECONDS).toFloat()
            val air = Air(1f - smooth((p - 0.84f) / 0.16f), lift = -down, lean = 4f * down, squash = 1f - 0.13f * bump(since / LAND))
            if (p >= 1f) return ground(shot, air.squash)
            return mix(if (was.here) was else above(aspect), to, e, air, here = was.here || p > 0.4f)
        }
        val go = bump(e)
        return mix(if (was.here) was else above(aspect), to, e, Air(1f, rush = 0.4f * go, lean = 26f * go), here = to.here && (was.here || p > 0.4f))
    }

    /** First a little back to gather strength, then faster and faster, head first, until you are in it. */
    private fun shootInto(was: Moment, to: FloatArray, k: Float, yaw: Float): Moment {
        val dx = to[0] - was.x; val dy = to[1] - was.y; val dz = to[2] - was.z; val far = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f)
        val go = ((k - 0.34f) / 0.66f).coerceIn(0f, 1f).let { it * it * (0.45f + 0.55f * it) }
        val gather = smooth(k / 0.3f) * (1f - smooth((k - 0.34f) / 0.2f)); val turned = smooth(k / 0.46f)
        val face = Math.toDegrees(atan2(dx, dz).toDouble()).toFloat() - REST
        val lean = 0.86f * (90f - Math.toDegrees(asin(dy / far).toDouble()).toFloat()) * smooth((k - 0.2f) / 0.28f) - 14f * gather
        return Moment(
            was.x + dx * go - dx / far * 9f * gather, was.y + dy * go - dy / far * 9f * gather - 3f * gather, was.z + dz * go - dz / far * 9f * gather,
            was.pitch * (1f - turned), yaw + round(face - yaw) * turned, Air(1f, rush = smooth((k - 0.26f) / 0.24f), lean = lean, squash = 1f - 0.07f * gather + 0.1f * go), here = go < 1f,
        )
    }

    private fun mix(a: Moment, b: Moment, k: Float, air: Air, lift: Float = 0f, back: Float = 0f, turn: Float = 0f, here: Boolean = true): Moment {
        fun m(x: Float, y: Float) = x + (y - x) * k
        return Moment(m(a.x, b.x), m(a.y, b.y) + lift, m(a.z, b.z) + back, m(a.pitch, b.pitch), a.yaw + round(b.yaw - a.yaw) * k + turn, air, here)
    }

    companion object {
        /** Seconds from pressing Play to the camera coming along, from choosing a planet to being in it, and of landing. */
        const val TAKEOFF = 0.40
        const val DASH = 0.86
        const val DASH_MS = 860L
        private const val LAND = 0.34f
        /** How far from the camera you float, beside the planets. */
        const val NEAR = 122f
        private const val WORLDS_NEAR = 52f
        /** The player is always drawn turned this far from the way they are asked to face. */
        private const val REST = 18f
        private val FLOAT = Air(1f)

        fun where(s: LobbyCamera.Shot) = if (Meteor.near(s)) Where.AWAY else if (Orrery.near(s)) Where.WORLDS else if (s.ty > 1000f) Where.GAMES else Where.GROUND

        private fun half(near: Float) = near * tan(Math.toRadians(LobbyCamera.FOV / 2.0)).toFloat()

        /** Standing on the island as [s] sees it. */
        fun ground(s: LobbyCamera.Shot, squash: Float): Moment {
            val f = Islands.FEET; val c = LobbyCamera.view(s).transform(Vec3(f[0], f[1] + Hover.MIDDLE, f[2]))
            return Moment(c[0], c[1], c[2], s.pitch, s.yaw + LobbyCamera.facing(s), Air(0f, squash = squash))
        }

        /** Beside the planet, half turned to it. */
        fun games(side: Float, aspect: Float): Moment {
            val h = half(NEAR) * (aspect / 2.1f).coerceAtMost(1f)
            return Moment(side * 0.80f * h, -0.10f * half(NEAR), -NEAR, 5f, -side * 34f - REST, FLOAT)
        }

        /** Close to the camera beside your worlds, looking at them. */
        fun worlds(left: Boolean, aspect: Float): Moment {
            val side = if (left) -1f else 1f
            return Moment(side * (0.70f + abs(Orrery.shot(left).shift)) * half(WORLDS_NEAR) * aspect, Hover.MIDDLE - 25f, -WORLDS_NEAR, 0f, side * -148f, FLOAT)
        }

        /** Over the top edge, out of sight. */
        private fun above(aspect: Float) = Moment(0f, 1.7f * half(NEAR), -NEAR, 0f, -REST, FLOAT, here = false)

        /** The short way round. */
        private fun round(d: Float): Float { var x = d % 360f; if (x > 180f) x -= 360f; if (x < -180f) x += 360f; return x }
        private fun smooth(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }
        /** Up and down again over 0..1, nothing outside it. */
        private fun bump(x: Float): Float = if (x <= 0f || x >= 1f) 0f else sin(PI.toFloat() * x).let { it * it }
    }
}
