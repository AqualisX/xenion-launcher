package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactTest {
    private fun clean(s: String, names: List<String> = emptyList()) = LogRedact.clean(s, names)

    @Test fun serverAddressesAreHidden() {
        val out = clean("[12:00:01] [Render thread/INFO]: Connecting to play.example.net, 25565\n[12:00:02] Connecting to 192.168.1.20, 25565")
        assertFalse(out.contains("play.example.net")); assertFalse(out.contains("192.168.1.20"))
        assertTrue(out.contains("Connecting to <server>"))
    }

    @Test fun ipAddressesAnywhereAreHidden() {
        assertEquals("from <ip> and <ip>", clean("from 10.0.0.5 and 2001:db8::8a2e:370:7334"))
    }

    @Test fun chatIsHidden() {
        assertEquals("[12:00:03] [Render thread/INFO]: [CHAT] <hidden chat>", clean("[12:00:03] [Render thread/INFO]: [CHAT] <Steve> my address is 12 Main St"))
    }

    @Test fun filePathsLoseTheAppFolder() {
        val out = clean("Loading /storage/emulated/0/Android/data/com.xenoorigin.xenion/files/.minecraft/mods/a.jar and /data/user/0/com.xenoorigin.xenion/files/x")
        assertEquals("Loading <game folder>/.minecraft/mods/a.jar and <app folder>/x", out)
    }

    @Test fun tokensAndNamesAreHidden() {
        val out = clean("Setting user: Xeno_F1\ntoken eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0In0.c2lnbmF0dXJlXzEyMzQ1Njc4\nuuid 069a79f4-44e9-4726-a5be-fca90e38aaf5", listOf("Xeno_F1"))
        assertFalse(out.contains("Xeno_F1")); assertFalse(out.contains("eyJhbGci")); assertFalse(out.contains("069a79f4"))
        assertTrue(out.contains("Setting user: <player>"))
    }

    @Test fun ordinaryLinesStayAsTheyAre() {
        val s = "[12:00:00] [Render thread/INFO]: Backend library: LWJGL version 3.3.3\nLoaded 1470 recipes"
        assertEquals(s, clean(s))
    }
}
