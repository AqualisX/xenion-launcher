package com.xenoorigin.xenion.cloud

import com.xenoorigin.xenion.engine.Wear
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Who stands in the lobby you're in ([members], you too; empty when you're alone), and who asks you into theirs. */
data class Lobby(val host: String?, val members: List<Card>, val invites: List<Card>) {
    fun hostedBy(id: String?) = host != null && host == id
    fun others(me: String?) = members.filter { it.id != me }
    /** Friends come into your own lobby, while there is a place. */
    fun canInvite(me: String?) = (host == null || hostedBy(me)) && members.size < Lobbies.MOST
}

/** What you wear, as friends in your lobby see it. A picture of your own on a cape stays on the phone. */
data class Worn(val cape: String?, val gloves: String?, val wear: List<String>) {
    companion object {
        fun of(config: Map<String, String>) = Worn(
            "mark".takeIf { config["cape"] == "1" && com.xenoorigin.xenion.ui.CapeArt.chosen(config) == "mark" },
            if (config["gloves"] != "1") null else if (config["gloves_aura"] == "off") "vampire_plain" else "vampire",
            Wear.shared(config),
        )
    }
}

/** The lobby you share with friends, and how many have Fenix open. */
object Lobbies {
    /** You and up to three friends. */
    const val MOST = 4

    fun parse(json: String): Lobby? = runCatching {
        val o = JSONObject(json)
        fun cards(k: String) = (o.optJSONArray(k) ?: JSONArray()).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(Cards::parse) } }
        Lobby(if (o.isNull("host")) null else o.optString("host"), cards("members").take(MOST), cards("invites").take(5))
    }.getOrNull()

    /** You're still here and wear [w]; how the lobby is now. null: no connection, or a server without lobbies. */
    fun beat(filesDir: File, w: Worn): Lobby? = Cloud.rpc(filesDir, "lobby_beat",
        JSONObject().put("p_cape", w.cape ?: JSONObject.NULL).put("p_gloves", w.gloves ?: JSONObject.NULL).put("p_wear", JSONArray(w.wear)).toString())?.let(::parse)

    fun invite(filesDir: File, id: String): String = Cards.word(Cloud.rpc(filesDir, "lobby_invite", JSONObject().put("p_to", id).toString()))
    fun answer(filesDir: File, id: String, accept: Boolean): String = Cards.word(Cloud.rpc(filesDir, "lobby_answer", JSONObject().put("p_from", id).put("p_accept", accept).toString()))
    fun leave(filesDir: File) { Cloud.rpc(filesDir, "lobby_leave", "{}") }
    fun remove(filesDir: File, id: String) { Cloud.rpc(filesDir, "lobby_remove", JSONObject().put("p_id", id).toString()) }

    /** What to say after asking or answering; null when the screen shows it anyway. */
    fun message(r: String, name: String): String? = when (r) {
        "sent", "already", "joined", "declined" -> null
        "here" -> "$name is already here."
        "not_friend" -> "You and $name aren't friends any more."
        "not_host" -> "Only the one whose lobby it is can invite. Leave it to start your own."
        "full" -> "The lobby is full. It holds four."
        "gone" -> "That invite has run out."
        "slow_down" -> "That's a lot at once. Try again in a minute."
        "offline" -> "Couldn't reach Fenix. Check your connection."
        else -> "That didn't work."
    }

    // ---- how many have Fenix open ----
    private const val KEY = "open.key"
    /** The server counts a number for 5 minutes after it was last heard; past this it is surely forgotten. */
    private const val FORGOTTEN_MS = 10 * 60_000L

    /**
     * The random number this phone is counted by. It says nothing about you or the phone. Coming back from
     * the game starts the app again: the number is still counted then, so it goes on with the same one
     * (a new one would count you twice). Once the server has forgotten it, there is a new one.
     */
    fun openKey(cacheDir: File, now: Long = System.currentTimeMillis()): String {
        val f = File(cacheDir, KEY)
        key(cacheDir)?.let { if (now - f.lastModified() in 0..FORGOTTEN_MS) return it }
        val k = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        runCatching { f.writeText(k) }
        return k
    }
    /** Counts this phone and says how many have Fenix open, or null. Remembers when it was last counted. */
    fun count(cacheDir: File, k: String): Int? { runCatching { File(cacheDir, KEY).setLastModified(System.currentTimeMillis()) }; return online(k) }
    fun key(cacheDir: File): String? = runCatching { File(cacheDir, KEY).readText() }.getOrNull()?.takeIf { it.matches(Regex("[0-9a-f]{32}")) }

    /** Counts this app ([key]; null only asks) and says how many are open now, or null. */
    fun online(key: String?): Int? {
        if (!com.xenoorigin.xenion.engine.AqualisList.configured) return null
        return Cloud.anonRpc("fenix_online", JSONObject().put("p_key", key ?: JSONObject.NULL).toString())?.trim()?.toIntOrNull()?.takeIf { it >= 0 }
    }
}
