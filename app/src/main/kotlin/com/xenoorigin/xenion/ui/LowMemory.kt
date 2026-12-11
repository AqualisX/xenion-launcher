package com.xenoorigin.xenion.ui

import java.io.File

/**
 * Low memory mode, for phones with little RAM: Minecraft gets at most 1 GB, and the heaviest
 * graphics settings come down a step before the game starts. Values the player already set lower
 * are kept; nothing is ever raised.
 */
object LowMemory {
    const val MAX_MB = 1024

    fun memory(mb: Int): Int = minOf(mb, MAX_MB)

    /** key to the light value; numbers are only lowered, the rest is set as given. */
    private val LIGHT = linkedMapOf(
        "renderDistance" to "6",
        "simulationDistance" to "5",
        "entityDistanceScaling" to "0.75",
        "biomeBlendRadius" to "0",
        "mipmapLevels" to "0",
        "entityShadows" to "false",
        "renderClouds" to "\"false\"",
        "menuBackgroundBlurriness" to "0",
    )

    /** options.txt lines with the light settings applied (missing ones are added). */
    fun lighten(lines: List<String>, light: Map<String, String> = LIGHT): List<String> {
        val out = lines.toMutableList()
        light.forEach { (key, light) ->
            val i = out.indexOfFirst { it.substringBefore(':') == key }
            if (i < 0) { out += "$key:$light"; return@forEach }
            val old = out[i].substringAfter(':', "")
            val lo = light.toDoubleOrNull()
            val keep = lo != null && old.toDoubleOrNull()?.let { it <= lo } == true
            if (!keep) out[i] = "$key:$light"
        }
        return out
    }

    /** Applies [lighten] to the game folder's options.txt. */
    fun apply(gameDir: File, light: Map<String, String> = LIGHT) {
        if (light.isEmpty()) return
        val f = File(gameDir, "options.txt")
        val lines = if (f.isFile) f.readLines() else emptyList()
        val next = lighten(lines, light)
        if (next == lines) return
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, "options.txt.part")
        tmp.writeText(next.joinToString("\n", postfix = "\n"))
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }
}
