package com.xenoorigin.xenion.quick

import android.graphics.Bitmap
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PicturesTest {
    private fun png(w: Int, h: Int): ByteArray {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    @Test fun sample_size_keeps_the_longest_side_small() {
        assertEquals(1, Pictures.sampleSize(64, 64))
        assertEquals(2, Pictures.sampleSize(256, 256))
        assertEquals(8, Pictures.sampleSize(1024, 512))
        assertEquals(1, Pictures.sampleSize(0, 0))
    }

    @Test fun base64_with_or_without_the_data_prefix() {
        val bytes = png(4, 4)
        val b64 = Base64.getEncoder().encodeToString(bytes)
        assertArrayEquals(bytes, Pictures.base64Png("data:image/png;base64,$b64"))
        assertArrayEquals(bytes, Pictures.base64Png(b64))
        assertArrayEquals(bytes, Pictures.base64Png(b64.chunked(60).joinToString("\n")))
        assertNull(Pictures.base64Png("not base64 !!!"))
        assertNull(Pictures.base64Png(null))
        assertNull(Pictures.base64Png("A".repeat(2 * Pictures.MAX_BYTES)))
    }

    @Test fun decodes_small_and_downsamples_big() {
        val small = Pictures.decode(png(4, 4))
        assertNotNull(small); assertEquals(4, small!!.width)
        val big = Pictures.decode(png(512, 512))!!
        assertEquals(128, big.width)
        assertNull(Pictures.decode(byteArrayOf(1, 2, 3)))
        assertNull(Pictures.decode(null))
    }

    @Test fun files_too_big_or_missing_give_nothing() {
        val dir = Files.createTempDirectory("pics").toFile()
        assertNull(Pictures.file(File(dir, "missing.png")))
        assertNull(Pictures.file(null))
        val big = File(dir, "big.png").also { it.writeBytes(ByteArray(Pictures.MAX_BYTES + 1)) }
        assertNull(Pictures.file(big))
        val ok = File(dir, "ok.png").also { it.writeBytes(png(64, 64)) }
        assertEquals(64, Pictures.file(ok)!!.width)
    }
    /** A server's live icon first; if it is broken, the icon the game saved; else nothing. */
    @Test fun the_first_picture_that_decodes_wins() {
        val good = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(png(8, 8))
        assertNotNull(Pictures.firstOf(listOf("data:image/png;base64,AAAA", good)))
        assertNotNull(Pictures.firstOf(listOf(null, good)))
        assertNull(Pictures.firstOf(listOf("data:image/png;base64,AAAA", null)))
    }
}
