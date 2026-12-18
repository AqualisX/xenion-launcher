package com.xenoorigin.xenion.cloud

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

/** Your Aqualis profile: the name friends see, your friend code, your banner, and "show what I play". */
data class MyProfile(val name: String?, val friendCode: String, val banner: String, val showActivity: Boolean)

object Profiles {
    val BANNERS = listOf("tide", "aurora", "abyss", "frost", "reef", "storm", "nebula", "midnight")
    const val CUSTOM = "custom"
    const val MAX_BYTES = 300 * 1024
    const val W = 1200
    const val H = 400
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
        "offline" -> "Couldn't reach Aqualis. Check your connection."
        else -> "Couldn't save that. Try again."
    }

    /**
     * Your own banner picture, ready to upload: cut to 3:1 from the middle, 1200×400, WebP, and made
     * smaller step by step until it is at most 300 KB (the server refuses anything bigger).
     */
    fun bannerBytes(bmp: Bitmap): ByteArray {
        val want = W.toFloat() / H
        val (cw, ch) = if (bmp.width.toFloat() / bmp.height > want) (bmp.height * want).toInt() to bmp.height
            else bmp.width to (bmp.width / want).toInt()
        val crop = Bitmap.createBitmap(bmp, (bmp.width - cw) / 2, (bmp.height - ch) / 2, cw.coerceAtLeast(1), ch.coerceAtLeast(1))
        val scaled = Bitmap.createScaledBitmap(crop, W, H, true)
        var q = 85
        while (true) {
            val out = ByteArrayOutputStream()
            @Suppress("DEPRECATION")
            val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
            scaled.compress(fmt, q, out)
            if (out.size() <= MAX_BYTES || q <= 10) return out.toByteArray()
            q -= 15
        }
    }

    private fun path(userId: String) = "banners/$userId/banner.webp"

    /** Uploads your banner picture (replacing the old one). */
    fun uploadBanner(filesDir: File, bmp: Bitmap): Boolean {
        val s = Cloud.current(filesDir) ?: return false
        val bytes = bannerBytes(bmp)
        val r = Cloud.callBytes(filesDir, "POST", "/storage/v1/object/${path(s.userId)}", bytes,
            mapOf("Content-Type" to "image/webp", "x-upsert" to "true", "Cache-Control" to "max-age=60")) ?: return false
        return r.first in 200..299
    }

    /** A banner picture (yours, or a friend's: the server only lets friends read it); kept for 30 minutes. */
    fun downloadBanner(filesDir: File, cacheDir: File, userId: String, fresh: Boolean = false): Bitmap? {
        if (!Regex("[0-9a-fA-F-]{36}").matches(userId)) return null
        val f = File(File(cacheDir, "banners").apply { mkdirs() }, "$userId.webp")
        if (!fresh && f.isFile && System.currentTimeMillis() - f.lastModified() < 30 * 60_000L)
            BitmapFactory.decodeFile(f.path)?.let { return it }
        val r = Cloud.callBytes(filesDir, "GET", "/storage/v1/object/authenticated/${path(userId)}", null)
        if (r == null || r.first !in 200..299) return BitmapFactory.decodeFile(f.path) // offline: the last one we had
        runCatching { f.writeBytes(r.second) }
        return BitmapFactory.decodeByteArray(r.second, 0, r.second.size)
    }

    fun forgetCachedBanner(cacheDir: File, userId: String) { File(File(cacheDir, "banners"), "$userId.webp").delete() }
}
