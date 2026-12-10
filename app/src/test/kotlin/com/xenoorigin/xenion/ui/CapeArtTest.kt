package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CapeArtTest {
    @Test fun recognisesCapeTexturesOldCapesAndPictures() {
        assertEquals(CapeArt.Kind.FULL, CapeArt.kind(64, 32))
        assertEquals(CapeArt.Kind.FULL, CapeArt.kind(512, 256))
        assertEquals(CapeArt.Kind.LEGACY, CapeArt.kind(22, 17))
        assertEquals(CapeArt.Kind.LEGACY, CapeArt.kind(88, 68))
        assertEquals(CapeArt.Kind.PICTURE, CapeArt.kind(1080, 1920))
        assertEquals(CapeArt.Kind.PICTURE, CapeArt.kind(96, 48)) // 2:1 but not a power of two
        assertEquals(CapeArt.Kind.TOO_SMALL, CapeArt.kind(8, 8))
    }

    @Test fun cropsTheMiddleInTheCapeShape() {
        assertEquals(CapeArt.Box(202, 0, 877, 1080), CapeArt.crop(1080, 1080))
        val tall = CapeArt.crop(100, 400)
        assertEquals(160, tall.bottom - tall.top)
        assertEquals(120, tall.top)
        assertEquals(4, CapeArt.floorPow2(7))
        assertEquals(1, CapeArt.floorPow2(0))
    }
}
