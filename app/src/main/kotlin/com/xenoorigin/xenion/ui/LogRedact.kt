package com.xenoorigin.xenion.ui

/**
 * Takes private things out of a game log before the player copies or shares it: server addresses,
 * IP addresses, chat, the app's folders on the phone, tokens, player UUIDs and the player's own names.
 * What's left still shows what the game and Aqualis did, which is what a bug report needs.
 */
object LogRedact {
    private val CONNECT = Regex("""(Connecting to )[^\s,]+(, ?\d{1,5})?""")
    private val IPV4 = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")
    /** Looks like IPv6: hex groups with "::", or eight full groups (so times like 12:00:01 are left alone). */
    private val IPV6 = Regex("""(?<![\w:])[0-9A-Fa-f]{0,4}(?::[0-9A-Fa-f]{0,4}){2,7}(?![\w:])""")
    private val CHAT = Regex("""(\[CHAT\]) .*""")
    private val GAME_DIR = Regex("""/storage/emulated/\d+/Android/data/[A-Za-z0-9_.]+/files""")
    private val APP_DIR = Regex("""/data/(?:user/\d+|data)/[A-Za-z0-9_.]+/files""")
    private val JWT = Regex("""\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b""")
    private val UUID = Regex("""\b[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}\b""")
    private val NAME = Regex("""^[A-Za-z0-9_]{3,16}$""")

    fun clean(log: String, names: List<String> = emptyList()): String {
        var s = log
        s = CONNECT.replace(s, "$1<server>")
        s = CHAT.replace(s, "$1 <hidden chat>")
        s = GAME_DIR.replace(s, "<game folder>")
        s = APP_DIR.replace(s, "<app folder>")
        s = JWT.replace(s, "<token>")
        s = UUID.replace(s, "<uuid>")
        s = IPV4.replace(s, "<ip>")
        s = IPV6.replace(s) { m -> if (m.value.contains("::") || m.value.count { it == ':' } == 7) "<ip>" else m.value }
        for (n in names.filter { NAME.matches(it) }.sortedByDescending { it.length }) {
            s = Regex("""\b${Regex.escape(n)}\b""").replace(s, "<player>")
        }
        return s
    }
}
