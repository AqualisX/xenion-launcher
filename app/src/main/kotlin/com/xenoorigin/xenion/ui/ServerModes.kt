package com.xenoorigin.xenion.ui

import androidx.compose.ui.graphics.Color
import net.kdt.pojavlaunch.QuickJoin

/**
 * A Home mode: the launcher's colours and hero for one server, and where Play takes you.
 * [accent] null = the player's own accent; [gradient] null = the player's banner art;
 * [address] null = Play opens the game normally; [art] = a picture behind the player (beats [gradient]).
 */
data class ServerMode(
    val id: String,
    val name: String,
    val tagline: String,
    val accent: Accent?,
    val gradient: List<Color>?,
    val address: String?,
    val test: Boolean,
    val art: Int? = null,
)

object ServerModes {
    const val PREF = "server_mode"

    val AQUALIS = ServerMode("aqualis", "Fenix", "Your own Fenix", null, null, null, test = false)

    /** Our own colours, no server: lets players try the switch. Only while Test versions is on. */
    val DEMO = ServerMode(
        "demo", "Demo", "A test mode to try the switch", Accent.RED,
        listOf(Color(0xFF3A0B12), Color(0xFFB3263A)), null, test = true,
        art = com.xenoorigin.xenion.R.drawable.hero_demo,
    )

    val ALL = listOf(AQUALIS, DEMO)

    fun offered(testVersions: Boolean): List<ServerMode> = ALL.filter { testVersions || !it.test }

    fun pick(savedId: String?, testVersions: Boolean): ServerMode =
        offered(testVersions).firstOrNull { it.id == savedId } ?: AQUALIS

    fun accent(mode: ServerMode, playerAccent: Accent?): Accent? = mode.accent ?: playerAccent

    fun joinAddress(mode: ServerMode): String? = mode.address?.takeIf { QuickJoin.valid(it) }

    /** Home's button: "Play on <mode>" for a mode with a server of its own, else "Play" (which goes on to your games). */
    fun playLabel(mode: ServerMode): String = if (joinAddress(mode) != null) "Play on ${mode.name}" else "Play"

    /** A game's button out in space: the same, or "Launch" (which goes on to your worlds). */
    fun launchLabel(mode: ServerMode): String = if (joinAddress(mode) != null) "Play on ${mode.name}" else "Launch"
}
