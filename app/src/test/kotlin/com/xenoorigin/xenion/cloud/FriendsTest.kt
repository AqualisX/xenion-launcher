package com.xenoorigin.xenion.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendsTest {
    private val a = "11111111-1111-1111-1111-111111111111"
    private val b = "22222222-2222-2222-2222-222222222222"
    private val c = "33333333-3333-3333-3333-333333333333"
    private val json = """[
        {"id":"$a","name":"Kim","banner":"aurora","state":"friend","online":true,"version":"1.21.11","server":"play.example.net"},
        {"id":"$b","name":"Lee","banner":"tide","state":"incoming","online":false,"version":null,"server":null},
        {"id":"$c","name":"New player","banner":"zzz","state":"outgoing","online":false,"version":null,"server":null},
        {"id":"not-a-uuid","name":"Bad","banner":"tide","state":"friend","online":true}
    ]"""

    @Test fun parsesTheList() {
        val l = Friends.parse(json)!!
        assertEquals(3, l.size)
        assertEquals(Friend(a, "Kim", "aurora", "friend", true, "1.21.11", "play.example.net"), l[0])
        assertEquals("incoming", l[1].state)
        assertEquals("tide", l[2].banner)
        assertNull(Friends.parse("not json"))
        assertEquals(emptyList<Friend>(), Friends.parse("[]"))
    }

    @Test fun newlyOnlineIsFriendsWhoCameOnline() {
        val l = Friends.parse(json)!!
        assertEquals(listOf("Kim"), Friends.newlyOnline(emptySet(), l))
        assertEquals(emptyList<String>(), Friends.newlyOnline(setOf(a), l))
    }

    @Test fun toastAtMostOncePerFriendEveryTenMinutes() {
        val g = Friends.ToastGate()
        assertTrue(g.allow("Kim", 0))
        assertFalse(g.allow("kim", 60_000))
        assertTrue(g.allow("Lee", 60_000))
        assertTrue(g.allow("Kim", 10 * 60_000L))
    }

    @Test fun whereFromTheGame() {
        val t = "abcdefabcdefabcdef12"
        assertEquals("play.example.net:25565", Friends.parseWhere("where $t play.example.net:25565", t))
        assertEquals("-", Friends.parseWhere("where $t -", t))
        assertNull(Friends.parseWhere("where wrongtokenwrongtoken -", t))
        assertNull(Friends.parseWhere("where $t", t))
    }

    @Test fun requestAnswersAreKnownWords() {
        assertEquals("Request sent.", Friends.requestMessage("sent"))
        assertEquals("You're friends now.", Friends.requestMessage("friends"))
        assertEquals("No player with that code or name.", Friends.requestMessage("not_found"))
    }
}
