package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPolicyTest {
    @Test fun animationsOffInSystemMeansReducedMotion() {
        assertTrue(MotionPolicy.reduced(0f))
        assertFalse(MotionPolicy.reduced(1f))
        assertFalse(MotionPolicy.reduced(0.5f))
    }

    @Test fun reducedMotionStopsTheAutomaticWave() {
        assertFalse(MotionPolicy.autoWaveAllowed(reduced = true))
        assertTrue(MotionPolicy.autoWaveAllowed(reduced = false))
    }

    @Test fun reducedPoseDoesNotMoveOverTime() {
        val a = Pose.at(0.0, null, reduced = true)
        val b = Pose.at(5.3, null, reduced = true)
        assertEquals(a, b)
    }

    @Test fun reducedPoseStillAllowsAWaveTheUserAskedFor() {
        val z = Pose.at(10.8, waveStart = 10.0, reduced = true).getValue(PartName.RIGHT_ARM).z
        assertTrue("z=$z", z < -120f)
    }
}
