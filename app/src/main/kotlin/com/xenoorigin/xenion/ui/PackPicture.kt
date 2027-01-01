package com.xenoorigin.xenion.ui

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

/**
 * One PNG out of a .zip that is still coming in, so the rest of the pack is never downloaded. (Java's own ZipInputStream can't
 * read Mojang's packs: some of their pictures are stored without saying how long they are.)
 */
internal object PackPicture {
    /** The first file called [name], in whatever folder; null when it isn't within the first [most] bytes or isn't a PNG. */
    fun read(input: InputStream, name: String, most: Int): ByteArray? {
        val raw = BufferedInputStream(AtMost(input, most), 1 shl 16); val d = DataInputStream(raw)
        var last = 0
        return runCatching {
            while (true) {
                last = (last shl 8) or d.readUnsignedByte()
                if (last != 0x504B0304) continue // the start of a file in the pack
                raw.mark(1024)
                val head = ByteArray(26).also { d.readFully(it) }
                fun u16(at: Int) = (head[at].toInt() and 255) or ((head[at + 1].toInt() and 255) shl 8)
                val long = u16(22)
                if (long in 1..512 && String(ByteArray(long).also { d.readFully(it) }).substringAfterLast('/') == name) {
                    d.readFully(ByteArray(u16(24)))
                    return@runCatching if (u16(4) == 8) png(DataInputStream(BufferedInputStream(InflaterInputStream(raw, Inflater(true)))), most) else png(d, most)
                }
                raw.reset(); last = 0
            }
            @Suppress("UNREACHABLE_CODE") null
        }.getOrNull()
    }

    /** A PNG says itself where it ends. */
    private fun png(d: DataInputStream, most: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream(1 shl 20); val o = java.io.DataOutputStream(out)
        val start = d.readLong(); if (start != -0x76afb1b8f2f5e5f6L) return null
        o.writeLong(start)
        while (true) {
            val long = d.readInt(); val kind = d.readInt()
            if (long < 0 || out.size() + long > most) return null
            o.writeInt(long); o.writeInt(kind); o.write(ByteArray(long + 4).also { d.readFully(it) })
            if (kind == 0x49454E44) return out.toByteArray() // IEND
        }
    }

    private class AtMost(val i: InputStream, var left: Int) : InputStream() {
        override fun read(): Int = if (left <= 0) -1 else i.read().also { if (it >= 0) left-- }
        override fun read(b: ByteArray, off: Int, len: Int): Int = if (left <= 0) -1 else i.read(b, off, minOf(len, left)).also { if (it > 0) left -= it }
    }
}
