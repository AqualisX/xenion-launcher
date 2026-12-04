package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertTrue
import org.junit.Test

class PoseTest {
    @Test fun restingArmsHangNearlyStraight() {
        for (t in listOf(0.0, 1.3, 7.9)) {
            val p = Pose.at(t, waveStart = null)
            assertTrue(p.getValue(PartName.RIGHT_ARM).z in -6f..6f)
            assertTrue(p.getValue(PartName.LEFT_ARM).z in -6f..6f)
        }
    }

    @Test fun rightArmIsRaisedOutwardMidWave() {
        for (dt in listOf(0.8, 1.0, 1.3, 1.6)) {
            val z = Pose.at(10.0 + dt, waveStart = 10.0).getValue(PartName.RIGHT_ARM).z
            assertTrue("z=$z at dt=$dt", z in -175f..-120f)
        }
    }

    @Test fun armReturnsToRestAfterTheWave() {
        val z = Pose.at(10.0 + Pose.WAVE_SECONDS + 0.5, waveStart = 10.0).getValue(PartName.RIGHT_ARM).z
        assertTrue("z=$z", z in -6f..6f)
    }

    @Test fun waveDoesNotMoveTheLeftArm() {
        val z = Pose.at(11.0, waveStart = 10.0).getValue(PartName.LEFT_ARM).z
        assertTrue("z=$z", z in -6f..6f)
    }
}
