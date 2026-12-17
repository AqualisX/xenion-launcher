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
    }

    /** Stands 3 and 4 (aqualis-pose_1_2/_1_3.json): hands behind the back, then a look aside. Held still. */
    @Test fun standsThreeAndFourMatchTheirPoseFiles() {
        val b = Pose.STAND_3; val c = Pose.STAND_4
        assertEquals(Rot(27f, 0f, 0f), b.head)
        assertEquals(Rot(41.5f, -43f, -5f), b.rightArm); assertEquals(Rot(41.5f, 43f, 5f), b.leftArm)
        assertEquals(Rot(1f, -24.5f, -1f), b.rightLeg); assertEquals(Rot(1f, 24.5f, 1f), b.leftLeg)
        assertEquals(Rot(16.4f, 22.8f, 0f), c.head)
        assertEquals(Rot(41.5f, -43f, -5f), c.rightArm); assertEquals(Rot(10f, 49.5f, 32.5f), c.leftArm)
        assertEquals(Rot(1f, -24.5f, -1f), c.rightLeg); assertEquals(Rot(1f, 24.5f, 1f), c.leftLeg)
        for (s in listOf(b, c)) {
            assertEquals(Rot(), s.body); assertEquals(0f, s.turn)
            assertEquals(0f, s.breath); assertEquals(0f, s.sway); assertEquals(0f, s.headNod); assertEquals(0f, s.headTurn)
        }
        assertEquals(listOf(Pose.STAND, Pose.STAND_2, Pose.STAND_3, Pose.STAND_4), Pose.STANDS)
    }

    /** Cosmetics offers one choice per stand plus Random; the straight stand is picked until you choose. */
    @Test fun everyStandCanBePicked() {
        val s = com.xenoorigin.xenion.ui.Setting.HomeStand
        assertEquals(Pose.STANDS.indices.map { "Stand ${it + 1}" } + "Random", s.options)
        assertEquals("Stand 1", s.defaultChoice)
    }

    @Test fun blendGoesFromOneStandToTheOther() {
        assertEquals(Pose.STAND, Pose.blend(Pose.STAND, Pose.STAND_2, 0f))
        assertEquals(Pose.STAND_2, Pose.blend(Pose.STAND, Pose.STAND_2, 1f))
        val mid = Pose.blend(Pose.STAND, Pose.STAND_2, 0.5f)
        assertEquals((1f - 117.8f) / 2, mid.leftArm.x, 0.01f)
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

    /** A picked stand eases in at once and then stays; no random switching. */
    @Test fun aPickedStandStays() {
        for (seed in 0..10) for (pin in Pose.STANDS.indices) {
            val c = StandCycle(Random(seed))
            c.at(0.0)
            var prev = c.at(0.05, pinned = pin)
            var t = 0.05
            while (t < 120.0) {
                t += 0.05
                val s = c.at(t, pinned = pin)
                assertTrue("jump at t=$t", gap(prev, s) < 8f)
                if (t > StandCycle.SWITCH + 0.2) assertEquals(Pose.STANDS[pin], s)
                prev = s
            }
        }
    }

    @Test fun aPickedStandShowsEvenWithReducedMotion() {
        val c = StandCycle(Random(3))
        c.at(0.0, reduced = true)
        assertEquals(Pose.STAND_2, c.at(5.0, reduced = true, pinned = 1).let { c.at(5.0 + StandCycle.SWITCH + 0.1, reduced = true, pinned = 1) })
    }

    /** No moves start on their own on Home: only a tap or a button plays one. */
    @Test fun homeNeverPlaysAMoveByItself() {
        assertTrue(!Pose.AUTO_MOVES)
    }
}
