package com.xenoorigin.xenion.engine

import android.content.SharedPreferences
import java.io.File

/**
 * A Shop item the player owns on the Aqualis server (the vampire gloves, the vampire wings).
 * The game only gets it on ([configKey] = "1") when the player picked it AND the server said they
 * own it: at each launch, or within the last [GRACE_MS] when the server can't be reached.
 * The player's pick lives in the app's settings ([choiceKey]); the game's file is only ever the result.
 */
open class WearGate(val item: String, val choiceKey: String, val okUntilKey: String, val configKey: String) {
    /** Owned now (server said so), not owned (server said no), or the last yes when offline (null). */
    fun allowed(ownedNow: Boolean?, okUntil: Long, now: Long): Boolean =
        ownedNow ?: (now < okUntil && okUntil - now <= GRACE_MS) // a clock set back doesn't stretch it

    fun nextOkUntil(ownedNow: Boolean?, okUntil: Long, now: Long): Long = when (ownedNow) {
        true -> now + GRACE_MS
        false -> 0L
        null -> okUntil
    }

    fun gameValue(choice: Boolean, allowed: Boolean) = if (choice && allowed) "1" else "0"

    /** The player's pick; before the first pick, what the game's file had. */
    fun choice(prefs: SharedPreferences, config: Map<String, String>): Boolean =
        prefs.getString(choiceKey, null)?.let { it == "1" } ?: (config[configKey] == "1")

    fun okNow(prefs: SharedPreferences, now: Long = System.currentTimeMillis()): Boolean =
        allowed(null, prefs.getLong(okUntilKey, 0L), now)

    /** Records what the server said ([ownedNow], null = offline) and writes the game's setting. Returns whether it may be worn. */
    fun sync(prefs: SharedPreferences, dir: File, ownedNow: Boolean?, now: Long = System.currentTimeMillis()): Boolean {
        val until = prefs.getLong(okUntilKey, 0L)
        val ok = allowed(ownedNow, until, now)
        val config = runCatching { ClientTools.read(dir) }.getOrDefault(emptyMap())
        val choice = choice(prefs, config)
        prefs.edit().putLong(okUntilKey, nextOkUntil(ownedNow, until, now)).putString(choiceKey, if (choice) "1" else "0").apply()
        val want = gameValue(choice, ok)
        if (config[configKey] != want) runCatching { ClientTools.save(dir, configKey, want) }
        return ok
    }

    companion object {
        const val GRACE_MS = 7L * 24 * 3600 * 1000
    }
}

/** The vampire gloves: redeemed once in the Shop for free. */
object GlovesGate : WearGate("vampire_gloves", "gloves_choice", "gloves_ok_until", "gloves") {
    const val ITEM = "vampire_gloves"
    const val CHOICE = "gloves_choice"
    const val OK_UNTIL = "gloves_ok_until"
    const val GRACE_MS = WearGate.GRACE_MS
}

/** The vampire wings: bought in the Shop with Aqua Coins. */
object WingsGate : WearGate("vampire_wings", "wings_choice", "wings_ok_until", "wings") {
    const val ITEM = "vampire_wings"
    const val CHOICE = "wings_choice"
}
