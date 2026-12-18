package com.xenoorigin.xenion.cloud

import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityTextTest {
    private val private = "A private server"

    @Test fun lanAndIpAddressesArePrivate() {
        listOf("192.168.1.5:25565", "10.0.0.2", "[::1]", "[2001:db8::1]:25565", "2001:db8::1", "localhost", "LOCALHOST:25565",
            "myhome.local", "box.lan", "nas", "127.0.0.1").forEach { assertEquals(it, private, ActivityText.server(it)) }
    }

    @Test fun publicHostsKeepJustTheHost() {
        assertEquals("play.example.net", ActivityText.server("Play.Example.net:25565"))
        assertEquals("mc.example.org", ActivityText.server(" mc.example.org "))
    }

    @Test fun nothingIsSingleplayer() {
        assertEquals("Singleplayer", ActivityText.server(null))
        assertEquals("Singleplayer", ActivityText.server("-"))
        assertEquals("Singleplayer", ActivityText.server(""))
    }

    @Test fun oddTextIsPrivate() = assertEquals(private, ActivityText.server("bad host!.com"))

    @Test fun lines() {
        fun f(online: Boolean, v: String?, s: String?) = Friend("id", "Kim", "tide", "friend", online, v, s)
        assertEquals("Playing 1.21.11 on play.example.net", ActivityText.line(f(true, "1.21.11", "play.example.net")))
        assertEquals("Playing 1.21.11 · Singleplayer", ActivityText.line(f(true, "1.21.11", "Singleplayer")))
        assertEquals("Playing 1.21.11 on a private server", ActivityText.line(f(true, "1.21.11", "A private server")))
        assertEquals("Playing 1.21.11", ActivityText.line(f(true, "1.21.11", null)))
        assertEquals("Online", ActivityText.line(f(true, null, null)))
        assertEquals("Offline", ActivityText.line(f(false, null, null)))
        assertEquals("Wants to be friends", ActivityText.line(Friend("id", "Kim", "tide", "incoming", false, null, null)))
        assertEquals("Request sent", ActivityText.line(Friend("id", "Kim", "tide", "outgoing", false, null, null)))
    }
}
