package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.quick.QuickTarget
import com.xenoorigin.xenion.quick.ServerEntry
import com.xenoorigin.xenion.quick.WorldEntry
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which worlds and servers are shown, in what order, on which page. */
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

    @Test fun sixToAPage() {
        assertEquals(1, WorldChoice.pages(0)); assertEquals(1, WorldChoice.pages(6)); assertEquals(2, WorldChoice.pages(7))
        val many = WorldChoice.worlds((1..14).map { WorldEntry("w$it", "World $it", it.toLong(), null) }, "", byName = false)
        assertEquals(listOf("w8", "w7", "w6", "w5", "w4", "w3"), WorldChoice.page(many, 1).map { it.world!!.folder })
        assertEquals(1, WorldChoice.pageOf(many, QuickTarget.World("w5"))); assertEquals(2, WorldChoice.pageOf(many, QuickTarget.World("w1")))
        assertEquals("one that is gone", 0, WorldChoice.pageOf(many, QuickTarget.World("x")))
        assertEquals("a page that is gone", 2, WorldChoice.page(many, 9).size)
    }
}
