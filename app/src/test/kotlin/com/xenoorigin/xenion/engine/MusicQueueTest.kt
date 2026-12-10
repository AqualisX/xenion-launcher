package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicQueueTest {
    @Test fun goesThroughTheFolderAndWrapsAround() {
        var q = MusicQueue(3)
        q = q.next(); assertEquals(1, q.current)
        q = q.next().next(); assertEquals(0, q.current)
        q = q.previous(); assertEquals(2, q.current)
        assertEquals(1, q.jump(1).current)
        assertEquals(2, q.jump(9).current)
        assertEquals(0, MusicQueue(0).next().current)
    }

    @Test fun shuffleKeepsTheSongPlayingAndPlaysEachOnce() {
        val q = MusicQueue(10).jump(4).shuffled(true, 42L)
        assertEquals(4, q.current)
        assertEquals(4, q.order.first())
        assertEquals((0 until 10).toSet(), q.order.toSet())
        var p = q
        val seen = mutableListOf(p.current)
        repeat(9) { p = p.next(); seen += p.current }
        assertEquals(10, seen.toSet().size)
        val off = q.shuffled(false, 0L)
        assertFalse(off.shuffle)
        assertEquals((0 until 10).toList(), off.order)
    }

    @Test fun recognisesSongsAndNames() {
        assertTrue(MusicQueue.isSong("a.MP3", ""))
        assertTrue(MusicQueue.isSong("track", "audio/flac"))
        assertFalse(MusicQueue.isSong("cover.jpg", "image/jpeg"))
        assertEquals("Title" to "Artist", MusicQueue.titleOf("01 - Artist - Title.mp3"))
        assertEquals("Song" to "", MusicQueue.titleOf("Song.m4a"))
        assertEquals("Song" to "", MusicQueue.titleOf("07. Song.ogg"))
    }
}
