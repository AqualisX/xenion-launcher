package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Small pictures: each point is the mean of what it covers (see Art.shrink). */
class ShrinkTest {
    private val red = 0xFFFF0000.toInt(); private val blue = 0xFF0000FF.toInt()

    @Test fun everyPointCounts() = assertEquals(0xFF800080.toInt(), Art.shrink(intArrayOf(red, blue, blue, red), 2, 2, 1, 1)[0])

    @Test fun seeThroughPointsDontTintTheEdge() = assertEquals(0x80FF0000.toInt(), Art.shrink(intArrayOf(red, 0x00FFFFFF), 2, 1, 1, 1)[0])

    @Test fun sizesThatDontDivideEvenly() {
        val out = Art.shrink(IntArray(7 * 5) { red }, 7, 5, 3, 2)
        assertEquals(6, out.size); assertEquals(setOf(red), out.toSet())
    }
}
