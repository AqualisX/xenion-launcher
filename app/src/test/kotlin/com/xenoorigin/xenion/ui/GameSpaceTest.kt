package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.PlanetKind
import com.xenoorigin.xenion.ui.world.Planets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSpaceTest {
    private val a = GameVersion("1.21.11", 21, ".minecraft", "Mounts of Mayhem", "", test = false, vulkan = false)
    private val b = GameVersion("26.3", 25, "aqualis-26.3", "Wilderness Bound", "", test = true, vulkan = true)
    private fun game(v: GameVersion, planet: PlanetKind, ready: Boolean, id: String = "fenix:${v.id}") = Game(id, v, GameKind.FENIX, v.id, v.name, "", emptyList(), planet, ready)
    private val games = listOf(game(a, PlanetKind.GREEN, true), game(b, PlanetKind.FROST, false))
    private fun space(making: NewGame? = null, draft: PlanetKind? = null, shown: Game = games[0], loadingVersion: GameVersion? = null, loading: Float = 0f) =
        GameSpace.of(games, shown, making, draft, loadingVersion, loading)

    @Test fun aGameNotDownloadedYetIsOnlyPartOfAPlanet() {
        val s = space(shown = games[1])
        assertEquals(1, s.at); assertEquals(1f, s.built[0]); assertEquals(GameSpace.UNMADE, s.built[1])
        val half = space(shown = games[1], loadingVersion = b, loading = 0.5f)
        assertTrue(half.built[1] > 0.5f && half.built[1] < 0.7f)
    }

    @Test fun choosingAVersionLooksAtThemAll() { assertTrue(space(NewGame(NewGame.Step.VERSION)).far) }

    @Test fun aNewGameUsesTheWaitingPlanetOrGetsOneOfItsOwn() {
        val first = space(NewGame(NewGame.Step.LOADING, b), loading = 1f)
        assertEquals(1, first.at); assertEquals(2, first.planets.size); assertEquals(1f, first.built[1])
        val more = space(NewGame(NewGame.Step.KIND, a))
        assertEquals(2, more.at); assertEquals(3, more.planets.size)
        assertTrue("it doesn't look like the others", more.planets[2] !in more.planets.take(2))
    }

    @Test fun tryingALookChangesOnlyThatPlanet() {
        assertEquals(listOf(PlanetKind.END, PlanetKind.FROST), space(draft = PlanetKind.END).planets)
        assertEquals(PlanetKind.END, space(NewGame(NewGame.Step.DETAILS, a), PlanetKind.END).planets[2])
    }

    /** From far off, every planet is beside the panel, whole, whichever side the panel is on. */
    @Test fun farOffShowsThemAll() {
        for (n in 2..6) for (left in listOf(false, true)) for (aspect in listOf(1.78f, 2.1f, 2.3f)) {
            val shot = LobbyCamera.fleet(n, if (left) 0.42f * 0.94f else -0.42f * 0.94f)
            for (i in 0 until n) {
                val p = Planets.place(i); val (x, y) = LobbyCamera.onScreen(shot, aspect, p[0], p[1], p[2])!!
                val clear = if (left) x in 0.42f..0.98f else x in 0.02f..0.58f
                assertTrue("$n planets, left=$left, $aspect: planet $i at $x, $y", clear && y in 0.1f..0.85f)
            }
        }
    }
}
