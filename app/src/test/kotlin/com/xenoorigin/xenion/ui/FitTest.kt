package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How much room every screen gives, and which part of a version's picture a card shows. */
class FitTest {
    @Test fun everyScreenGivesAboutTheSameRoom() {
        fun room(w: Int, h: Int) = Setting.uiScale("Auto", w, h).let { w / it to h / it }
        for ((w, h) in listOf(873 to 393, 915 to 412, 800 to 360, 851 to 393, 960 to 432, 1280 to 800, 1024 to 768)) {
            val (rw, rh) = room(w, h)
            assertTrue("$w x $h is $rw x $rh", rw >= 799f && rh >= 419f)
        }
        assertEquals("a button never gets too small to hit", 0.84f, Setting.uiScale("Auto", 560, 300))
        assertEquals("your own choice counts", 1.15f, Setting.uiScale("Large", 560, 300))
    }

    @Test fun aVersionsPictureKeepsToWhatMatters() {
        val art = VersionArt("", x = 0.5f, top = 0.2f, bottom = 0.8f)
        for (aspect in listOf(0.8f, 1f, 4f, 9f)) {
            val (at, part) = artWindow(art, 1920, 1080, aspect)
            assertEquals("the shape of the card", aspect, part.width / part.height.toFloat(), 0.03f)
            assertTrue(at.x >= 0 && at.x + part.width <= 1920 && at.y >= 215 && at.y + part.height <= 865)
        }
        assertEquals("never past the edge", 0, artWindow(VersionArt("", x = 0f), 1920, 1080, 1f).first.x)
    }
}
