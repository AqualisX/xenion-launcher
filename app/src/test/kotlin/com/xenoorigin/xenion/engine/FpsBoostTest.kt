package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.shared.BoostSteps
import com.xenoorigin.xenion.shared.BoostSteps.Draw
import com.xenoorigin.xenion.shared.CrowdPick
import com.xenoorigin.xenion.shared.HeapWatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FpsBoostTest {
    private val own = Draw(10, 1.0, 0)

    /** Plays [seconds], with [fps] worked out from what is drawn; gives every change. */
    private fun play(b: BoostSteps, from: Draw, seconds: Int, start: Long = 100_000, target: Int = 45, tight: Boolean = false, coarse: Boolean = false, mine: Draw = own, fps: (Draw) -> Int): List<Draw> {
        var now = from; val out = ArrayList<Draw>()
        repeat(seconds) { s -> b.second(now, mine, fps(now), target, tight, coarse, start + s * 1000L)?.let { now = it; out += it } }
        return out
    }

    @Test fun slowShortensTheViewThenThingsThenTheViewAgain() {
        assertEquals(listOf(Draw(8, 1.0, 0), Draw(6, 1.0, 0), Draw(6, .75, 0), Draw(6, .5, 0), Draw(5, .5, 0), Draw(4, .5, 0)), play(BoostSteps(), own, 60) { 20 })
    }

    @Test fun thePictureGetsCoarserOnlyWhenAllowedAndLast() {
        val floor = Draw(4, .5, 0)
        assertTrue(play(BoostSteps(), floor, 30) { 20 }.isEmpty())
        assertEquals(listOf(1, 2, 3), play(BoostSteps(), floor, 60, coarse = true) { 20 }.map { it.coarse })
        assertEquals("switched off: sharp again", Draw(4, .5, 0), play(BoostSteps(), Draw(4, .5, 2), 10) { 20 }.first())
    }

    @Test fun aSmallerChoiceIsNeverRaised() {
        val small = Draw(6, .75, 0)
        assertTrue(play(BoostSteps(), small, 120, mine = small) { 60 }.isEmpty())
        assertTrue(play(BoostSteps(), Draw(5, .5, 0), 300, mine = small) { 60 }.all { it.view <= 6 && it.things <= .75 })
    }

    @Test fun fastBringsEverythingBack() = assertEquals(own, play(BoostSteps(), Draw(4, .5, 2), 400, coarse = true) { 60 }.last())

    @Test fun itStopsHuntingAroundTheLimit() {
        // 7 chunks is too much for this phone, 6 is fine: it may try again, but less and less often
        val tries = play(BoostSteps(), Draw(6, 1.0, 0), 600) { if (it.view >= 7) 30 else 55 }.count { it.view == 7 }
        assertTrue("$tries tries in ten minutes", tries in 2..9)
    }

    @Test fun inBetweenNothingHappens() = assertTrue(play(BoostSteps(), own, 120) { 41 }.isEmpty())

    @Test fun fullMemoryShortensTheViewEvenWhenFastAndHoldsIt() {
        val b = BoostSteps()
        assertEquals(listOf(8, 6, 4), play(b, own, 15, tight = true) { 60 }.map { it.view })
        assertNull("no step up right after", b.second(Draw(4, 1.0, 0), own, 60, 45, false, false, 130_000))
    }

    @Test fun heapCountsOnlyWhatStaysAfterACleanUp() {
        val h = HeapWatch()
        // up to 95% and back down to 50% at every clean-up: fine
        assertFalse((0 until 60).any { h.second(50.0 + it % 10 * 5, 100.0) })
        h.reset()
        assertTrue((0 until 30).map { h.second(92.0 + it % 5, 100.0) }.last())
    }

    private fun pick(c: CrowdPick, n: Int, most: Int = CrowdPick.EVERYONE, far: (Int) -> Double = { 5.0 + it }) = c.also { it.pick(IntArray(n) { i -> i }, DoubleArray(n, far), n, most) }

    @Test fun aFewPlayersStayWhole() {
        val c = pick(CrowdPick(), 13)
        assertFalse(c.crowd()); assertFalse((0 until 13).any { c.plain(it) || c.left(it) })
    }

    @Test fun inACrowdTheNearestStayWholeAndTheRestArePlain() {
        val c = pick(CrowdPick(), 60) { 20.0 + it }
        assertTrue(c.crowd())
        assertEquals((8 until 60).toList(), (0 until 60).filter { c.plain(it) })
        assertFalse((0 until 60).any { c.left(it) })
    }

    @Test fun nobodyCloseIsPlainOrLeftOut() {
        val c = pick(CrowdPick(), 60, most = 10) { 1.0 + it * .1 }
        assertFalse((0 until 60).any { c.plain(it) || c.left(it) })
    }

    @Test fun pastTheNumberTheFurthestAreLeftOut() {
        val c = pick(CrowdPick(), 60, most = 30) { 20.0 + it }
        assertEquals((30 until 60).toList(), (0 until 60).filter { c.left(it) })
    }

    @Test fun aCrowdEndsLaterThanItStartsAndNobodyFlickers() {
        val c = pick(CrowdPick(), 14)
        assertTrue(c.crowd()); assertTrue(pick(c, 11).crowd()); assertFalse(pick(c, 9).crowd())
        pick(c, 20) { 20.0 + it }
        // number 8 steps half a block closer than number 7: number 7 keeps its clothes
        pick(c, 20) { if (it == 8) 26.5 else 20.0 + it }
        assertFalse(c.plain(7)); assertTrue(c.plain(8))
    }

    private fun poses(distance: Double, fps: Int = 60): Int {
        var last = 0L; var n = 0
        for (f in 0 until fps) { val now = 1_000_000L + f * 1000L / fps; if (com.xenoorigin.xenion.shared.FarPace.due(7, distance * distance, last, now)) { last = now; n++ } }
        return n
    }

    @Test fun mobsFarOffMoveInFewerSteps() {
        assertEquals("close by nothing changes", 60, poses(10.0))
        assertTrue("${poses(24.0)}", poses(24.0) in 14..18); assertTrue("${poses(40.0)}", poses(40.0) in 7..10)
        assertEquals("a slow game gains no extra steps", 10, poses(24.0, fps = 10))
    }

    /** Otherwise every mob would be worked out in the same frame, and that frame would stutter. */
    @Test fun theyDontAllMoveInTheSameFrame() {
        val last = LongArray(100) { 1_000_000L }
        val most = (1..120).maxOf { f -> val now = 1_000_000L + f * 16; (0 until 100).count { id -> com.xenoorigin.xenion.shared.FarPace.due(id, 1600.0, last[id], now).also { if (it) last[id] = now } } }
        assertTrue("$most of 100 at once", most < 40)
    }
}
