package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.quick.QuickTarget
import com.xenoorigin.xenion.quick.ServerEntry
import com.xenoorigin.xenion.quick.WorldEntry
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.Sky
import com.xenoorigin.xenion.ui.world.WorldLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which worlds and servers are shown, in what order, and what they look like. */
class WorldChoiceTest {
    private val worlds = listOf(
        WorldEntry("b", "Birch valley", 5_000, "1.21.11"), WorldEntry("a", "apple farm", 9_000, "1.21.11"), WorldEntry("c", "Castle", 1_000, "1.21.4"),
    )

    @Test fun lastPlayedFirstOrByName() {
        assertEquals(listOf("a", "b", "c"), WorldChoice.worlds(worlds, "", byName = false).map { it.world!!.folder })
        assertEquals(listOf("apple farm", "Birch valley", "Castle"), WorldChoice.worlds(worlds, "", byName = true).map { it.name })
    }

    @Test fun findingLooksAtNamesAndAddresses() {
        assertEquals(listOf("Birch valley"), WorldChoice.worlds(worlds, " VALL ", byName = false).map { it.name })
        val servers = listOf(ServerEntry("Home", "10.0.0.5"), ServerEntry("Friends", "play.example.net"))
        assertEquals(listOf("Friends"), WorldChoice.servers(servers, emptyList(), "example").map { it.name })
    }

    @Test fun findingDoesNotChangeAWorldsLook() {
        val all = WorldChoice.worlds(worlds, "", byName = false).associate { it.name to it.look }
        assertEquals(all["Castle"], WorldChoice.worlds(worlds, "cas", byName = true).single().look)
    }

    @Test fun serversYouWentToComeFirstAndDoublesAreOne() {
        val servers = listOf(ServerEntry("A", "a.net"), ServerEntry("B", "b.net"), ServerEntry("C", "c.net"), ServerEntry("A again", "a.net"))
        val went = listOf(QuickTarget.World("b"), QuickTarget.Server("c.net"), QuickTarget.Server("gone.net"))
        assertEquals(listOf("C", "A", "B"), WorldChoice.servers(servers, went, "").map { it.name })
    }

    @Test fun theIslandsTakeTurnsAndStayTheSame() {
        val ids = (1..10).map { "w$it" }
        val a = WorldChoice.looks(ids)
        assertEquals("the order doesn't matter", a, WorldChoice.looks(ids.reversed()))
        assertEquals("each island twice before any comes a third time", setOf(2), a.values.groupingBy { it.island }.eachCount().values.toSet())
        assertEquals(1, WorldChoice.looks(listOf("one", "one")).size)
    }

    @Test fun theSkyIsTheOneInTheWorld() {
        assertEquals(listOf(Sky.MORNING, Sky.DAY, Sky.SUNSET, Sky.NIGHT, Sky.MORNING), listOf(0L, 6_000, 12_500, 18_000, 23_500).map(WorldChoice::skyAt))
        assertEquals("whatever day it is", Sky.NIGHT, WorldChoice.skyAt(24_000L * 318 + 18_000))
        val night = WorldChoice.worlds(listOf(WorldEntry("a", "A", 1, null, clock = 42_000)), "", byName = false).single()
        assertEquals(Sky.NIGHT, night.look.sky); assertEquals(1L, night.world!!.day)
    }

    @Test fun everyLookHasItsPicture() {
        for (i in Island.entries) for (s in Sky.entries.filter { it != Sky.AUTO }) assertTrue("$i $s", java.io.File("src/main/assets/" + WorldLook(i, s).picture).length() > 10_000)
    }
}
