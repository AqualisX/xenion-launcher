package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaypointLinkTest {
    @Test fun messagesHaveNoSpacesInNames() {
        val m = WaypointLink.here(0x3AA8FF, "บ้าน ของฉัน")
        assertTrue(m, m.startsWith("wp here 3aa8ff "))
        assertEquals(4, m.split(' ').size)
        assertEquals("wp at -120 64 300 ff5555 Mine", WaypointLink.at(-120, 64, 300, 0xFF5555, "Mine"))
        assertNull(WaypointLink.at(40_000_000, 0, 0, 0, "x"))
        assertNull(WaypointLink.rename(3, "   "))
        // a blank name must not leave a trailing space (the mod splits on spaces)
        assertEquals("wp here 3aa8ff -", WaypointLink.here(0x3AA8FF, ""))
        assertEquals("wp look 3aa8ff -", WaypointLink.look(0x3AA8FF, "  "))
        assertEquals("wp del 7", WaypointLink.delete(7))
        assertEquals("wp on 2 0", WaypointLink.on(2, false))
    }

    @Test fun namesAreCleaned() {
        assertEquals("ab", WaypointLink.cleanName("a\u0000b\n"))
        assertEquals(32, WaypointLink.cleanName("x".repeat(50)).length)
    }

    @Test fun reportIsParsed() {
        val name = WaypointLink.enc("บ้าน ของฉัน")
        val packet = "wps My+World minecraft:overworld 10 70 -5\n" +
            "1 $name 12 64 -9 3aa8ff 1 0 minecraft:overworld 7\n" +
            "2 Death 0 30 0 ff5555 0 1 minecraft:the_nether -1\n" +
            "bad line\n" +
            "3 x 1 2 3 zzzzzz 1 0 minecraft:overworld 4"
        val r = WaypointLink.parse(packet)!!
        assertEquals("My World", r.world)
        assertEquals(10, r.x); assertEquals(-5, r.z)
        assertEquals(2, r.points.size)
        assertEquals("บ้าน ของฉัน", r.points[0].name)
        assertEquals(0x3AA8FF, r.points[0].color)
        assertTrue(r.points[1].death); assertFalse(r.points[1].on)
        assertEquals("Nether", WaypointLink.dimName(r.points[1].dim))
        assertNull(WaypointLink.parse("hud fps,0,0,0,0,1"))
        assertEquals("1.2 km", WaypointLink.distance(1234))
        assertEquals("80 m", WaypointLink.distance(80))
    }

    @Test fun waypointSettingsAreValid() {
        assertTrue(ClientTools.valid("waypoints", "1"))
        assertTrue(ClientTools.valid("wp_beam", "off"))
        assertFalse(ClientTools.valid("wp_beam", "maybe"))
    }
}
