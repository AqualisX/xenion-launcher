package com.xenoorigin.xenion.ui.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile

/**
 * The skin your player actually wears in the game.
 * A Microsoft account has its own skin (from Mojang's skin server). An offline account has none, so
 * the game gives it one of its nine default skins, picked from the player's UUID; we pick the same one
 * the same way and read it from the game files already on this phone (nothing is bundled or sent).
 */
object PlayerSkin {
    data class Skin(val bitmap: Bitmap, val slim: Boolean)

    /** The game's default skins in its own order: slim first, then wide (DefaultPlayerSkin, 1.21.x). */
    val NAMES = listOf("alex", "ari", "efe", "kai", "makena", "noor", "steve", "sunny", "zuri")

    /** Which default skin the game gives [uuid]: (model folder, name). */
    fun defaultFor(uuid: UUID): Pair<String, String> {
        val i = Math.floorMod(uuid.hashCode(), NAMES.size * 2)
        return (if (i < NAMES.size) "slim" else "wide") to NAMES[i % NAMES.size]
    }

    /** "a1b2…" (32 hex, as accounts store it) or the dashed form. */
    fun parseUuid(s: String): UUID? = runCatching {
        val h = s.replace("-", "")
        require(h.length == 32)
        UUID(java.lang.Long.parseUnsignedLong(h.substring(0, 16), 16), java.lang.Long.parseUnsignedLong(h.substring(16), 16))
    }.getOrNull()

    fun entry(model: String, name: String) = "assets/minecraft/textures/entity/player/$model/$name.png"

    /**
     * [skinHash] for a Microsoft account, else [uuid] for an offline one. Falls back to Steve from the
     * skin server when the game isn't installed yet.
     */
    fun load(context: Context, gameDir: File, skinHash: String?, uuid: String?): Skin? {
        if (skinHash != null) SkinRepository.load(context, skinHash)?.let { return Skin(it, false) }
        if (skinHash == null) OfflineSkin.load(context, uuid)?.let { return Skin(it.bitmap, it.slim) }
        uuid?.let(::parseUuid)?.let { id ->
            val (model, name) = defaultFor(id)
            fromGame(gameDir, entry(model, name))?.let { return Skin(it, model == "slim") }
        }
        return SkinRepository.steve(context)?.let { Skin(it, false) }
    }

    /** Reads a texture out of any installed game jar (versions/<id>/<id>.jar). */
    private fun fromGame(gameDir: File, path: String): Bitmap? {
        val jars = File(gameDir, "versions").listFiles()?.mapNotNull { d -> File(d, d.name + ".jar").takeIf { it.isFile } }
            ?.sortedByDescending { it.lastModified() } ?: return null
        for (jar in jars) {
            val bmp = runCatching {
                ZipFile(jar).use { z ->
                    val e = z.getEntry(path) ?: return@use null
                    val opts = BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }
                    z.getInputStream(e).use { BitmapFactory.decodeStream(it, null, opts) }
                }
            }.getOrNull()
            if (bmp != null && bmp.width == 64 && bmp.height == 64) return bmp
        }
        return null
    }
}
