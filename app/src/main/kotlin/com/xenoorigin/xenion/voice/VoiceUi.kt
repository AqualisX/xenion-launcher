package com.xenoorigin.xenion.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.AqButton
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import kotlinx.coroutines.delay

internal val TALKING = Color(0xFF3DDC84)

/**
 * The mic button's touch. Not in voice: a tap opens the voice panel. In voice, tap mode: a tap opens or shuts the
 * mic, holding opens the panel. Hold mode: the mic is open while held, a quick tap opens the panel.
 */
@Composable
internal fun Modifier.micTouch(v: LobbyVoice, askMic: () -> Unit, onPanel: () -> Unit): Modifier {
    val panel by rememberUpdatedState(onPanel); val ask by rememberUpdatedState(askMic)
    fun toggle() { if (!v.voice.mic && !v.canRecord) ask() else v.voice.mic(!v.voice.mic) }
    val on = v.voice.on; val hold = v.hold
    LaunchedEffect(on) { while (on) { v.voice.listen(); delay(400) } }
    return semantics {
        role = Role.Button
        contentDescription = when { !on -> "Voice"; v.voice.mic -> "Your mic is on"; else -> "Your mic is off" }
        onClick(if (on) "Turn your mic on or off" else "Open voice") { if (on) toggle() else panel(); true }
        if (on) onLongClick("Open voice") { panel(); true }
    }.pointerInput(on, hold) {
        if (on && hold) awaitEachGesture {
            val down = awaitFirstDown(); down.consume()
            if (v.canRecord) v.voice.mic(true)
            var up = down.uptimeMillis
            try {
                do { val e = awaitPointerEvent(); e.changes.forEach { it.consume(); up = it.uptimeMillis } } while (e.changes.any { it.pressed })
            } finally { v.voice.mic(false) }
            if (up - down.uptimeMillis < 250) panel() else if (!v.canRecord) ask()
        } else detectTapGestures(onLongPress = if (on) { _ -> panel() } else null) { if (on) toggle() else panel() }
    }
}

/** The mic: crossed out while shut, dim while you aren't in voice. */
@Composable
internal fun MicFace(v: LobbyVoice, modifier: Modifier) {
    val open = v.voice.mic
    GlyphIcon(if (v.voice.on && !open) Glyph.MIC_OFF else Glyph.MIC, when { open -> Xc.OnAccent; v.voice.on -> Xc.Text; else -> Xc.Muted }, modifier)
}

/** Joining, who is in voice, muting, and how the button works. Stands on a panel of the caller's. */
@Composable
internal fun VoicePanel(v: LobbyVoice, askMic: () -> Unit, modifier: Modifier = Modifier) {
    val soft = Xc.Text.copy(alpha = 0.78f)
    val small = Type.Small.copy(fontSize = 12.sp, color = soft)
    LaunchedEffect(v) { while (true) { v.voice.listen(); delay(400) } }
    Column(modifier.background(Xc.Ground.copy(alpha = 0.5f)).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (!v.voice.on) {
            BasicText("Talk with your lobby", style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            BasicText("Voices go straight from phone to phone, so people here who use voice can see your IP address. Only join with people you trust.", style = small)
            BasicText("Your mic stays off until you turn it on.", style = small)
            AqButton("Join voice", filled = true) { v.join(); if (v.voice.on && !v.canRecord) askMic() }
            return@Column
        }
        v.voice.people.forEach { p ->
            Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (p.loud) TALKING else if (p.at == Voice.At.ON) Xc.Text.copy(alpha = 0.55f) else Xc.Text.copy(alpha = 0.2f)))
                Column(Modifier.weight(1f)) {
                    BasicText(p.name, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(
                        when { p.muted && p.at == Voice.At.ON -> "Muted by you"; p.loud -> "Talking"; p.at == Voice.At.ON -> "In voice"; p.at == Voice.At.CONNECTING -> "Connecting…"; p.at == Voice.At.FAILED -> "Can't connect. Try another network."; else -> "Not in voice" },
                        style = small.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (p.at == Voice.At.ON || p.muted) AqButton(if (p.muted) "Unmute" else "Mute", filled = false, said = (if (p.muted) "Unmute " else "Mute ") + p.name, modifier = Modifier.width(82.dp)) { v.mute(p.id, !p.muted) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AqButton("Tap to talk", filled = !v.hold, modifier = Modifier.weight(1f)) { v.holdToTalk(false) }
            AqButton("Hold to talk", filled = v.hold, modifier = Modifier.weight(1f)) { v.holdToTalk(true) }
        }
        BasicText(if (v.hold) "Hold the mic button while you talk. A quick tap opens this." else "Tap the mic button to turn your mic on or off. Hold it to open this.", style = small)
        AqButton("Leave voice", filled = false) { v.leave() }
    }
}
