package com.xenoorigin.xenion.cloud

import org.json.JSONObject
import java.io.File

/** A line of chat from someone in your lobby, or ([call]) what their phone needs to start a voice call with yours. */
data class Note(val id: Long, val from: String, val call: Boolean, val body: String)
/** What came since the last look. [last]: where to go on from. */
data class Mail(val last: Long, val notes: List<Note>)

/** Talking with the friends in your lobby. The server keeps nothing once you have all left. */
object Talk {
    const val LONGEST = 200
    private const val LONGEST_CALL = 16_000
    private val ID = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

    fun parse(json: String): Mail? = runCatching {
        val o = JSONObject(json); val a = o.getJSONArray("mail")
        Mail(o.getLong("last"), (0 until a.length()).mapNotNull { i ->
            val n = a.optJSONObject(i) ?: return@mapNotNull null
            val from = n.optString("from").takeIf(ID::matches) ?: return@mapNotNull null
            val call = when (n.optString("kind")) { "chat" -> false; "call" -> true; else -> return@mapNotNull null }
            val body = n.optString("body").take(if (call) LONGEST_CALL else LONGEST).ifBlank { return@mapNotNull null }
            Note(n.optLong("id"), from, call, body)
        })
    }.getOrNull()

    /** null: no connection, or a server without chat. */
    fun mail(filesDir: File, after: Long): Mail? = Cloud.rpc(filesDir, "lobby_mail", JSONObject().put("p_after", after).toString())?.let(::parse)
    fun say(filesDir: File, text: String): String = Cards.word(Cloud.rpc(filesDir, "lobby_say", JSONObject().put("p_text", text).toString()))
    fun signal(filesDir: File, to: String, body: String): String = Cards.word(Cloud.rpc(filesDir, "lobby_signal", JSONObject().put("p_to", to).put("p_body", body).toString()))

    /** Why a line wasn't sent; null when it was. */
    fun message(r: String): String? = when (r) {
        "ok" -> null
        "alone" -> "Nobody else is here now."
        "slow_down" -> "That's a lot at once. Try again in a minute."
        "offline" -> "Couldn't reach Fenix. Check your connection."
        else -> "Couldn't send that."
    }
}
