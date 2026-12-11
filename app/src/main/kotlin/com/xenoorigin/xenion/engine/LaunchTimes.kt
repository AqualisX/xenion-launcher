package com.xenoorigin.xenion.engine

import android.os.SystemClock
import java.io.File

/**
 * How long each step of "Play" takes on this phone (before the game's own window opens), kept in a small
 * file so Settings can show it. The game's own start-up inside the engine is not counted here.
 */
class LaunchTimes(private val dir: File) {
    private val steps = ArrayList<Pair<String, Long>>()
    private var label: String? = null
    private var since = SystemClock.elapsedRealtime()

    /** A new step began: the previous one is closed with its time. */
    @Synchronized fun step(next: String) {
        val now = SystemClock.elapsedRealtime()
        label?.let { steps += it to (now - since) }
        label = next; since = now
    }

    /** The game window was started: save the list. */
    @Synchronized fun finish() {
        step("end")
        runCatching { File(dir, FILE).writeText(format(steps.filter { it.first != "end" })) }
    }

    companion object {
        const val FILE = "launch-times.txt"

        /** "Preparing the engine… 3.1 s · Checking Java 21… 0.2 s" -> short readable line, total first. */
        fun format(steps: List<Pair<String, Long>>): String {
            if (steps.isEmpty()) return ""
            val total = steps.sumOf { it.second }
            val parts = steps.filter { it.second >= 100 }.joinToString(" · ") { "${it.first.trimEnd('…', '.', ' ')} %.1f s".format(it.second / 1000.0) }
            return "%.1f s".format(total / 1000.0) + if (parts.isNotEmpty()) " — $parts" else ""
        }

        fun last(dir: File): String? = File(dir, FILE).takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() }
    }
}
