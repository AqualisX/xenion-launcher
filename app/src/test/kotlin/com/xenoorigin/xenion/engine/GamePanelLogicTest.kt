package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamePanelLogicTest {
    @Test fun presetsMatchTheirOwnValues() {
        Preset.entries.forEach { assertEquals(it, Preset.matching(it.resolution, it.sustained)) }
    }

    @Test fun otherValuesAreCustom() {
        assertNull(Preset.matching(60, true))
    }

    @Test fun batteryIsLowestAndMaxIsFull() {
        assertTrue(Preset.BATTERY.resolution < Preset.BALANCED.resolution)
        assertEquals(100, Preset.MAX.resolution)
        assertFalse(Preset.MAX.sustained)
    }

    @Test fun thermalWarnsFromSevere() {
        assertFalse(Thermal.warn(2)) // moderate
        assertTrue(Thermal.warn(3)) // severe
        assertEquals("Cool", Thermal.label(0))
        assertEquals("Hot", Thermal.label(3))
        assertEquals("Unknown", Thermal.label(-1))
    }

    @Test fun statsLineSkipsMissingParts() {
        assertEquals("RAM 1.2 / 3.4 GB · 38°C · 72%", Stats.line(1229, 3488, 38.4f, 72))
        assertEquals("RAM 0.5 / 3.4 GB", Stats.line(512, 3488, null, null))
        assertEquals("57 FPS (low 36) · RAM 0.5 / 3.4 GB", Stats.line(512, 3488, null, null, Stats.fps("57 36 1000\n", 2000)))
        assertEquals(null, Stats.fps("57 36 1000", 9000))
        assertEquals(null, Stats.fps("57 36", 2000))
        assertEquals(null, Stats.fps("garbage", 2000))
        assertEquals(null, Stats.fps(null, 2000))
    }
}
