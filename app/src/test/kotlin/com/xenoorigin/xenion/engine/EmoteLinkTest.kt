package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmoteLinkTest {
    private val key = "0123456789abcdef"

    @Test fun joinsAPublicBroadcastChannelPerServer() {
        val m = EmoteLink.joinMessage(key, "1")
        assertTrue(m.contains(""""topic":"realtime:aq-$key""""))
        assertTrue(m.contains(""""event":"phx_join""""))
        assertTrue(m.contains(""""private":false"""))
        assertTrue(m.contains(""""self":false"""))
    }

    @Test fun heartbeatGoesToPhoenix() {
        assertEquals("""{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"7"}""", EmoteLink.heartbeatMessage("7"))
    }

    @Test fun emoteCarriesOnlyNameAndEmote() {
        assertEquals(
            """{"topic":"realtime:aq-$key","event":"broadcast","payload":{"type":"broadcast","event":"emote","payload":{"n":"Steve","e":"wave"}},"ref":"3","join_ref":"1"}""",
            EmoteLink.emoteMessage(key, "3", "Steve", "wave"),
        )
    }

    @Test fun readsEmotesFromTheChannelAndIgnoresTheRest() {
        val sent = EmoteLink.emoteMessage(key, "3", "Steve", "dance")
        assertEquals("Steve" to "dance", EmoteLink.parseEmote(sent))
        assertNull(EmoteLink.parseEmote(EmoteLink.emoteMessage(key, "3", "Steve", "dance").replace("dance", "hack")))
        assertNull(EmoteLink.parseEmote("""{"event":"broadcast","payload":{"event":"emote","payload":{"n":"bad name","e":"wave"}}}"""))
        assertNull(EmoteLink.parseEmote("""{"event":"phx_reply","payload":{"status":"ok"}}"""))
        assertNull(EmoteLink.parseEmote("x".repeat(5000)))
    }

    @Test fun knowsWhenTheJoinWorked() {
        assertTrue(EmoteLink.isJoinOk("""{"event":"phx_reply","payload":{"response":{},"status":"ok"},"ref":"1","topic":"realtime:aq-$key"}"""))
        assertFalse(EmoteLink.isJoinOk("""{"event":"phx_reply","payload":{"status":"error"},"ref":"1","topic":"realtime:aq-$key"}"""))
    }

    @Test fun wheelHasEveryEmoteTheModKnows() {
        assertEquals(EmoteLink.EMOTES, EMOTE_LIST.map { it.first }.toSet())
    }
}
