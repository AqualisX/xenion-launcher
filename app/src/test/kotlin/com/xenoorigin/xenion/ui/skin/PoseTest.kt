package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseTest {
    /** Relaxed stand: arms out wide in an A shape, a little forward, feet almost together. */
    @Test fun standingArmsAreOutInAnAShape() {
        for (t in listOf(0.0, 1.3, 7.9)) {
            val p = Pose.at(t, waveStart = null)
            assertTrue(p.getValue(PartName.RIGHT_ARM).z in -36f..-28f)
            assertTrue(p.getValue(PartName.LEFT_ARM).z in 28f..36f)
        }
        val still = Pose.at(3.0, waveStart = null, reduced = true)
        assertEquals(-Pose.ARM_REST.toFloat(), still.getValue(PartName.RIGHT_ARM).z)
        assertEquals(Pose.ARM_REST.toFloat(), still.getValue(PartName.LEFT_ARM).z)
        assertTrue(still.getValue(PartName.RIGHT_ARM).x < 0f && still.getValue(PartName.LEFT_ARM).x < 0f)
        assertTrue(still.getValue(PartName.RIGHT_LEG).z < 0f && still.getValue(PartName.LEFT_LEG).z > 0f)
    }

    private fun atRest(z: Float, right: Boolean) = if (right) z in -36f..-28f else z in 28f..36f

    @Test fun rightArmIsRaisedOutwardMidWave() {
        for (dt in listOf(0.8, 1.0, 1.3, 1.6)) {
            val z = Pose.at(10.0 + dt, waveStart = 10.0).getValue(PartName.RIGHT_ARM).z
            assertTrue("z=$z at dt=$dt", z in -175f..-120f)
        }
    }

    @Test fun armReturnsToRestAfterTheWave() {
        val z = Pose.at(10.0 + Pose.WAVE_SECONDS + 0.5, waveStart = 10.0).getValue(PartName.RIGHT_ARM).z
        assertTrue("z=$z", atRest(z, right = true))
    }

    @Test fun waveDoesNotMoveTheLeftArm() {
        val z = Pose.at(11.0, waveStart = 10.0).getValue(PartName.LEFT_ARM).z
        assertTrue("z=$z", atRest(z, right = false))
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
            assertTrue("$a right arm", atRest(after.getValue(PartName.RIGHT_ARM).z, right = true))
            assertTrue("$a legs", after.getValue(PartName.RIGHT_LEG).x == 0f)
            assertEquals(Root(), Pose.root(10.0 + a.seconds + 0.2, a, 10.0))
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
