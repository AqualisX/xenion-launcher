package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.cloud.Card
import com.xenoorigin.xenion.cloud.Talk
import kotlinx.coroutines.delay

internal const val CHAT = "chat"
internal const val VOICE = "voice"

/** Opens the chat; a number while there is something new. */
@Composable
internal fun ChatButton(unread: Int, open: Boolean, haze: GlassBackdrop, onClick: () -> Unit) = Row(
    Modifier.height(48.dp).glass(haze, 8.dp).pressable(role = Role.Button) { onClick() }
        .semantics(mergeDescendants = true) { contentDescription = if (open) "Close the chat" else if (unread > 0) "Chat, $unread new" else "Chat" }.padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
) {
    BasicText("Chat", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
    if (unread > 0) BasicText(
        if (unread > 9) "9+" else "$unread", style = Type.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Xc.OnAccent),
        modifier = Modifier.clip(CircleShape).background(Xc.aBase).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** What someone just said, over their head for a few seconds. ([x], [y]): just over their name; [lean]: how much of it goes to the left (or right, below 0), away from the others. */
@Composable
internal fun SaidOver(line: Party.Line?, still: Boolean, x: Float, y: Float, lean: Float) {
    fun left() = if (line == null) 0L else SHOWN_MS - (android.os.SystemClock.uptimeMillis() - line.at)
    var on by remember(line?.id) { mutableStateOf(left() > 0) }
    LaunchedEffect(line?.id) { delay(left().coerceAtLeast(0)); on = false }
    if (line == null) return
    AnimatedVisibility(
        on,
        Modifier.layout { m, c ->
            val p = m.measure(c.copy(minWidth = 0, minHeight = 0))
            layout(0, 0) { p.place((x - p.width * (0.5f + lean)).toInt(), (y - p.height - 4.dp.toPx()).toInt()) }
        },
        enter = if (still) fadeIn(tween(80)) else scaleIn(spring(0.7f, 420f), 0.8f) + fadeIn(tween(120)), exit = fadeOut(tween(220)),
    ) {
        BasicText(
            line.text, style = Type.Body.copy(fontSize = 12.sp, color = Color(0xFF14161B)), maxLines = 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.94f)).padding(horizontal = 10.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "${line.name}: ${line.text}" },
        )
    }
}
private const val SHOWN_MS = 7_000L

/** Over the buttons at the bottom: the chat, or the profile of someone in the lobby. */
@Composable
internal fun LobbyPanel(vm: LauncherViewModel, haze: GlassBackdrop, chat: Boolean, voice: Boolean, who: Card?, still: Boolean, modifier: Modifier, askMic: () -> Unit, onClose: () -> Unit) {
    var last by remember { mutableStateOf<Card?>(null) }
    var talk by remember { mutableStateOf(false) }
    if (who != null) last = who else if (chat || voice) last = null
    if (voice) talk = true else if (chat) talk = false
    AnimatedVisibility(
        chat || voice || who != null, modifier.imePadding().padding(bottom = 56.dp),
        enter = if (still) fadeIn(tween(80)) else slideInVertically(spring(0.85f, 380f)) { it / 6 } + fadeIn(tween(140)),
        exit = if (still) fadeOut(tween(80)) else slideOutVertically(tween(160)) { it / 8 } + fadeOut(tween(140)),
    ) {
        val c = last
        Box(Modifier.width(if (c != null) 270.dp else 300.dp).heightIn(max = 250.dp).glass(haze, 14.dp)) {
            if (c != null) FriendCard(vm, inLobby(vm, c), Modifier.fillMaxWidth(), onClose) else if (talk) com.xenoorigin.xenion.voice.VoicePanel(vm.voice, askMic) else Chat(vm.party)
        }
    }
}

@Composable
private fun Chat(party: Party) {
    var text by remember { mutableStateOf("") }
    var why by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    val n = party.lines.size
    LaunchedEffect(party.lines.lastOrNull()?.id) { if (n > 0) list.scrollToItem(n - 1) }
    Column(Modifier.background(Xc.Ground.copy(alpha = 0.5f)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (n == 0) BasicText("Say hello. Only the people here can read this, and it's gone once you leave.", style = Type.Small.copy(color = Xc.Text.copy(alpha = 0.78f)), modifier = Modifier.padding(4.dp))
        else LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), list, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(party.lines, key = { it.id }) { l ->
                BasicText(buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = if (l.mine) Xc.Accent else Xc.Text)) { append(l.name) }
                    append("  "); withStyle(SpanStyle(color = Xc.Text.copy(alpha = 0.9f))) { append(l.text) }
                }, style = Type.Body.copy(fontSize = 13.sp), modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
        why?.let { AqNote(it, color = Xc.Text) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AqField(text, { text = it }, "Message", Modifier.weight(1f), max = Talk.LONGEST, hint = Xc.Text.copy(alpha = 0.78f))
            AqButton("Send", filled = true, enabled = !busy && text.isNotBlank(), modifier = Modifier.width(72.dp)) {
                busy = true; why = null
                party.say(text) { w -> busy = false; why = w; if (w == null) text = "" }
            }
        }
    }
}
