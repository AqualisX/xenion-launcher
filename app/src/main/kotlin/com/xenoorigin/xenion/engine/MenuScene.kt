package com.xenoorigin.xenion.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.Islands
import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.Sky
import java.io.File
import java.util.Locale

/**
 * What stands behind the game's own main menu: your island at the time of day you picked, the same as in
 * the app. The pictures come with the app (assets/menu, drawn by WorldShots "menu:…"); before the game
 * starts, yours goes into config/aqualis as menu.png, with menu.txt saying where you stand in it and what
 * drifts through the air. The Fenix Client mod draws the rest.
 */
object MenuScene {
    /** The world picked in Appearance. */
    class Look(val island: Island, val sky: Sky, val dark: Boolean, val still: Boolean)

    /** How wide the pictures are for their height. */
    private const val ASPECT = 1600f / 760f
    /** From the feet to the top of the head, in the world's units. */
    private const val TALL = 32f

    fun key(island: Island, sky: Sky, dark: Boolean): String = "${island.name.lowercase(Locale.ROOT)}_${sky.resolve(dark).name.lowercase(Locale.ROOT)}"

    fun asset(key: String) = "menu/$key.webp"

    private fun words(key: String, island: Island, still: Boolean): String {
        val shot = LobbyCamera.menu(island)
        fun at(up: Float) = LobbyCamera.onScreen(shot, ASPECT, Islands.FEET[0], Islands.FEET_Y + up, Islands.FEET[2])!!
        val (x, feet) = at(0f); val (_, head) = at(TALL)
        return String.format(Locale.ROOT, "key=%s\nfeet=%.4f,%.4f\nhead=%.4f\ndrift=%s\nstill=%d\n", key, x, feet, head, island.drift.name.lowercase(Locale.ROOT), if (still) 1 else 0)
    }

    /**
     * Puts the picture of [island] in place if it isn't there yet. [picture] writes one (by its key) as a PNG and says
     * whether it could. False: the game shows its own menu background.
     */
    fun prepare(gameDir: File, island: Island, sky: Sky, dark: Boolean, still: Boolean, picture: (String, File) -> Boolean): Boolean {
        val dir = File(gameDir, "config/aqualis").apply { mkdirs() }
        // the beach that was downloaded for the menu before this
        File(dir, "menu-pack").deleteRecursively(); File(dir, "menu-pack.part").deleteRecursively(); File(dir, "menu-pack.failed").delete()
        val png = File(dir, "menu.png"); val txt = File(dir, "menu.txt")
        val key = key(island, sky, dark); val words = words(key, island, still)
        val there = png.isFile && runCatching { txt.readLines().firstOrNull() == "key=$key" }.getOrDefault(false)
        if (!there) {
            txt.delete()
            val part = File(dir, "menu.png.part")
            val ok = runCatching { picture(key, part) }.getOrDefault(false) && part.isFile
            png.delete()
            if (!ok || !part.renameTo(png)) { part.delete(); return false }
        }
        txt.writeText(words)
        return true
    }

    /** Unpacks a picture that comes with the app and saves it as a PNG, the only kind the game reads. */
    fun unpack(c: Context, key: String, to: File): Boolean {
        val b = c.assets.open(asset(key)).use { BitmapFactory.decodeStream(it) } ?: return false
        return try { to.outputStream().buffered().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } finally { b.recycle() }
    }
}
