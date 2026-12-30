package com.xenoorigin.xenion.ui.world

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WorldTest {
    private val worlds = Island.entries.associateWith { Islands.build(it) }

    // ---------------------------------------------------------------- the islands

    @Test fun anIslandIsTheSameEveryTime() {
        for (i in Island.entries) {
            val a = Islands.meshes(Islands.build(i)); val b = Islands.meshes(Islands.build(i))
            assertArrayEquals("$i", a.solid.data, b.solid.data, 0f)
            assertTrue("$i is a real island", a.solid.count > 9000)
            assertTrue("$i has water", a.water.count > 0)
        }
    }

    @Test fun youStandOnFlatOpenGroundEverywhere() {
        for ((i, w) in worlds) {
            for (x in -2..2) for (z in -2..2) assertEquals("$i $x $z", 0, Islands.height(i, x, z))
            assertNotNull("$i: ground under you", w.blocks[key(0, 0, 0)])
            for (y in 1..3) for (x in -1..1) for (z in -1..1) assertNull("$i: nothing where you stand", w.blocks[key(x, y, z)])
        }
    }

    @Test fun theIslandEndsAtItsEdge() {
        for (i in Island.entries) { assertNull(Islands.height(i, Islands.RADIUS + 3, 0)); assertNotNull(Islands.height(i, 0, -Islands.RADIUS + 4)) }
    }

    @Test fun treesGrowFromTheGroundAndNotInWater() {
        for ((i, w) in worlds) {
            assertTrue(w.canopy.isNotEmpty())
            for (t in w.trees) { assertNotNull("$i ${t.toList()}", Islands.height(i, t[0], t[1])); assertFalse("$i ${t.toList()}", Islands.inWater(i, t[0], t[1])) }
        }
    }

    @Test fun everyIslandHasLanterns() { for ((i, w) in worlds) assertEquals("$i", 2, w.lamps.size) }

    @Test fun hiddenFacesAreLeftOut() {
        assertFalse(Islands.visible(Block.DIRT, Block.STONE))
        assertTrue(Islands.visible(Block.DIRT, null))
        assertTrue("you see dirt through leaves", Islands.visible(Block.DIRT, Block.OAK_LEAVES))
        assertFalse(Islands.visible(Block.OAK_LEAVES, Block.OAK_LEAVES))
        val two = MeshBuilder().also { Islands.shell(mapOf(key(0, 0, 0) to Block.STONE, key(1, 0, 0) to Block.STONE), it) }
        assertEquals("two cubes side by side show ten faces", 10, two.lit.size)
    }

    @Test fun thePondIsFullUpToJustUnderTheGrass() {
        for (i in listOf(Island.CHERRY, Island.OASIS)) { val m = Islands.meshes(worlds.getValue(i)).water; for (v in 0 until m.count) assertEquals(Islands.FEET_Y - 2f, m.data[v * Mesh.FLOATS + 1], 0.001f) }
    }

    @Test fun nothingTallStandsBetweenYouAndTheCloseCameras() {
        for ((i, w) in worlds) for (s in LobbyCamera.CLOSE_ONES) {
            val e = LobbyCamera.eye(s); val f = Islands.FEET
            // from the camera to the player's head, in small steps
            for (n in 0..60) {
                val k = n / 60f
                val x = (e.x + (f[0] - e.x) * k) / 16f; val y = (e.y + (f[1] + 28f - e.y) * k) / 16f; val z = (e.z + (f[2] - e.z) * k) / 16f
                val b = w.blocks[key(kotlin.math.floor(x).toInt(), kotlin.math.floor(y).toInt(), kotlin.math.floor(z).toInt())]
                assertNull("$i: $b in the way of $s at $x $y $z", b)
            }
        }
    }

    // ---------------------------------------------------------------- pictures

    @Test fun tilesSitInsideTheirOwnPlaceInTheAtlas() {
        val seen = HashSet<Pair<Int, Int>>(); val s = 1f / Atlas.COLS
        assertTrue(Tile.entries.size <= Atlas.COLS * Atlas.COLS)
        for (t in Tile.entries) {
            val uv = Atlas.uv(t)
            assertTrue(seen.add(t.col to t.row))
            assertTrue(uv[0] > t.col * s && uv[2] < (t.col + 1) * s && uv[1] > t.row * s && uv[3] < (t.row + 1) * s)
        }
    }

    @Test fun weDrawEveryPictureOurselvesWhenTheGameIsNotThere() {
        for (i in Island.entries) {
            val a = BlockPictures.atlas(emptyMap(), i)
            for (t in Tile.entries) assertTrue("$t is empty", (0 until 256).any { a[t.col * 16 + it % 16, t.row * 16 + it / 16] ushr 24 == 255 })
            for (t in Block.entries.filter { it.opaque }.flatMap { listOf(it.top, it.side, it.bottom) }.toSet())
                assertTrue("$t has holes", (0 until 256).all { a[t.col * 16 + it % 16, t.row * 16 + it / 16] ushr 24 == 255 })
        }
    }

    @Test fun gamePicturesAreUsedWhenFoundAndGreyOnesGetTheIslandsColour() {
        val red = Pixels(16, 16, IntArray(256) { 0xFFFF0000.toInt() }); val white = Pixels(16, 16, IntArray(256) { -1 })
        val a = BlockPictures.atlas(mapOf("dirt" to red, "grass_block_top" to white), Island.MEADOW)
        assertEquals(0xFFFF0000.toInt(), a[Tile.DIRT.col * 16 + 3, Tile.DIRT.row * 16 + 3])
        assertEquals(0xFF000000.toInt() or Island.MEADOW.grass, a[Tile.GRASS_TOP.col * 16 + 3, Tile.GRASS_TOP.row * 16 + 3])
    }

    @Test fun smallerCopiesNeverMixTwoTiles() {
        val a = Pixels(Atlas.SIZE, Atlas.SIZE)
        for (t in 0 until 64) for (y in 0 until 16) for (x in 0 until 16) a[t % 8 * 16 + x, t / 8 * 16 + y] = 0xFF000000.toInt() or (t * 3)
        val small = BlockPictures.smaller(a)
        assertEquals(listOf(64, 32, 16, 8, 4, 2, 1), small.map { it.w })
        for (p in small.take(4)) { val n = p.w / 8; for (t in 0 until 64) for (y in 0 until n) for (x in 0 until n) assertEquals(t * 3, p[t % 8 * n + x, t / 8 * n + y] and 0xFFFFFF) }
    }

    @Test fun cloudShapesRepeatWithoutASeam() {
        val n = 256; val c = BlockPictures.clouds(n)
        fun v(x: Int, y: Int) = c[Math.floorMod(y, n) * n + Math.floorMod(x, n)].toInt() and 255
        for (k in 0 until n) { assertTrue(abs(v(-1, k) - v(0, k)) < 24); assertTrue(abs(v(k, -1) - v(k, 0)) < 24) }
        assertTrue((0 until n * n).maxOf { c[it].toInt() and 255 } - (0 until n * n).minOf { c[it].toInt() and 255 } > 100)
    }

    @Test fun theNewestGameByNumberGivesThePictures() {
        assertEquals("26.3", BlockPictures.newest(listOf("1.21.11", "26.3", "1.21.4")))
        assertEquals("26.4.1", BlockPictures.newest(listOf("26.4", "26.4.1", "26.3")))
        assertEquals("1.21.11", BlockPictures.newest(listOf("custom", "1.21.11")))
        assertNull(BlockPictures.newest(emptyList()))
    }

    // ---------------------------------------------------------------- light

    private fun top(l: List<Lit>, x: Int, y: Int, z: Int) = l.indexOfFirst { !it.plant && it.face == 0 && it.x == x.toFloat() && it.y == y + 1f && it.z == z.toFloat() }
    private fun LightMap.at(slot: Int, i: Int, j: Int, c: Int): Int {
        val cols = Bake.WIDTH / Bake.SIDE
        return rgba[(((slot / cols) * Bake.SIDE + j) * Bake.WIDTH + (slot % cols) * Bake.SIDE + i) * 4 + c].toInt() and 255
    }
    /** A 9 × 9 floor with a wall of three blocks at x = 2, lit from +x or from above. */
    private fun room(sun: FloatArray, extra: Map<Long, Block> = emptyMap(), lamps: List<FloatArray> = emptyList()): Pair<List<Lit>, LightMap> {
        val b = HashMap<Long, Block>()
        for (x in -4..4) for (z in -4..4) b[key(x, 0, z)] = Block.STONE
        for (z in -4..4) for (y in 1..3) b[key(2, y, z)] = Block.STONE
        b.putAll(extra)
        val m = MeshBuilder(); Islands.shell(b, m)
        return m.lit to Bake.light(Bake.Space(b, lamps), m.lit, sun, 2)
    }

    @Test fun aWallThrowsAShadowAwayFromTheSun() {
        val (l, m) = room(floatArrayOf(1f, 1f, 0f))
        assertEquals("in the wall's shadow", 0, m.at(top(l, 0, 0, 0), 4, 4, 0))
        assertEquals("past its end", 255, m.at(top(l, -4, 0, 0), 2, 4, 0))
    }

    @Test fun cornersAreSoftlyDarker() {
        val (l, m) = room(floatArrayOf(-1f, 1f, 0f))
        val by = top(l, 1, 0, 0)
        assertTrue("darker towards the wall", m.at(by, 7, 4, 1) + 20 < m.at(by, 0, 4, 1))
        assertTrue(m.at(top(l, -4, 0, 0), 2, 4, 1) > m.at(by, 7, 4, 1) + 60)
    }

    @Test fun leavesLetSomeSunThrough() {
        val roof = buildMap { for (x in -4..1) for (z in -4..4) put(key(x, 3, z), Block.OAK_LEAVES) }
        val (l, m) = room(floatArrayOf(0f, 1f, 0f), roof)
        val s = (-3..0).flatMap { x -> (-3..3).flatMap { z -> val t = top(l, x, 0, z); (0..63).map { m.at(t, it % 8, it / 8, 0) } } }
        assertTrue("some spots are bright", s.any { it > 200 }); assertTrue("most is shade", s.average() < 130); assertTrue(s.average() > 15)
    }

    @Test fun lanternsLightWhatIsNear() {
        val (l, m) = room(floatArrayOf(0f, 1f, 0f), lamps = listOf(floatArrayOf(0.5f, 2.5f, 0.5f)))
        val near = m.at(top(l, 0, 0, 0), 4, 4, 2); val far = m.at(top(l, -4, 0, -4), 0, 0, 2)
        assertTrue("$near > $far", near > far + 30)
        assertEquals("nothing behind the wall", 0, m.at(top(l, 4, 0, 0), 6, 4, 2))
    }

    @Test fun sharingTheWorkChangesNothing() {
        val m = Islands.meshes(worlds.getValue(Island.CHERRY)); val s = Bake.Space(m.world.blocks, m.world.lamps); val some = m.solidLit.take(700)
        assertArrayEquals(Bake.light(s, some, Sky.DAY.light.sun, 1).rgba, Bake.light(s, some, Sky.DAY.light.sun, 3).rgba)
    }

    @Test fun autoTimeFollowsTheMode() { assertEquals(Sky.SUNSET, Sky.AUTO.resolve(true)); assertEquals(Sky.DAY, Sky.AUTO.resolve(false)); assertEquals(Sky.NIGHT, Sky.NIGHT.resolve(false)) }

    // ---------------------------------------------------------------- what drifts

    @Test fun petalsFallAndFade() {
        val c = worlds.getValue(Island.CHERRY).canopy
        for (k in Drift.entries) {
            val a = Drifting.at(k, 3.0, c); val b = Drifting.at(k, 3.4, c)
            for (i in 0 until Drifting.COUNT) assertTrue(a[i * Drifting.STEP + 4] in 0f..1f)
            if (k != Drift.POLLEN) assertTrue("$k falls", (0 until Drifting.COUNT).count { b[it * Drifting.STEP + 1] < a[it * Drifting.STEP + 1] } > Drifting.COUNT * 2 / 3)
        }
    }

    // ---------------------------------------------------------------- the camera

    @Test fun youAreInTheMiddleOfTheHomeView() {
        val f = Islands.FEET
        val (x, y) = LobbyCamera.onScreen(LobbyCamera.HOME, 2f, f[0], f[1], f[2])!!
        assertEquals(0.5f, x, 0.03f); assertTrue("feet in the lower half", y in 0.5f..0.85f)
    }

    @Test fun upCloseYouStandOnTheLeftWithRoomForThePage() {
        val f = Islands.FEET
        fun at(h: Float) = LobbyCamera.onScreen(LobbyCamera.CLOSE, 2f, f[0], f[1] + h, f[2])!!
        assertTrue(at(16f).first in 0.2f..0.4f)
        assertTrue("whole body in view", at(34f).second > 0.02f && at(0f).second < 0.98f)
    }

    @Test fun theCameraFliesSmoothly() {
        val a = LobbyCamera.HOME; val b = LobbyCamera.CLOSE
        assertEquals(a, LobbyCamera.between(a, b, 0f)); assertEquals(b, LobbyCamera.between(a, b, 1f))
        assertEquals(0f, LobbyCamera.ease(0f), 0f); assertEquals(1f, LobbyCamera.ease(1f), 0f); assertTrue(LobbyCamera.ease(0.1f) < 0.1f)
        val mid = LobbyCamera.between(a, b, 0.5f).dist
        assertTrue(mid < a.dist && mid > b.dist)
        assertEquals(LobbyCamera.SPACE_SECONDS, LobbyCamera.seconds(a, LobbyCamera.planet(0)), 0.0)
    }

    @Test fun theEyeIsWhereTheViewPutsIt() {
        for (s in listOf(LobbyCamera.HOME, LobbyCamera.CLOSE, LobbyCamera.planet(2))) {
            val e = LobbyCamera.eye(s); val v = LobbyCamera.view(s).transform(e)
            assertEquals(0f, v[0], 0.01f); assertEquals(0f, v[1], 0.01f); assertEquals(0f, v[2], 0.01f)
        }
    }

    // ---------------------------------------------------------------- space and the gallery

    @Test fun everyPlanetIsRoundAndDifferent() {
        val seen = HashSet<Int>()
        for (k in PlanetKind.entries) {
            val b = Planets.build(k)
            assertTrue("$k", b.mesh.count > 1500); assertTrue(seen.add(b.mesh.data.contentHashCode()))
            for (d in FACES) assertTrue("$k has ground on every side", (3..9).any { b.blocks[key(d[0] * it, d[1] * it, d[2] * it)] != null })
        }
        assertTrue((0..20).none { PlanetKind.nth(it) == PlanetKind.METEOR })
    }

    @Test fun thePickedPlanetIsBesideItsDetails() {
        for (i in 0..5) {
            val p = Planets.place(i); val (x, y) = LobbyCamera.onScreen(LobbyCamera.planet(i), 2f, p[0], p[1], p[2])!!
            assertEquals(0.29f, x, 0.02f); assertEquals(0.5f, y, 0.02f)
        }
    }

    @Test fun yourWorldsAreCubesWithGroundOnEverySide() {
        val seen = HashSet<Int>()
        for (k in PlanetKind.PICKS) {
            val b = Planets.build(k, small = true); val s = Planets.SMALL
            assertTrue(seen.add(b.mesh.data.contentHashCode()))
            for (d in FACES) assertTrue("$k has ground on every side", (s - 2..s + 1).any { b.blocks[key(d[0] * it, d[1] * it, d[2] * it)] != null })
            // far out towards the edges too, where a ball would be empty
            assertTrue("$k is a cube", b.blocks[key(s - 1, s - 1, 0)] != null)
            assertTrue("$k has soft corners", b.blocks[key(s + 1, s + 1, s + 1)] == null)
        }
    }

    @Test fun everyWorldCanBeSeenAndTouchedOnItsOwn() {
        for (left in listOf(false, true)) for (aspect in listOf(1.6f, 2.1f, 2.4f)) {
            val shot = Orrery.shot(left)
            val at = (0 until Orrery.SLOTS).map { i -> val p = Orrery.place(i, aspect, left); LobbyCamera.onScreen(shot, aspect, p[0], p[1], p[2])!!.let { (x, y) -> x * aspect to y } }
            for ((x, y) in at) { assertTrue("$x of $aspect", x in 0.09f..aspect - 0.09f); assertTrue("$y", y in 0.2f..0.8f) }
            for (i in at.indices) for (j in 0 until i) assertTrue("$i and $j", kotlin.math.hypot(at[i].first - at[j].first, at[i].second - at[j].second) > 0.22f)
        }
    }

    @Test fun aWorldKeepsItsLookWhateverTheOrder() {
        val ids = (1..20).map { "World $it" }
        val a = Orrery.looks(ids)
        assertEquals(a, Orrery.looks(ids.reversed()))
        assertTrue("all of them are used", a.values.toSet().size == PlanetKind.PICKS.size)
    }

    @Test fun theNextExhibitWaitsBehindTheChosenOne() {
        for (h in Hall.entries) for (i in listOf(0f, 1f, 40f)) {
            val s = Gallery.shot(h, i, -0.42f)
            val a = Gallery.place(h, i); val b = Gallery.place(h, i + 1)
            val e = LobbyCamera.eye(s)
            fun far(p: FloatArray) = kotlin.math.sqrt((p[0] - e.x) * (p[0] - e.x) + (p[1] - e.y) * (p[1] - e.y) + (p[2] - e.z) * (p[2] - e.z))
            val (x, y) = LobbyCamera.onScreen(s, 2f, a[0], a[1], a[2])!!; val (nx, _) = LobbyCamera.onScreen(s, 2f, b[0], b[1], b[2])!!
            assertEquals("$h", 0.29f, x, 0.03f); assertTrue("$h above the words", y in 0.3f..0.5f)
            assertTrue(far(b) > far(a) + 60); assertTrue("$h beside it, still on screen", nx > x + 0.03f && nx < 0.9f)
            assertTrue(Gallery.near(s))
        }
        for (s in LobbyCamera.CLOSE_ONES + LobbyCamera.HOME + LobbyCamera.OPENING) assertFalse(Gallery.near(s))
    }

    @Test fun everyHallHasItsOwnGround() {
        val seen = HashSet<Int>()
        for (h in Hall.entries) {
            val g = Gallery.ground(h)
            assertTrue("$h", g.mesh.count > 150); assertTrue("$h", seen.add(g.mesh.data.contentHashCode()))
            // nothing grows through what is shown: it hovers over the middle
            assertTrue("$h", g.blocks.keys.none { keyX(it) == 0 && keyZ(it) == 0 && keyY(it) > 0 })
        }
    }

    // ---------------------------------------------------------------- gliding along a hall

    private fun Glide.run(seconds: Float, each: (Float) -> Unit = {}) { repeat((seconds * 60).toInt()) { step(1 / 60f); each(at) } }

    @Test fun oneStepAlongAHallStopsExactlyThere() {
        val g = Glide(); g.aim = 1f
        var last = 0f
        g.run(1.4f) { assertTrue("never back or past", it >= last - 1e-4f && it <= 1.001f); last = it }
        assertEquals(1f, g.at, 0f); assertFalse(g.moving)
    }

    @Test fun tappingAgainOnTheWayKeepsMoving() {
        val g = Glide(); g.aim = 1f; g.run(0.2f)
        val before = g.at; g.step(1 / 60f); val pace = g.at - before
        g.aim = 2f; val was = g.at; g.step(1 / 60f)
        assertTrue("no stop and start again", g.at - was >= pace * 0.9f)
        g.run(1.6f); assertEquals(2f, g.at, 0f)
    }

    @Test fun aLongWayIsNotABlur() {
        val g = Glide(); g.aim = 40f
        var last = 0f; g.run(5f) { assertTrue(it - last < Glide.FASTEST / 60f + 0.01f); last = it }
        assertEquals(40f, g.at, 0f)
    }

    @Test fun aFingerIsFollowedClosely() {
        val g = Glide(); g.held = true
        repeat(30) { g.aim = it * 0.02f; g.step(1 / 60f) }
        assertEquals(29 * 0.02f, g.at, 0.12f)
        g.step(5f); assertEquals("a long pause does no harm", g.aim, g.at, 0.05f)
    }

    @Test fun aLongerHopPullsTheCameraBackOnTheWay() {
        val a = Gallery.shot(Hall.MODS, 0f, 0.4f); val b = Gallery.shot(Hall.TEXTURES, 0f, 0.4f)
        assertTrue(LobbyCamera.between(a, b, 0.5f).dist > a.dist * 1.3f)
        assertEquals(a, LobbyCamera.between(a, b, 0f)); assertEquals(b, LobbyCamera.between(a, b, 1f))
    }
}
