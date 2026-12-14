package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModFavoritesTest {
    @Test fun nothingSavedMeansNoFavourites() {
        assertTrue(ModFavorites.decode(null).isEmpty())
        assertTrue(ModFavorites.decode("").isEmpty())
    }

    @Test fun unknownAndBlankKeysAreDropped() {
        // a mod removed in an update, a blank entry and stray spaces
        assertEquals(setOf("fps", "zoom"), ModFavorites.decode("fps,,zoom, nope"))
    }

    @Test fun savingRoundTrips() {
        val s = ModFavorites.encode(setOf("zoom", "fps"))
        assertEquals("fps,zoom", s)
        assertEquals(setOf("fps", "zoom"), ModFavorites.decode(s))
    }

    @Test fun toggleAddsAndRemoves() {
        assertEquals(emptySet<String>(), ModFavorites.toggle(setOf("fps"), "fps"))
        assertEquals(setOf("fps"), ModFavorites.toggle(emptySet(), "fps"))
    }

    @Test fun favouritesFilterWithNoFavouritesShowsNothing() {
        assertTrue(ModFavorites.shown(ClientTools.TOOLS, null, "", true, emptySet()).isEmpty())
    }

    @Test fun searchAndFavouritesTogether() {
        val s = ModFavorites.shown(ClientTools.TOOLS, null, " FPS ", true, setOf("fps", "zoom"))
        assertEquals(listOf("fps"), s.map { it.key })
    }

    @Test fun noFiltersShowsEverything() {
        assertEquals(ClientTools.TOOLS.size, ModFavorites.shown(ClientTools.TOOLS, null, "", false, emptySet()).size)
    }

    @Test fun groupFilterKeepsOnlyThatGroup() {
        val s = ModFavorites.shown(ClientTools.TOOLS, "PvP", "", false, emptySet())
        assertTrue(s.isNotEmpty() && s.all { it.group == ClientTools.Group.PVP })
    }

    @Test fun emptyMessageExplainsWhyNothingShows() {
        assertEquals("No favourites yet. Tap ♥ on a mod.", ModFavorites.emptyMessage(favOnly = true, favCount = 0, query = ""))
        assertEquals("No favourites in this category.", ModFavorites.emptyMessage(favOnly = true, favCount = 2, query = ""))
        assertEquals("No favourites match \"zz\".", ModFavorites.emptyMessage(favOnly = true, favCount = 2, query = " zz "))
        assertEquals("Nothing matches \"zz\".", ModFavorites.emptyMessage(favOnly = false, favCount = 2, query = "zz"))
    }
}
