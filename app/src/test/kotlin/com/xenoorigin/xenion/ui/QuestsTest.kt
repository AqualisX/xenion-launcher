package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Achievements: counted on the phone, earned once, kept, and never from time played. */
@RunWith(RobolectricTestRunner::class)
class QuestsTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun file() = java.io.File(tmp.root, "quests.json")

    @Test fun differentThingsCountOnceEach() {
        val log = QuestLog(file())
        val n = Quests.of("explorer").goal
        for (i in 1 until n) { assertNull(log.note("explorer", "place$i")); assertNull("the same place again adds nothing", log.note("explorer", "place$i")) }
        assertEquals(n - 1, log.count("explorer")); assertFalse(log.has("explorer"))
        assertEquals("explorer", log.note("explorer", "the last")?.id)
        assertTrue(log.has("explorer")); assertNull("earned once", log.note("explorer", "one more"))
    }
    @Test fun aNumberCanBeReached() {
        val log = QuestLog(file()); val q = Quests.of("collector")
        assertNull(log.reach("collector", 3)); assertNull(log.reach("collector", 1)); assertEquals("never goes down", 3, log.count("collector"))
        assertEquals(q, log.reach("collector", q.goal + 5)); assertEquals("not past the goal", q.goal, log.count("collector"))
    }
    @Test fun itIsAllThereAfterARestart() {
        QuestLog(file()).run { note("first_flight"); note("explorer", "a") }
        val log = QuestLog(file())
        assertTrue(log.has("first_flight")); assertEquals(1, log.count("explorer")); assertNull(log.note("first_flight"))
    }
    @Test fun whatTheServerSaysIsAdded() {
        val log = QuestLog(file()); log.note("first_flight")
        val new = log.merge(QuestLog.parse("""[{"id":"first_friend","at":"2026-12-30"},{"id":"first_flight","at":"2026-12-29"},{"id":"nonsense","at":"x"}]""")!!)
        assertEquals(listOf("first_friend"), new.map { it.id }); assertTrue(log.has("first_friend"))
        assertNull(QuestLog.parse("<html>"))
    }
    @Test fun serverOnesAreNeverEarnedHere() {
        val log = QuestLog(file()); assertNull(log.note("full_lobby")); assertFalse(log.has("full_lobby"))
        assertEquals("only what this phone saw is sent", emptyList<String>(), log.mine())
    }
    @Test fun aBrokenFileStartsOver() { file().writeText("{{{"); assertFalse(QuestLog(file()).has("first_flight")) }

    @Test fun everyOneSaysHowAndHasAPicture() {
        assertEquals(16, Quests.ALL.size); assertEquals(16, Quests.ALL.map { it.id }.toSet().size)
        for (q in Quests.ALL) { assertTrue(q.how.length in 8..60); assertTrue(q.art != 0) }
        val sql = java.io.File("../supabase/migrations/20261230000000_fenix_online.sql").readText()
        for (q in Quests.ALL) assertTrue("${q.id} is the same kind on the server", sql.contains("('${q.id}', ${q.server})"))
    }
}
