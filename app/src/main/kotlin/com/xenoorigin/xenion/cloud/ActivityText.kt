package com.xenoorigin.xenion.cloud

import java.util.Locale

/** What friends see you doing: never a raw IP or a home network's name. */
object ActivityText {
    const val SINGLE = "Singleplayer"
    const val PRIVATE = "A private server"
    private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")
    private val HOST = Regex("""[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+""")
    private val HOME = listOf(".local", ".lan", ".home", ".internal", ".localdomain")

    /** The server address the game is on → "Singleplayer", "A private server" or a lower-case host. */
    fun server(address: String?): String {
        val a = address?.trim().orEmpty()
        if (a.isEmpty() || a == "-") return SINGLE
        if (a.startsWith("[") || a.count { it == ':' } > 1) return PRIVATE // IPv6
        val host = a.substringBefore(':').lowercase(Locale.ROOT).trimEnd('.')
        if (IPV4.matches(host) || host == "localhost") return PRIVATE
        if (HOME.any { host.endsWith(it) }) return PRIVATE
        if (!HOST.matches(host) || host.length > 64) return PRIVATE // no dots (a LAN name) or odd text
        return host
    }

    /** The server a friend is on when anyone can go there too, or null. */
    fun joinable(f: Friend): String? = f.server?.takeIf { f.state == "friend" && f.online && server(it) == it && it != SINGLE && it != PRIVATE }

    /** The line under a friend's name. */
    fun line(f: Friend): String = when (f.state) {
        "incoming" -> "Wants to be friends"
        "outgoing" -> "Request sent"
        else -> when {
            !f.online -> "Offline"
            f.version == null -> "Online"
            f.server == SINGLE -> "Playing ${f.version} · Singleplayer"
            f.server == PRIVATE -> "Playing ${f.version} on a private server"
            f.server != null -> "Playing ${f.version} on ${f.server}"
            else -> "Playing ${f.version}"
        }
    }
}
