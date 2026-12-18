package com.xenoorigin.xenion.ui.skin

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * How the vampire wings move with the player, the same as in game (WingMotion.java). Each frame
 * [step] eases the wings toward what the player is doing and [pose] says where each wing is:
 *
 * - resting: a slow beat; walking: a small bob with the steps; sprinting: swept back; sneaking or
 *   swimming: folded tight
 * - flying: strong beats when hovering, harder and faster going up, still and spread gliding down;
 *   gliding with an elytra: spread wide; falling: spread with a quick flutter
 * - a jump, a landing or a hit gives one big flap; turning makes them trail
 *
 * Angles are degrees: sweep = how far back (round y), lift = how far the tips are raised (round z).
 */
object WingMotion {
    enum class Mode { REST, WALK, SPRINT, SNEAK, SWIM, FALL, HOVER, FLY_UP, FLY_DOWN, FLY_FAST, GLIDE }

    /** What the player is doing this frame. dy and speed are blocks a tick; yaw is the body's turn in degrees. */
    data class Move(
        val flying: Boolean = false, val gliding: Boolean = false, val onGround: Boolean = true,
        val dy: Float = 0f, val speed: Float = 0f, val sprinting: Boolean = false, val sneaking: Boolean = false,
        val swimming: Boolean = false, val walkPos: Float = 0f, val walkAmount: Float = 0f, val yaw: Float = 0f,
        val hurt: Boolean = false,
    )

    /** sweep, lift, sweep swing, lift swing, beats (radians a second). */
    class Target(val sweep: Float, val lift: Float, val swingSweep: Float, val swingLift: Float, val beat: Float)

    fun target(m: Mode): Target = when (m) {
        Mode.REST -> Target(22f, 0f, 6f, 6f, 2.2f)
        Mode.WALK -> Target(28f, -4f, 3f, 3f, 2.2f)
        Mode.SPRINT -> Target(46f, -20f, 2f, 2f, 3f)
        Mode.SNEAK -> Target(50f, -28f, 1f, 1f, 1.5f)
        Mode.SWIM -> Target(60f, -32f, 2f, 2f, 1.2f)
        Mode.FALL -> Target(8f, 14f, 4f, 6f, 9f)
        Mode.HOVER -> Target(12f, 6f, 8f, 30f, 6f)
        Mode.FLY_UP -> Target(10f, 8f, 8f, 38f, 8f)
        Mode.FLY_DOWN -> Target(6f, 16f, 2f, 4f, 3f)
        Mode.FLY_FAST -> Target(20f, 4f, 6f, 22f, 6f)
        Mode.GLIDE -> Target(4f, 10f, 1f, 3f, 2f)
    }

    fun mode(m: Move): Mode = when {
        m.swimming -> Mode.SWIM
        m.gliding -> Mode.GLIDE
        m.flying && m.dy > 0.05f -> Mode.FLY_UP
        m.flying && m.dy < -0.05f -> Mode.FLY_DOWN
        m.flying && m.speed > 0.3f -> Mode.FLY_FAST
        m.flying -> Mode.HOVER
        !m.onGround && m.dy < -0.35f -> Mode.FALL
        m.sneaking -> Mode.SNEAK
        m.sprinting -> Mode.SPRINT
        m.walkAmount > 0.1f -> Mode.WALK
        else -> Mode.REST
    }

    class State {
        var sweep = 22f; var lift = 0f; var swingSweep = 6f; var swingLift = 6f; var beat = 2.2f
        var phase = 0.0
        /** one-off flap: extra lift and spread, fading away */
        var kick = 0f; var flare = 0f
        var turn = 0f
        var lastYaw = Float.NaN
        var wasGround = true; var air = 0f
        var walkPos = 0f; var walkAmount = 0f
        var mode = Mode.REST
    }

    /** Moves the wings on by [dt] seconds. */
    fun step(s: State, m: Move, dt: Float) {
        val d = dt.coerceIn(0f, 0.1f)
        val mode = mode(m)
        s.mode = mode
        val t = target(mode)
        val k = 1f - exp(-d * 6f)
        s.sweep += (t.sweep - s.sweep) * k
        s.lift += (t.lift - s.lift) * k
        s.swingSweep += (t.swingSweep - s.swingSweep) * k
        s.swingLift += (t.swingLift - s.swingLift) * k
        s.beat += (t.beat - s.beat) * (1f - exp(-d * 10f))
        s.phase = (s.phase + s.beat * d) % (2 * PI * 1000)
        // one big flap on a jump, a landing (after a real fall) or a hit
        if (m.onGround) {
            if (!s.wasGround && s.air > 0.35f) { s.kick = maxOf(s.kick, 16f); s.flare = minOf(s.flare, -14f) }
            s.air = 0f
        } else {
            if (s.wasGround && m.dy > 0f && !m.flying) { s.kick = maxOf(s.kick, 28f); s.flare = minOf(s.flare, -10f) }
            s.air += d
        }
        s.wasGround = m.onGround
        if (m.hurt) { s.kick = maxOf(s.kick, 20f); s.flare = minOf(s.flare, -22f) }
        val fade = exp(-d * 5f)
        s.kick *= fade; s.flare *= fade
        // turning: they trail behind the turn
        val rate = if (s.lastYaw.isNaN() || d <= 0f) 0f else wrap(m.yaw - s.lastYaw) / d
        s.lastYaw = m.yaw
        s.turn += ((-rate * 0.05f).coerceIn(-14f, 14f) - s.turn) * (1f - exp(-d * 8f))
        s.walkPos = m.walkPos; s.walkAmount = m.walkAmount
    }

    /** Where one wing is now: sweep back and lift, in degrees ([left] = the wing on the player's left). */
    fun pose(s: State, left: Boolean): Pair<Float, Float> {
        val flap = sin(s.phase).toFloat()
        val step = 4f * sin(s.walkPos * 0.6662f) * s.walkAmount.coerceIn(0f, 1f)
        val side = if (left) 1f else -1f
        val sweep = s.sweep + s.swingSweep * flap + s.flare + s.turn * side
        val lift = s.lift + s.swingLift * sin(s.phase + 0.6).toFloat() + s.kick + step
        return sweep.coerceIn(-10f, 85f) to lift.coerceIn(-35f, 45f)
    }

    /** The rest pose, for reduced motion: still, a little swept back. */
    fun still(left: Boolean): Pair<Float, Float> = 22f to 0f

    /**
     * What the launcher's player is doing, for the wings: [lift] is how high the body is off the
     * ground now (model px, from Pose.root) and [lastLift] a frame ago; [yaw] its turn (drag spin
     * included). Hops and cheers jump, a dance walks, sitting folds, a stretch or a wave flaps up,
     * a sword swing flares; and every 12 seconds of standing about, a short stretch of the wings.
     */
    fun launcherMove(t: Double, action: Action?, start: Double?, lift: Float, lastLift: Float, dt: Float, yaw: Float): Move {
        val e = if (action != null && start != null) t - start else -1.0
        val busy = action != null && e >= 0 && e <= action.seconds
        val air = lift > 0.3f
        val dy = if (dt > 0f) (lift - lastLift) / 16f / (dt * 20f) else 0f
        if (busy) return when (action) {
            Action.HOP, Action.CHEER -> Move(onGround = !air, dy = dy, yaw = yaw)
            Action.DANCE -> Move(walkPos = (e * 8).toFloat(), walkAmount = 1f, yaw = yaw)
            Action.SIT -> Move(sneaking = true, yaw = yaw)
            Action.STRETCH -> Move(flying = true, onGround = false, dy = if (e < action.seconds * 0.6) 0.09f else 0f, yaw = yaw)
            Action.WAVE -> Move(flying = true, onGround = false, yaw = yaw)
            Action.SWORD -> Move(hurt = e in 0.25..0.4, yaw = yaw)
            else -> Move(yaw = yaw)
        }
        val cycle = t % 12.0
        if (cycle in 9.0..11.2) return Move(flying = true, onGround = false, dy = if (cycle < 10.2) 0.09f else 0f, yaw = yaw)
        return Move(onGround = !air, dy = dy, yaw = yaw)
    }

    private fun wrap(a: Float): Float { var x = a % 360f; if (x > 180f) x -= 360f; if (x < -180f) x += 360f; return x }
}
