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
                    val buf = ByteArray(64)
                    var first = true
                    while (true) {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        last = String(p.data, 0, p.length, Charsets.US_ASCII)
                        lastAt = SystemClock.elapsedRealtime()
                        if (first) { first = false; EngineLog.line("FPS received: $last") }
                    }
                }
            }.onFailure { EngineLog.line("FPS listener stopped: $it"); started = false }
        }, "xenion-fps").apply { isDaemon = true }.start()
    }

    /** "57 FPS (low 36)", or null when nothing arrived in the last 4 seconds. */
    fun latest(): String? =
        if (SystemClock.elapsedRealtime() - lastAt > 4000) null else Stats.fps(last)
}
