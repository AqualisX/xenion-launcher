package com.xenoorigin.xenion.ui

import java.io.File

/** One place the Mods page can work on: a game version and one of its mod sets (the player's own, or a modpack's). */
data class ModTarget(val gameVersion: String, val key: String, val title: String) {
    val own: Boolean get() = key == gameVersion
    /** Short text for the chip on the Mods page, e.g. "1.21.11 · My mods". */
    val label: String get() = "$gameVersion · $title"
}

object ModTargets {
    const val OWN = "My mods"

    /** Every mod set of each game in [games] (game version to its game folder): "My mods" first, then its modpacks. */
    fun list(games: List<Pair<String, File>>): List<ModTarget> = games.flatMap { (gv, dir) ->
        listOf(ModTarget(gv, gv, OWN)) +
            Packs.modpacks(dir).filter { it.key.startsWith("$gv+") }.map { ModTarget(gv, it.key, it.title) }
    }

    /** The set game version [gv] plays with now, from [targets]; falls back to its own mods. */
    fun current(targets: List<ModTarget>, gv: String, activeKey: String): ModTarget? =
        targets.firstOrNull { it.gameVersion == gv && it.key == activeKey } ?: targets.firstOrNull { it.gameVersion == gv && it.own }
}
