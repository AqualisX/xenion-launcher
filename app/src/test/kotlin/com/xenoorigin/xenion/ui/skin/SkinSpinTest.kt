package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SkinSpinTest {
    private fun run(s0: SkinSpin.State, seconds: Float, reduced: Boolean = true): SkinSpin.State {
        var s = s0; var t = 0.0
        repeat((seconds * 60).toInt()) { t += 1 / 60.0; s = SkinSpin.step(s, 1 / 60f, t.toFloat(), t, reduced) }
        return s
    }

    @Test fun flickSpinsThenSettlesFacingFront() {
        val s = run(SkinSpin.State(SkinSpin.REST_YAW, 20f, SkinSpin.release(600f)), 8f)
        assertEquals(0f, s.spin, 0f)
        val off = ((s.yaw - SkinSpin.REST_YAW) % 360f + 360f) % 360f
        assertTrue("yaw $off", off < 1f || off > 359f)
        assertEquals(SkinSpin.REST_PITCH, s.pitch, 0.5f)
        assertTrue(s.yaw > SkinSpin.REST_YAW + 100f) // it really turned
    }

    @Test fun slowReleaseAndHugeFlicks() {
        assertEquals(0f, SkinSpin.release(30f), 0f)
        assertEquals(SkinSpin.MAX_SPIN, SkinSpin.release(99999f), 0f)
        assertEquals(-SkinSpin.MAX_SPIN, SkinSpin.release(-99999f), 0f)
    }

    @Test fun swayOnlyWithMotion() {
        val still = run(SkinSpin.State(SkinSpin.REST_YAW, SkinSpin.REST_PITCH, 0f), 6f, reduced = true)
        assertEquals(SkinSpin.REST_YAW, still.yaw, 0.01f)
        val moving = run(SkinSpin.State(SkinSpin.REST_YAW, SkinSpin.REST_PITCH, 0f), 6f, reduced = false)
        assertTrue(abs(moving.yaw - SkinSpin.REST_YAW) < 8f)
    }

    @Test fun turnsRoundWhenTheRestIsBehind() {
        var s = SkinSpin.State(SkinSpin.REST_YAW, SkinSpin.REST_PITCH, 0f); var t = 5.0
        repeat(240) { t += 1 / 60.0; s = SkinSpin.step(s, 1 / 60f, 5f, t, true, SkinSpin.REST_YAW + 158f) }
        assertEquals(SkinSpin.REST_YAW + 158f, s.yaw, 0.5f)
    }
}
