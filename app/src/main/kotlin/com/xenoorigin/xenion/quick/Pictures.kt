package com.xenoorigin.xenion.quick

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.util.Base64

/**
 * Small pictures for the Quick join sheet: a world's `icon.png`, a server's icon (Base64 PNG from
 * `servers.dat` or a ping's `data:image/png;base64,` favicon). Big or broken data gives null, never a crash,
 * and pictures are shrunk while decoding so a huge file can't fill memory.
 */
object Pictures {
    const val MAX_BYTES = 1 shl 20
    const val MAX_SIDE = 128
    private const val PREFIX = "data:image/png;base64,"

    /** The power of two to shrink by so the longer side is at most [max]. */
    fun sampleSize(w: Int, h: Int, max: Int = MAX_SIDE): Int {
        var s = 1
        while (maxOf(w, h) / s > max) s *= 2
        return s
    }

    fun base64Png(s: String?): ByteArray? {
        if (s == null) return null
        val body = s.removePrefix(PREFIX).filterNot { it.isWhitespace() }
        if (body.isEmpty() || body.length.toLong() * 3 / 4 > MAX_BYTES) return null
        return try { Base64.getDecoder().decode(body) } catch (_: IllegalArgumentException) { null }
    }

    fun decode(bytes: ByteArray?): Bitmap? {
        if (bytes == null || bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: RuntimeException) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    fun file(f: File?): Bitmap? {
        if (f == null || !f.isFile || f.length() > MAX_BYTES) return null
        return try { decode(f.readBytes()) } catch (_: java.io.IOException) { null }
    }

    /** The first of [candidates] (Base64 PNGs, best first) that decodes, or null. */
    fun firstOf(candidates: List<String?>): Bitmap? = candidates.firstNotNullOfOrNull { decode(base64Png(it)) }
}
