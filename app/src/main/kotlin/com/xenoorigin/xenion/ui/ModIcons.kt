package com.xenoorigin.xenion.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * ไอคอนม็อดจาก Modrinth และภาพของแต่ละเวอร์ชันจาก minecraft.net: โหลดจากสองที่นี้เท่านั้น ย่อให้เล็ก เก็บไว้ในหน่วยความจำ + cache/mod-icons
 * โหลดไม่ได้ (ไม่มีเน็ต, เป็น SVG ฯลฯ) = null แล้วแสดงไอคอนสำรอง
 */
object ModIcons {
    private const val HOST = "cdn.modrinth.com"
    private const val MOJANG = "https://www.minecraft.net/content/dam/"
    private const val MAX_BYTES = 1_000_000
    /** A picture of how a pack looks may be bigger than an icon. */
    private const val MAX_WIDE = 6_000_000
    private const val SIDE = 192
    private val mem = LruCache<String, Bitmap>(80)

    fun isAllowed(url: String?): Boolean {
        val u = runCatching { URL(url) }.getOrNull() ?: return false
        return u.protocol == "https" && (u.host == HOST || url!!.startsWith(MOJANG) && ".." !in url)
    }

    private fun key(url: String) = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }

    fun cached(url: String): Bitmap? = mem.get(url)

    /** The picture at [url], scaled to about [side]; only icon sizes are kept in memory. */
    fun load(url: String, cacheDir: File, side: Int = SIDE): Bitmap? {
        if (!isAllowed(url)) return null
        if (side == SIDE) mem.get(url)?.let { return it }
        val dir = File(cacheDir, "mod-icons").apply { mkdirs() }
        val f = File(dir, key(url))
        val bytes = if (f.isFile) f.readBytes() else runCatching { fetch(url, if (side == SIDE) MAX_BYTES else MAX_WIDE) }.getOrNull()?.also { b ->
            runCatching { File(dir, f.name + ".part").apply { writeBytes(b) }.renameTo(f) }
        } ?: return null
        val bmp = decode(bytes, side) ?: return null
        if (side == SIDE) mem.put(url, bmp)
        return bmp
    }

    private fun fetch(url: String, most: Int): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "FenixClient/1.0 (Android)")
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            // one picture out of a pack: the pack may be as big as it likes, only the part up to the picture is read
            url.substringAfter('#', "").takeIf { it.isNotEmpty() }?.let { name -> return c.inputStream.use { PackPicture.read(it, name, most) } ?: throw IllegalStateException("not in there") }
            if (c.contentLengthLong > most) throw IllegalStateException("too big")
            return c.inputStream.use { i ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = i.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > most) throw IllegalStateException("too big")
                }
                out.toByteArray()
            }
        } finally { c.disconnect() }
    }

    private fun decode(b: ByteArray, side: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, o)
        if (o.outWidth <= 0) return null
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= side) s *= 2
        return BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = s })
    }
}

/** ไอคอนม็อดมุมมน; ไม่มีรูป = ไอคอนจิ๊กซอว์บนพื้นฟ้าจาง */
@Composable
fun ModIcon(url: String?, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val img by produceState<ImageBitmap?>(url?.let { ModIcons.cached(it)?.asImageBitmap() }, url) {
        if (value == null && url != null) value = withContext(Dispatchers.IO) { ModIcons.load(url, ctx.cacheDir)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(size * 0.24f)
    Box(modifier.size(size).clip(shape).background(Xc.Accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
        val i = img
        if (i != null) Image(i, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else GlyphIcon(Glyph.MODS, Xc.Accent, Modifier.size(size * 0.52f))
    }
}
