package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerModesTest {
    /** A mode with a server of its own, as one will look when there is one. */
    private val smp = ServerModes.AQUALIS.copy(id = "smp", name = "Test SMP", accent = Accent.RED, address = "mc.example.org")

    @Test fun saved_gone_or_unknown_falls_back() {
        for (id in listOf("demo", "nope", null)) assertEquals("aqualis", ServerModes.pick(id).id)
    }

    @Test fun accent_follows_mode_then_player() {
        assertEquals(Accent.RED, ServerModes.accent(smp, Accent.GREEN))
        assertEquals(Accent.GREEN, ServerModes.accent(ServerModes.AQUALIS, Accent.GREEN))
        assertNull(ServerModes.accent(ServerModes.AQUALIS, null))
    }

    @Test fun no_address_means_plain_play() {
        assertNull(ServerModes.joinAddress(ServerModes.AQUALIS))
        assertEquals("Play", ServerModes.playLabel(ServerModes.AQUALIS))
    }

    @Test fun address_mode_label_and_join() {
        assertEquals("Play on Test SMP", ServerModes.playLabel(smp))
        assertEquals("mc.example.org", ServerModes.joinAddress(smp))
    }

    @Test fun bad_address_is_dropped() {
        val m = smp.copy(address = "a.b --demo")
        assertNull(ServerModes.joinAddress(m))
        assertEquals("Play", ServerModes.playLabel(m))
    }

    @Test fun aGameLaunchesOnlyWhenTheModeHasNoServer() {
        assertEquals("Launch", ServerModes.launchLabel(ServerModes.AQUALIS))
        assertEquals("Play on Test SMP", ServerModes.launchLabel(ServerModes.AQUALIS.copy(name = "Test SMP", address = "smp.example.net")))
    }
}
