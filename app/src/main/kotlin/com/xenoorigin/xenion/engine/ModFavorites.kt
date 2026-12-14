package com.xenoorigin.xenion.engine

/**
 * The player's favourite mods (the heart on each card in the Client menu), kept on the phone,
 * and which cards the menu shows for a category, a search and the favourites filter.
 */
object ModFavorites {
    /** SharedPreferences ("xenion") key: favourite tool keys, comma-separated. */
    const val PREF = "mod_favorites"

    /** Saved favourites; keys of mods that no longer exist are dropped. */
    fun decode(s: String?): Set<String> {
        if (s.isNullOrBlank()) return emptySet()
        val known = ClientTools.TOOLS.mapTo(HashSet()) { it.key }
        return s.split(',').map { it.trim() }.filterTo(LinkedHashSet()) { it in known }
    }

    fun encode(keys: Set<String>): String = keys.sorted().joinToString(",")

    fun toggle(keys: Set<String>, key: String): Set<String> = if (key in keys) keys - key else keys + key

    /** Cards to show: [group] is a group title (null = All); [query] matches name, help or group. */
    fun shown(
        tools: List<ClientTools.Tool>, group: String?, query: String, favOnly: Boolean, favs: Set<String>,
    ): List<ClientTools.Tool> {
        val q = query.trim().lowercase()
        return tools.filter { t ->
            (group == null || t.group.title == group) &&
                (!favOnly || t.key in favs) &&
                (q.isEmpty() || t.title.lowercase().contains(q) || t.help.lowercase().contains(q) || t.group.title.lowercase().contains(q))
        }
    }

    /** Why the grid is empty, for the line shown in its place. */
    fun emptyMessage(favOnly: Boolean, favCount: Int, query: String): String {
        val q = query.trim()
        return when {
            favOnly && favCount == 0 -> "No favourites yet. Tap ♥ on a mod."
            favOnly && q.isNotEmpty() -> "No favourites match \"$q\"."
            favOnly -> "No favourites in this category."
            else -> "Nothing matches \"$q\"."
        }
    }
}
