package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How finely and how often the 3D world is drawn, chosen by what the phone manages. */
class FramePaceTest {
    private fun FramePace.many(n: Int, ms: Float) = repeat(n) { took(ms) }
    /** A phone that needs [full] ms for a whole-size picture; what the pace settles on. */
    private fun settle(p: FramePace, full: Float, looks: Int = 200): FramePace.Level { repeat(looks) { p.took(full * p.now.scale * p.now.scale) }; return p.now }

    @Test fun aFastPhoneGetsTheBestPicture() = assertEquals(FramePace.LEVELS.first(), settle(FramePace(1), 3f))

    @Test fun aSlowPhoneGetsLessUntilItKeepsUp() {
        for (full in listOf(14f, 25f, 45f)) {
            val l = settle(FramePace(1), full)
            assertTrue("$full ms: ${l.scale} every ${l.gapMs}", full * l.scale * l.scale < l.gapMs * 0.6f)
        }
        assertEquals("the least there is", FramePace.LEVELS.last(), settle(FramePace(1), 400f))
    }

    @Test fun oneSlowPictureChangesNothing() {
        val p = FramePace(1); p.many(5, 4f); p.took(90f); p.many(2, 6f)
        assertEquals(FramePace.LEVELS[1], p.now)
    }

    /** Going up and down again and again would show as a picture that keeps changing its sharpness. */
    @Test fun itDoesNotSwingBackAndForth() {
        for (full in 4..60) {
            val p = FramePace(1); var changes = 0; var was = p.now
            repeat(3000) { p.took(full * p.now.scale * p.now.scale); if (p.now != was) { changes++; was = p.now } }
            assertTrue("$full ms: $changes changes", changes <= FramePace.LEVELS.size + 1)
        }
    }

    @Test fun whatItFoundIsKeptForNextTime() {
        var kept = -1
        val p = FramePace(1) { kept = it }
        settle(p, 400f)
        assertEquals(FramePace.LEVELS.lastIndex, kept)
        assertEquals(FramePace.LEVELS.last(), FramePace(kept).now)
        assertEquals("a number from somewhere else is put right", FramePace.LEVELS.last(), FramePace(99).now)
    }

    @Test fun savingPowerAndTheSimpleWorldDrawLessOften() {
        val p = FramePace(0)
        assertEquals(16L, p.gap(flying = false))
        p.easy = true
        assertEquals(33L, p.gap(flying = false))
        assertTrue(p.scale() <= 0.7f)
        assertEquals("a flight stays smooth", 16L, p.gap(flying = true))
    }

    /** Never more than about 60 a second, whatever the screen can show. */
    @Test fun aFlightIsNotDrawnFasterThanItNeedsToBe() { for (i in FramePace.LEVELS.indices) assertEquals(16L, FramePace(i).gap(flying = true)) }
}
