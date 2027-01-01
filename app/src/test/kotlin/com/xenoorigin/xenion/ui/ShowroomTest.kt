package com.xenoorigin.xenion.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the Mods page's four parts show, with Modrinth played by a list of 65 made-up projects. */
class ShowroomTest {
    private val asked = mutableListOf<String>()
    private var offline = false
    private var gv = "1.21.11"

    private fun answer(url: String): String {
        val u = java.net.URLDecoder.decode(url, "UTF-8"); asked += u
        if (offline) throw IllegalStateException("no internet")
        val from = Regex("offset=(\\d+)").find(u)!!.groupValues[1].toInt()
        val word = Regex("query=([^&]+)").find(u)?.groupValues?.get(1)
        val all = if (word == null) 65 else 2
        // the last of a page comes again on the next one, as it does when Modrinth's order changes in between
        val ids = (maxOf(0, from - 1) until minOf(all, from + Modrinth.PAGE)).map { "${word.orEmpty()}$it" }
        return """{"total_hits":$all,"hits":[${ids.joinToString { """{"project_id":"$it","slug":"$it","title":"T$it","author":"me","downloads":5}""" }}]}"""
    }

    private fun room() = Showroom(CoroutineScope(Dispatchers.Unconfined), { gv }, ::answer, Dispatchers.Unconfined)

    @Test fun theBundlesComeFirstUntilSomethingIsSearched() {
        val r = room(); val s = r.shelf
        assertEquals("there before Modrinth answers", Bundle.ALL, r.pieces.mapNotNull { it.bundle })
        s.look()
        assertEquals(Bundle.ALL, r.pieces.take(Bundle.ALL.size).map { it.bundle })
        assertEquals(30, r.pieces.count { it.hit != null })
        s.query = "map"; s.look()
        assertEquals(listOf("map0", "map1"), r.pieces.map { it.id })
        r.open(Hall.TEXTURES); r.shelf.look()
        assertTrue(r.pieces.isNotEmpty() && r.pieces.none { it.bundle != null })
        assertTrue(asked.last(), "project_type:resourcepack" in asked.last())
    }

    @Test fun theListGrowsWithoutDoublesUntilItsEnd() {
        val s = room().shelf; s.look()
        val list = s.list
        s.more(); s.more(); s.more(); s.more()
        val ids = s.found.mapNotNull { it.hit?.id }
        assertEquals((0 until 65).map { "$it" }, ids)
        assertEquals("three pages, and nothing after the end", 3, asked.size)
        assertEquals("still the same list", list, s.list)
        s.query = "map"; s.look()
        assertTrue(s.list > list)
    }

    @Test fun theSameQuestionIsAskedOnce() {
        val s = room().shelf
        s.look(); s.look(); assertEquals(1, asked.size)
        gv = "26.3"; s.look()
        assertEquals(2, asked.size); assertTrue("versions:26.3" in asked.last())
    }

    @Test fun withoutInternetItSaysSoAndCanTryAgain() {
        val s = room().shelf
        offline = true; s.look()
        assertNotNull(s.error); assertFalse(s.searching)
        assertEquals("the bundles are still there", Bundle.ALL.size, s.found.size)
        offline = false; s.look()
        assertNull(s.error); assertTrue(s.found.size > 20)
        offline = true; s.more()
        assertNotNull(s.error); assertTrue("what was found stays", s.found.size > 20)
        offline = false; s.more()
        assertNull(s.error); assertTrue(s.found.size > 50)
    }

    @Test fun aSearchThatFailsDoesNotShowTheOldAnswers() {
        val s = room().shelf; s.look()
        offline = true; s.query = "map"; s.look()
        assertNotNull(s.error); assertTrue("those were for other words", s.found.isEmpty())
        offline = false; s.again()
        assertNull(s.error); assertEquals(listOf("map0", "map1"), s.found.map { it.id })
    }

    @Test fun tryingAgainAsksForThePartThatFailed() {
        val s = room().shelf; s.look()
        offline = true; s.more(); offline = false; asked.clear(); s.again()
        assertTrue("the next page: $asked", asked.size == 1 && "offset=30" in asked[0])
        offline = true; gv = "26.3"; s.look(); assertTrue("the list stays when only the game changed", s.found.size > 30)
        offline = false; asked.clear(); s.again()
        assertTrue("from the front, for the new game: $asked", asked.size == 1 && "offset=0" in asked[0] && "versions:26.3" in asked[0])
    }

    private fun Showroom.pickAt(i: Int) = pick(pieces[i])

    @Test fun theFirstIsPickedUntilYouPickAnother() {
        val r = room(); r.shelf.look()
        assertEquals("the bundles first", Bundle.ALL, r.pieces.take(2).map { it.bundle }); assertEquals(Bundle.ALL[0], r.chosen?.bundle)
        r.pickAt(3); assertEquals("1", r.chosen?.id)
        r.pick(Piece("not here", "")); assertEquals("something that isn't listed changes nothing", "1", r.chosen?.id)
    }

    @Test fun eachPartKeepsItsPlace() {
        val r = room(); r.shelf.look()
        r.pickAt(8); val p = r.chosen
        r.shelf.more(); assertEquals(8, r.at); assertEquals(p, r.chosen)
        r.open(Hall.SHADERS); assertEquals(0, r.at)
        r.open(Hall.MODS); assertEquals(p, r.chosen)
        r.shelf.query = "map"; r.shelf.look(); assertEquals("another list starts at its front", 0, r.at)
    }

    @Test fun anotherGameVersionKeepsYouWhereYouAre() {
        val r = room(); r.shelf.look(); r.pickAt(6); val p = r.chosen?.id; val list = r.shelf.list
        gv = "26.3"; r.shelf.look()
        assertEquals(p, r.chosen?.id); assertEquals("the same list, for another version", list, r.shelf.list)
    }

    private fun own(vararg n: String) = n.map { Piece(it, it, own = Own(it, on = true)) }

    @Test fun takingSomeAwayStaysAsNearAsItCan() {
        val r = room(); r.yours = true
        r.setOwn(Hall.MODS, own("a", "b", "c", "d", "e")); r.pickAt(2)
        r.setOwn(Hall.MODS, own("a", "b", "d", "e")); assertEquals("d", r.chosen?.id)
        r.setOwn(Hall.MODS, own("a")); assertEquals("a", r.chosen?.id)
        r.setOwn(Hall.MODS, emptyList()); assertEquals(null, r.chosen)
    }

    @Test fun pickingAnotherLeavesAQuestion() {
        val r = room(); r.shelf.look(); r.step = Showroom.Step.GAMES
        r.pickAt(1); assertEquals(Showroom.Step.LIST, r.step)
    }

    @Test fun aBundleIsInstalledWhenAllOfItIs() {
        val r = room(); val b = Piece.of(Bundle.FPS); fun have(l: List<Bundle.Mod>) = r.setOwn(Hall.MODS, l.map { Piece(it.slug, it.slug, own = Own(it.slug, on = true, projectId = it.id)) })
        have(Bundle.FPS.mods.drop(1)); assertTrue(!r.has(Hall.MODS, b)); have(Bundle.FPS.mods); assertTrue(r.has(Hall.MODS, b))
    }

    @Test fun aBundleSaysHowMuchOfItIsThere() {
        val b = Bundle.FPS
        assertEquals(Modrinth.FPS_PACK, b.mods.map { it.slug })
        assertEquals(2, b.there { it == b.mods[0].id || it == b.mods[3].id })
        assertTrue("no heavy or doubled things in it", Bundle.ESSENTIALS.mods.none { it.slug in listOf("dynamic-fps", "sodium") })
    }
}
