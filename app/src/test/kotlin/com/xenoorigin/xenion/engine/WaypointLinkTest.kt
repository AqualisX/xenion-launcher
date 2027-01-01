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
        assertEquals(5, m.split(' ').size)
        assertEquals("wp at -120 64 300 ff5555 Mine chest", WaypointLink.at(-120, 64, 300, 0xFF5555, "Mine", "chest"))
        assertNull(WaypointLink.at(40_000_000, 0, 0, 0, "x"))
        assertNull(WaypointLink.rename(3, "   "))
        // a blank name must not leave a trailing space (the mod splits on spaces)
        assertEquals("wp here 3aa8ff - pin", WaypointLink.here(0x3AA8FF, ""))
        assertEquals("wp look 3aa8ff - pin", WaypointLink.look(0x3AA8FF, "  "))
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

    @Test fun iconsAndTheWayYouLook() {
        val r = WaypointLink.parse("wps W minecraft:overworld 0 64 0 90\n1 a 100 64 0 3aa8ff 1 0 minecraft:overworld 100 chest\n2 b 0 64 -5000 3aa8ff 1 1 minecraft:overworld 5000 nope")!!
        assertEquals(90f, r.yaw, 0f) // 90 = you look west
        assertEquals("chest", r.points[0].icon)
        assertEquals("death", r.points[1].icon)
        assertEquals("east is behind you", 180f, kotlin.math.abs(WaypointLink.turn(r, r.points[0])), 0.1f)
        assertEquals("north is to your right", 90f, WaypointLink.turn(r, r.points[1]), 0.1f)
        val (x, y) = WaypointLink.onMap(r, r.points[0]); assertTrue(x > 0.3f && x < 1f); assertEquals(0f, y, 0.01f)
        val (fx, fy) = WaypointLink.onMap(r, r.points[1]); assertEquals(0f, fx, 0.01f); assertEquals("far points stay on the map", -1f, fy, 0.001f)
        // a launcher newer than the mod in an old world: no icons, no way you look
        assertEquals("pin", WaypointLink.parse("wps W minecraft:overworld 0 64 0\n1 a 1 64 0 3aa8ff 1 0 minecraft:overworld 1")!!.points[0].icon)
    }

    @Test fun theGameHasTheSameIcons() {
        val mod = java.io.File("../client-mod/src/main/java/com/xenoorigin/xenion/client/Waypoints.java").readText()
        val theirs = Regex("ICONS = List.of\\(([^)]*)\\)").find(mod)!!.groupValues[1].split(',').map { it.trim().trim('"') }
        assertEquals(theirs, WaypointIcons.SHAPES.keys.toList())
        assertEquals(14, WaypointLink.ICONS.size)
    }

    @Test fun labelsNeverCoverEachOther() {
        val rnd = java.util.Random(3)
        repeat(400) {
            val labels = List(8) { _ -> val x = 60 + rnd.nextFloat() * 300; val y = 40 + rnd.nextFloat() * 120; com.xenoorigin.xenion.shared.LabelLayout.Label(x - 40, x + 40, x - 8, x + 8, y, 16f, rnd.nextBoolean()) }
            com.xenoorigin.xenion.shared.LabelLayout.place(labels, 4f, 236f)
            assertTrue("the first one always has its name", labels[0].wide && labels[0].dy == 0f)
            for (i in labels.indices) for (j in 0 until i) {
                val a = labels[i]; val b = labels[j]
                val ax0 = if (a.wide) a.wide0 else a.small0; val ax1 = if (a.wide) a.wide1 else a.small1
                val bx0 = if (b.wide) b.wide0 else b.small0; val bx1 = if (b.wide) b.wide1 else b.small1
                assertTrue("$i over $j", ax1 <= bx0 || bx1 <= ax0 || a.top + a.dy + 16 <= b.top + b.dy || b.top + b.dy + 16 <= a.top + a.dy)
            }
        }
    }
}
