package com.xenoorigin.xenion.ui.world

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroveTest {
    @Test fun theWorldIsTheSameEveryTime() {
        val a = Grove.meshes(); val b = Grove.meshes()
        assertEquals(a.solid.count, b.solid.count)
        assertArrayEquals(a.solid.data, b.solid.data, 0f)
        assertTrue("a real island", a.solid.count > 3000)
        assertTrue(a.water.count > 0)
    }

    @Test fun youStandOnFlatGrassInTheMiddle() {
        val w = Grove.build()
        for (x in -2..2) for (z in -2..2) assertEquals(0, Grove.height(x, z))
        assertEquals(Grove.Block.GRASS, w.blocks[Grove.key(0, 0, 0)])
        assertNull("nothing where you stand", w.blocks[Grove.key(0, 1, 0)])
        assertNull("nothing at head height", w.blocks[Grove.key(0, 2, 0)])
    }

    @Test fun theIslandEndsAtItsEdge() {
        assertNull(Grove.height(Grove.RADIUS + 3, 0))
        assertNotNull(Grove.height(Grove.RADIUS - 4, 0))
    }

    @Test fun treesStandOnTheIslandAndNotInThePond() {
        for (t in Grove.TREES) { assertNotNull(Grove.height(t.x, t.z)); assertFalse(Grove.inPond(t.x, t.z)) }
        assertTrue(Grove.build().canopy.isNotEmpty())
    }

    @Test fun hiddenFacesAreLeftOut() {
        assertFalse(Grove.visible(Grove.Block.DIRT, Grove.Block.STONE))
        assertTrue(Grove.visible(Grove.Block.DIRT, null))
        assertTrue("you see dirt through leaves", Grove.visible(Grove.Block.DIRT, Grove.Block.LEAVES))
        assertFalse(Grove.visible(Grove.Block.LEAVES, Grove.Block.LEAVES))
    }

    @Test fun tilesSitInsideTheirOwnPlaceInTheAtlas() {
        val seen = HashSet<Pair<Int, Int>>()
        for (t in Tile.entries) {
            val uv = Atlas.uv(t)
            assertTrue(seen.add(t.col to t.row))
            assertTrue(uv[0] > t.col / 4f && uv[2] < (t.col + 1) / 4f)
            assertTrue(uv[1] > t.row / 4f && uv[3] < (t.row + 1) / 4f)
        }
    }

    @Test fun petalsFallAndFade() {
        val c = Grove.build().canopy
        val a = Petals.at(3.0, c); val b = Petals.at(3.5, c)
        var lower = 0
        for (i in 0 until Petals.COUNT) { if (b[i * 5 + 1] < a[i * 5 + 1]) lower++; assertTrue(a[i * 5 + 4] in 0f..1f) }
        assertTrue(lower > Petals.COUNT / 2)
    }

    @Test fun greyPicturesGetTheGrovesColour() {
        val grey = Pixels(1, 1, intArrayOf(0xFFFFFFFF.toInt()))
        assertEquals(0xFF000000.toInt() or GroveTextures.GRASS, GroveTextures.tint(grey, GroveTextures.GRASS).argb[0])
    }

    @Test fun missingPicturesAreDrawnByUs() {
        val atlas = GroveTextures.atlas(emptyMap())
        assertEquals(Atlas.SIZE, atlas.w)
        // the grass top has no see-through pixels
        for (y in 0 until 16) for (x in 0 until 16) assertEquals(0xFF, atlas[x, y] ushr 24)
        assertEquals(16 * GroveTextures.WATER_FRAMES, GroveTextures.water(emptyMap()).h)
    }

    @Test fun gamePicturesAreUsedWhenFound() {
        val red = Pixels(16, 16, IntArray(256) { 0xFFFF0000.toInt() })
        val atlas = GroveTextures.atlas(mapOf("dirt" to red))
        assertEquals(0xFFFF0000.toInt(), atlas[Tile.DIRT.col * 16 + 3, Tile.DIRT.row * 16 + 3])
    }

    @Test fun thePondIsFullUpToJustUnderTheGrass() {
        val w = Grove.meshes().water
        for (i in 0 until w.count) assertEquals(Grove.FEET_Y - 2f, w.data[i * Mesh.FLOATS + 1], 0.001f)
    }

    @Test fun youAreInTheMiddleOfTheHomeView() {
        val f = Grove.FEET
        val (x, y) = LobbyCamera.onScreen(LobbyCamera.HOME, 2f, f[0], f[1], f[2])!!
        assertEquals(0.5f, x, 0.03f)
        assertTrue("feet in the lower half", y in 0.5f..0.85f)
    }

    @Test fun theNewestGameByNumberGivesThePictures() {
        assertEquals("26.3", GroveTextures.newest(listOf("1.21.11", "26.3", "1.21.4")))
        assertEquals("1.21.11", GroveTextures.newest(listOf("1.21.4", "1.21.11")))
        assertEquals("1.21.11", GroveTextures.newest(listOf("custom", "1.21.11")))
        assertNull(GroveTextures.newest(emptyList()))
    }

    @Test fun lightLevelsLookLikeTheGame() {
        assertEquals(1f, Grove.brightness(15), 0.001f)
        assertTrue(Grove.brightness(12) < Grove.brightness(15))
        assertTrue(Grove.brightness(0) in 0.03f..0.1f)
    }

    @Test fun itIsDarkerUnderTheTrees() {
        val w = Grove.build(); val light = Grove.Light(w)
        val t = Grove.TREES[0]
        val h = w.heights[Grove.key2(t.x + 1, t.z)]!!
        assertEquals(15, light.sky(0, 1, 0))
        assertTrue(light.sky(t.x + 1, h + 1, t.z) < 15)
    }

    @Test fun cornersByAWallAreShaded() {
        // grass next to a log: the corner touching the trunk is darker than one in the open
        val w = Grove.build(); val light = Grove.Light(w)
        val t = Grove.TREES[0]
        val h = w.heights[Grove.key2(t.x + 1, t.z)]!!
        val up = intArrayOf(0, 1, 0)
        val byTrunk = light.smooth(t.x + 1, h, t.z, up, intArrayOf(0, 1, 0))
        val open = light.smooth(0, 0, 0, up, intArrayOf(1, 1, 1))
        assertTrue(byTrunk < open)
    }

    @Test fun theCameraFliesSmoothlyFromHomeToCloseUp() {
        val a = LobbyCamera.HOME; val b = LobbyCamera.CLOSE
        assertEquals(a, LobbyCamera.between(a, b, 0f))
        assertEquals(b.dist, LobbyCamera.between(a, b, 1f).dist, 0.01f)
        assertEquals(0f, LobbyCamera.ease(0f), 0f); assertEquals(1f, LobbyCamera.ease(1f), 0f)
        assertTrue(LobbyCamera.ease(0.1f) < 0.1f)
        val mid = LobbyCamera.between(a, b, 0.5f).dist
        assertTrue(mid < a.dist && mid > b.dist)
    }

    @Test fun upCloseYouStandOnTheLeftWithRoomForThePage() {
        val f = Grove.FEET
        val (x, _) = LobbyCamera.onScreen(LobbyCamera.CLOSE, 2f, f[0], f[1] + 16f, f[2])!!
        assertTrue("left third: $x", x in 0.2f..0.4f)
        val (_, top) = LobbyCamera.onScreen(LobbyCamera.CLOSE, 2f, f[0], f[1] + 34f, f[2])!!
        val (_, foot) = LobbyCamera.onScreen(LobbyCamera.CLOSE, 2f, f[0], f[1], f[2])!!
        assertTrue("whole body in view", top > 0.02f && foot < 0.98f)
    }

    @Test fun nothingTallStandsBetweenYouAndTheCloseUpCamera() {
        assertTrue(Grove.inCloseView(1, 2))
        assertFalse(Grove.inCloseView(-6, -6))
    }
}
