package com.xenoorigin.xenion.ui

import java.io.File

/**
 * Minecraft 26.3 with Vulkan, as a test. The game picks its graphics from options.txt
 * (preferredGraphicsBackend) and falls back to OpenGL by itself when the phone lacks what Vulkan needs.
 * What it can't survive is a native crash while Vulkan starts, which would happen again on every start.
 * So each try leaves a marker; if the next start finds the marker and no "Using graphics backend" line
 * written after it, Vulkan is turned off and the game goes back to its default (OpenGL first).
 * With the setting off, "default" is written every start, so a Vulkan pick in the game's own options
 * can't lock the game out either.
 */
object VulkanTrial {
    const val MARKER = "aqualis-vulkan-try"
    private const val KEY = "preferredGraphicsBackend"
    private val USING = Regex("""Using graphics backend (\w+)""")

    /** What to do before a 26.3 start. */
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

    /** [on] = the player wants Vulkan; [pending] = the last start was a try; [lastBackend] = what that start used. */
    fun plan(on: Boolean, pending: Boolean, lastBackend: String?): Plan {
        if (pending && on) return when {
            lastBackend == null -> Plan("default", markTry = false, turnOff = true,
                note = "26.3 didn't start with Vulkan on this phone, so it uses OpenGL again.")
            !lastBackend.equals("Vulkan", ignoreCase = true) -> Plan("default", markTry = false, turnOff = true,
                note = "This phone can't run 26.3 with Vulkan; it used OpenGL. Vulkan is off again.", ran = lastBackend)
            else -> Plan("vulkan", markTry = true, turnOff = false, note = "26.3 ran with Vulkan on this phone.", ran = lastBackend)
        }
        return if (on) Plan("vulkan", markTry = true, turnOff = false, note = null) else Plan("default", markTry = false, turnOff = false, note = null)
    }

    /** Applies the plan to the 26.3 game folder [dir]. Background thread. */
    fun prepare(dir: File, on: Boolean): Plan {
        val marker = File(dir, MARKER)
        val pending = marker.isFile
        val log = File(dir, "logs/latest.log")
        val last = if (pending && log.isFile && log.lastModified() >= marker.lastModified())
            runCatching { backendFromLog(log.readText()) }.getOrNull() else null
        val p = plan(on, pending, last)
        val options = File(dir, "options.txt")
        val lines = if (options.isFile) options.readLines().filter { it.isNotEmpty() } else emptyList()
        val tmp = File(dir, "options.txt.part")
        tmp.writeText(withBackend(lines, p.backend).joinToString("\n", postfix = "\n"))
        if (!tmp.renameTo(options)) { options.delete(); tmp.renameTo(options) }
        if (p.markTry) marker.writeText(System.currentTimeMillis().toString()) else marker.delete()
        return p
    }
}
