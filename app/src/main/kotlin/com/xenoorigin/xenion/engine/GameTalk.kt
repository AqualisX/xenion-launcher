package com.xenoorigin.xenion.engine

import android.app.Activity
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.pressable
import com.xenoorigin.xenion.voice.TALKING
import com.xenoorigin.xenion.voice.VoicePanel
import com.xenoorigin.xenion.cloud.Cloud
import com.xenoorigin.xenion.cloud.Lobbies
import com.xenoorigin.xenion.cloud.Lobby
import com.xenoorigin.xenion.cloud.Talk
import com.xenoorigin.xenion.cloud.Worn
import com.xenoorigin.xenion.voice.LobbyVoice
import java.io.File
import java.util.concurrent.Executors

/** Voice with your lobby while you play. Reads the lobby's mailbox only while you are in voice. */
internal class GameTalk(private val activity: Activity, private val gameDir: File) {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val files = activity.filesDir
    private var lobby: Lobby? = null
    private var me: String? = null
    /** null: the server hasn't been asked yet. */
    private var knows: Boolean? = null
    private var asked = 0
    private var last = 0L
    private var over = false; private var busy = false
    val voice = LobbyVoice(activity, { me })

    /** The lobby as [FriendBeat] last heard of it. Any thread. */
    fun heard(l: Lobby?) { if (l != null) main.post { if (!over) { if (l.host != lobby?.host) last = 0L; lobby = l } } }

    private val step = object : Runnable {
        override fun run() {
            if (activity.isDestroyed) return stop()
            val shown = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
            val l = lobby
            if (!shown) voice.pause()
            else if (l != null && !busy) {
                voice.beat(l.host, l.others(me).associate { it.id to it.name }, me != null && knows == true)
                if (voice.voice.on || (knows == null && l.members.size > 1 && asked++ < 5)) read(l)
            }
            main.postDelayed(this, if (voice.voice.connecting) 1_000 else 2_000)
        }
    }
    private fun read(l: Lobby) {
        busy = true
        io.execute {
            val who = runCatching { Cloud.current(files)?.userId }.getOrNull()
            val m = runCatching { Talk.mail(files, last) }.getOrNull()
            // someone we haven't heard of yet: ask who is here
            val new = m?.notes.orEmpty().any { n -> n.call && l.members.none { it.id == n.from } }
            val now = if (new) runCatching { Lobbies.beat(files, Worn.of(ClientTools.read(gameDir))) }.getOrNull() else null
            main.post {
                busy = false
                if (over) return@post
                me = who
                if (m != null) {
                    knows = true; last = maxOf(last, m.last)
                    if (now != null) { lobby = now; voice.beat(now.host, now.others(me).associate { it.id to it.name }, true) }
                    m.notes.filter { it.call }.forEach { voice.voice.receive(it.from, it.body) }
                }
            }
        }
    }
    fun start() { main.postDelayed(step, 2_000) }
    private fun stop() { over = true; voice.pause(); io.shutdown() }
}

/** The names of friends who are talking, small at the top; it takes no touches. */
@androidx.compose.runtime.Composable
internal fun TalkingNow(v: LobbyVoice, modifier: Modifier) {
    val who = v.voice.people.filter { it.loud }
    if (who.isEmpty()) return
    Row(
        modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(TALKING))
        BasicText(who.joinToString(", ") { it.name }, style = Type.Small.copy(color = Color.White, fontWeight = FontWeight.SemiBold), maxLines = 1)
    }
}

/** The voice panel over the game; a tap beside it closes it. */
@androidx.compose.runtime.Composable
internal fun VoiceSheet(state: PanelState, v: LobbyVoice) = Box(
    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pressable { state.voiceOpen = false }, contentAlignment = Alignment.Center,
) {
    Box(
        Modifier.padding(12.dp).width(330.dp).glassPanel(16.dp, 0.95f)
            .clickable(interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { },
    ) { VoicePanel(v, { state.askMic() }) }
}
