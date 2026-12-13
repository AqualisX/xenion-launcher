package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineSkinTest {
    private val solid = 0xFF336699.toInt()

    @Test fun nameRules() {
        assertTrue(OfflineSkin.validName("Steve_01"))
        assertFalse(OfflineSkin.validName("ab"))
        assertFalse(OfflineSkin.validName("a".repeat(17)))
        assertFalse(OfflineSkin.validName("bad name"))
        assertFalse(OfflineSkin.validName("../x"))
    }

    @Test fun mojangTextureLinks() {
        val h = "a".repeat(64)
        assertEquals("https://textures.minecraft.net/texture/$h", OfflineSkin.textureUrl("http://textures.minecraft.net/texture/$h"))
        assertEquals("https://textures.minecraft.net/texture/$h", OfflineSkin.textureUrl("https://textures.minecraft.net/texture/$h"))
        assertEquals(null, OfflineSkin.textureUrl("http://evil.example/texture/$h"))
        assertEquals(null, OfflineSkin.textureUrl("https://textures.minecraft.net.evil.example/texture/$h"))
    }

    @Test fun slimIsSeenFromTheRightArmColumn() {
        val classic = IntArray(64 * 64) { solid }
        assertFalse(OfflineSkin.isSlim(classic))
        val slim = classic.copyOf()
        for (y in 20..31) for (x in 54..55) slim[y * 64 + x] = 0
        assertTrue(OfflineSkin.isSlim(slim))
    }

    @Test fun oldSkinGetsMirroredLeftLimbs() {
        val old = IntArray(64 * 32)
        // right leg front (4,20) 4x12: give every column its own colour
        for (y in 20 until 32) for (x in 4 until 8) old[y * 64 + x] = 0xFF000000.toInt() or (x * 10)
        // right arm front (44,20)
        for (y in 20 until 32) for (x in 44 until 48) old[y * 64 + x] = 0xFF000000.toInt() or (x * 7)
        val p = OfflineSkin.fromLegacy(old)
        assertEquals(64 * 64, p.size)
        // left leg front sits at (20,52), mirrored left-to-right
        assertEquals(old[20 * 64 + 4], p[52 * 64 + 23])
        assertEquals(old[20 * 64 + 7], p[52 * 64 + 20])
        // left arm front sits at (36,52), mirrored
        assertEquals(old[20 * 64 + 44], p[52 * 64 + 39])
        assertEquals(old[20 * 64 + 47], p[52 * 64 + 36])
        // the top half is kept
        assertEquals(old[20 * 64 + 5], p[20 * 64 + 5])
    }

    @Test fun solidOldSkinHidesTheHatBox() {
        val old = IntArray(64 * 32) { solid }
        val p = OfflineSkin.fromLegacy(old)
        assertEquals(0, p[5 * 64 + 40] ushr 24)
        assertEquals(0xFF, p[5 * 64 + 10] ushr 24)
    }

    @Test fun bodyBecomesOpaque() {
        val p = IntArray(64 * 64)
        OfflineSkin.opaqueBody(p)
        assertEquals(0xFF, p[5 * 64 + 5] ushr 24)      // head
        assertEquals(0xFF, p[52 * 64 + 20] ushr 24)    // left leg
        assertEquals(0, p[5 * 64 + 40] ushr 24)        // hat layer stays see-through
    }
}
