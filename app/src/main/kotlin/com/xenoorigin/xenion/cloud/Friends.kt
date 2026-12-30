package com.xenoorigin.xenion.cloud

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Someone on your friends list, or a request to or from them. state: "friend", "incoming" or "outgoing".
 * [lobby]: "mine" when they stand in your lobby, "asked" when your invite waits for them. [card]: their profile.
 */
data class Friend(
    val id: String, val name: String, val banner: String, val state: String, val online: Boolean, val version: String?, val server: String?,
    val lobby: String? = null, val card: Card? = null,
)

/** Friends: requests by friend code or name, the list with who's online and what they play, and your own presence. */
object Friends {
    private val ID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val STATES = setOf("friend", "incoming", "outgoing")

    fun parse(json: String): List<Friend>? = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { ID.matches(it) } ?: return@mapNotNull null
            val state = o.optString("state").takeIf { it in STATES } ?: return@mapNotNull null
            fun str(k: String) = if (o.isNull(k)) null else o.optString(k).takeIf { it.isNotBlank() }
            Friend(
                id, str("name")?.take(16) ?: "New player",
                str("banner")?.takeIf { it in Profiles.BANNERS || it == Profiles.CUSTOM } ?: "tide",
                state, o.optBoolean("online", false), str("version")?.take(16), str("server")?.take(64),
            )
        }
    }.getOrNull()

    /** The list with everyone's profile. */
    fun parseCards(json: String): List<Friend>? = runCatching {
        val a = JSONArray(json)
        val cards = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.associate { it.optString("id") to it }
        parse(json)?.map { f ->
            val o = cards.getValue(f.id); val c = o.optJSONObject("card")?.let(Cards::parse)
            f.copy(name = c?.name ?: f.name, banner = c?.look?.banner ?: f.banner, lobby = o.optString("lobby").takeIf { it == "mine" || it == "asked" }, card = c)
        }
    }.getOrNull()

    fun list(filesDir: File): List<Friend>? =
        Cloud.rpc(filesDir, "friends_cards", "{}")?.let(::parseCards) ?: Cloud.rpc(filesDir, "friends_list", "{}")?.let(::parse)

    /** "sent", "friends", "already", "not_found", "slow_down", "refused" or "offline". */
    fun request(filesDir: File, who: String): String {
        val w = who.trim().take(16)
        if (w.isEmpty()) return "not_found"
        return word(Cloud.rpc(filesDir, "friend_request", JSONObject().put("p_who", w).toString()))
    }

    fun requestMessage(r: String): String = when (r) {
        "sent" -> "Request sent."
        "friends" -> "You're friends now."
        "already" -> "You've already asked, or you're friends."
        "not_found" -> "No player with that code or name."
        "slow_down" -> "That's a lot of requests today. Try again tomorrow."
        "offline" -> "Couldn't reach Fenix. Check your connection."
        else -> "Couldn't send that request."
    }

    fun respond(filesDir: File, id: String, accept: Boolean): Boolean? =
        bool(Cloud.rpc(filesDir, "friend_respond", JSONObject().put("p_from", id).put("p_accept", accept).toString()))

    fun remove(filesDir: File, id: String): Boolean? = bool(Cloud.rpc(filesDir, "friend_remove", JSONObject().put("p_id", id).toString()))
    fun block(filesDir: File, id: String): Boolean? = bool(Cloud.rpc(filesDir, "friend_block", JSONObject().put("p_id", id).toString()))

    /** You're playing: [version] and [server] as ActivityText.server gave it. Both null: Fenix is open, no game. */
    fun beat(filesDir: File, version: String?, server: String?): Boolean? =
        bool(Cloud.rpc(filesDir, "presence_beat", JSONObject().put("p_version", version ?: JSONObject.NULL).put("p_server", server ?: JSONObject.NULL).toString()))

    fun leave(filesDir: File) { Cloud.rpc(filesDir, "presence_leave", "{}") }

    /** Names of friends who are online now but weren't (by id) in [before]. */
    fun newlyOnline(before: Set<String>, now: List<Friend>): List<String> =
        now.filter { it.state == "friend" && it.online && it.id !in before }.map { it.name }

    /** "where <token> <address or ->" from the game: the server address, or null if the token is wrong. */
    fun parseWhere(packet: String, token: String): String? {
        val w = packet.trim().split(' ')
        if (w.size != 3 || w[0] != "where" || token.length < 16) return null
        if (!java.security.MessageDigest.isEqual(w[1].toByteArray(), token.toByteArray())) return null
        return w[2].take(255)
    }

    /** "X is online" in the game at most once per friend every 10 minutes. */
    class ToastGate(private val everyMs: Long = 10 * 60_000L) {
        private val last = HashMap<String, Long>()
        @Synchronized fun allow(name: String, nowMs: Long): Boolean {
            val k = name.lowercase(Locale.ROOT)
            val t = last[k]
            if (t != null && nowMs - t < everyMs) return false
            last[k] = nowMs
            return true
        }
    }

    private fun word(r: String?) = r?.trim()?.trim('"')?.takeIf { it.matches(Regex("[a-z_]{2,12}")) } ?: "offline"
    private fun bool(r: String?) = r?.trim()?.toBooleanStrictOrNull()
}
