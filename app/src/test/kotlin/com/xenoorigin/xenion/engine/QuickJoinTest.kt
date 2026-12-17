package com.xenoorigin.xenion.engine

import net.kdt.pojavlaunch.QuickJoin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class QuickJoinTest {
    @Test fun plain_host_and_port_are_valid() {
        assertTrue(QuickJoin.valid("play.example.net"))
        assertTrue(QuickJoin.valid("10.0.0.5:25565"))
    }

    @Test fun bad_addresses_are_refused() {
        listOf(null, "", "a b", "a.b --demo", "-x.net", "host:0", "host:65536", "host:", "h_st.net", "a".repeat(254))
            .forEach { assertFalse(it.toString(), QuickJoin.valid(it)) }
    }

    /** IPv6 the way the game reads it (Guava HostAndPort): [addr], [addr]:port, or a bare address. */
    @Test fun ipv6_addresses_are_valid() {
        listOf("[2001:db8::1]", "[2001:db8::1]:25565", "2001:db8::1", "[::1]:25570", "::1", "::ffff:10.0.0.5",
            "[fe80::1]", "2001:DB8:0:0:0:0:0:1", "[1:2:3:4:5:6:7:8]:1")
            .forEach { assertTrue(it, QuickJoin.valid(it)) }
    }

    @Test fun bad_ipv6_addresses_are_refused() {
        listOf("[2001:db8::1", "[2001:db8::1]x", "[]", "[2001:db8::1]:0", "[2001:db8::1]:65536", "[2001:db8::1]:",
            "2001:db8:::1", "1::2::3", "1:2:3:4:5:6:7:8:9", "[g::1]", "[2001:db8::1%eth0]", "[host.net]:25565",
            "[::1] --demo", "12345::1", "::1.2.3", "::256.1.1.1", "[[::1]]", ":::")
            .forEach { assertFalse(it, QuickJoin.valid(it)) }
    }

    @Test fun ipv6_literal_check() {
        assertTrue(QuickJoin.isIpv6("2001:db8::1"))
        assertFalse(QuickJoin.isIpv6("10.0.0.5"))
        assertFalse(QuickJoin.isIpv6("mc.example.net"))
    }

    @Test fun args_are_the_two_items() {
        assertArrayEquals(arrayOf("--quickPlayMultiplayer", "mc.example.org:25566"), QuickJoin.args("mc.example.org:25566"))
        assertArrayEquals(arrayOf("--quickPlayMultiplayer", "[2001:db8::1]:25566"), QuickJoin.args("[2001:db8::1]:25566"))
    }

    @Test fun no_or_bad_address_adds_nothing() {
        assertEquals(0, QuickJoin.args(null).size)
        assertEquals(0, QuickJoin.args("x y").size)
    }

    @Test fun world_names_follow_the_rule() {
        listOf("New World", "โลกของฉัน", "a", "x".repeat(255)).forEach { assertTrue(it, QuickJoin.validWorld(it)) }
        listOf(null, "", ".", "..", "-x", "a/b", "a\\b", "a\u0000", "a\nb", "a\u007Fb", "x".repeat(256))
            .forEach { assertFalse(it.toString(), QuickJoin.validWorld(it)) }
    }

    private fun gameDir(): File = Files.createTempDirectory("qj").toFile()
    private fun makeWorld(dir: File, name: String) = File(dir, "saves/$name").also { it.mkdirs(); File(it, "level.dat").writeBytes(byteArrayOf(1)) }

    @Test fun world_args_need_the_level_dat() {
        val dir = gameDir()
        assertEquals(0, QuickJoin.worldArgs("My World", dir).size)
        File(dir, "saves/My World").mkdirs()
        assertEquals(0, QuickJoin.worldArgs("My World", dir).size)
        makeWorld(dir, "My World")
        assertArrayEquals(arrayOf("--quickPlaySingleplayer", "My World"), QuickJoin.worldArgs("My World", dir))
        assertEquals(0, QuickJoin.worldArgs("..", dir).size)
        assertEquals(0, QuickJoin.worldArgs("My World", null).size)
    }

    @Test fun server_wins_over_world() {
        val dir = gameDir(); makeWorld(dir, "My World")
        assertArrayEquals(arrayOf("--quickPlayMultiplayer", "mc.example.org"), QuickJoin.launchArgs("mc.example.org", "My World", dir))
        assertArrayEquals(arrayOf("--quickPlaySingleplayer", "My World"), QuickJoin.launchArgs("bad host", "My World", dir))
        assertEquals(0, QuickJoin.launchArgs(null, null, dir).size)
        assertEquals(0, QuickJoin.launchArgs(null, "Gone", dir).size)
    }
}
