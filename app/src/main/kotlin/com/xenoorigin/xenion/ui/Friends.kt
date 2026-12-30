package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.cloud.ActivityText
import com.xenoorigin.xenion.cloud.Friend
import kotlinx.coroutines.delay

/**
 * Friends: who's online and what they're playing (refreshed every 30 seconds while this page is
 * open), requests to answer, and adding someone by friend code or name.
 */
@Composable
fun FriendsPage(vm: LauncherViewModel) {
    if (vm.account == null) {
        SignedOutFriends(vm)
        return
    }
    LaunchedEffect(vm.account?.userId) {
        while (true) { vm.loadFriends(); delay(30_000) }
    }
    val all = vm.friends
    val online = all.orEmpty().filter { it.state == "friend" && it.online }
    val offline = all.orEmpty().filter { it.state == "friend" && !it.online }
    val requests = all.orEmpty().filter { it.state != "friend" }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1.5f).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                all == null && vm.friendsOffline -> AqNote("Couldn't reach Fenix. Friends need a connection.")
                all == null -> AqNote("Loading your friends…")
                all.isEmpty() -> AqNote("No friends yet. Share your friend code, or add someone by theirs.")
            }
            if (requests.isNotEmpty()) {
                Section("Requests · ${requests.size}")
                requests.forEach { FriendRow(vm, it) }
            }
            if (online.isNotEmpty()) {
                Section("Online · ${online.size}")
                online.forEach { FriendRow(vm, it) }
            }
            if (offline.isNotEmpty()) {
                Section("Offline · ${offline.size}")
                offline.forEach { FriendRow(vm, it) }
            }
        }
        AddFriendCard(vm, Modifier.weight(1f))
    }
}

@Composable
private fun SignedOutFriends(vm: LauncherViewModel) = Column(
    Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
) {
    ArtImage(com.xenoorigin.xenion.R.drawable.badge_party, Modifier.size(96.dp), androidx.compose.ui.layout.ContentScale.Fit)
    BasicText("Play together", style = Type.Title.copy(fontSize = 20.sp))
    BasicText(
        if (vm.cloudOn) "Sign in with a Fenix ID to add friends and bring them into your lobby."
        else if (com.xenoorigin.xenion.BuildConfig.SANDBOX) "Friends are only in the real app." else "Friends aren't set up in this build.",
        style = Type.Body.copy(color = Xc.Muted),
    )
    if (vm.cloudOn) AqButton("Sign in", filled = true, said = "Sign in or create a Fenix ID", modifier = Modifier.width(160.dp)) { vm.signInOpen = true }
}

@Composable
private fun Section(title: String) {
    BasicText(title, style = Type.Label.copy(color = Xc.Muted, fontSize = 13.sp), modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun FriendRow(vm: LauncherViewModel, f: Friend) {
    var more by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().glassChip(12.dp, false)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(64.dp).height(36.dp)) {
                ProfileBanner(f.banner, null, Modifier.fillMaxSize(), soft(8.dp))
                if (f.state == "friend") Box(
                    Modifier.align(Alignment.BottomEnd).padding(3.dp).size(10.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)).padding(2.dp).clip(CircleShape)
                        .background(if (f.online) Color(0xFF3BE48A) else Color(0xFF6B7280)),
                )
            }
            Column(Modifier.weight(1f)) {
                BasicText(f.name, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(ActivityText.line(f), style = Type.Small.copy(color = if (f.online) Xc.Accent else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            when (f.state) {
                "incoming" -> {
                    AqButton("Accept", filled = true, said = "Accept ${f.name}", modifier = Modifier.width(84.dp)) { vm.friendAction(f, "accept") }
                    AqButton("Decline", filled = false, said = "Decline ${f.name}", modifier = Modifier.width(84.dp)) { vm.friendAction(f, "decline") }
                }
                "outgoing" -> AqButton("Cancel", filled = false, said = "Cancel request to ${f.name}", modifier = Modifier.width(84.dp)) { vm.friendAction(f, "remove") }
                else -> Box(
                    Modifier.size(36.dp).clip(CircleShape).pressable { more = !more }.semantics { contentDescription = "More for ${f.name}" },
                    contentAlignment = Alignment.Center,
                ) { BasicText("···", style = Type.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)) }
            }
        }
        if (more) Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AqButton("Remove friend", filled = false, modifier = Modifier.weight(1f)) { more = false; vm.friendAction(f, "remove") }
            AqButton("Block", filled = false, said = "Block ${f.name}. They can't add you again.", modifier = Modifier.weight(1f)) { more = false; vm.friendAction(f, "block") }
        }
    }
}

@Composable
private fun AddFriendCard(vm: LauncherViewModel, modifier: Modifier) {
    var who by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(modifier.glassChip(14.dp, false).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("Add a friend", style = Type.Label.copy(fontSize = 15.sp))
        vm.profile?.let { FriendCodeChip(it.friendCode) }
        AqField(who, { who = it.filter { c -> c.isLetterOrDigit() || c == '_' } }, "Friend code or name", max = 16)
        AqButton(if (busy) "Sending…" else "Send request", filled = true, enabled = !busy && who.length >= 3) {
            busy = true; msg = null
            vm.addFriend(who) { m -> busy = false; msg = m; if (m.startsWith("Request") || m.startsWith("You're")) who = "" }
        }
        msg?.let { AqNote(it, color = Xc.Accent) }
        AqNote("Friends see your name, banner and, if you allow it in your profile, the game version and server you're on. Never your email or a server's IP address.")
    }
}
