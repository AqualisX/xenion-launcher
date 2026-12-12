package com.xenoorigin.xenion.ui

import java.io.File
import java.io.IOException

/**
 * Starter mods: mods every Aqualis player gets with a Fabric version, without searching for them.
 * They are not packed inside the app (each mod keeps its own licence on Modrinth): the first time a
 * Fabric version starts, they are downloaded from Modrinth's CDN on the phone, like any mod from the Mods tab.
 *
 * Each mod is offered once per mod set. mods/.aqualis-starter.txt lists the ones already handled
 * (it moves with the set, see [ModSets]), so a mod the player removes or turns off stays that way.
 * A mod with no build for the game version yet is looked up again after a week.
 * With no internet nothing is marked, and the next launch tries again.
 *
 * Sodium is not here on purpose: it stops the game on some phone renderers, so players add it
 * themselves with the FPS pack. ModernFix has no official build for 1.21.11, and Zoomify would
 * clash with the Client's own zoom.
 */
object StarterMods {
    /** Modrinth slugs. Fabric API comes along by itself where a mod needs it. */
    val MODS = listOf(
        "lithium",         // faster game logic
        "ferrite-core",    // less RAM
        "immediatelyfast", // faster HUD, text and UI drawing
        "entityculling",   // skips mobs and chests hidden behind walls
        "modmenu",         // mod list and settings in game
        "xaeros-minimap",  // minimap
        "appleskin",       // food and saturation on the HUD
    )

    const val FILE = ".aqualis-starter.txt"
    const val RETRY_MS = 7L * 24 * 60 * 60 * 1000

    /** added = file names put in, offline = stopped early because Modrinth couldn't be reached. */
    data class Result(val added: List<String>, val offline: Boolean)

    /** Slugs that still need a look: never handled, or "no build" more than a week ago. */
    fun pending(modsDir: File, now: Long = System.currentTimeMillis()): List<String> {
        val state = read(modsDir)
        return MODS.filter { slug ->
            if (!state.containsKey(slug)) true else state[slug]?.let { now - it >= RETRY_MS } ?: false
        }
    }

    /** Background thread only. Never throws: a starter mod must never keep the game from starting. */
    fun ensure(
        modsDir: File,
        gameVersion: String,
        now: Long = System.currentTimeMillis(),
        fetch: (String) -> String = Modrinth::get,
        download: (ModDownload, File) -> File = Modrinth::download,
        onStep: (String) -> Unit = {},
    ): Result {
        val todo = pending(modsDir, now)
        if (todo.isEmpty()) return Result(emptyList(), false)
        val state = read(modsDir)
        val added = ArrayList<String>()
        var offline = false
        for (slug in todo) {
            try {
                val r = ModInstaller.install(listOf(slug), gameVersion, modsDir, fetch, download, onStep, presentIds = installedIds(modsDir))
                added += r.added
                state[slug] = null
            } catch (e: NoBuildException) {
                state[slug] = now
            } catch (e: IOException) {
                offline = true; break
            } catch (e: Exception) {
                // Modrinth answered oddly or a download broke: this one is tried again next launch
            }
        }
        runCatching { write(modsDir, state) }
        return Result(added, offline)
    }

    /** Fabric mod ids of every mod file in [modsDir], turned on or off. */
    fun installedIds(modsDir: File): Set<String> =
        modsDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".jar") || it.name.endsWith(".jar.disabled")) }
            ?.mapNotNull { ModCompat.readMeta(it)?.id?.ifEmpty { null } }
            ?.toSet() ?: emptySet()

    /** slug → null (handled) or the time Modrinth had no build for it. */
    private fun read(modsDir: File): LinkedHashMap<String, Long?> {
        val map = LinkedHashMap<String, Long?>()
        val f = File(modsDir, FILE)
        if (f.isFile) f.readLines().forEach { line ->
            val p = line.trim().split(' ')
            if (p[0].isNotEmpty()) map[p[0]] = p.getOrNull(1)?.toLongOrNull()
        }
        return map
    }

    private fun write(modsDir: File, state: Map<String, Long?>) {
        modsDir.mkdirs()
        val tmp = File(modsDir, "$FILE.part")
        tmp.writeText(state.entries.joinToString("") { (k, v) -> if (v == null) "$k\n" else "$k $v\n" })
        val f = File(modsDir, FILE)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }
}
