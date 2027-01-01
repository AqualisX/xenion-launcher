package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockLayoutTest {
    @Test fun defaultsAreOnScreen() {
        DockLayout.KEYS.forEach { k ->
            val s = DockLayout.default(k)
            assertTrue("$k x", s.x in 0f..1f)
            assertTrue("$k y", s.y in 0f..1f)
            assertEquals(DockLayout.DEFAULT_SIZE, s.size)
        }
        assertTrue("the Fenix button is nearest the edge", DockLayout.default("menu").x > DockLayout.default("zoom").x)
    }

    @Test fun savesAndReadsBack() {
        val layout = DockLayout.KEYS.associateWith { DockLayout.default(it) }.toMutableMap()
        layout["zoom"] = DockLayout.Slot(0.25f, 0.5f, 80)
        val back = DockLayout.decode(DockLayout.encode(layout))
        assertEquals(DockLayout.Slot(0.25f, 0.5f, 80), back["zoom"])
        assertEquals(DockLayout.default("menu"), back["menu"])
    }

    @Test fun brokenOrUnknownPartsAreSkippedAndValuesKeptInRange() {
        val m = DockLayout.decode("zoom=2,-1,500;nope=0.1,0.1,40;menu=abc;emote=0.5,0.5")
        assertEquals(DockLayout.Slot(1f, 0f, DockLayout.MAX_SIZE), m["zoom"])
        assertEquals(DockLayout.default("menu"), m["menu"])
        assertEquals(DockLayout.default("emote"), m["emote"])
        assertTrue("nope" !in m)
        assertEquals(DockLayout.KEYS.toSet(), DockLayout.decode(null).keys)
    }

    @Test fun pixelsAndFractionsRoundTrip() {
        val s = DockLayout.Slot(0.3f, 0.7f, 48)
        val (x, y) = DockLayout.toPx(s, 2000, 1000, 120)
        assertEquals(0.3f * (2000 - 120), x, 0.01f)
        assertEquals(0.7f * (1000 - 120), y, 0.01f)
        val back = DockLayout.fromPx(x, y, 2000, 1000, 120, 48)
        assertEquals(s.x, back.x, 0.001f); assertEquals(s.y, back.y, 0.001f)
    }
}
