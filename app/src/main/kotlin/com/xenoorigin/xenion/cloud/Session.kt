package com.xenoorigin.xenion.cloud

import org.json.JSONObject

/**
 * A signed-in Aqualis account: the short-lived access token (a JWT the server checks), the refresh
 * token that gets a new one, when the access token runs out, and who it is. Never log any of it.
 */
data class Session(val access: String, val refresh: String, val expiresAt: Long, val userId: String, val email: String?) {
    override fun toString() = "Session(user=$userId)" // keeps the tokens out of logs and crash reports

    object Parse {
        /** Supabase Auth's token answer: {"access_token","refresh_token","expires_in","user":{"id","email"}}. */
        fun token(json: String, nowMs: Long): Session? = runCatching {
            val o = JSONObject(json)
            val access = o.optString("access_token").takeIf { it.isNotBlank() } ?: return null
            val refresh = o.optString("refresh_token").takeIf { it.isNotBlank() } ?: return null
            val user = o.optJSONObject("user") ?: return null
            val id = user.optString("id").takeIf { it.isNotBlank() } ?: return null
            val email = user.optString("email").takeIf { it.isNotBlank() && !user.isNull("email") }
            Session(access, refresh, nowMs + o.optLong("expires_in", 3600L) * 1000L, id, email)
        }.getOrNull()
    }
}
