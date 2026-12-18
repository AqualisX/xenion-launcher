package com.xenoorigin.xenion.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class ReminderTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 100 * day

    @Test fun neverShownIsDue() = assertTrue(Reminder.due(null, now, signedIn = false))
    @Test fun twoDaysAgoIsNotDue() = assertFalse(Reminder.due(now - 2 * day, now, signedIn = false))
    @Test fun threeDaysAgoIsDue() = assertTrue(Reminder.due(now - 3 * day, now, signedIn = false))
    @Test fun signedInIsNeverDue() = assertFalse(Reminder.due(null, now, signedIn = true))
    @Test fun aClockSetBackIsNotDue() = assertFalse(Reminder.due(now + day, now, signedIn = false))

    @Test fun shownIsRemembered() {
        val dir = Files.createTempDirectory("rem").toFile()
        assertNull(Reminder.lastShown(dir))
        Reminder.shown(dir, now)
        assertEquals(now, Reminder.lastShown(dir))
        dir.deleteRecursively()
    }
}
