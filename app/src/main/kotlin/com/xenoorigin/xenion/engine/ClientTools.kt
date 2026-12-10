package com.xenoorigin.xenion.engine

import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom
import java.util.Properties

/**
 * Aqualis Client's in-game tools (HUD, keystrokes, zoom, …), as the launcher sees them.
 * The choices live in config/aqualis-client.properties, which the Fabric mod reads when the game starts.
 * While the game runs, the in-game panel changes them live over 127.0.0.1 with a per-launch token,
 * so no other app on the phone can switch them.
 */
object ClientTools {
    const val PORT = 47654
    const val FILE = "config/aqualis-client.properties"

    data class Tool(val key: String, val title: String, val help: String)

    val TOOLS = listOf(
        Tool("fps", "FPS", "Frames per second, top left."),
        Tool("ping", "Ping", "Your latency to the server. Shows - in single player."),
        Tool("cps", "CPS", "Clicks per second: attack | use."),
        Tool("keystrokes", "Keystrokes", "W A S D, mouse buttons and jump, lit while held."),
        Tool("coords", "Coordinates", "X Y Z and the way you're facing."),
        Tool("zoom", "Zoom", "Adds a hold-to-zoom button on the screen."),
        Tool("toggle_sprint", "Toggle sprint", "Tap sprint once to keep running."),
        Tool("boost", "FPS boost", "Fast graphics, no clouds, fewer particles, shorter view distance. Your settings come back when you turn it off."),
    )
    private val KEYS = TOOLS.map { it.key }.toSet()

    fun file(gameDir: File) = File(gameDir, FILE)

    fun read(gameDir: File): Map<String, Boolean> {
        val p = load(file(gameDir))
        return TOOLS.associate { it.key to (p.getProperty(it.key, "0").trim() == "1") }
    }

    fun token(gameDir: File): String = load(file(gameDir)).getProperty("token", "").trim()

    /** Before a launch: keep the player's choices, give this game a fresh token. Returns the token. */
    fun prepare(gameDir: File, random: SecureRandom = SecureRandom()): String {
        val token = ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        write(gameDir, read(gameDir), token)
        return token
    }

    /** Saves one choice (for the next launch too). Unknown keys are ignored. */
    fun save(gameDir: File, key: String, on: Boolean) {
        if (key !in KEYS) return
        write(gameDir, read(gameDir) + (key to on), token(gameDir))
    }

    fun setMessage(token: String, key: String, on: Boolean) = "$token set $key ${if (on) 1 else 0}"
    fun zoomMessage(token: String, held: Boolean) = "$token zoom ${if (held) 1 else 0}"

    /** Fire and forget; call off the main thread. */
    fun send(message: String) {
        runCatching {
            DatagramSocket().use { s ->
                val b = message.toByteArray(Charsets.US_ASCII)
                s.send(DatagramPacket(b, b.size, InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)), PORT))
            }
        }
    }

    private fun write(gameDir: File, values: Map<String, Boolean>, token: String) {
        val f = file(gameDir)
        f.parentFile?.mkdirs()
        val text = buildString {
            append("# Aqualis Client: written by the launcher\n")
            TOOLS.forEach { append(it.key).append('=').append(if (values[it.key] == true) "1" else "0").append('\n') }
            if (token.isNotEmpty()) append("token=").append(token).append('\n')
        }
        val tmp = File(f.parentFile, f.name + ".part")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    private fun load(f: File): Properties = Properties().apply {
        if (f.isFile) runCatching { f.reader().use { load(it) } }
    }
}
