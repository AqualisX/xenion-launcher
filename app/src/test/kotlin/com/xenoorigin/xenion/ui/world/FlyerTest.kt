package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.ui.skin.Air
import com.xenoorigin.xenion.ui.skin.Hover
import com.xenoorigin.xenion.ui.skin.PartName
import com.xenoorigin.xenion.ui.skin.Rot
import com.xenoorigin.xenion.ui.skin.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** You on the way to the planets, beside them, across and into them. */
class FlyerTest {
    private val aspect = 2.1f
    private val planet = LobbyCamera.planet(0, -0.395f)

    /** Goes from [a] to [b] as the renderer does, 60 times a second; returns every moment on the way. */
    private fun fly(f: Flyer, a: LobbyCamera.Shot, b: LobbyCamera.Shot, into: FloatArray? = null, still: Boolean = false, t0: Double = 10.0): List<Flyer.Moment> {
        val wait = f.leave(t0, a, b, into != null, still); val long = LobbyCamera.seconds(a, b); val out = ArrayList<Flyer.Moment>(); var t = t0
        while (t < t0 + wait + long + 0.6) {
            val p = if (still) 1f else ((t - t0 - wait) / long).toFloat()
            out += f.at(t, p, if (p >= 1f) b else LobbyCamera.between(a, b, LobbyCamera.ease(p)), b, aspect, false, into, still); t += 1.0 / 60
        }
        return out
    }
    private fun at(s: LobbyCamera.Shot) = Flyer().also { it.settle(s); it.at(0.0, 1f, s, s, aspect, false, null, false) }
    /** Across the screen, 0..1, with the whole body's width in it. */
    private fun across(m: Flyer.Moment, shift: Float) = ((LobbyCamera.lens(aspect, shift).transform(Vec3(m.x, m.y, m.z)).let { it[0] / it[3] }) + 1f) / 2f

    @Test fun onHomeYouStandWhereYouAlwaysDid() {
        val m = at(LobbyCamera.HOME).now!!; val f = Islands.FEET
        val c = LobbyCamera.view(LobbyCamera.HOME).transform(Vec3(f[0], f[1] + Hover.MIDDLE, f[2]))
        assertEquals(c[0], m.x, 0.01f); assertEquals(c[1], m.y, 0.01f); assertEquals(c[2], m.z, 0.01f); assertEquals(0f, m.air.air, 0f)
    }

    @Test fun playLiftsYouOffAndYouStayInThePicture() {
        val way = fly(at(LobbyCamera.HOME), LobbyCamera.HOME, planet)
        assertTrue("into the knees first", way.take(12).any { it.air.squash < 0.95f }); assertTrue(way.any { it.air.lift > 0.9f })
        assertTrue(way.all { it.here }); assertEquals(1f, way.last().air.air, 0.001f)
        for (m in way) { val c = LobbyCamera.lens(aspect).transform(Vec3(m.x, m.y, m.z)); assertTrue("up or down ${c[1] / c[3]}", abs(c[1] / c[3]) < 0.9f) }
    }

    @Test fun nothingJumps() {
        val f = at(LobbyCamera.HOME); val other = LobbyCamera.planet(1, -0.395f)
        val legs = listOf(fly(f, LobbyCamera.HOME, planet), fly(f, planet, other, t0 = 30.0), fly(f, other, LobbyCamera.HOME, t0 = 50.0))
        for (way in legs) for ((a, b) in way.zipWithNext()) {
            assertTrue("moved ${hypot(a.x - b.x, a.y - b.y)}", hypot(a.x - b.x, a.y - b.y) < 6f); assertTrue(abs(a.air.air - b.air.air) < 0.15f)
            assertTrue("turned ${a.yaw} to ${b.yaw}", abs(((a.yaw - b.yaw + 540f) % 360f) - 180f) < 16f)
        }
        assertEquals("standing again", 0f, legs.last().last().air.air, 0f)
    }

    @Test fun anotherPlanetTakesYouToItsOtherSide() {
        val f = at(planet); val first = f.now!!
        assertTrue(across(first, planet.shift) in 0.05f..0.2f)
        val over = fly(f, planet, LobbyCamera.planet(1, -0.395f)).last()
        assertTrue("clear of the page", across(over, planet.shift) in 0.40f..0.53f); assertTrue(first.x < 0f && over.x > 0f)
        assertTrue(fly(f, LobbyCamera.planet(1, -0.395f), planet, t0 = 40.0).last().x < 0f)
    }

    @Test fun choosingShootsYouIntoIt() {
        val f = at(planet); val p = Planets.place(0); val aim = LobbyCamera.view(planet).transform(Vec3(p[0], p[1], p[2]))
        val way = fly(f, planet, Orrery.shot(false), into = p)
        val dash = way.takeWhile { it.here }
        assertTrue(dash.any { it.air.rush > 0.95f }); val last = dash.last()
        assertTrue("reached it", hypot(last.x - aim[0], last.y - aim[1]) < 12f && last.z < aim[2] + 60f)
        assertTrue(way.last().here); assertEquals("beside your worlds", Flyer.worlds(false, aspect).x, way.last().x, 0.01f)
        assertEquals(Flyer.DASH, Flyer.DASH_MS / 1000.0, 0.0001)
    }

    @Test fun withoutMotionYouAreJustThere() {
        val f = at(LobbyCamera.HOME); assertEquals(0.0, f.leave(1.0, LobbyCamera.HOME, planet, true, true), 0.0)
        val m = f.at(1.0, 1f, planet, planet, aspect, false, null, true); assertEquals(1f, m.air.air, 0f); assertFalse(f.dashing)
    }

    @Test fun aFloatingBodyNeverStopsAndNeverRepeats() {
        val stand = PartName.entries.associateWith { Rot(0f, 0f, 0f) }; val air = Air(1f)
        assertEquals(stand, Hover.over(stand, 3.0, Air(0f)))
        fun arm(t: Double) = Hover.over(stand, t, air).getValue(PartName.RIGHT_ARM)
        for (i in 0..200) { val t = i * 0.31; val a = arm(t); val b = arm(t + 1 / 60.0); assertTrue(abs(a.x - b.x) < 2f && abs(a.z - b.z) < 2f); assertTrue(a.z < 0f) }
        for (gap in listOf(4.0, 5.46, 8.0, 12.0)) assertNotEquals(arm(2.0).z, arm(2.0 + gap).z, 0.02f)
    }
}
