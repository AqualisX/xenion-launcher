package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Standing around: small, layered, never mechanical, and gone with reduced motion. */
class IdleTest {
    private val step = 1.0 / 30
    private fun times(from: Double, seconds: Double) = generateSequence(from) { it + step }.takeWhile { it < from + seconds }
    private fun pose(t: Double, stand: Stand = Pose.STAND, amount: Float = 1f) = Idle.over(Pose.at(t, null, null, stand = stand), t, amount)
    private fun gap(a: Rot, b: Rot) = maxOf(abs(a.x - b.x), abs(a.y - b.y), abs(a.z - b.z))

    @Test fun everyPartIsAliveButStaysNearTheStand() {
        for (stand in Pose.STANDS) {
            val still = Pose.at(0.0, null, null, reduced = true, stand = stand)
            for (part in PartName.entries) {
                val gaps = times(0.0, 60.0).map { gap(pose(it, stand).getValue(part), still.getValue(part)) }.toList()
                assertTrue("$part moves", gaps.max() - gaps.min() > 0.8f)
                assertTrue("$part keeps the stand: ${gaps.max()}", gaps.max() < if (part == PartName.HEAD) 36f else 9f)
            }
        }
    }

    @Test fun nothingJumps() {
        var last = pose(0.0); var lastRoot = Idle.root(0.0)
        for (t in times(step, 300.0)) {
            val p = pose(t); val r = Idle.root(t)
            for (part in PartName.entries) assertTrue("$part at $t", gap(p.getValue(part), last.getValue(part)) < 3.2f)
            assertTrue(abs(r.side - lastRoot.side) < 0.06f && abs(r.yaw - lastRoot.yaw) < 0.5f)
            last = p; lastRoot = r
        }
    }

    @Test fun theHeadLooksAroundAndRests() {
        val y = times(0.0, 120.0).map { Idle.over(Pose.at(it, null, null), it, 1f).getValue(PartName.HEAD).y }.toList()
        assertTrue("both sides", y.max() > 10f && y.min() < -10f)
        // people look, hold, then look elsewhere: most of the time the head hardly turns
        val quiet = y.zipWithNext().count { (a, b) -> abs(a - b) < 0.12f }
        assertTrue("$quiet of ${y.size} quiet", quiet > y.size * 0.6)
        assertTrue("mostly towards you", y.count { abs(it) < 14f } > y.size / 2)
    }

    @Test fun itDoesNotRepeatLikeALoop() {
        val a = times(10.0, 8.0).map { pose(it).getValue(PartName.HEAD).y }.toList()
        for (later in 1..12) { val b = times(10.0 + later * 8, 8.0).map { pose(it).getValue(PartName.HEAD).y }.toList(); assertTrue(a.zip(b).sumOf { (p, q) -> abs(p - q).toDouble() } / a.size > 0.8) }
    }

    /** The hips move over one leg, then the other; the feet stay where they are. */
    @Test fun feetStayPlantedWhileTheWeightShifts() {
        for (t in times(0.0, 60.0)) {
            val lean = Idle.root(t).side
            val leg = pose(t).getValue(PartName.RIGHT_LEG).z - Pose.STAND.rightLeg.z
            // a 12-long leg turned by the lean's angle puts the foot back
            assertEquals(0.0, lean + 12 * kotlin.math.sin(Math.toRadians(leg.toDouble())), 0.12)
        }
        val s = times(0.0, 60.0).map { Idle.root(it).side }.toList()
        assertTrue(s.max() > 0.25f && s.min() < -0.25f)
    }

    @Test fun noneOfItWhenTurnedOff() { assertEquals(Pose.at(5.0, null, null), pose(5.0, amount = 0f)); assertEquals(Root(), Idle.root(5.0, 0f)) }

    @Test fun aMoveTakesOverGently() {
        assertEquals(1f, Idle.amount(10.0, null, null), 0f)
        assertEquals(1f, Idle.amount(10.0, Action.WAVE, 10.0), 0.01f)
        assertEquals(0f, Idle.amount(11.2, Action.WAVE, 10.0), 0.01f)
        assertEquals(1f, Idle.amount(30.0, Action.WAVE, 10.0), 0f)
    }
}
