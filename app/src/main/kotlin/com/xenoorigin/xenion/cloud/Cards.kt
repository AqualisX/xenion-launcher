package com.xenoorigin.xenion.cloud

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** How a profile looks: its picture, the frame round it, its colour, a line about you and up to three achievements. */
data class Look(
    val avatar: String = "skin", val frame: String = "none", val accent: String = "red",
    val about: String = "", val shown: List<String> = emptyList(), val banner: String = "tide",
) {
    fun text(): String = JSONObject().put("avatar", avatar).put("frame", frame).put("accent", accent).put("about", about).put("shown", JSONArray(shown)).put("banner", banner).toString()

    companion object {
        const val ABOUT = 120
        const val SHOWN = 3
        val AVATARS = listOf("skin", "fenix", "ember", "night", "forest", "frost", "blossom")
        const val CUSTOM = "custom"
        val FRAMES = listOf("none", "line", "ember", "petals", "frost", "gold")
        val ACCENTS = linkedMapOf("red" to 0xFFE23A4D, "orange" to 0xFFF08A3C, "gold" to 0xFFE6B84A, "green" to 0xFF5DBB63, "teal" to 0xFF35B5A6, "blue" to 0xFF4C8DF0, "pink" to 0xFFF07FA8, "grey" to 0xFFA89C9F)
        private val BADGE = Regex("[a-z_]{3,24}")

        /** One line, no odd characters, not too long. */
        fun about(s: String) = s.replace(Regex("[\\p{Cntrl}\\s]+"), " ").trim().take(ABOUT)

        fun of(text: String?): Look = runCatching { of(JSONObject(text!!)) }.getOrDefault(Look())
        fun of(o: JSONObject): Look {
            fun one(k: String, from: Collection<String>, other: String) = if (o.isNull(k)) other else o.optString(k).takeIf { it in from } ?: other
            val s = o.optJSONArray("shown") ?: JSONArray()
            return Look(
                one("avatar", AVATARS + CUSTOM, "skin"), one("frame", FRAMES, "none"), one("accent", ACCENTS.keys, "red"),
                if (o.isNull("about")) "" else about(o.optString("about")), (0 until s.length()).map { s.optString(it) }.filter(BADGE::matches).distinct().take(SHOWN),
                one("banner", Profiles.BANNERS + Profiles.CUSTOM, "tide"),
            )
        }
    }
}

/** Someone's profile as friends see it, with who they are in the game and what they wear (in the lobby). */
data class Card(
    val id: String, val name: String, val look: Look, val mcName: String?, val skin: String?, val slim: Boolean,
    val since: String?, val badges: Int, val cape: String?, val gloves: String?, val wear: List<String>,
)

object Cards {
    private val ID = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")
    private val SKIN = Regex("[0-9a-f]{16,64}")
    private val WEAR = Regex("[a-z0-9_]{1,32}")

    fun parse(json: String): Card? = runCatching { parse(JSONObject(json)) }.getOrNull()
    fun parse(o: JSONObject): Card? {
        val id = o.optString("id").takeIf { ID.matches(it) } ?: return null
        fun str(k: String, r: Regex) = if (o.isNull(k)) null else o.optString(k).takeIf { r.matches(it) }
        val w = o.optJSONArray("wear") ?: JSONArray()
        return Card(
            id, str("name", NAME) ?: "New player", Look.of(o), str("mc_name", NAME), str("skin", SKIN), o.optBoolean("slim", false),
            str("since", Regex("\\d{4}-\\d\\d-\\d\\d")), o.optInt("badges").coerceIn(0, 99), str("cape", WEAR), str("gloves", WEAR),
            (0 until w.length()).map { w.optString(it) }.filter(WEAR::matches).take(8),
        )
    }
    private val NAME = Regex("[A-Za-z0-9_]{3,16}")

    /** Your card, or a friend's. */
    fun get(filesDir: File, id: String? = null): Card? =
        Cloud.rpc(filesDir, "profile_card", JSONObject().put("p_id", id ?: JSONObject.NULL).toString())?.let(::parse)

    /** "ok", "bad", "slow_down", "refused" or "offline". */
    fun style(filesDir: File, l: Look): String = word(Cloud.rpc(filesDir, "profile_style",
        JSONObject().put("p_avatar", l.avatar).put("p_frame", l.frame).put("p_accent", l.accent).put("p_about", l.about).put("p_shown", JSONArray(l.shown)).toString()))

    /** Who you are in the game, so friends see the same player: the name, and the skin when it is one from Mojang. */
    fun game(filesDir: File, name: String, skin: String?, slim: Boolean): Boolean =
        Cloud.rpc(filesDir, "profile_game", JSONObject().put("p_name", name).put("p_skin", skin ?: JSONObject.NULL).put("p_slim", slim).toString())?.trim() == "true"

    /** Sends the achievements this phone saw; the server's whole list, or null. */
    fun badges(filesDir: File, mine: List<String>): String? = Cloud.rpc(filesDir, "badges_sync", JSONObject().put("p_ids", JSONArray(mine)).toString())

    internal fun word(r: String?) = r?.trim()?.trim('"')?.takeIf { it.matches(Regex("[a-z_]{2,12}")) } ?: "offline"
}
