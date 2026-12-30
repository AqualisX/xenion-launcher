package com.xenoorigin.xenion.cloud

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/** Your Fenix profile: the name friends see, your friend code, your banner, and "show what I play". */
data class MyProfile(val name: String?, val friendCode: String, val banner: String, val showActivity: Boolean)

object Profiles {
    val BANNERS = listOf("tide", "aurora", "abyss", "frost", "reef", "storm", "nebula", "midnight")
    const val CUSTOM = "custom"
    const val MAX_BYTES = 300 * 1024
    const val W = 1200
    const val H = 400
    const val AVATAR_BYTES = 128 * 1024
    const val AVATAR_SIDE = 320
    private val NAME = Regex("[A-Za-z0-9_]{3,16}")
    private val CODE = Regex("[A-HJ-NP-Z2-9]{8}")

    fun validName(name: String) = NAME.matches(name)

    /** profile_me's answer → profile; null for `null` (signed out) or anything odd. */
    fun parse(json: String): MyProfile? = runCatching {
        val o = JSONObject(json)
        val code = o.optString("friend_code").takeIf { CODE.matches(it) } ?: return null
        val name = if (o.isNull("name")) null else o.optString("name").takeIf { validName(it) }
        val banner = o.optString("banner").takeIf { it in BANNERS || it == CUSTOM } ?: "tide"
        MyProfile(name, code, banner, o.optBoolean("show_activity", true))
    }.getOrNull()

    fun me(filesDir: File): MyProfile? = Cloud.rpc(filesDir, "profile_me", "{}")?.let(::parse)

    /** "ok", "bad_name", "bad_banner", "name_taken", "slow_down", "refused" or "offline". */
    fun update(filesDir: File, name: String, banner: String, show: Boolean): String {
        if (!validName(name)) return "bad_name"
        if (banner !in BANNERS && banner != CUSTOM) return "bad_banner"
        val body = JSONObject().put("p_name", name).put("p_banner", banner).put("p_show_activity", show).toString()
        return Cloud.rpc(filesDir, "profile_update", body)?.trim()?.trim('"')?.takeIf { it.matches(Regex("[a-z_]{2,12}")) } ?: "offline"
    }

    /** What a profile_update answer means to the player; null for "ok". */
    fun message(result: String): String? = when (result) {
        "ok" -> null
        "bad_name" -> "Names are 3 to 16 letters, numbers or _."
        "name_taken" -> "That name is taken. Try another."
        "slow_down" -> "That's a lot of changes. Try again in an hour."
        "offline" -> "Couldn't reach Fenix. Check your connection."
        else -> "Couldn't save that. Try again."
    }

    /** Your own banner, ready to upload: 1200×400 from the middle, WebP, at most 300 KB (the server refuses anything bigger). */
    fun bannerBytes(bmp: Bitmap): ByteArray = webp(bmp, W, H, MAX_BYTES)
    /** Your own profile picture: a square from the middle, at most 128 KB. */
    fun avatarBytes(bmp: Bitmap): ByteArray = webp(bmp, AVATAR_SIDE, AVATAR_SIDE, AVATAR_BYTES)

    /** Cut to [w]:[h] from the middle and made that size; the quality goes down until it fits in [max] bytes. */
    private fun webp(bmp: Bitmap, w: Int, h: Int, max: Int): ByteArray {
        val want = w.toFloat() / h
        val (cw, ch) = if (bmp.width.toFloat() / bmp.height > want) (bmp.height * want).toInt() to bmp.height
            else bmp.width to (bmp.width / want).toInt()
        val crop = Bitmap.createBitmap(bmp, (bmp.width - cw) / 2, (bmp.height - ch) / 2, cw.coerceAtLeast(1), ch.coerceAtLeast(1))
        val scaled = Bitmap.createScaledBitmap(crop, w, h, true)
        var q = 85
        while (true) {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.WEBP_LOSSY, q, out)
            if (out.size() <= max || q <= 10) return out.toByteArray()
            q -= 15
        }
    }

    /** Where the two kinds of picture live: bucket/file. */
    const val BANNER = "banners/banner.webp"
    const val AVATAR = "avatars/avatar.webp"
    private fun path(place: String, userId: String) = place.substringBefore('/') + "/$userId/" + place.substringAfter('/')
    private val USER = Regex("[0-9a-fA-F-]{36}")

    /** Uploads one of your pictures (replacing the old one). */
    fun put(filesDir: File, place: String, webp: ByteArray): Boolean {
        val s = Cloud.current(filesDir) ?: return false
        val r = Cloud.callBytes(filesDir, "POST", "/storage/v1/object/${path(place, s.userId)}", webp,
            mapOf("Content-Type" to "image/webp", "x-upsert" to "true", "Cache-Control" to "max-age=60")) ?: return false
        return r.first in 200..299
    }

    /** A picture as it is on the server (yours, or a friend's: it only lets friends read it). */
    fun fetch(filesDir: File, place: String, userId: String): ByteArray? {
        if (!USER.matches(userId)) return null
        val r = Cloud.callBytes(filesDir, "GET", "/storage/v1/object/authenticated/${path(place, userId)}", null) ?: return null
        return r.second.takeIf { r.first in 200..299 && it.size <= MAX_BYTES }
    }

    /** A friend's picture, kept for 30 minutes. */
    fun friends(filesDir: File, cacheDir: File, place: String, userId: String): Bitmap? {
        if (!USER.matches(userId)) return null
        val f = File(File(cacheDir, place.substringBefore('/')).apply { mkdirs() }, "$userId.webp")
        if (!f.isFile || System.currentTimeMillis() - f.lastModified() >= 30 * 60_000L)
            fetch(filesDir, place, userId)?.let { b -> runCatching { f.writeBytes(b) } }
        return BitmapFactory.decodeFile(f.path)
    }
}
