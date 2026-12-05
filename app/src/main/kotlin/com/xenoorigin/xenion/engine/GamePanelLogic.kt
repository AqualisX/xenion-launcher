package com.xenoorigin.xenion.engine

import java.util.Locale

/** One-tap performance modes: render resolution (%) and Android's sustained performance mode. */
enum class Preset(val label: String, val resolution: Int, val sustained: Boolean, val help: String) {
    BATTERY("Battery", 50, true, "Half resolution, steady clocks. Cooler and longer battery."),
    BALANCED("Balanced", 75, true, "Sharp enough, steady clocks. A good default."),
    MAX("Max", 100, false, "Full resolution, full speed. Gets hot faster.");

    companion object {
        fun matching(resolution: Int, sustained: Boolean): Preset? =
            entries.firstOrNull { it.resolution == resolution && it.sustained == sustained }
    }
}

/** Android thermal status (PowerManager.THERMAL_STATUS_*) in plain words. */
object Thermal {
    fun label(status: Int): String = when (status) {
        0 -> "Cool"
        1 -> "Warm"
        2 -> "Warm"
        3 -> "Hot"
        4, 5, 6 -> "Too hot"
        else -> "Unknown"
    }

    /** Severe (3) and above: the phone is about to slow itself down. */
    fun warn(status: Int): Boolean = status >= 3
}

object Stats {
    fun line(usedMb: Long, totalMb: Long, batteryTempC: Float?, batteryPct: Int?, fps: String? = null): String = buildList {
        fps?.let { add(it) }
        add(String.format(Locale.US, "RAM %.1f / %.1f GB", usedMb / 1024f, totalMb / 1024f))
        batteryTempC?.let { add(String.format(Locale.US, "%.0f°C", it)) }
        batteryPct?.let { add("$it%") }
    }.joinToString(" · ")

    /**
     * Xenion Client's "<fps> <low> <time ms>" file → "57 FPS (low 36)". null when missing, malformed
     * or older than 4 seconds (the game left the world or closed). The time is inside the file because
     * phone storage doesn't always update a file's modified time promptly.
     */
    fun fps(raw: String?, nowMs: Long): String? {
        val p = raw?.trim()?.split(' ')?.mapNotNull { it.toLongOrNull() } ?: return null
        if (p.size != 3 || nowMs - p[2] > 4000 || p[2] - nowMs > 4000) return null
        return "${p[0]} FPS (low ${p[1]})"
    }
}
