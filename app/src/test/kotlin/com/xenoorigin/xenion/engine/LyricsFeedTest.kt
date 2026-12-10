package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsFeedTest {
    private val lrc = "[ar:Someone]\n[00:01.50] First line\n[00:05.00][00:20.25] Chorus\n[00:09.123]Third\nno stamp here"

    @Test fun parsesStampsSkipsTagsAndSortsByTime() {
        val lines = LyricsFeed.parseLrc(lrc)
        assertEquals(listOf(1500L, 5000L, 9123L, 20250L), lines.map { it.ms })
        assertEquals(listOf("First line", "Chorus", "Third", "Chorus"), lines.map { it.text })
    }

    @Test fun emptyOrMissingLyricsGiveNoLines() {
        assertTrue(LyricsFeed.parseLrc(null).isEmpty())
        assertTrue(LyricsFeed.parseLrc("  ").isEmpty())
        assertTrue(LyricsFeed.parseLrc("just words").isEmpty())
    }

    @Test fun currentLineIsTheLastOneThatStarted() {
        val lines = LyricsFeed.parseLrc(lrc)
        assertEquals("", LyricsFeed.currentLine(lines, 0))
        assertEquals("First line", LyricsFeed.currentLine(lines, 1500))
        assertEquals("First line", LyricsFeed.currentLine(lines, 4999))
        assertEquals("Third", LyricsFeed.currentLine(lines, 15_000))
        assertEquals("Chorus", LyricsFeed.currentLine(lines, 999_999))
        assertEquals("", LyricsFeed.currentLine(emptyList(), 5000))
    }

    @Test fun readsAndUnescapesSyncedLyrics() {
        val json = """{"id":1,"trackName":"Song","syncedLyrics":"[00:01.00] Hi \"you\"\n[00:02.00] café ไทย","plainLyrics":"x"}"""
        assertEquals("[00:01.00] Hi \"you\"\n[00:02.00] café ไทย", LyricsFeed.syncedOf(json))
        assertNull(LyricsFeed.syncedOf("""{"syncedLyrics":null}"""))
    }

    @Test fun searchPicksTheSyncedRecordClosestInLength() {
        val json = """[{"id":1,"duration":180.0,"syncedLyrics":"[00:01.00] far"},""" +
            """{"id":2,"duration":201.0,"syncedLyrics":"[00:01.00] close"},""" +
            """{"id":3,"duration":200.0,"syncedLyrics":null}]"""
        assertEquals("[00:01.00] close", LyricsFeed.pickSearch(json, 200))
        assertNull(LyricsFeed.pickSearch(json, 300))
        assertEquals("[00:01.00] far", LyricsFeed.pickSearch(json, 0))
        assertNull(LyricsFeed.pickSearch("[]", 200))
    }

    @Test fun userAgentNamesTheAppAndALink() {
        assertTrue(LyricsFeed.USER_AGENT.startsWith("Aqualis Client v"))
        assertTrue(LyricsFeed.USER_AGENT.contains("https://"))
    }
}
