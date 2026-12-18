package com.xenoorigin.xenion.engine

import net.kdt.pojavlaunch.customcontrols.keyboard.KeyPicks
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class KeyPicksTest {
    @Test fun addsInOrderUpToFour() {
        var p = intArrayOf(0, 0, 0, 0)
        for (k in listOf(65, 340, -3, 87, 83)) p = KeyPicks.toggle(p, k)
        assertArrayEquals(intArrayOf(65, 340, -3, 87), p)
    }

    @Test fun tappingAgainRemovesAndCloses() {
        val p = KeyPicks.toggle(intArrayOf(65, 340, -3, 0), 340)
        assertArrayEquals(intArrayOf(65, -3, 0, 0), p)
    }

    @Test fun orderOfAKeyIsOneBasedOrZero() {
        val p = intArrayOf(65, -3, 0, 0)
        assertEquals(2, KeyPicks.order(p, -3))
        assertEquals(0, KeyPicks.order(p, 87))
        assertEquals(0, KeyPicks.order(p, 0))
    }

    @Test fun clearEmptiesAll() {
        assertArrayEquals(intArrayOf(0, 0, 0, 0), KeyPicks.clear())
    }
}
