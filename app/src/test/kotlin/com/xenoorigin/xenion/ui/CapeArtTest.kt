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

    @Test fun oneAqualisCapeAndOldDesignsBecomeIt() {
        assertEquals(listOf("mark"), CapeArt.PRESETS.map { it.id })
        assertEquals("mark", CapeArt.style("tide"))
        assertEquals("mark", CapeArt.style(null))
        assertEquals("custom", CapeArt.style("custom"))
        assertEquals("mark", CapeArt.chosen(mapOf("cape" to "1", "cape_style" to "aurora")))
        assertEquals("custom", CapeArt.chosen(mapOf("cape" to "1", "cape_style" to "custom")))
        assertEquals(null, CapeArt.chosen(mapOf("cape" to "0", "cape_style" to "mark")))
        assertEquals(null, CapeArt.chosen(mapOf("cape" to "1", "cape_style" to "evil")))
        assertEquals(CapeArt.Kind.FULL, CapeArt.kind(2048, 1024))
    }

    @Test fun aCapeFromTheShopGoesOverTheFreeOne() {
        assertEquals("cape_night", CapeArt.chosen(mapOf("cape" to "1", "cape_style" to "mark", "shop_cape" to "night")))
        assertEquals("mark", CapeArt.chosen(mapOf("cape" to "1", "cape_style" to "mark", "shop_cape" to "none")))
        assertEquals(null, CapeArt.chosen(mapOf("cape" to "0", "shop_cape" to "night")))
        assertEquals(com.xenoorigin.xenion.engine.Wear.CAPE.items, CapeArt.SHOP.map { it.id })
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
