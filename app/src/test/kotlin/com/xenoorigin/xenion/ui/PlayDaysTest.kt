package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class PlayDaysTest {
    private val utc = ZoneOffset.UTC
    private fun ms(day: String, hour: Int = 12) = LocalDate.parse(day).atTime(hour, 0).toInstant(utc).toEpochMilli()

    @Test fun secondsGoToTheDayTheyWerePlayedAndSessionsCount() {
        var s = PlayStats()
        s = PlayStats.tick(s, 0, ms("2026-12-08"), "v", newSession = true, zone = utc)
        s = PlayStats.tick(s, 60, ms("2026-12-08"), "v", zone = utc)
        s = PlayStats.tick(s, 30, ms("2026-12-10", 1), "v", newSession = true, zone = utc)
        assertEquals(mapOf("2026-12-08" to 60L, "2026-12-10" to 30L), s.days)
        assertEquals(2, s.sessions)
        assertEquals(90, s.totalSeconds)
    }

    @Test fun survivesSaveAndLoad() {
        val s = PlayStats(totalSeconds = 90, days = mapOf("2026-12-08" to 60L, "2026-12-10" to 30L), sessions = 4)
        val back = PlayStats.parse(s.serialize())
        assertEquals(s.days, back.days)
        assertEquals(4, back.sessions)
    }

    @Test fun badDayLinesAreIgnored() {
        val s = PlayStats.parse("total=5\nd:2026-12-01=40\nd:nope=10\nd:2026-12-02=-3\nsessions=x\n")
        assertEquals(mapOf("2026-12-01" to 40L), s.days)
        assertEquals(0, s.sessions)
    }

    @Test fun streakCountsDaysInARowEndingTodayOrYesterday() {
        val s = PlayStats(days = mapOf("2026-12-07" to 5L, "2026-12-08" to 5L, "2026-12-09" to 5L, "2026-12-05" to 5L))
        assertEquals(3, s.streak(LocalDate.parse("2026-12-09")))
        assertEquals(3, s.streak(LocalDate.parse("2026-12-10"))) // not played yet today: still on
        assertEquals(0, s.streak(LocalDate.parse("2026-12-11")))
    }

    @Test fun lastDaysAreOldestFirstWithZeros() {
        val s = PlayStats(days = mapOf("2026-12-09" to 70L))
        val d = s.lastDays(LocalDate.parse("2026-12-10"), 3)
        assertEquals(listOf(0L, 70L, 0L), d.map { it.second })
        assertEquals(LocalDate.parse("2026-12-08"), d.first().first)
    }

    @Test fun oldDaysAreDropped() {
        val s = PlayStats(days = mapOf("2024-01-01" to 9L, "2026-12-01" to 9L))
        val t = PlayStats.tick(s, 10, ms("2026-12-10"), null, zone = utc)
        assertEquals(setOf("2026-12-01", "2026-12-10"), t.days.keys)
    }
}
