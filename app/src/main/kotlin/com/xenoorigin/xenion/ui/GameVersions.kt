package com.xenoorigin.xenion.ui

import java.io.File

/**
 * A Minecraft version Fenix can install and play. Each has its own game folder (worlds, options, mods),
 * because Minecraft upgrades a world when a newer version opens it and the older one can't open it again.
 * [test] versions are still being tested: they are listed with a "Testing" badge.
 */
data class GameVersion(val id: String, val java: Int, val folder: String, val name: String, val released: String, val test: Boolean) {
    /** Can draw with Vulkan by itself (new since 26.x); see [VulkanTrial]. */
    val vulkan get() = !id.startsWith("1.")
}

object GameVersions {
    val ALL = listOf(
        GameVersion("1.21.11", 21, ".minecraft", "Mounts of Mayhem", "Dec 9, 2025", test = false),
        GameVersion("26.3", 25, "aqualis-26.3", "Wilderness Bound", "Sep 15, 2026", test = true),
        GameVersion("26.4.1", 25, "aqualis-26.4.1", "Deep Freeze", "Dec 17, 2026", test = true),
    )
    val DEFAULT = ALL.first()

    fun offered(): List<GameVersion> = ALL

    /** The version for a game id or a Fabric id (fabric-loader-X-<game>); null when Fenix doesn't support it. */
    fun byId(id: String?): GameVersion? = id?.let { VersionLabel.gameVersion(it) }?.let { g -> ALL.firstOrNull { it.id == g } }

    /** The version to use: the saved one when Fenix supports it, otherwise the default. */
    fun pick(savedId: String?): GameVersion = byId(savedId) ?: DEFAULT

    /** The version's game folder under the engine's game home. */
    fun dataDir(gameHome: File, v: GameVersion): File = File(gameHome, v.folder)
}
