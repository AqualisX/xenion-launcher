package com.xenoorigin.xenion.ui

import java.io.File

/**
 * The picture Mojang made for an update, on minecraft.net: [url] is a picture, or a wallpaper pack and the picture to take out
 * of it ("…/pack.zip#picture.png"). [x] is what to keep in view where the whole width doesn't fit ([y] where the height doesn't),
 * and only what lies between [top] and [bottom] is shown.
 */
class VersionArt(val url: String, val x: Float = 0.5f, val y: Float = 0.5f, val top: Float = 0f, val bottom: Float = 1f)

/**
 * A Minecraft version Fenix can install and play. Each has its own game folder (worlds, options, mods),
 * because Minecraft upgrades a world when a newer version opens it and the older one can't open it again.
 * [test] versions are still being tested: they are listed with a "Testing" badge. [vulkan] ones can draw with Vulkan by themselves (see [VulkanTrial]);
 * 26.2 could too, but makes its window in an older way our engine was never tried with, so it stays on OpenGL, its own default.
 * [art] is the picture Mojang made for the update, on minecraft.net. It is shown from there and never shipped with Fenix.
 */
data class GameVersion(val id: String, val java: Int, val folder: String, val name: String, val released: String, val test: Boolean, val vulkan: Boolean, val art: VersionArt? = null)

object GameVersions {
    /** The update's wallpaper pack: the same picture as its page, big and with no writing on it. */
    private fun art(pack: String, picture: String, x: Float, y: Float) =
        VersionArt("https://www.minecraft.net/content/dam/minecraftnet/games/minecraft/software/wallpapers_${pack}_drop.zip#$picture", x, y)

    /** One for each of the last five updates, oldest first. */
    val ALL = listOf(
        GameVersion("1.21.11", 21, ".minecraft", "Mounts of Mayhem", "Dec 9, 2025", test = false, vulkan = false, art = art("mounts_of_mayhem", "MCV_HOL25Drop_MoM_DotNet_Wallpaper_1920x1080.png", 0.56f, 0.45f)),
        GameVersion("26.1.2", 25, "aqualis-26.1.2", "Tiny Takeover", "Apr 9, 2026", test = true, vulkan = false, art = art("tiny_takeover", "MCV_SPR26Drop_TT_DotNet_Wallpaper_1920x1080.png", 0.48f, 0.45f)),
        GameVersion("26.2", 25, "aqualis-26.2", "Chaos Cubed", "Jun 16, 2026", test = true, vulkan = false, art = art("chaos_cubed", "MCV_SummerDropKeyArt_NetDownloadableWallpaper_1920x1080.png", 0.56f, 0.45f)),
        GameVersion("26.3", 25, "aqualis-26.3", "Wilderness Bound", "Sep 15, 2026", test = false, vulkan = true, art = art("wilderness_bound", "Minecraft_WildernessBound_.Net_1920x1080.png", 0.49f, 0.5f)),
        GameVersion("26.4.1", 25, "aqualis-26.4.1", "Deep Freeze", "Dec 17, 2026", test = true, vulkan = true, art = art("deep_freeze", "Minecraft_DeepFreeze_NetWallpaper_1920x1080.png", 0.46f, 0.45f)),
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
