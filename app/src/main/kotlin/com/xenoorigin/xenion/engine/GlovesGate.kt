package com.xenoorigin.xenion.engine

import android.content.SharedPreferences
import java.io.File

/**
 * The vampire gloves are redeemed once in the Shop, and the Aqualis server keeps who owns them.
 * The game only gets gloves on ("gloves" = "1") when the player picked them AND the server said they
 * own them: at each launch, or within the last [GRACE_MS] when the server can't be reached.
 * The player's pick lives in the app's settings ([CHOICE]); the game's file is only ever the result.
 */
object GlovesGate {
    const val ITEM = "vampire_gloves"
    const val CHOICE = "gloves_choice"
    const val OK_UNTIL = "gloves_ok_until"
    const val GRACE_MS = 7L * 24 * 3600 * 1000

    /** Owned now (server said so), not owned (server said no), or the last yes when offline (null). */
    fun allowed(ownedNow: Boolean?, okUntil: Long, now: Long): Boolean =
        ownedNow ?: (now < okUntil && okUntil - now <= GRACE_MS) // a clock set back doesn't stretch it

    fun nextOkUntil(ownedNow: Boolean?, okUntil: Long, now: Long): Long = when (ownedNow) {
        true -> now + GRACE_MS
        false -> 0L
        null -> okUntil
    }

    fun gameValue(choice: Boolean, allowed: Boolean) = if (choice && allowed) "1" else "0"

    /** The player's pick; before the first pick, what the game's file had (older versions saved it there). */
    fun choice(prefs: SharedPreferences, config: Map<String, String>): Boolean =
        prefs.getString(CHOICE, null)?.let { it == "1" } ?: (config["gloves"] == "1")

    fun okNow(prefs: SharedPreferences, now: Long = System.currentTimeMillis()): Boolean =
        allowed(null, prefs.getLong(OK_UNTIL, 0L), now)

    /** Records what the server said ([ownedNow], null = offline) and writes the game's gloves. Returns whether they may be worn. */
    fun sync(prefs: SharedPreferences, dir: File, ownedNow: Boolean?, now: Long = System.currentTimeMillis()): Boolean {
        val until = prefs.getLong(OK_UNTIL, 0L)
        val ok = allowed(ownedNow, until, now)
        val config = runCatching { ClientTools.read(dir) }.getOrDefault(emptyMap())
        val choice = choice(prefs, config)
        prefs.edit().putLong(OK_UNTIL, nextOkUntil(ownedNow, until, now)).putString(CHOICE, if (choice) "1" else "0").apply()
        val want = gameValue(choice, ok)
        if (config["gloves"] != want) runCatching { ClientTools.save(dir, "gloves", want) }
        return ok
    }
}
