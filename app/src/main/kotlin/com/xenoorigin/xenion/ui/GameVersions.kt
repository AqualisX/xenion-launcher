package com.xenoorigin.xenion.ui

import java.io.File

/**
 * A Minecraft version Aqualis can install and play. Each has its own game folder (worlds, options, mods),
 * because Minecraft upgrades a world when a newer version opens it and the older one can't open it again.
 * [test] versions are only listed while the hidden "Test versions" switch is on.
 */
data class GameVersion(val id: String, val java: Int, val folder: String, val name: String, val released: String, val test: Boolean)

object GameVersions {
    val ALL = listOf(
        GameVersion("1.21.11", 21, ".minecraft", "Mounts of Mayhem", "Dec 9, 2025", test = false),
        GameVersion("26.3", 25, "aqualis-26.3", "Wilderness Bound", "Sep 15, 2026", test = true),
    )
    val DEFAULT = ALL.first()

    fun offered(testVersions: Boolean): List<GameVersion> = ALL.filter { testVersions || !it.test }

    /** The version for a game id or a Fabric id (fabric-loader-X-<game>); null when Aqualis doesn't support it. */
    fun byId(id: String?): GameVersion? = id?.let { VersionLabel.gameVersion(it) }?.let { g -> ALL.firstOrNull { it.id == g } }

    /** The version to use: the saved one when it is offered, otherwise the default. */
    fun pick(savedId: String?, testVersions: Boolean): GameVersion =
        byId(savedId)?.takeIf { testVersions || !it.test } ?: DEFAULT

    /** The version's game folder under the engine's game home. */
    fun dataDir(gameHome: File, v: GameVersion): File = File(gameHome, v.folder)
}
