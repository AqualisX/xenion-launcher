package com.xenoorigin.xenion.ui

import java.io.File

/**
 * The speed mods (see [Bundle.FPS]) put themselves into every Fabric version on phones that need them, once for each version.
 * A new game version can come out before these mods are ready for it, so the first starts are a try: if the game
 * twice doesn't get through its loading screen, they are switched off again.
 */
object FpsPack {
    private const val OK = "ok"
    private const val TRIES = 2

    private fun file(dataDir: File, key: String) = File(dataDir, "xenion-mods/.fps-${key.replace(Regex("[^A-Za-z0-9._+-]"), "_")}")

    /** What was done for the mod set [key]: the pack's version, how many starts failed (or [OK]), and the mods it added. */
    private class Note(val version: Int, val tries: String, val mods: List<String>)

    private fun read(dataDir: File, key: String): Note? = file(dataDir, key).takeIf { it.isFile }?.readLines()?.let { l ->
        Note(l.getOrNull(0)?.toIntOrNull() ?: 0, l.getOrNull(1) ?: OK, l.drop(2).filter { it.isNotBlank() })
    }

    private fun write(dataDir: File, key: String, n: Note) = file(dataDir, key).run { parentFile?.mkdirs(); writeText((listOf("${n.version}", n.tries) + n.mods).joinToString("\n")) }

    /**
     * Add them before this start? [key] is the mod set ("26.3", or "26.3+pack" for a modpack, which brings its own mods).
     * [before] is what the app noted when it kept only one note for all versions: the version that has them then is done.
     */
    fun wants(dataDir: File, modsDir: File, key: String, tier: Tier, before: Int): Boolean {
        if (tier == Tier.HIGH || '+' in key) return false
        val n = read(dataDir, key)
        if (n != null) return n.version < Modrinth.FPS_PACK_VERSION
        if (before < Modrinth.FPS_PACK_VERSION || modsDir.list()?.any { it.startsWith("sodium", ignoreCase = true) } != true) return true
        write(dataDir, key, Note(before, OK, emptyList()))
        return false
    }

    /** They are in: [mods] are the files it added, without ".jar". */
    fun added(dataDir: File, key: String, mods: List<String>) = write(dataDir, key, Note(Modrinth.FPS_PACK_VERSION, if (mods.isEmpty()) OK else "0", mods))

    /** Before a start: how did the last one with new speed mods go? Returns how many it switched off, or null when all is well. */
    fun check(dataDir: File, modsDir: File, key: String): Int? {
        val n = read(dataDir, key) ?: return null
        val failed = n.tries.toIntOrNull() ?: return null
        val log = File(dataDir, "logs/latest.log").takeIf { it.isFile && it.lastModified() >= file(dataDir, key).lastModified() } ?: return null
        if (VulkanTrial.drewFromLog(runCatching { log.readText() }.getOrDefault(""))) { write(dataDir, key, Note(n.version, OK, n.mods)); return null }
        if (failed + 1 < TRIES) { write(dataDir, key, Note(n.version, "${failed + 1}", n.mods)); return null }
        val off = n.mods.count { m -> File(modsDir, "$m.jar").let { it.isFile && it.renameTo(File(modsDir, "$m.jar.disabled")) } }
        write(dataDir, key, Note(n.version, OK, n.mods))
        return off
    }
}
