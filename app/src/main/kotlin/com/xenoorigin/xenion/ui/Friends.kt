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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.cloud.ActivityText
import com.xenoorigin.xenion.cloud.Friend

/**
 * Friends: who's online and what they're playing, requests to answer, inviting them into your lobby or
 * going where they are, and adding someone by friend code or name. Tap a friend for their profile.
 */
@Composable
fun FriendsPage(vm: LauncherViewModel) {
    if (vm.account == null) {
        SignedOutFriends(vm)
        return
    }
    LaunchedEffect(vm.account?.userId) { vm.loadFriends() }
    val all = vm.friends
    val online = all.orEmpty().filter { it.state == "friend" && it.online }
    val offline = all.orEmpty().filter { it.state == "friend" && !it.online }
    val requests = all.orEmpty().filter { it.state != "friend" }
    val shown = all.orEmpty().firstOrNull { it.id == vm.friendShown && it.state == "friend" }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(if (shown == null) 1.35f else 1f).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                all == null && vm.friendsOffline -> AqNote("Couldn't reach Fenix. Friends need a connection.")
                all == null -> AqNote("Loading your friends…")
                all.isEmpty() -> AqNote("No friends yet. Share your friend code, or add someone by theirs.")
            }
            if (requests.isNotEmpty()) {
                Section("Requests · ${requests.size}")
                requests.forEach { RequestRow(vm, it) }
            }
            if (online.isNotEmpty()) {
                Section("Online · ${online.size}")
                online.forEach { FriendRow(vm, it, it.id == shown?.id, invite = shown == null) }
            }
            if (offline.isNotEmpty()) {
                Section("Offline · ${offline.size}")
                offline.forEach { FriendRow(vm, it, it.id == shown?.id, invite = shown == null) }
            }
        }
        androidx.compose.animation.Crossfade(shown?.id, Modifier.weight(1f), label = "side") { id ->
            val f = all.orEmpty().firstOrNull { it.id == id }
            if (f == null) AddFriendCard(vm, Modifier.fillMaxWidth()) else FriendCard(vm, f)
        }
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

private fun lookOf(f: Friend) = f.card?.look ?: com.xenoorigin.xenion.cloud.Look(banner = f.banner)

/** Someone who asked to be your friend, or whom you asked. */
@Composable
private fun RequestRow(vm: LauncherViewModel, f: Friend) {
    val look = lookOf(f)
    Column(Modifier.fillMaxWidth().glassChip(12.dp, false).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(look, friendPictures(f.id, look, f.card?.skin), 40.dp)
            Column(Modifier.weight(1f)) {
                BasicText(f.name, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(ActivityText.line(f), style = Type.Small.copy(color = Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (f.state == "outgoing") AqButton("Cancel", filled = false, said = "Cancel request to ${f.name}", modifier = Modifier.width(84.dp)) { vm.friendAction(f, "remove") }
        }
        if (f.state == "incoming") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AqButton("Accept", filled = true, said = "Accept ${f.name}", modifier = Modifier.weight(1f)) { vm.friendAction(f, "accept") }
            AqButton("Decline", filled = false, said = "Decline ${f.name}", modifier = Modifier.weight(1f)) { vm.friendAction(f, "decline") }
        }
    }
}

@Composable
private fun FriendRow(vm: LauncherViewModel, f: Friend, picked: Boolean, invite: Boolean) {
    Row(
        Modifier.fillMaxWidth().glassChip(12.dp, picked)
            .pressable { vm.friendShown = if (picked) null else f.id }.semantics { contentDescription = "${f.name}'s profile" }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val look = lookOf(f)
        Box {
            Avatar(look, friendPictures(f.id, look, f.card?.skin), 40.dp)
            if (f.online) Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(Xc.Ground).padding(2.dp).clip(CircleShape).background(ONLINE))
        }
        Column(Modifier.weight(1f)) {
            BasicText(f.name, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(ActivityText.line(f), style = Type.Small.copy(color = Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (invite) InviteButton(vm, f, Modifier.width(76.dp)) // else the open card has it
    }
}

/** Asks a friend into your lobby; shows when they were asked or are in it. Nothing while that can't be done. */
@Composable
private fun InviteButton(vm: LauncherViewModel, f: Friend, modifier: Modifier, main: Boolean = f.online) {
    val here = vm.party.seats.any { it?.id == f.id }
    when {
        here -> BasicText("In lobby", style = Type.Small.copy(color = Xc.Accent, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(horizontal = 8.dp))
        f.lobby == "asked" -> AqButton("Asked", filled = false, enabled = false, said = "${f.name} was asked", modifier = modifier) { }
        vm.party.canInvite -> AqButton("Invite", filled = main, enabled = !vm.party.busy, said = "Invite ${f.name} to your lobby", modifier = modifier) { vm.party.invite(f.id, f.name) }
    }
}

/** A friend's profile, and what you can do together. */
@Composable
private fun FriendCard(vm: LauncherViewModel, f: Friend) {
    var sure by remember(f.id) { mutableStateOf<String?>(null) }
    val look = lookOf(f); val c = f.card
    Column(Modifier.fillMaxWidth().glassChip(14.dp, false).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileHead(f.name, look, friendPictures(f.id, look, c?.skin), bannerHeight = 58.dp, picture = 60.dp, badges = false, corner = {
            look.shown.mapNotNull(Quests::find).forEach { q -> BadgePicture(q, true, Modifier.size(34.dp).semantics { contentDescription = q.title }) }
        }) {
            BasicText(ActivityText.line(f), style = Type.Small.copy(color = Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ActivityText.joinable(f)?.let { host -> AqButton("Join $host", filled = true, said = "Play on $host with ${f.name}") { vm.joinFriend(f) } }
        if (vm.party.seats.any { it?.id == f.id }) { if (vm.party.hosting) AqButton("Ask to leave the lobby", filled = false) { vm.party.remove(f.id) } }
        else InviteButton(vm, f, Modifier.fillMaxWidth(), main = f.online && ActivityText.joinable(f) == null) // one main button at a time
        Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            c?.mcName?.let { Fact("In Minecraft", it) }
            c?.let { Fact("Achievements", "${it.badges} of ${Quests.ALL.size}") }
        }
        when (sure) {
            null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AqButton("Remove", filled = false, said = "Remove ${f.name} from your friends", modifier = Modifier.weight(1f)) { sure = "remove" }
                AqButton("Block", filled = false, said = "Block ${f.name}. They can't add you again.", modifier = Modifier.weight(1f)) { sure = "block" }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AqButton(if (sure == "block") "Yes, block" else "Yes, remove", filled = true, modifier = Modifier.weight(1f)) { val s = sure!!; sure = null; vm.friendShown = null; vm.friendAction(f, s) }
                AqButton("Keep", filled = false, modifier = Modifier.weight(1f)) { sure = null }
            }
        }
    }
}

@Composable
private fun Fact(what: String, value: String) = Column {
    BasicText(what, style = Type.Small.copy(fontSize = 11.sp, color = Xc.Muted), maxLines = 1)
    BasicText(value, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun AddFriendCard(vm: LauncherViewModel, modifier: Modifier) {
    var who by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(modifier.glassChip(14.dp, false).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("Add a friend", style = Type.Label.copy(fontSize = 15.sp))
        vm.profile?.let {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { BasicText("Your code", style = Type.Small.copy(color = Xc.Muted)); FriendCodeChip(it.friendCode, null) }
        }
        AqField(who, { who = it.filter { c -> c.isLetterOrDigit() || c == '_' } }, "Code or name", max = 16)
        AqButton(if (busy) "Sending…" else "Send request", filled = true, enabled = !busy && who.length >= 3) {
            busy = true; msg = null
            vm.addFriend(who) { m -> busy = false; msg = m; if (m.startsWith("Request") || m.startsWith("You're")) who = "" }
        }
        msg?.let { AqNote(it, color = Xc.Accent) }
        AqNote("Friends see your profile and, if you allow it, the version and server you play. Never your email or an IP address.")
    }
}
