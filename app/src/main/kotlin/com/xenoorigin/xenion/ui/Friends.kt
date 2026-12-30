package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.cloud.ActivityText
import com.xenoorigin.xenion.cloud.Friend

/**
 * Friends: your code and a box to add someone on top, then requests to answer and who's online and what
 * they're playing, over the whole width. Tap a friend and their profile opens beside the list, where you
 * can invite them into your lobby or go where they are.
 */
@Composable
fun FriendsPage(vm: LauncherViewModel) {
    if (vm.account == null) {
        PageTitle("Friends")
        SignedOutFriends(vm)
        return
    }
    LaunchedEffect(vm.account?.userId) { vm.loadFriends() }
    val all = vm.friends
    val online = all.orEmpty().filter { it.state == "friend" && it.online }
    val offline = all.orEmpty().filter { it.state == "friend" && !it.online }
    val requests = all.orEmpty().filter { it.state != "friend" }
    val shown = all.orEmpty().firstOrNull { it.id == vm.friendShown && it.state == "friend" }
    val wide = shown == null
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            PageTitle("Friends")
            Spacer(Modifier.weight(1f))
            // with nobody there yet the code is the big thing on the page instead
            if (all?.isEmpty() != true) vm.profile?.let { FriendCodeChip(it.friendCode, "Your code") }
        }
        if (wide) AddFriendBar(vm)
        when {
            all == null -> Middle { AqNote(if (vm.friendsOffline) "Couldn't reach Fenix. Friends need a connection." else "Loading your friends…", color = Quiet) }
            all.isEmpty() -> Middle { NobodyYet(vm) }
            else -> Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (requests.isNotEmpty()) {
                        Section("Requests · ${requests.size}")
                        requests.forEach { RequestRow(vm, it, wide) }
                    }
                    if (online.isNotEmpty()) {
                        Section("Online · ${online.size}")
                        online.forEach { FriendRow(vm, it, it.id == shown?.id, invite = wide) }
                    }
                    if (offline.isNotEmpty()) {
                        Section("Offline · ${offline.size}")
                        offline.forEach { FriendRow(vm, it, it.id == shown?.id, invite = wide) }
                    }
                    if (wide) AqNote(WHAT_THEY_SEE, Modifier.padding(top = 4.dp), color = Quiet)
                }
                if (shown != null) FriendCard(vm, shown, Modifier.weight(1.15f).fillMaxHeight()) { vm.friendShown = null }
            }
        }
    }
}

private const val WHAT_THEY_SEE = "Friends see your profile and, if you allow it, what you play. Never your email. Your IP address is only seen by people you join voice with."

/** Small words that still read well when the glass is nearly clear and the world is bright behind it. */
private val Quiet get() = Xc.Text.copy(alpha = 0.78f)

/** What the rows and boxes here stand on: dark enough (light in light mode) to read on, whatever is behind the glass. */
private fun Modifier.plate(radius: Dp = 12.dp, picked: Boolean = false): Modifier =
    clip(soft(radius + 4.dp)).background(Xc.Ground.copy(alpha = 0.5f)).glassChip(radius, picked)

@Composable
private fun ColumnScope.Middle(content: @Composable () -> Unit) = Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { content() }

/** Nobody in the list yet: your code, big, and what to do with it. */
@Composable
private fun NobodyYet(vm: LauncherViewModel) = Row(
    Modifier.fillMaxWidth().plate(14.dp).padding(horizontal = 18.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
) {
    ArtImage(com.xenoorigin.xenion.R.drawable.badge_party, Modifier.size(84.dp), androidx.compose.ui.layout.ContentScale.Fit)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText("No friends yet", style = Type.Title.copy(fontSize = 18.sp))
        BasicText("Send a friend your code, or add them by theirs.", style = Type.Body.copy(fontSize = 13.sp, color = Quiet))
        vm.profile?.let { FriendCodeChip(it.friendCode, null, big = true) }
        BasicText(WHAT_THEY_SEE, style = Type.Small.copy(fontSize = 11.sp, color = Quiet))
    }
}

/** Someone's code or name, and the button beside it. */
@Composable
private fun AddFriendBar(vm: LauncherViewModel) {
    var who by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AqField(who, { who = it.filter { c -> c.isLetterOrDigit() || c == '_' } }, "Friend's code or name", Modifier.weight(1f).clip(soft(11.dp)).background(Xc.Ground.copy(alpha = 0.5f)), max = 16, hint = Quiet)
            AqButton(if (busy) "Sending…" else "Add", filled = true, enabled = !busy && who.length >= 3, said = "Send a friend request", modifier = Modifier.width(92.dp)) {
                busy = true; msg = null
                vm.addFriend(who) { m -> busy = false; msg = m; if (m.startsWith("Request") || m.startsWith("You're")) who = "" }
            }
        }
        msg?.let { AqNote(it, color = Xc.Text) }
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
        else "Friends aren't set up in this build.",
        style = Type.Body.copy(color = Xc.Muted),
    )
    if (vm.cloudOn) AqButton("Sign in", filled = true, said = "Sign in or create a Fenix ID", modifier = Modifier.width(160.dp)) { vm.signInOpen = true }
}

@Composable
private fun Section(title: String) {
    BasicText(title, style = Type.Label.copy(color = Quiet, fontSize = 13.sp), modifier = Modifier.padding(top = 2.dp, start = 2.dp))
}

private fun lookOf(f: Friend) = f.card?.look ?: com.xenoorigin.xenion.cloud.Look(banner = f.banner)

/** Someone who asked to be your friend, or whom you asked. In one line when there is room for it. */
@Composable
private fun RequestRow(vm: LauncherViewModel, f: Friend, wide: Boolean) {
    val look = lookOf(f)
    val answers: @Composable (Modifier) -> Unit = { m ->
        AqButton("Accept", filled = true, said = "Accept ${f.name}", modifier = m) { vm.friendAction(f, "accept") }
        AqButton("Decline", filled = false, said = "Decline ${f.name}", modifier = m) { vm.friendAction(f, "decline") }
    }
    Column(Modifier.fillMaxWidth().plate().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(look, friendPictures(f.id, look, f.card?.skin), 40.dp)
            Who(f, Modifier.weight(1f).padding(start = 4.dp))
            if (f.state == "outgoing") AqButton("Cancel", filled = false, said = "Cancel request to ${f.name}", modifier = Modifier.width(84.dp)) { vm.friendAction(f, "remove") }
            else if (wide) answers(Modifier.width(84.dp))
        }
        if (f.state == "incoming" && !wide) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { answers(Modifier.weight(1f)) }
    }
}

/** A name, and what they are up to. */
@Composable
private fun Who(f: Friend, modifier: Modifier) = Column(modifier) {
    BasicText(f.name, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
    BasicText(ActivityText.line(f), style = Type.Small.copy(color = Quiet), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun FriendRow(vm: LauncherViewModel, f: Friend, picked: Boolean, invite: Boolean) {
    Row(
        Modifier.fillMaxWidth().plate(picked = picked)
            .pressable { vm.friendShown = if (picked) null else f.id }.semantics { contentDescription = "${f.name}'s profile" }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val look = lookOf(f)
        Box {
            Avatar(look, friendPictures(f.id, look, f.card?.skin), 40.dp, Modifier.alpha(if (f.online) 1f else 0.6f))
            if (f.online) Box(Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(Xc.Ground).padding(2.dp).clip(CircleShape).background(ONLINE))
        }
        Who(f, Modifier.weight(1f))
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

/** Someone in your lobby whom you don't have as a friend: they came with whoever hosts it. */
private const val MET_HERE = "met"
/** The one in your lobby with card [c], as your friends list knows them, or as someone you only met here. */
internal fun inLobby(vm: LauncherViewModel, c: com.xenoorigin.xenion.cloud.Card): Friend =
    vm.friends.orEmpty().firstOrNull { it.id == c.id }?.let { it.copy(card = it.card ?: c) } ?: Friend(c.id, c.name, c.look.banner, MET_HERE, true, null, null, "mine", c)

/** A friend's profile, and what you can do together. [onClose]: put it away. */
@Composable
internal fun FriendCard(vm: LauncherViewModel, f: Friend, modifier: Modifier, onClose: () -> Unit) {
    var asked by remember(f.id) { mutableStateOf<String?>(null) }
    var sure by remember(f.id) { mutableStateOf<String?>(null) }
    val look = lookOf(f); val c = f.card
    Column(modifier.plate(14.dp).verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileHead(f.name, look, friendPictures(f.id, look, c?.skin), bannerHeight = 46.dp, picture = 52.dp, badges = false, corner = {
            look.shown.mapNotNull(Quests::find).forEach { q -> BadgePicture(q, true, Modifier.size(30.dp).semantics { contentDescription = q.title }) }
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f))
                    .pressable { onClose() }.semantics { contentDescription = "Close ${f.name}'s profile" },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(Glyph.CLOSE, androidx.compose.ui.graphics.Color.White, Modifier.size(14.dp)) }
        }) {
            BasicText(if (f.state == MET_HERE) "In this lobby" else ActivityText.line(f), style = Type.Small.copy(color = Quiet), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val host = ActivityText.joinable(f); val here = vm.party.seats.any { it?.id == f.id }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (host != null) AqButton("Join", filled = true, said = "Play on $host with ${f.name}", modifier = Modifier.weight(1f)) { vm.joinFriend(f) }
            if (!here) InviteButton(vm, f, Modifier.weight(1f), main = f.online && host == null) // one main button at a time
            else if (vm.party.hosting) AqButton("Ask to leave", filled = false, said = "Ask ${f.name} to leave your lobby", modifier = Modifier.weight(1f)) { vm.party.remove(f.id) }
        }
        Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            c?.mcName?.let { Fact("In Minecraft", it) }
            c?.let { Fact("Achievements", "${it.badges} of ${Quests.ALL.size}") }
        }
        if (f.state == MET_HERE) {
            AqButton("Add friend", filled = true, enabled = asked == null, said = "Ask ${f.name} to be friends", modifier = Modifier.fillMaxWidth()) { asked = "Sending…"; vm.addFriend(f.name) { asked = it } }
            asked?.let { AqNote(it, color = Xc.Text) }
        }
        when (sure) {
            null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (f.state == "friend") AqButton("Remove", filled = false, said = "Remove ${f.name} from your friends", modifier = Modifier.weight(1f)) { sure = "remove" }
                AqButton("Block", filled = false, said = "Block ${f.name}. They can't add you again.", modifier = Modifier.weight(1f)) { sure = "block" }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AqButton(if (sure == "block") "Yes, block" else "Yes, remove", filled = true, modifier = Modifier.weight(1f)) { val s = sure!!; sure = null; onClose(); vm.friendAction(f, s) }
                AqButton("Keep", filled = false, modifier = Modifier.weight(1f)) { sure = null }
            }
        }
    }
}

@Composable
private fun Fact(what: String, value: String) = Column {
    BasicText(what, style = Type.Small.copy(fontSize = 11.sp, color = Quiet), maxLines = 1)
    BasicText(value, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
