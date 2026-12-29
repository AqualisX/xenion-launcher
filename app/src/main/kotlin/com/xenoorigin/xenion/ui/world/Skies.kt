package com.xenoorigin.xenion.ui.world

import kotlin.math.exp
import kotlin.math.ln

/**
 * Everything about the light at one time of day. Colours are amounts of light (they can go past 1);
 * the shaders squeeze the result into what a screen can show, the way a camera does.
 */
class Light(
    /** Towards the sun (or the moon). */
    sun: FloatArray, val sunColour: FloatArray,
    /** Light from the sky above and bounced up from below. */
    val above: FloatArray, val below: FloatArray,
    /** The sky straight up and at the horizon, and the clouds' lit and shaded sides. */
    val zenith: FloatArray, val horizon: FloatArray, val cloud: FloatArray, val cloudShade: FloatArray,
    /** How bright lanterns and glowing things are, and how many stars show. */
    val lamps: Float, val stars: Float,
) {
    val sun: FloatArray = Bake.norm(sun)

    companion object {
        /** Part of the way from [a] to [b]; the sun's place jumps with the shadows, so it follows [b]. */
        fun mix(a: Light, b: Light, k: Float): Light {
            if (k <= 0f) return a
            if (k >= 1f) return b
            fun f(x: Float, y: Float) = x + (y - x) * k
            fun v(x: FloatArray, y: FloatArray) = FloatArray(3) { f(x[it], y[it]) }
            return Light(
                v(a.sun, b.sun), v(a.sunColour, b.sunColour), v(a.above, b.above), v(a.below, b.below), v(a.zenith, b.zenith), v(a.horizon, b.horizon),
                v(a.cloud, b.cloud), v(a.cloudShade, b.cloudShade), f(a.lamps, b.lamps), f(a.stars, b.stars),
            )
        }
    }
}

/** Times of day to pick in Appearance. "Auto" goes with the app: evening when it is dark, day when it is light. */
enum class Sky(val label: String) {
    AUTO("Auto"), MORNING("Morning"), DAY("Day"), SUNSET("Sunset"), NIGHT("Night");

    fun resolve(dark: Boolean): Sky = if (this == AUTO) (if (dark) SUNSET else DAY) else this

    val light: Light get() = when (this) {
        MORNING -> MORNING_LIGHT
        DAY, AUTO -> DAY_LIGHT
        SUNSET -> SUNSET_LIGHT
        NIGHT -> NIGHT_LIGHT
    }

    companion object {
        fun of(label: String?): Sky = entries.firstOrNull { it.label == label } ?: AUTO

        private fun c(r: Double, g: Double, b: Double) = floatArrayOf(r.toFloat(), g.toFloat(), b.toFloat())
        private val MORNING_LIGHT = Light(
            c(-0.72, 0.46, 0.42), c(2.25, 1.66, 1.02), c(0.40, 0.51, 0.70), c(0.28, 0.25, 0.20),
            c(0.17, 0.38, 0.72), c(0.93, 0.74, 0.56), c(1.25, 1.05, 0.86), c(0.52, 0.58, 0.74), 0.5f, 0f,
        )
        private val DAY_LIGHT = Light(
            c(-0.45, 0.85, 0.42), c(1.95, 1.77, 1.42), c(0.38, 0.52, 0.76), c(0.26, 0.27, 0.22),
            c(0.10, 0.32, 0.78), c(0.52, 0.74, 0.96), c(1.25, 1.24, 1.2), c(0.58, 0.68, 0.86), 0.35f, 0f,
        )
        private val SUNSET_LIGHT = Light(
            c(0.80, 0.34, 0.06), c(2.55, 1.12, 0.52), c(0.30, 0.27, 0.44), c(0.24, 0.14, 0.13),
            c(0.055, 0.055, 0.17), c(0.86, 0.28, 0.13), c(1.15, 0.46, 0.26), c(0.13, 0.085, 0.19), 1.5f, 0.35f,
        )
        private val NIGHT_LIGHT = Light(
            c(-0.55, 0.62, 0.30), c(0.46, 0.60, 0.98), c(0.085, 0.115, 0.23), c(0.045, 0.05, 0.085),
            c(0.006, 0.010, 0.032), c(0.035, 0.060, 0.135), c(0.15, 0.19, 0.32), c(0.025, 0.035, 0.075), 2.3f, 1f,
        )
        /** Out in space, where the planets are: hard sun from the side, black all round. */
        val SPACE = Light(
            c(-0.62, 0.36, 0.70), c(2.2, 2.0, 1.8), c(0.12, 0.13, 0.20), c(0.05, 0.03, 0.05),
            c(0.0015, 0.0018, 0.005), c(0.006, 0.004, 0.012), c(0.05, 0.02, 0.04), c(0.01, 0.005, 0.01), 2.2f, 1f,
        )
    }
}

/** The squeeze from light to screen colour used in every shader, here for colours worked out in Kotlin. */
fun toScreen(v: Float): Float {
    val x = v * 0.8f
    val f = (x * (2.51f * x + 0.03f)) / (x * (2.43f * x + 0.59f) + 0.14f)
    return exp(ln(f.coerceIn(0.0001f, 1f)) / 2.2f)
}
