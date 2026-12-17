package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerModesTest {
    @Test fun demo_only_with_test_versions() {
        assertEquals(listOf("aqualis"), ServerModes.offered(false).map { it.id })
        assertEquals(listOf("aqualis", "demo"), ServerModes.offered(true).map { it.id })
    }

    @Test fun saved_hidden_or_unknown_falls_back() {
        assertEquals("aqualis", ServerModes.pick("demo", false).id)
        assertEquals("aqualis", ServerModes.pick("nope", true).id)
        assertEquals("aqualis", ServerModes.pick(null, true).id)
        assertEquals("demo", ServerModes.pick("demo", true).id)
    }

    @Test fun accent_follows_mode_then_player() {
        assertEquals(Accent.RED, ServerModes.accent(ServerModes.DEMO, Accent.GREEN))
        assertEquals(Accent.GREEN, ServerModes.accent(ServerModes.AQUALIS, Accent.GREEN))
        assertNull(ServerModes.accent(ServerModes.AQUALIS, null))
    }

    @Test fun no_address_means_plain_play() {
        assertNull(ServerModes.joinAddress(ServerModes.DEMO))
        assertEquals("Play", ServerModes.playLabel(ServerModes.DEMO))
    }

    @Test fun address_mode_label_and_join() {
        val m = ServerModes.DEMO.copy(name = "Test SMP", address = "mc.example.org")
        assertEquals("Play on Test SMP", ServerModes.playLabel(m))
        assertEquals("mc.example.org", ServerModes.joinAddress(m))
    }

    @Test fun bad_address_is_dropped() {
        val m = ServerModes.DEMO.copy(address = "a.b --demo")
        assertNull(ServerModes.joinAddress(m))
        assertEquals("Play", ServerModes.playLabel(m))
    }

    @Test fun play_label_names_the_place() {
        assertEquals("Play · My World", ServerModes.playLabel(ServerModes.AQUALIS, "My World"))
        assertEquals("Play", ServerModes.playLabel(ServerModes.AQUALIS, null))
        val m = ServerModes.DEMO.copy(name = "Test SMP", address = "mc.example.org")
        assertEquals("Play on Test SMP", ServerModes.playLabel(m, "My World"))
    }
}
