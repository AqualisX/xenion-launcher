package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * An achievement: something to do in Fenix, [goal] times. [server]: only the server can tell (friends,
 * the lobby, what you own). They are for show: they never pay coins, and none counts how long you play.
 */
data class Quest(val id: String, val title: String, val how: String, val goal: Int, val art: Int, val server: Boolean = false)

object Quests {
    val ALL = listOf(
        Quest("first_flight", "First flight", "Start a game from Fenix", 1, R.drawable.badge_first_flight),
        Quest("new_world", "New worlds", "Play in 3 different worlds", 3, R.drawable.badge_new_world),
        Quest("server_hopper", "Server hopper", "Quick play on 3 servers", 3, R.drawable.badge_server_hopper),
        Quest("collector", "Collector", "Have 10 mods in one game", 10, R.drawable.badge_collector),
        Quest("mod_smith", "Game smith", "Make a game of your own", 1, R.drawable.badge_mod_smith),
        Quest("decorator", "Decorator", "Change 3 things in Appearance", 3, R.drawable.badge_decorator),
        Quest("new_skin", "Fresh look", "Put on a skin of your own", 1, R.drawable.badge_new_skin),
        Quest("explorer", "Explorer", "Visit all 5 islands", 5, R.drawable.badge_explorer),
        Quest("steady_hand", "Steady hand", "Arrange the game buttons your way", 1, R.drawable.badge_steady_hand),
        Quest("regular", "Regular", "Open Fenix on 7 different days", 7, R.drawable.badge_regular),
        Quest("named", "Name tag", "Pick a name for your Fenix ID", 1, R.drawable.badge_named, true),
        Quest("first_friend", "First friend", "Add a friend", 1, R.drawable.badge_first_friend, true),
        Quest("party", "Party", "Meet a friend in the lobby", 1, R.drawable.badge_party, true),
        Quest("full_lobby", "Full house", "Fill the lobby with 4 players", 1, R.drawable.badge_full_lobby, true),
        Quest("dressed_up", "Dressed up", "Get something from the Shop", 1, R.drawable.badge_dressed_up, true),
        Quest("wardrobe", "Wardrobe", "Own 5 things from the Shop", 1, R.drawable.badge_wardrobe, true),
    )
    private val BY = ALL.associateBy { it.id }
    fun find(id: String): Quest? = BY[id]
    fun of(id: String): Quest = BY.getValue(id)
}

/** What has been done so far, in one small file on the phone. */
class QuestLog(private val file: File) {
    private class Entry(val seen: LinkedHashSet<String> = LinkedHashSet(), var n: Int = 0, var at: String? = null)
    private val all = HashMap<String, Entry>()
    /** Not a quest: something to compare with the next time (the button layout as it was). */
    private var marks = HashMap<String, String>()

    init {
        runCatching {
            val o = JSONObject(file.readText())
            for (q in Quests.ALL) o.optJSONObject(q.id)?.let { e ->
                val s = e.optJSONArray("seen") ?: JSONArray()
                all[q.id] = Entry(LinkedHashSet((0 until s.length()).map { s.getString(it) }), e.optInt("n"), e.optString("at").ifEmpty { null })
            }
            o.optJSONObject("marks")?.let { m -> m.keys().forEach { marks[it] = m.getString(it) } }
        }.onFailure { all.clear() }
    }

    private fun entry(id: String) = all.getOrPut(id) { Entry() }
    @Synchronized fun count(id: String): Int = Quests.of(id).goal.let { g -> if (has(id)) g else (all[id]?.n ?: 0).coerceAtMost(g) }
    @Synchronized fun has(id: String): Boolean = all[id]?.at != null
    @Synchronized fun earned(): List<String> = Quests.ALL.map { it.id }.filter(::has)
    /** Earned here (not the ones only the server can tell). */
    @Synchronized fun mine(): List<String> = earned().filter { !Quests.of(it).server }

    /** Did it, with [what] ("a third island"); each different one counts once. The quest when that was the last one needed. */
    @Synchronized fun note(id: String, what: String = ""): Quest? {
        val q = Quests.find(id) ?: return null
        if (q.server || has(id)) return null
        val e = entry(id)
        if (!e.seen.add(what.take(80))) return null
        return got(q, e, e.seen.size)
    }
    /** There are [n] of them now. */
    @Synchronized fun reach(id: String, n: Int): Quest? {
        val q = Quests.find(id) ?: return null
        if (q.server || has(id) || n <= (all[id]?.n ?: 0)) return null
        return got(q, entry(id), n)
    }
    private fun got(q: Quest, e: Entry, n: Int): Quest? {
        e.n = n
        val done = n >= q.goal
        if (done) { e.at = java.time.LocalDate.now().toString(); e.seen.clear() }
        save(); return q.takeIf { done }
    }

    /** Adds what the server has; returns those that are new here. */
    @Synchronized fun merge(server: Map<String, String>): List<Quest> {
        val new = server.filterKeys { Quests.find(it) != null && !has(it) }
        for ((id, at) in new) entry(id).at = at
        if (new.isNotEmpty()) save()
        return new.keys.map { Quests.of(it) }
    }
    /** True when [now] is different from the last time (and there was a last time). */
    @Synchronized fun changed(name: String, now: String): Boolean {
        val was = marks.put(name, now)
        if (was != now) save()
        return was != null && was != now
    }

    private fun save() {
        val o = JSONObject()
        for ((id, e) in all) o.put(id, JSONObject().put("n", e.n).put("seen", JSONArray(e.seen.toList())).put("at", e.at ?: ""))
        o.put("marks", JSONObject(marks as Map<*, *>))
        runCatching { val t = File(file.path + ".part"); t.writeText(o.toString()); if (!t.renameTo(file)) { file.delete(); t.renameTo(file) } }
    }

    companion object {
        /** badges_sync's answer: id to day. */
        fun parse(json: String): Map<String, String>? = runCatching {
            val a = JSONArray(json); (0 until a.length()).map { a.getJSONObject(it) }.associate { it.getString("id") to it.optString("at").ifEmpty { "2026" } }
        }.getOrNull()
    }
}
