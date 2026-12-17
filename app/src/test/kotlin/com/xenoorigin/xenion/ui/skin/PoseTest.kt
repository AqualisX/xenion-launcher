package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseTest {
    private val S = Pose.STAND

    /** The stand made in the pose editor (aqualis-pose.json): every part at its saved angle, the body turned. */
    @Test fun standMatchesTheSavedPoseFile() {
        val still = Pose.at(3.0, waveStart = null, reduced = true)
        assertEquals(Rot(-10f, -144f, 10f), still.getValue(PartName.RIGHT_ARM))
        assertEquals(Rot(-10f, 22f, 8f), still.getValue(PartName.LEFT_ARM))
        assertEquals(Rot(-3f, -27f, -6f), still.getValue(PartName.RIGHT_LEG))
        assertEquals(Rot(0f, 17f, 1.5f), still.getValue(PartName.LEFT_LEG))
        assertEquals(Rot(), still.getValue(PartName.HEAD))
        assertEquals(Rot(), still.getValue(PartName.BODY))
        assertEquals(Root(yaw = -18f), Pose.root(3.0, null, null))
        assertEquals(1f, S.breath); assertEquals(3f, S.sway); assertEquals(3f, S.headNod); assertEquals(6f, S.headTurn)
    }

    /** Breathing and sway move the arms by the saved amounts around the saved angles. */
    @Test fun idleMotionUsesTheSavedAmounts() {
        for (t in (0 until 80).map { it * 0.1 }) {
            val p = Pose.at(t, waveStart = null)
            val r = p.getValue(PartName.RIGHT_ARM); val l = p.getValue(PartName.LEFT_ARM)
            assertTrue("t=$t", r.z in 9f..11f && l.z in 7f..9f)
            assertTrue("t=$t", r.x in -13f..-7f && l.x in -13f..-7f)
            assertEquals(-144f, r.y)
        }
    }

    private fun near(a: Rot, b: Rot, tol: Float = 0.5f) =
        kotlin.math.abs(a.x - b.x) <= tol && kotlin.math.abs(a.y - b.y) <= tol && kotlin.math.abs(a.z - b.z) <= tol

    /** Every move starts and ends exactly in the stand, so nothing jumps, the twisted arm included. */
    @Test fun everyMoveStartsAndEndsInTheStand() {
        val stand = Pose.at(10.0, null, null, reduced = true)
        for (a in Action.entries) for (tw in listOf(0.0, a.seconds)) {
            val p = Pose.at(10.0 + tw, a, 10.0, reduced = true)
            for (part in PartName.entries) assertTrue("$a $part at $tw: ${p[part]} vs ${stand[part]}", near(p.getValue(part), stand.getValue(part)))
            assertEquals("$a root at $tw", -18f, Pose.root(10.0 + tw, a, 10.0).yaw, 0.5f)
        }
    }

    /** While a move uses an arm, the arm's twist eases out, so a raised arm isn't turned inside out. */
    @Test fun armTwistEasesOutDuringAMove() {
        val mid = Pose.at(11.3, waveStart = 10.0).getValue(PartName.RIGHT_ARM)
        assertTrue("y=${mid.y}", kotlin.math.abs(mid.y) < 1f)
        assertEquals(22f, Pose.at(11.3, waveStart = 10.0).getValue(PartName.LEFT_ARM).y)
    }

    private fun atRest(r: Rot, part: PartName) = near(r, Pose.at(0.0, null, null, reduced = true).getValue(part), 3.5f)

    @Test fun rightArmIsRaisedOutwardMidWave() {
        for (dt in listOf(0.8, 1.0, 1.3, 1.6)) {
            val z = Pose.at(10.0 + dt, waveStart = 10.0).getValue(PartName.RIGHT_ARM).z
            assertTrue("z=$z at dt=$dt", z in -175f..-120f)
        }
    }

    @Test fun armReturnsToRestAfterTheWave() {
        val r = Pose.at(10.0 + Pose.WAVE_SECONDS + 0.5, waveStart = 10.0).getValue(PartName.RIGHT_ARM)
        assertTrue("$r", atRest(r, PartName.RIGHT_ARM))
    }

    @Test fun waveDoesNotMoveTheLeftArm() {
        val r = Pose.at(11.0, waveStart = 10.0).getValue(PartName.LEFT_ARM)
        assertTrue("$r", atRest(r, PartName.LEFT_ARM))
    }

    @Test fun everyMoveStaysFiniteAndEndsAtRest() {
        for (a in Action.entries) {
            var t = 0.0
            while (t <= a.seconds) {
                Pose.at(10.0 + t, a, 10.0).values.forEach { r -> assertTrue("$a $t", r.x.isFinite() && r.y.isFinite() && r.z.isFinite()) }
                val root = Pose.root(10.0 + t, a, 10.0)
                assertTrue("$a lift", root.lift in -11f..4.5f)
                t += 0.05
            }
            val after = Pose.at(10.0 + a.seconds + 0.2, a, 10.0, reduced = true)
            assertTrue("$a right arm", atRest(after.getValue(PartName.RIGHT_ARM), PartName.RIGHT_ARM))
            assertEquals("$a legs", Rot(-3f, -27f, -6f), after.getValue(PartName.RIGHT_LEG))
            assertEquals(Root(yaw = -18f), Pose.root(10.0 + a.seconds + 0.2, a, 10.0))
        }
    }

    @Test fun sitLowersTheBodyAndPutsTheLegsForward() {
        val mid = 10.0 + Action.SIT.seconds / 2
        assertTrue(Pose.root(mid, Action.SIT, 10.0).lift < -9f)
        assertTrue(Pose.at(mid, Action.SIT, 10.0).getValue(PartName.RIGHT_LEG).x < -80f)
    }

    @Test fun swordSwingsTheArmOverheadThenDown() {
        val up = Pose.at(10.4, Action.SWORD, 10.0).getValue(PartName.RIGHT_ARM).x
        val down = Pose.at(10.7, Action.SWORD, 10.0).getValue(PartName.RIGHT_ARM).x
        assertTrue("up=$up", up < -150f)
        assertTrue("down=$down", down > -40f)
    }

    @Test fun cheerAndStretchRaiseBothArms() {
        for (a in listOf(Action.CHEER, Action.STRETCH)) {
            val p = Pose.at(10.0 + a.seconds / 2, a, 10.0)
            assertTrue("$a", p.getValue(PartName.RIGHT_ARM).z < -130f && p.getValue(PartName.LEFT_ARM).z > 130f)
        }
    }

    @Test fun randomMoveNeverRepeatsTheLastOne() {
        val r = kotlin.random.Random(7)
        var last: Action? = null
        val seen = HashSet<Action>()
        repeat(200) { val n = Pose.next(r, last); assertTrue(n != last); seen += n; last = n }
        assertEquals(Action.entries.toSet(), seen)
    }

    @Test fun narrowViewsStepTheCameraBack() {
        assertEquals(80f, fitDistance(1.2f))
        assertTrue(fitDistance(0.6f) > 120f)
    }
}
