package com.xenoorigin.xenion.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenoorigin.xenion.cloud.Talk
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Voice as the launcher and the game both use it. They are two processes: whichever is on the screen holds the
 * calls. A small file says which lobby you joined voice in, so the game goes on where the launcher stopped
 * (listening; your mic stays shut until you open it).
 */
class LobbyVoice(context: Context, me: () -> String?, calls: Calls = makeCalls(context)) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("xenion", 0)
    private val room = File(app.filesDir, "voice_room")
    private val out = Executors.newSingleThreadExecutor()
    val voice = Voice(me, calls, { to, body -> out.execute { runCatching { Talk.signal(app.filesDir, to, body) } } }, SystemClock::elapsedRealtime, { UUID.randomUUID().toString().take(13) })
        .also { it.muted = prefs.getStringSet(MUTED, null).orEmpty().toSet() }
    private var host: String? = null
    /** There is someone to talk with, and the server knows how. */
    var here by mutableStateOf(false); private set
    /** Hold the button to talk, instead of a tap that opens and shuts the mic. */
    var hold by mutableStateOf(prefs.getString(MODE, null) == "hold"); private set
    fun holdToTalk(on: Boolean) { hold = on; voice.mic(false); prefs.edit().putString(MODE, if (on) "hold" else "tap").apply() }

    val canRecord: Boolean get() = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Who else is in the lobby of [host] now (id to name), and whether the server [knows] voice. Call every second or two. */
    fun beat(host: String?, others: Map<String, String>, knows: Boolean) {
        val with = if (knows && host != null) others else emptyMap()
        if (this.host != null && this.host != host && voice.on) leave()
        this.host = host; here = with.isNotEmpty()
        val was = voice.on
        voice.who(with)
        if (was && !voice.on) room.delete() // everyone left
        if (!voice.on && here && joinedIn(host)) voice.join()
        if (voice.on) { voice.tick(); keep() }
    }
    private fun joinedIn(host: String?) = runCatching { room.lastModified() > System.currentTimeMillis() - KEPT_MS && room.readText() == host }.getOrDefault(false)
    private fun keep() { runCatching { host?.let(room::writeText) } }

    fun join() { voice.join(); if (voice.on) keep() }
    fun leave() { voice.leave(); room.delete() }
    /** This process goes off the screen: its calls end, and the next one on the screen goes on. */
    fun pause() { voice.leave() }

    fun mute(id: String, off: Boolean) { voice.mute(id, off); prefs.edit().putStringSet(MUTED, voice.muted.toSet()).apply() }

    companion object {
        private const val MODE = "voice_mode"; private const val MUTED = "voice_muted"
        private const val KEPT_MS = 10 * 60_000L
        /** What carries the sound; tests put their own here. */
        internal var makeCalls: (Context) -> Calls = ::WebRtcCalls
    }
}
