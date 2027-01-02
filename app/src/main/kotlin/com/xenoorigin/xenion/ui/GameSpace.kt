package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.PlanetKind

/** Making a new game, one step at a time: a version, its download, what kind of game, then its name. */
data class NewGame(val step: Step, val version: GameVersion? = null, val kind: GameKind = GameKind.FENIX) {
    enum class Step { VERSION, LOADING, KIND, BRING, DETAILS }
}

/** What space shows right now: the [planets] in their places, how much of each is there, and which one ([at]) the camera is at. */
data class GameSpace(val planets: List<PlanetKind>, val built: List<Float>, val at: Int, val far: Boolean) {
    /** The camera's place; the panel covers [width] of the screen on the [left] or the right, or with the [row] of games in front there is none. */
    fun shot(left: Boolean, width: Float, row: Boolean = false): LobbyCamera.Shot {
        if (row && !far) return LobbyCamera.overRow(at)
        val shift = if (left) width * 0.94f else -width * 0.94f
        return if (far) LobbyCamera.fleet(planets.size, shift) else LobbyCamera.planet(at, shift)
    }

    companion object {
        /** How much of a planet is there before its game is downloaded. */
        const val UNMADE = 0.16f

        /**
         * [shown] is the game on the panel; [draft] the look being tried on it, or on the one being made.
         * [loading]: how far a download of [NewGame.version] or of [loadingVersion] has come.
         */
        fun of(games: List<Game>, shown: Game, making: NewGame?, draft: PlanetKind?, loadingVersion: GameVersion?, loading: Float): GameSpace {
            val planets = games.map { it.planet }.toMutableList()
            val built = games.map { g -> if (g.ready) 1f else if (g.version == loadingVersion) UNMADE + (1f - UNMADE) * loading.coerceIn(0f, 1f) else UNMADE }.toMutableList()
            var at = games.indexOfFirst { it.id == shown.id }.coerceAtLeast(0)
            val v = making?.version
            if (v != null) {
                // the planet waiting for this version becomes the new game's; otherwise it gets one of its own
                val waiting = games.indexOfFirst { it.version == v && !it.ready }
                val made = if (making.step == NewGame.Step.LOADING) UNMADE + (1f - UNMADE) * loading.coerceIn(0f, 1f) else 1f
                if (waiting >= 0) { at = waiting; built[at] = made } else { at = planets.size; planets += GameShelf.fresh(planets); built += made }
            }
            if (draft != null) planets[at] = draft
            return GameSpace(planets, built, at, far = making != null && v == null)
        }
    }
}
