package com.xenoorigin.xenion.ui

import java.io.File

/**
 * A Minecraft version Fenix can install and play. Each has its own game folder (worlds, options, mods),
 * because Minecraft upgrades a world when a newer version opens it and the older one can't open it again.
 * [test] versions are still being tested: they are listed with a "Testing" badge.
 * [art] is the picture Mojang made for the update, on minecraft.net. It is shown from there and never shipped with Fenix.
 */
/**
 * The picture Mojang made for an update, on minecraft.net. [x] is what to keep in view where the whole width doesn't
 * fit ([y] where the height doesn't), and only what lies between [top] and [bottom] is shown: the update's name is often written above or below.
 */
class VersionArt(val url: String, val x: Float = 0.5f, val y: Float = 0.5f, val top: Float = 0f, val bottom: Float = 1f)

data class GameVersion(val id: String, val java: Int, val folder: String, val name: String, val released: String, val test: Boolean, val art: VersionArt? = null) {
    /** Can draw with Vulkan by itself (new since 26.x); see [VulkanTrial]. */
    val vulkan get() = !id.startsWith("1.")
}

object GameVersions {
    private const val ART = "https://www.minecraft.net/content/dam/minecraftnet/games/minecraft/"

    val ALL = listOf(
        GameVersion("1.21.11", 21, ".minecraft", "Mounts of Mayhem", "Dec 9, 2025", test = false, art = VersionArt(ART + "key-art/Mounts_of_mayhem_1920x1080.png", x = 0.56f, top = 0.18f, bottom = 0.79f)),
        GameVersion("26.3", 25, "aqualis-26.3", "Wilderness Bound", "Sep 15, 2026", test = true, art = VersionArt(ART + "key-art/Minecraft_WildernessBound.Net_1170x500.jpg", x = 0.49f, top = 0.19f, bottom = 0.775f)),
        GameVersion("26.4.1", 25, "aqualis-26.4.1", "Deep Freeze", "Dec 17, 2026", test = true, art = VersionArt(ART + "key-art/Minecraft_DeepFreeze_NetBlog_1170x500.jpg", x = 0.46f, top = 0.15f, bottom = 0.815f)),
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
