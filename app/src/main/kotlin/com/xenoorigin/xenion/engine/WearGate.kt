package com.xenoorigin.xenion.engine

import android.content.SharedPreferences
import java.io.File

/**
 * A Shop item the player owns on the Fenix server (the vampire gloves, the vampire wings).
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

/** The vampire wings: bought in the Shop with Fenix Coins. */
object WingsGate : WearGate("vampire_wings", "wings_choice", "wings_ok_until", "wings") {
    const val ITEM = "vampire_wings"
    const val CHOICE = "wings_choice"
}

/**
 * A place that holds one Shop item at a time: a cape, or an aura. The pick ([choiceKey]) is kept in the app;
 * the game gets it ([configKey]) under the same rule as a [WearGate]: picked, and owned when the server was last asked.
 */
class WearSlot(private val prefix: String, val choiceKey: String, val configKey: String, val items: List<String>) {
    private val rule = WearGate("", "", "", "")
    /** What the game's settings call [item]: "cape_ember" is "ember". */
    fun value(item: String) = item.removePrefix(prefix)
    /** The item behind a game setting, or null for none. */
    fun item(value: String?): String? = (prefix + value).takeIf { it in items }
    fun worn(config: Map<String, String>): String? = item(config[configKey])

    fun choice(prefs: SharedPreferences): String? = prefs.getString(choiceKey, null)?.takeIf { it in items }
    fun choose(prefs: SharedPreferences, item: String?) = prefs.edit().putString(choiceKey, item?.takeIf { it in items }.orEmpty()).apply()

    /** Records what the server said ([owned], null = offline) and writes the game's setting. */
    fun sync(prefs: SharedPreferences, dir: File, owned: Collection<String>?, now: Long = System.currentTimeMillis()) {
        val until = items.associateWith { prefs.getLong(it + OK_UNTIL, 0L) }
        val edit = prefs.edit()
        if (owned != null) for (i in items) edit.putLong(i + OK_UNTIL, rule.nextOkUntil(i in owned, 0L, now))
        edit.apply()
        val pick = choice(prefs)?.takeIf { rule.allowed(owned?.contains(it), until.getValue(it), now) }
        val want = pick?.let(::value) ?: NONE
        val has = runCatching { ClientTools.read(dir) }.getOrDefault(emptyMap())[configKey]
        if (has != want) runCatching { ClientTools.save(dir, configKey, want) }
    }

    companion object { const val NONE = "none"; private const val OK_UNTIL = "_ok_until" }
}

/** Everything from the Shop you can wear. */
object Wear {
    val CAPE = WearSlot("cape_", "cape_choice", "shop_cape", listOf("cape_ember", "cape_night", "cape_forest", "cape_blossom"))
    val AURA = WearSlot("aura_", "aura_choice", "shop_aura", listOf("aura_embers", "aura_petals", "aura_fireflies", "aura_frost"))
    val SLOTS = listOf(CAPE, AURA)
    private val GATES = listOf(GlovesGate, WingsGate)
    /** Where the player's picks are kept in the app. */
    val PICKS: List<String> = GATES.map { it.choiceKey } + SLOTS.map { it.choiceKey }
    /** What others may see on you besides gloves (the server checks you own it). */
    val SHARED: Set<String> = setOf(WingsGate.ITEM) + CAPE.items + AURA.items

    fun slot(item: String): WearSlot? = SLOTS.firstOrNull { item in it.items }

    /** Anything picked that has to be asked about. */
    fun wanted(prefs: SharedPreferences, config: Map<String, String>) = GATES.any { it.choice(prefs, config) } || SLOTS.any { it.choice(prefs) != null }

    /** Writes all of it for the game; [owned]: what the server says you have, null when it can't be asked. */
    fun sync(prefs: SharedPreferences, dir: File, owned: Collection<String>?, now: Long = System.currentTimeMillis()) {
        for (g in GATES) g.sync(prefs, dir, owned?.contains(g.item), now)
        for (s in SLOTS) s.sync(prefs, dir, owned, now)
    }

    /** What is on, from the game's settings, for the Fenix player list. */
    fun shared(config: Map<String, String>): List<String> =
        listOfNotNull(WingsGate.ITEM.takeIf { config["wings"] == "1" }, CAPE.worn(config).takeIf { config["cape"] == "1" }, AURA.worn(config))
}
