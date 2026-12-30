package com.xenoorigin.xenion.ui.skin

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * How the player model turns when nobody is holding it:
 * a flick keeps it spinning and slows down, then it settles back to face the viewer (with a soft sway).
 */
object SkinSpin {
    const val REST_YAW = 25f
    const val REST_PITCH = 8f
    const val MAX_SPIN = 900f // degrees per second

    data class State(val yaw: Float, val pitch: Float, val spin: Float)

    /** [idle] = seconds since the finger let go; [t] = clock for the sway. */
    fun step(s: State, dt: Float, idle: Float, t: Double, reduced: Boolean, rest: Float = REST_YAW): State {
        if (dt <= 0f) return s
        var yaw = s.yaw
        var spin = s.spin
        if (abs(spin) > 1f) {
            yaw += spin * dt
            spin *= exp(-2.6f * dt)
        } else spin = 0f
        // after a short pause, glide back to the nearest "front" angle ([rest])
        var pitch = s.pitch
        if (idle > 1.4f && abs(spin) < 40f) {
            val turns = Math.round((yaw - rest) / 360f)
            val sway = if (reduced) 0f else 7f * sin(t * 0.55).toFloat()
            val target = rest + turns * 360f + sway
            val k = 1f - exp(-2.2f * dt)
            yaw += (target - yaw) * k
            pitch += (REST_PITCH - pitch) * k
        }
        return State(yaw, pitch, spin)
    }

    /** Spin speed when the finger lets go: drag speed in degrees per second, kept in a sane range. */
    fun release(degPerSec: Float) = degPerSec.coerceIn(-MAX_SPIN, MAX_SPIN).let { if (abs(it) < 60f) 0f else it }
}
