package com.xenoorigin.xenion.engine

import net.kdt.pojavlaunch.QuickJoin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickJoinTest {
    @Test fun plain_host_and_port_are_valid() {
        assertTrue(QuickJoin.valid("play.example.net"))
        assertTrue(QuickJoin.valid("10.0.0.5:25565"))
    }

    @Test fun bad_addresses_are_refused() {
        listOf(null, "", "a b", "a.b --demo", "-x.net", "host:0", "host:65536", "host:", "h_st.net", "a".repeat(254))
            .forEach { assertFalse(it.toString(), QuickJoin.valid(it)) }
    }

    @Test fun args_are_the_two_items() {
        assertArrayEquals(arrayOf("--quickPlayMultiplayer", "mc.example.org:25566"), QuickJoin.args("mc.example.org:25566"))
    }

    @Test fun no_or_bad_address_adds_nothing() {
        assertEquals(0, QuickJoin.args(null).size)
        assertEquals(0, QuickJoin.args("x y").size)
    }
}
