package com.xenoorigin.xenion.engine

import android.os.SystemClock
import android.util.Log
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * Receives the FPS that Xenion Client (the Fabric mod) sends once a second while in a world.
 * The game runs inside this app's game process, so it talks over the loopback address only.
 */
object FpsListener {
    const val PORT = 47653
    @Volatile private var last: String? = null
    @Volatile private var lastAt = 0L
    @Volatile private var started = false
    @Volatile private var boxes: List<ClientTools.Box> = emptyList()
    @Volatile private var boxesAt = 0L
    @Volatile private var waypoints: WaypointLink.Report? = null
    @Volatile private var waypointsAt = 0L
    /** Gets the mod's "ui …" requests (pause menu buttons), on the listener thread. */
    @Volatile var onUi: ((String) -> Unit)? = null
    /** Gets the mod's "near …" lists (players around you, for the Fenix player list), on the listener thread. */
    @Volatile var onNear: ((String) -> Unit)? = null
    /** Gets the mod's "where <token> <address>" (the server you're on), on the listener thread. */
    @Volatile var onWhere: ((String) -> Unit)? = null
    /** Gets the mod's "pic …" (how soft FPS Boost wants the picture), on the listener thread. */
    @Volatile var onPicture: ((String) -> Unit)? = null
    /** Gets the name of a fight clip the mod just saved ("replay <name>"), on the listener thread. */
    @Volatile var onReplay: ((String) -> Unit)? = null

    /** The mod's waypoint list, while the waypoint sheet asks for it; null when nothing came in the last 2.5 seconds. */
    fun waypoints(): WaypointLink.Report? =
        if (SystemClock.elapsedRealtime() - waypointsAt > 2500) null else waypoints

    fun start() {
        if (started) return
        started = true
        Thread({
            runCatching {
                DatagramSocket(null).use { s ->
                    s.reuseAddress = true
                    // IPv4 on purpose: Android's getLoopbackAddress() is ::1, but the game sends to 127.0.0.1
                    s.bind(InetSocketAddress(InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)), PORT))
                    EngineLog.line("FPS listener ready on 127.0.0.1:$PORT")
                    val buf = ByteArray(16384)
                    var first = true
                    while (true) {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        val text = String(p.data, 0, p.length, Charsets.US_ASCII)
                        val hud = if (text.startsWith("wps ") || text.startsWith("ui ") || text.startsWith("near ") || text.startsWith("where ") || text.startsWith("replay ") || text.startsWith("pic ")) null else ClientTools.parseBoxes(text)
                        if (text.startsWith("replay ")) {
                            onReplay?.invoke(text.removePrefix("replay ").trim())
                        } else if (text.startsWith("pic ")) {
                            onPicture?.invoke(text)
                        } else if (text.startsWith("ui ")) {
                            onUi?.invoke(text)
                        } else if (text.startsWith("near ")) {
                            onNear?.invoke(text)
                        } else if (text.startsWith("where ")) {
                            onWhere?.invoke(text)
                        } else if (text.startsWith("wps ")) {
                            WaypointLink.parse(text)?.let { waypoints = it; waypointsAt = SystemClock.elapsedRealtime() }
                        } else if (hud != null) {
                            boxes = hud; boxesAt = SystemClock.elapsedRealtime()
                        } else {
                            last = text
                            lastAt = SystemClock.elapsedRealtime()
                            if (first) { first = false; EngineLog.line("FPS received: $last") }
                        }
                    }
                }
            }.onFailure { EngineLog.line("FPS listener stopped: $it"); started = false }
        }, "xenion-fps").apply { isDaemon = true }.start()
    }

    /** Where the mod drew each HUD tool, while the HUD editor is open; null when nothing came in the last 1.5 seconds. */
    fun hudBoxes(): List<ClientTools.Box>? =
        if (SystemClock.elapsedRealtime() - boxesAt > 1500) null else boxes

    /** "57 FPS (low 36)", or null when nothing arrived in the last 4 seconds. */
    fun latest(): String? =
        if (SystemClock.elapsedRealtime() - lastAt > 4000) null else Stats.fps(last)
}
