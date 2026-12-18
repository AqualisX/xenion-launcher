package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.skin.Cosmetic

/** What can be worn together, and which worn items count (only those the server says you own). */
internal object ShopRules {
    /** App setting with what the player chose to wear; the game's file gets only the owned part. */
    const val PREF = "wear_choice"

    /** Where an item sits: one item per slot. */
    fun slot(c: Cosmetic): String = when (c) {
        Cosmetic.AQUA_CROWN, Cosmetic.ANGEL_HALO -> "hat"
        Cosmetic.DRAGON_WINGS -> "back"
    }

    fun parse(wear: String?): Set<Cosmetic> =
        wear.orEmpty().split(',').mapNotNull { Cosmetic.byId(it.trim()) }.toCollection(LinkedHashSet())

    fun format(set: Set<Cosmetic>): String = Cosmetic.entries.filter { it in set }.joinToString(",") { it.id }

    /** Puts [c] on (taking off whatever shares its slot) or takes it off. */
    fun toggle(worn: Set<Cosmetic>, c: Cosmetic, on: Boolean): Set<Cosmetic> =
        if (on) worn.filterTo(LinkedHashSet()) { slot(it) != slot(c) } + c else worn - c

    /** Worn items the server confirmed you own; nothing when ownership isn't known (offline). */
    fun allowed(worn: Set<Cosmetic>, owned: Collection<String>?): Set<Cosmetic> =
        if (owned == null) emptySet() else worn.filterTo(LinkedHashSet()) { it.id in owned }

    /** "5h 12m" / "12m" / "under a minute" until the lineup changes. */
    fun countdown(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val h = s / 3600; val m = (s % 3600) / 60
        return when {
            h > 0 -> "${h}h ${m}m"
            m > 0 -> "${m}m"
            else -> "under a minute"
        }
    }
}
