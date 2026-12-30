package com.xenoorigin.xenion.ui

import net.kdt.pojavlaunch.QuickJoin

/**
 * A Home mode: the launcher's colour for one server, and where Play takes you. Only Fenix for now.
 * [accent] null = the player's own accent; [address] null = Play opens the game normally.
 */
data class ServerMode(val id: String, val name: String, val tagline: String, val accent: Accent?, val address: String?)

object ServerModes {
    const val PREF = "server_mode"

    val AQUALIS = ServerMode("aqualis", "Fenix", "Your own Fenix", null, null)

    val ALL = listOf(AQUALIS)

    fun pick(savedId: String?): ServerMode = ALL.firstOrNull { it.id == savedId } ?: AQUALIS

    fun accent(mode: ServerMode, playerAccent: Accent?): Accent? = mode.accent ?: playerAccent

    fun joinAddress(mode: ServerMode): String? = mode.address?.takeIf { QuickJoin.valid(it) }

    /** Home's button: "Play on <mode>" for a mode with a server of its own, else "Play" (which goes on to your games). */
    fun playLabel(mode: ServerMode): String = if (joinAddress(mode) != null) "Play on ${mode.name}" else "Play"

    /** A game's button out in space: the same, or "Launch" (which goes on to your worlds). */
    fun launchLabel(mode: ServerMode): String = if (joinAddress(mode) != null) "Play on ${mode.name}" else "Launch"
}
