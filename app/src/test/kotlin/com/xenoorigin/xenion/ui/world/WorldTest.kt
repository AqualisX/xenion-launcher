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

    /** Whole blocks come first and may be drawn from the front only; leaves and plants have holes and come after them. */
    @Test fun wholeBlocksComeFirstAndLookOutwards() {
        for ((i, w) in worlds) {
            val m = Islands.meshes(w).solid; val f = Mesh.FLOATS
            assertTrue("$i", m.whole in 1 until m.count); assertEquals(0, m.whole % 6)
            for (v in 0 until m.whole step 3) {
                val face = m.data[v * f + 7].toInt()
                assertTrue("$i: $face has holes", face < 6)
                fun p(k: Int, c: Int) = m.data[(v + k) * f + c]
                val a = FloatArray(3) { p(1, it) - p(0, it) }; val b = FloatArray(3) { p(2, it) - p(0, it) }
                // clockwise as you look at it
                val n = floatArrayOf(b[1] * a[2] - b[2] * a[1], b[2] * a[0] - b[0] * a[2], b[0] * a[1] - b[1] * a[0]); val d = FACES[face]
                assertTrue("$i: side $face looks inwards", n[0] * d[0] + n[1] * d[1] + n[2] * d[2] > 0f)
            }
            for (v in m.whole until m.count step 6) assertTrue("$i", m.data[v * f + 7] > 5.5f || holes(m, v))
        }
    }
    /** Whether the picture on the side that starts at [v] is one with holes. */
    private fun holes(m: Mesh, v: Int): Boolean {
        val u = m.data[v * Mesh.FLOATS + 3]; val w = m.data[v * Mesh.FLOATS + 4]
        return Tile.entries.first { it.col == (u * Atlas.COLS).toInt() && it.row == (w * Atlas.COLS).toInt() }.let { it.holes || it == Tile.SNOW }
    }

    /** Our own pictures say which tiles have holes; the list the renderer uses must agree. */
    @Test fun weKnowWhichPicturesHaveHoles() {
        for (i in Island.entries) {
            val a = BlockPictures.atlas(emptyMap(), i)
            for (t in Tile.entries) if ((0 until 256).any { a[t.col * 16 + it % 16, t.row * 16 + it / 16] ushr 24 < 255 }) assertTrue("$t has holes", t.holes)
        }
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

    // ---------------------------------------------------------------- space and the Mods page

    @Test fun everyPlanetIsASquareWithAMapOfItsOwn() {
        val seen = HashSet<Int>()
        for (k in PlanetKind.entries) {
            val m = Planets.map(k)
            assertEquals(Planets.SIDE * 4, m.w); assertEquals(Planets.SIDE * 4, m.h)
            assertTrue("$k looks like no other", seen.add(m.argb.contentHashCode()))
            for (f in 0 until 6) {
                val colours = (0 until Planets.SIDE * Planets.SIDE).map { i -> val (x, y) = Planets.cell(f, i % Planets.SIDE, i / Planets.SIDE); m[x, y] }
                assertTrue("$k side $f is painted", colours.none { it == 0 }); assertTrue("$k side $f has ground of many kinds", colours.toSet().size >= 5)
            }
        }
        assertEquals("the same every time", Planets.map(PlanetKind.GREEN).argb.contentHashCode(), Planets.map(PlanetKind.GREEN).argb.contentHashCode())
    }

    /** What is ground, water or glowing goes on over an edge onto the next side. */
    @Test fun thePlanetsMapsGoOnRoundTheCorners() {
        val n = Planets.SIDE
        for (f in 0..3) {
            val a = Planets.point(f, 1f, 0.3f); val b = Planets.point((f + 1) % 4, 0f, 0.3f)
            for (i in 0..2) assertEquals(a[i], b[i], 0.0001f)
            for (i in 0..2) assertEquals(1f, maxOf(kotlin.math.abs(a[0]), kotlin.math.abs(a[1]), kotlin.math.abs(a[2])), 0.0001f)
        }
        // the top's near edge is the front's top edge, and the bottom's is its lowest
        assertEquals(Planets.point(0, 0.2f, 0f).toList(), Planets.point(4, 0.2f, 1f).toList()); assertEquals(Planets.point(0, 0.2f, 1f).toList(), Planets.point(5, 0.2f, 0f).toList())
        val m = Planets.map(PlanetKind.GREEN)
        fun wet(f: Int, x: Int, y: Int): Boolean { val (u, v) = Planets.cell(f, x, y); return (m[u, v] ushr 24) == Planets.WET }
        val same = (0 until 4 * n).count { i -> wet(i / n, n - 1, i % n) == wet((i / n + 1) % 4, 0, i % n) }
        assertTrue("$same of ${4 * n}", same > 4 * n * 0.85)
    }

    @Test fun aPlanetsBoxIsABoxAndItsPictureStaysOnItsSide() {
        val d = Planets.box(); val s = Planets.BOX
        assertEquals(6 * Planets.PIECES * Planets.PIECES * 6 * s, d.size)
        for (i in d.indices step s) {
            val p = floatArrayOf(d[i], d[i + 1], d[i + 2]); val normal = floatArrayOf(d[i + 7], d[i + 8], d[i + 9])
            assertEquals("on the side it says", 1f, p[0] * normal[0] + p[1] * normal[1] + p[2] * normal[2], 0.0001f)
            assertTrue(d[i + 3] in 0f..Planets.SIDE.toFloat() && d[i + 4] in 0f..Planets.SIDE.toFloat())
        }
        // seen from outside every triangle turns the same way, so the backs can be left out
        for (i in d.indices step 3 * s) {
            val a = floatArrayOf(d[i], d[i + 1], d[i + 2]); fun e(o: Int) = floatArrayOf(d[i + o * s] - a[0], d[i + o * s + 1] - a[1], d[i + o * s + 2] - a[2])
            val u = e(1); val v = e(2)
            val out = (u[1] * v[2] - u[2] * v[1]) * d[i + 7] + (u[2] * v[0] - u[0] * v[2]) * d[i + 8] + (u[0] * v[1] - u[1] * v[0]) * d[i + 9]
            assertTrue(out < 0f)
        }
    }

    @Test fun thePickedPlanetIsBesideItsDetails() {
        for (i in 0..5) {
            val p = Planets.place(i); val (x, y) = LobbyCamera.onScreen(LobbyCamera.planet(i), 2f, p[0], p[1], p[2])!!
            assertEquals(0.29f, x, 0.02f)
            // in the middle between the bar on top (to 60 of 420) and the row of games (from 336), so a little above the screen's middle
            assertEquals("planet $i", 0.472f, y, 0.02f)
        }
    }

    @Test fun theMeteorIsARockWithFireInIt() {
        val b = Meteor.rock()
        assertTrue(b.mesh.count > 1500); assertTrue(b.blocks.values.any { it == Block.MAGMA } && b.blocks.values.any { it == Block.BLACKSTONE })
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
        assertTrue("all of them are used", a.values.toSet().size == PlanetKind.entries.size)
    }

    @Test fun betweenTheModCardsYouStandInTheMiddle() {
        val f = Islands.FEET; val s = LobbyCamera.MODS
        for (aspect in listOf(1.6f, 2.1f, 2.4f)) {
            val (x, top) = LobbyCamera.onScreen(s, aspect, f[0], Islands.FEET_Y + 32f, f[2])!!
            val (_, bottom) = LobbyCamera.onScreen(s, aspect, f[0], Islands.FEET_Y, f[2])!!
            assertEquals(0.5f, x, 0.01f)
            assertTrue("under the tabs: $top", top > 0.2f); assertTrue("feet on the screen: $bottom", bottom in 0.8f..0.97f)
            // arm to arm you fit between two cards (190 of 800 dp)
            val (l, _) = LobbyCamera.onScreen(s, aspect, f[0] - 8f, Islands.FEET_Y + 20f, f[2])!!
            assertTrue("$l", 0.5f - l < 0.12f)
        }
    }

    @Test fun aLongerHopPullsTheCameraBackOnTheWay() {
        val a = Orrery.shot(false); val b = a.copy(tx = a.tx + 640f)
        assertTrue(LobbyCamera.between(a, b, 0.5f).dist > a.dist * 1.2f)
        assertEquals(a, LobbyCamera.between(a, b, 0f)); assertEquals(b, LobbyCamera.between(a, b, 1f))
    }
}
