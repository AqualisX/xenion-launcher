package com.xenoorigin.xenion.ui.skin

import android.content.Context

/**
 * How finely and how often the 3D world is drawn, so any phone keeps up with it: [took] hears what a
 * picture cost, and the pace goes down a step when that is too much, or up when there is plenty to
 * spare. A step that turned out too much is not tried again until the app is opened next time, so the
 * picture never keeps changing. [keep]: told each new step, to start with it next time.
 */
class FramePace(first: Int = START, private val keep: (Int) -> Unit = {}) {
    /** [scale]: the size of the picture against the screen's own dots; [gapMs]: the least time between two. */
    data class Level(val scale: Float, val gapMs: Long)

    private var at = first.coerceIn(LEVELS.indices)
    /** The finest step still worth trying. */
    private var best = 0
    private val heard = FloatArray(3)
    private var n = 0
    private var easyFor = 0
    /** Draw less: the player asked for the simple world, or the phone is short of memory. */
    @Volatile var easy = false
    /** The phone's battery saver is on. */
    @Volatile var saving = false

    val now: Level get() = LEVELS[at]
    fun scale(): Float = if (easy) minOf(now.scale, EASY) else now.scale
    /** ms to leave between two pictures. While the camera flies it is about 60 a second for everyone. */
    fun gap(flying: Boolean): Long = if (flying) FAST else if (easy || saving) SLOW else now.gapMs

    /** A picture took [ms], from the first command until the graphics chip was done with it. */
    fun took(ms: Float) {
        heard[n++ % heard.size] = ms
        if (n < heard.size) return
        val mid = maxOf(minOf(heard[0], heard[1]), minOf(maxOf(heard[0], heard[1]), heard[2]))
        if (mid > now.gapMs * TOO_MUCH) { if (at < LEVELS.lastIndex) { best = at + 1; go(at + 1) }; return }
        if (at <= best) return
        val up = LEVELS[at - 1]; val more = up.scale / now.scale
        easyFor = if (mid * more * more < up.gapMs * PLENTY) easyFor + 1 else 0
        if (easyFor >= SURE) go(at - 1)
    }

    private fun go(to: Int) { at = to; n = 0; easyFor = 0; keep(to) }

    companion object {
        private const val FAST = 16L
        private const val SLOW = 33L
        private const val EASY = 0.7f
        /** Part of the time between two pictures one may take; the rest is for the app itself. */
        private const val TOO_MUCH = 0.55f
        private const val PLENTY = 0.35f
        private const val SURE = 10
        val LEVELS = listOf(Level(0.85f, FAST), Level(0.7f, FAST), Level(0.7f, SLOW), Level(0.55f, SLOW), Level(0.42f, SLOW))
        const val START = 1

        /** The step this phone ended on last time. */
        fun kept(c: Context): FramePace {
            val p = c.getSharedPreferences("xenion", 0)
            return FramePace(p.getInt("world_pace", START)) { p.edit().putInt("world_pace", it).apply() }
        }
    }
}
