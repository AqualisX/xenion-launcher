package com.xenoorigin.xenion.engine

/**
 * Where the round in-game buttons sit and how big they are, like the game's own control buttons.
 * x and y are fractions (0..1) of the room left on screen after the button, so a layout fits any
 * screen; size is in dp. Saved as "menu=0.97,0.04,48;zoom=…".
 */
object DockLayout {
    const val PREF = "dock_layout_v2"
    const val MIN_SIZE = 32
    const val MAX_SIZE = 112
    const val DEFAULT_SIZE = 48

    /** Every button, top to bottom in the default column. */
    val KEYS = listOf("menu", "zoom", "freelook", "waypoint", "emote", "music", "voice")

    data class Slot(val x: Float, val y: Float, val size: Int)

    /** A column on the right edge, the Fenix button on top. */
    fun default(key: String): Slot {
        if (key == "voice") return Slot(0.915f, 0.04f, DEFAULT_SIZE) // beside the Fenix button: the column is full
        val i = KEYS.indexOf(key).coerceAtLeast(0)
        return Slot(0.985f, 0.04f + 0.184f * i, DEFAULT_SIZE)
    }

    fun clamp(s: Slot) = Slot(s.x.coerceIn(0f, 1f), s.y.coerceIn(0f, 1f), s.size.coerceIn(MIN_SIZE, MAX_SIZE))

    /** Reads a saved layout; unknown keys and broken parts are skipped, missing buttons get their default. */
    fun decode(text: String?): Map<String, Slot> {
        val out = KEYS.associateWith { default(it) }.toMutableMap()
        text?.split(';')?.forEach { part ->
            val (k, v) = part.split('=', limit = 2).takeIf { it.size == 2 } ?: return@forEach
            if (k !in KEYS) return@forEach
            val n = v.split(',')
            if (n.size != 3) return@forEach
            val x = n[0].toFloatOrNull(); val y = n[1].toFloatOrNull(); val s = n[2].toIntOrNull()
            if (x == null || y == null || s == null || x.isNaN() || y.isNaN()) return@forEach
            out[k] = clamp(Slot(x, y, s))
        }
        return out
    }

    fun encode(layout: Map<String, Slot>): String =
        KEYS.mapNotNull { k -> layout[k]?.let { "$k=${"%.4f".format(java.util.Locale.ROOT, it.x)},${"%.4f".format(java.util.Locale.ROOT, it.y)},${it.size}" } }
            .joinToString(";")

    /** Top-left corner in px for a slot on a screen of [w]×[h] px with a button of [px] px. */
    fun toPx(s: Slot, w: Int, h: Int, px: Int): Pair<Float, Float> =
        s.x * (w - px).coerceAtLeast(0) to s.y * (h - px).coerceAtLeast(0)

    /** The slot for a button whose top-left corner is at ([x], [y]) px. */
    fun fromPx(x: Float, y: Float, w: Int, h: Int, px: Int, size: Int): Slot {
        val rw = (w - px).coerceAtLeast(1); val rh = (h - px).coerceAtLeast(1)
        return clamp(Slot(x / rw, y / rh, size))
    }
}
