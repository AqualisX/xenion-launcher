package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test fun everyAccentHasAName() {
        assertEquals(Accent.AQUALIS, Accent.of("nope"))
        assertEquals(Accent.VIOLET, Accent.of("Violet"))
        assertEquals(Accent.entries.map { it.label }, Setting.AccentColor.options)
    }
}
