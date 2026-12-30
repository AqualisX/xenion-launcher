package com.xenoorigin.xenion.ui.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * A skin you picked for an offline account. It stays on this phone: saved as 64 x 64 PNG under
 * skins/offline/<uuid>.png (+ <uuid>.json with the arm shape). The game shows it to you only.
 * You can use a PNG file, or fetch the skin of a Minecraft player by name from Mojang's own servers.
 */
object OfflineSkin {
    data class Saved(val bitmap: Bitmap, val slim: Boolean)

    private const val MAX_BYTES = 1_000_000
    private val NAME = Regex("[A-Za-z0-9_]{3,16}")
    private val TEXTURE = Regex("https://textures\\.minecraft\\.net/texture/[0-9a-f]{16,64}")

    // ---- pure pixel work (ARGB ints, row by row), tested without a device ----

    /** Is [p] (64 x 64) a slim (3 px arm) skin? The right arm's last column is empty in those. */
    fun isSlim(p: IntArray): Boolean {
        if (p.size != 64 * 64) return false
        for (y in 20..31) for (x in 54..55) if ((p[y * 64 + x] ushr 24) != 0) return false
        return true
    }

    /** Old 64 x 32 skins get the left arm and leg copied (mirrored) from the right ones, as the game does. */
    fun fromLegacy(p: IntArray): IntArray {
        require(p.size == 64 * 32)
        val out = IntArray(64 * 64)
        System.arraycopy(p, 0, out, 0, p.size)
        fun copy(x: Int, y: Int, xo: Int, yo: Int, w: Int, h: Int) {
            for (dy in 0 until h) for (dx in 0 until w) {
                val sx = x + dx; val sy = y + dy
                val tx = x + xo + (w - 1 - dx); val ty = y + yo + dy
                out[ty * 64 + tx] = p[sy * 64 + sx]
            }
        }
        // leg: right leg (0,16) -> left leg (16,48)
        copy(4, 16, 16, 32, 4, 4); copy(8, 16, 16, 32, 4, 4)
        copy(0, 20, 24, 32, 4, 12); copy(4, 20, 16, 32, 4, 12); copy(8, 20, 8, 32, 4, 12); copy(12, 20, 16, 32, 4, 12)
        // arm: right arm (40,16) -> left arm (32,48)
        copy(44, 16, -8, 32, 4, 4); copy(48, 16, -8, 32, 4, 4)
        copy(40, 20, 0, 32, 4, 12); copy(44, 20, -8, 32, 4, 12); copy(48, 20, -16, 32, 4, 12); copy(52, 20, -8, 32, 4, 12)
        // an old skin without see-through parts has an opaque hat box: hide it
        var clear = true
        for (y in 0 until 32) for (x in 32 until 64) if ((out[y * 64 + x] ushr 24) < 128) clear = false
        if (clear) for (y in 0 until 32) for (x in 32 until 64) out[y * 64 + x] = out[y * 64 + x] and 0x00FFFFFF
        return out
    }

    /** The body of a skin is never see-through (the game does the same). */
    fun opaqueBody(p: IntArray) {
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in y0 until y1) for (x in x0 until x1) p[y * 64 + x] = p[y * 64 + x] or (0xFF shl 24)
        }
        fill(0, 0, 32, 16); fill(0, 16, 64, 32); fill(16, 48, 48, 64)
    }

    fun validName(n: String) = NAME.matches(n)

    /** Mojang lists skins as http://textures.minecraft.net/...: use https, and only for that host. */
    fun textureUrl(url: String): String? = url.replaceFirst("http://", "https://").takeIf { TEXTURE.matches(it) }

    // ---- files ----

    private fun dir(context: Context) = File(context.filesDir, "skins/offline")
    private fun png(context: Context, uuid: String) = File(dir(context), safe(uuid) + ".png")
    private fun meta(context: Context, uuid: String) = File(dir(context), safe(uuid) + ".json")
    private fun safe(uuid: String) = uuid.filter { it.isLetterOrDigit() || it == '-' }.take(40)

    fun has(context: Context, uuid: String?): Boolean = uuid != null && png(context, uuid).isFile

    fun file(context: Context, uuid: String): File? = png(context, uuid).takeIf { it.isFile }

    fun slim(context: Context, uuid: String): Boolean =
        runCatching { JSONObject(meta(context, uuid).readText()).optBoolean("slim", false) }.getOrDefault(false)

    fun load(context: Context, uuid: String?): Saved? {
        if (uuid == null) return null
        val f = png(context, uuid).takeIf { it.isFile } ?: return null
        val opts = BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }
        val b = BitmapFactory.decodeFile(f.path, opts) ?: return null
        return if (b.width == 64 && b.height == 64) Saved(b, slim(context, uuid)) else null
    }

    fun setSlim(context: Context, uuid: String, slim: Boolean) {
        if (!has(context, uuid)) return
        meta(context, uuid).writeText(JSONObject().put("slim", slim).toString())
    }

    fun remove(context: Context, uuid: String) {
        png(context, uuid).delete(); meta(context, uuid).delete()
    }

    /**
     * Saves [bytes] (a PNG, 64 x 64 or the old 64 x 32) as the skin of [uuid].
     * [slim] null = work it out from the picture. Returns null when saved, else a short reason.
     */
    fun save(context: Context, uuid: String, bytes: ByteArray, slim: Boolean? = null): String? {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return "That file is too big for a skin."
        val opts = BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return "That isn't a PNG picture."
        val w = src.width; val h = src.height
        if (w != 64 || (h != 64 && h != 32)) return "A skin must be 64×64 (or the old 64×32). This one is ${w}×$h."
        val raw = IntArray(w * h).also { src.getPixels(it, 0, w, 0, 0, w, h) }
        val arms = slim ?: (h == 64 && isSlim(raw))
        val px = if (h == 32) fromLegacy(raw) else raw
        opaqueBody(px)
        val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { isPremultiplied = false; setPixels(px, 0, 64, 0, 0, 64, 64) }
        val data = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        dir(context).mkdirs()
        val tmp = File(png(context, uuid).path + ".part")
        tmp.writeBytes(data)
        if (!tmp.renameTo(png(context, uuid))) { tmp.delete(); return "Couldn't save the skin." }
        setSlim(context, uuid, arms)
        return null
    }

    /** Puts on the skin that comes with Fenix. Returns null when saved, else a short reason. */
    fun saveFenix(context: Context, uuid: String): String? =
        save(context, uuid, context.resources.openRawResource(com.xenoorigin.xenion.R.drawable.skin_fenix).use { it.readBytes() })

    // ---- fetching a player's skin by name from Mojang ----

    class Fetched(val bytes: ByteArray, val slim: Boolean)

    /** (skin png, slim) of the Minecraft player [name], or a reason it failed. Needs the internet. */
    fun fetch(name: String): Pair<Fetched?, String?> {
        if (!validName(name)) return null to "Use 3–16 letters, numbers or _"
        return try {
            val id = JSONObject(get("https://api.mojang.com/users/profiles/minecraft/$name") ?: return null to "No Minecraft player is called $name.")
                .getString("id")
            if (!Regex("[0-9a-f]{32}").matches(id)) return null to "Mojang sent something unexpected."
            val profile = JSONObject(get("https://sessionserver.mojang.com/session/minecraft/profile/$id") ?: return null to "Couldn't reach Mojang. Try again in a minute.")
            val props = profile.getJSONArray("properties")
            var value: String? = null
            for (i in 0 until props.length()) if (props.getJSONObject(i).optString("name") == "textures") value = props.getJSONObject(i).optString("value")
            val skin = JSONObject(String(Base64.getDecoder().decode(value ?: return null to "That player has no skin.")))
                .getJSONObject("textures").optJSONObject("SKIN") ?: return null to "That player has no skin."
            val url = textureUrl(skin.getString("url")) ?: return null to "Mojang sent something unexpected."
            val slim = skin.optJSONObject("metadata")?.optString("model") == "slim"
            val png = getBytes(url) ?: return null to "Couldn't download the skin."
            Fetched(png, slim) to null
        } catch (e: Exception) {
            null to "Couldn't reach Mojang. Check the internet and try again."
        }
    }

    private fun get(url: String): String? = getBytes(url)?.let { String(it) }

    private fun getBytes(url: String): ByteArray? {
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 15_000; conn.readTimeout = 15_000
            if (conn.responseCode != 200) return null
            conn.inputStream.use { com.xenoorigin.xenion.core.Streams.readUpTo(it, MAX_BYTES + 1) }.takeIf { it.size <= MAX_BYTES }
        } finally {
            conn.disconnect()
        }
    }

    // ---- the game ----

    /**
     * Before the game starts: an offline account with its own skin hands it to the mod
     * (config/aqualis-skin.png + the arm shape). Anything else removes it, so a Microsoft account never wears it.
     */
    fun prepareGame(context: Context, gameDir: File, uuid: String, offline: Boolean) {
        val target = File(gameDir, "config/aqualis-skin.png")
        val src = if (offline) file(context, uuid) else null
        if (src == null) { target.delete(); return }
        target.parentFile?.mkdirs()
        src.copyTo(target, overwrite = true)
        com.xenoorigin.xenion.engine.ClientTools.save(gameDir, "own_skin_slim", if (slim(context, uuid)) "1" else "0")
    }
}
