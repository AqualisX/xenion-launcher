package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Test

class SkinFaceTest {
    private fun skin(face: Int, hat: Int) = IntArray(64 * 64).also { px ->
        for (y in 8 until 16) for (x in 8 until 16) px[y * 64 + x] = face
        for (y in 8 until 16) for (x in 40 until 48) px[y * 64 + x] = hat
    }

    @Test fun clearHatShowsTheFace() {
        val f = SkinFace.face(skin(0xFF112233.toInt(), 0x00FFFFFF))
        assertEquals(64, f.size)
        assertEquals(0xFF112233.toInt(), f[0])
    }

    @Test fun solidHatCoversTheFace() {
        assertEquals(0xFFAA0000.toInt(), SkinFace.face(skin(0xFF112233.toInt(), 0xFFAA0000.toInt()))[63])
    }

    @Test fun halfHatBlends() {
        val c = SkinFace.over(0x80FFFFFF.toInt(), 0xFF000000.toInt())
        assertEquals(0xFF, c ushr 24)
        assertEquals(128, (c shr 16) and 0xFF)
    }

    @Test fun seeThroughFaceBecomesSolid() {
        assertEquals(0xFF, SkinFace.face(skin(0x00123456, 0))[5] ushr 24)
    }
}
