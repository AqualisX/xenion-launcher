package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Live emotes between Aqualis players on the same Minecraft server, over Supabase Realtime
 * Broadcast (protocol 1.0.0, see supabase.com/docs/guides/realtime/protocol). One public channel
 * per server: "aq-" + the server key the mod sends (a hash, not the address). Messages carry only
 * {"n": player name, "e": emote}. Nothing is stored on the server. Only used while the player
 * shares in Aqualis mark and plays on a server.
 */
class EmoteLink(private val onEmote: (name: String, emote: String) -> Unit) {
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private val timer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "aqualis-emotes").apply { isDaemon = true } }
    private var socket: WebSocket? = null
    private var server: String? = null
    private var joined = false
    private var ref = 0
    private var heartbeat: ScheduledFuture<*>? = null
    private var retry = 0

    /** Join the channel for this server key; null leaves. Safe to call often with the same key. */
    @Synchronized fun follow(key: String?) {
        val k = key?.takeIf { KEY.matches(it) }
        if (k == server) return
        close()
        server = k
        if (k != null && AqualisList.configured) open()
    }

    /** Your emote, to the others on this server. */
    @Synchronized fun send(name: String, emote: String) {
        val s = server ?: return
        if (!joined || !AqualisList.validName(name) || emote !in EMOTES) return
        socket?.send(emoteMessage(s, (++ref).toString(), name, emote))
    }

    @Synchronized fun close() {
        heartbeat?.cancel(false); heartbeat = null
        socket?.close(1000, null); socket = null
        joined = false; server = null; retry = 0
    }

    @Synchronized private fun open() {
        val s = server ?: return
        val url = BuildConfig.AQUALIS_URL.trimEnd('/').replaceFirst("https://", "wss://") +
            "/realtime/v1/websocket?apikey=" + BuildConfig.AQUALIS_KEY + "&vsn=1.0.0"
        socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                synchronized(this@EmoteLink) {
                    if (socket !== webSocket) return
                    webSocket.send(joinMessage(s, (++ref).toString()))
                    heartbeat?.cancel(false)
                    heartbeat = timer.scheduleWithFixedDelay({
                        synchronized(this@EmoteLink) { if (socket === webSocket) webSocket.send(heartbeatMessage((++ref).toString())) }
                    }, 25, 25, TimeUnit.SECONDS)
                }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (socket !== webSocket) return
                if (isJoinOk(text)) synchronized(this@EmoteLink) { joined = true; retry = 0; EngineLog.line("Aqualis emotes: joined the server channel") }
                parseEmote(text)?.let { (n, e) -> onEmote(n, e) }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                synchronized(this@EmoteLink) {
                    if (socket !== webSocket) return
                    socket = null; joined = false
                    heartbeat?.cancel(false); heartbeat = null
                    val wait = minOf(60L, 5L shl minOf(retry++, 4))
                    EngineLog.line("Aqualis emotes: connection lost ($t), trying again in ${wait}s")
                    timer.schedule({ synchronized(this@EmoteLink) { if (socket == null && server == s) open() } }, wait, TimeUnit.SECONDS)
                }
            }
        })
    }

    companion object {
        val EMOTES = setOf("wave", "dance", "cheer", "clap", "bow", "sit", "point", "shrug", "facepalm")
        private val KEY = Regex("[0-9a-f]{16}")

        fun topic(server: String) = "realtime:aq-$server"

        fun joinMessage(server: String, ref: String) =
            """{"topic":"${topic(server)}","event":"phx_join","payload":{"config":{"broadcast":{"ack":false,"self":false},"presence":{"enabled":false},"private":false}},"ref":"$ref","join_ref":"1"}"""

        fun heartbeatMessage(ref: String) = """{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"$ref"}"""

        fun emoteMessage(server: String, ref: String, name: String, emote: String) =
            """{"topic":"${topic(server)}","event":"broadcast","payload":{"type":"broadcast","event":"emote","payload":{"n":"$name","e":"$emote"}},"ref":"$ref","join_ref":"1"}"""

        /** A reply that says our phx_join worked. */
        fun isJoinOk(text: String) =
            Regex(""""event"\s*:\s*"phx_reply"""").containsMatchIn(text) && Regex(""""status"\s*:\s*"ok"""").containsMatchIn(text) &&
                Regex(""""topic"\s*:\s*"realtime:aq-""").containsMatchIn(text)

        /** Someone's emote from the channel, or null for anything else or anything odd. */
        fun parseEmote(text: String): Pair<String, String>? {
            if (text.length > 2048) return null
            if (!Regex(""""event"\s*:\s*"broadcast"""").containsMatchIn(text)) return null
            if (!Regex(""""event"\s*:\s*"emote"""").containsMatchIn(text)) return null
            val n = Regex(""""n"\s*:\s*"([A-Za-z0-9_]{1,16})"""").find(text)?.groupValues?.get(1) ?: return null
            val e = Regex(""""e"\s*:\s*"([a-z]{1,10})"""").find(text)?.groupValues?.get(1)?.takeIf { it in EMOTES } ?: return null
            return n to e
        }
    }
}
