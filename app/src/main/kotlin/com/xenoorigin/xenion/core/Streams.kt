package com.xenoorigin.xenion.core

import java.io.ByteArrayOutputStream
import java.io.InputStream

object Streams {
    /**
     * Reads at most [max] bytes. Use this instead of InputStream.readNBytes, which only exists from
     * Android 13; Aqualis also runs on Android 12, where readNBytes crashes the app.
     */
    fun readUpTo(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1 shl 16)
        while (out.size() < max) {
            val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
