package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class StandCycleTest {
    /** The second stand the user made (aqualis-pose_1.json): left arm up, head tilted. */
    @Test fun secondStandMatchesItsPoseFile() {
        val s = Pose.STAND_2
        assertEquals(Rot(7.7f, 25.5f, 0f), s.head)
        assertEquals(Rot(0.1f, 0f, -1.2f), s.body)
        assertEquals(Rot(-10f, -144f, 10f), s.rightArm)
        assertEquals(Rot(-117.8f, 22f, -63.2f), s.leftArm)
        assertEquals(Rot(4.5f, -27f, -12.4f), s.rightLeg)
        assertEquals(Rot(0.8f, 17f, 6.2f), s.leftLeg)
        assertEquals(-18f, s.turn)
        assertEquals(listOf(Pose.STAND, Pose.STAND_2), Pose.STANDS)
    }

    @Test fun blendGoesFromOneStandToTheOther() {
        assertEquals(Pose.STAND, Pose.blend(Pose.STAND, Pose.STAND_2, 0f))
        assertEquals(Pose.STAND_2, Pose.blend(Pose.STAND, Pose.STAND_2, 1f))
        val mid = Pose.blend(Pose.STAND, Pose.STAND_2, 0.5f)
        assertEquals((-10f - 117.8f) / 2, mid.leftArm.x, 0.01f)
    }

    private fun gap(a: Stand, b: Stand): Float {
        val pa = listOf(a.head, a.body, a.rightArm, a.leftArm, a.rightLeg, a.leftLeg)
        val pb = listOf(b.head, b.body, b.rightArm, b.leftArm, b.rightLeg, b.leftLeg)
        return pa.zip(pb).maxOf { (x, y) -> maxOf(abs(x.x - y.x), abs(x.y - y.y), abs(x.z - y.z)) }
    }

    /** Holds a stand for a while, then eases into another one; every stand gets shown. */
    @Test fun switchesBetweenStandsSmoothly() {
        val c = StandCycle(Random(4))
        var prev = c.at(0.0)
        val seen = HashSet<Stand>()
        var switches = 0
        var t = 0.0
        while (t < 200.0) {
            t += 0.05
            val s = c.at(t)
            assertTrue("jump at t=$t", gap(prev, s) < 8f)
            if (s in Pose.STANDS) seen += s
            if (s != prev && prev in Pose.STANDS) switches++
            prev = s
        }
        assertEquals(Pose.STANDS.toSet(), seen)
        assertTrue("switched $switches times", switches in 7..20)
    }

    @Test fun neverSwitchesBeforeTheShortestHold() {
        val c = StandCycle(Random(9))
        val first = c.at(0.0)
        var t = 0.0
        while (t < StandCycle.HOLD_MIN) { assertEquals(first, c.at(t)); t += 0.1 }
    }

    /** Reduced motion and a move playing both keep the stand still. */
    @Test fun staysPutWhileBusyOrWithReducedMotion() {
        val busy = StandCycle(Random(1)); val first = busy.at(0.0)
        for (i in 0..2000) assertEquals(first, busy.at(i * 0.1, busy = true))
        val calm = StandCycle(Random(1)); val f2 = calm.at(0.0)
        for (i in 0..2000) assertEquals(f2, calm.at(i * 0.1, reduced = true))
    }

    @Test fun aSwitchGoesToADifferentStand() {
        for (seed in 0..20) {
            val c = StandCycle(Random(seed))
            val first = c.at(0.0)
            c.at(StandCycle.HOLD_MAX + 0.01)
            val after = c.at(StandCycle.HOLD_MAX + StandCycle.SWITCH + 0.1)
            assertTrue(after in Pose.STANDS)
            assertNotEquals(first, after)
        }
    }
}
