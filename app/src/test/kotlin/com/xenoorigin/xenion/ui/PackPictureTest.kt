package com.xenoorigin.xenion.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater

class PackPictureTest {
    private fun png(fill: Int, long: Int) = ByteArrayOutputStream().also { o ->
        DataOutputStream(o).apply {
            writeLong(-0x76afb1b8f2f5e5f6L)
            for ((kind, body) in listOf("IHDR" to ByteArray(13) { 1 }, "IDAT" to ByteArray(long) { (fill + it).toByte() }, "IEND" to ByteArray(0))) { writeInt(body.size); writeBytes(kind); write(body); writeInt(7) }
        }
    }.toByteArray()

    /** A pack as Mojang makes them: no lengths in front of the files, packed or not. */
    private fun pack(vararg files: Triple<String, ByteArray, Boolean>) = ByteArrayOutputStream().also { o ->
        fun le(v: Long, n: Int) { for (i in 0 until n) o.write((v shr (8 * i)).toInt() and 255) }
        for ((name, bytes, squeezed) in files) {
            le(0x04034b50, 4); le(20, 2); le(8, 2); le(if (squeezed) 8 else 0, 2); le(0, 4); le(0, 4); le(0, 4); le(0, 4); le(name.length.toLong(), 2); le(5, 2)
            o.write(name.toByteArray()); o.write(ByteArray(5))
            if (squeezed) { val d = Deflater(9, true); d.setInput(bytes); d.finish(); val b = ByteArray(bytes.size + 99); o.write(b, 0, d.deflate(b)) } else o.write(bytes)
            le(0x08074b50, 4); le(CRC32().apply { update(bytes) }.value, 4); le(0, 4); le(bytes.size.toLong(), 4)
        }
    }.toByteArray()

    private val a = png(1, 9000); private val b = png(60, 5000); private val c = png(99, 300)
    private val zip = pack(Triple("w/phone.png", a, false), Triple("__MACOSX/w/._desk.png", c, true), Triple("w/w/desk.png", b, true), Triple("w/last.png", c, false))

    @Test fun takesOnePictureOutPackedOrNot() {
        assertArrayEquals(a, PackPicture.read(zip.inputStream(), "phone.png", 1 shl 20))
        assertArrayEquals(b, PackPicture.read(zip.inputStream(), "desk.png", 1 shl 20))
        assertArrayEquals(c, PackPicture.read(zip.inputStream(), "last.png", 1 shl 20))
    }

    @Test fun nothingWhenItIsNotThereTooFarInOrCutShort() {
        assertNull(PackPicture.read(zip.inputStream(), "other.png", 1 shl 20))
        assertNull(PackPicture.read(zip.inputStream(), "last.png", 8000))
        assertNull(PackPicture.read(zip.copyOf(5000).inputStream(), "phone.png", 1 shl 20))
        assertNull(PackPicture.read(pack(Triple("x.png", ByteArray(50), false)).inputStream(), "x.png", 1 shl 20))
        assertNull(PackPicture.read(ByteArray(0).inputStream(), "x.png", 1 shl 20))
    }

    @Test fun onlyReadsAsFarAsThePicture() {
        var read = 0
        val counted = object : java.io.InputStream() {
            val i = (zip + ByteArray(1_000_000)).inputStream()
            override fun read() = i.read().also { if (it >= 0) read++ }
            override fun read(b: ByteArray, off: Int, len: Int) = i.read(b, off, len).also { if (it > 0) read += it }
        }
        PackPicture.read(counted, "phone.png", 1 shl 21)
        assert(read <= 200_000) { "read $read bytes" }
    }
}
