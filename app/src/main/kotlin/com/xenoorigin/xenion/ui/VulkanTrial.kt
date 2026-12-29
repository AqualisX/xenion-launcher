package com.xenoorigin.xenion.ui

import java.io.File

/**
 * Vulkan in Minecraft 26 and newer. The game picks its graphics from options.txt
 * (preferredGraphicsBackend) and falls back to OpenGL by itself when the phone lacks what Vulkan needs.
 * What it can't survive is a native crash while Vulkan starts, which would happen again on every start.
 * So each try leaves a marker; if the next start finds the marker and a log that never got past the
 * loading screen, Vulkan is turned off and the game goes back to OpenGL. With the setting off, "opengl"
 * is written every start: the game's own "default" means Vulkan first from 26.4 on.
 */
object VulkanTrial {
    const val MARKER = "aqualis-vulkan-try"
    private const val KEY = "preferredGraphicsBackend"
    private val USING = Regex("""Using graphics backend (\w+)""")
    /** Logged when the pictures are loaded, after many frames of the loading screen. */
    private val DREW = Regex("""Created: \S+ minecraft:textures/atlas/""")

    /** What to do before a start. */
    data class Plan(val backend: String, val markTry: Boolean, val turnOff: Boolean, val note: String?, val ran: String? = null)

    /** options.txt [lines] with the backend set to [backend] ("vulkan", "opengl" or "default"). */
    fun withBackend(lines: List<String>, backend: String): List<String> {
        val line = "$KEY:\"$backend\""
        var found = false
        val out = lines.map { if (it.startsWith("$KEY:")) { found = true; line } else it }
        return if (found) out else out + line
    }

    /** The backend the game said it used ("Vulkan", "OpenGL"), or null if it never got that far. */
    fun backendFromLog(log: String): String? = USING.find(log)?.groupValues?.get(1)

    /** Whether the game got through its loading screen, so its graphics work. */
    fun drewFromLog(log: String): Boolean = DREW.containsMatchIn(log)

    /**
     * For Minecraft [version]: [on] = the player wants Vulkan; [pending] = the last start was a try;
     * [lastBackend] = what that start used; [drew] = it got through the loading screen.
     */
    fun plan(version: String, on: Boolean, pending: Boolean, lastBackend: String?, drew: Boolean): Plan {
        if (!on) return Plan("opengl", markTry = false, turnOff = false, note = null)
        if (pending && lastBackend != null && !lastBackend.equals("Vulkan", ignoreCase = true)) return Plan("opengl", markTry = false, turnOff = true,
            note = "This phone can't run Minecraft $version with Vulkan, so it uses OpenGL.", ran = lastBackend)
        if (pending && !drew) return Plan("opengl", markTry = false, turnOff = true,
            note = "Minecraft $version didn't start with Vulkan, so it uses OpenGL again.", ran = lastBackend)
        return Plan("vulkan", markTry = true, turnOff = false, note = null, ran = lastBackend)
    }

    /** Applies the plan to the game folder [dir] of Minecraft [version]. Background thread. */
    fun prepare(dir: File, version: String, on: Boolean): Plan {
        val marker = File(dir, MARKER)
        val pending = marker.isFile
        val log = File(dir, "logs/latest.log")
        val said = if (pending && log.isFile && log.lastModified() >= marker.lastModified()) runCatching { log.readText() }.getOrNull() else null
        val p = plan(version, on, pending, said?.let { backendFromLog(it) }, said != null && drewFromLog(said))
        val options = File(dir, "options.txt")
        val lines = if (options.isFile) options.readLines().filter { it.isNotEmpty() } else emptyList()
        val tmp = File(dir, "options.txt.part")
        tmp.writeText(withBackend(lines, p.backend).joinToString("\n", postfix = "\n"))
        if (!tmp.renameTo(options)) { options.delete(); tmp.renameTo(options) }
        if (p.markTry) marker.writeText(System.currentTimeMillis().toString()) else marker.delete()
        return p
    }
}
