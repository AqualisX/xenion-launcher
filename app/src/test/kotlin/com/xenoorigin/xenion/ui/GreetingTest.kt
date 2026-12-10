package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test fun greetsByTheHour() {
        assertEquals("Good night", greeting(3))
        assertEquals("Good morning", greeting(5))
        assertEquals("Good morning", greeting(11))
        assertEquals("Good afternoon", greeting(12))
        assertEquals("Good evening", greeting(17))
        assertEquals("Good night", greeting(22))
    }

    @Test fun everyAccentHasAName() {
        assertEquals(Accent.AQUALIS, Accent.of("nope"))
        assertEquals(Accent.VIOLET, Accent.of("Violet"))
        assertEquals(Accent.entries.map { it.label }, Setting.AccentColor.options)
    }
}
