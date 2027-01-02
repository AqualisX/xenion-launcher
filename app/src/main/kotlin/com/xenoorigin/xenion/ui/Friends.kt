package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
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

/** The friends list on its glass beside the lobby. Chat and voice ([open]) take its place while they are open. */
@Composable
internal fun FriendsPanel(vm: LauncherViewModel, haze: GlassBackdrop, open: String?, still: Boolean, askMic: () -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().glass(haze, 11.dp).background(Xc.Ground.copy(alpha = 0.34f))) {
        AnimatedContent(
            open.takeIf { it == CHAT || it == VOICE }, Modifier.fillMaxSize().imePadding(),
            transitionSpec = { swap(still, if (targetState != null) 1 else -1) }, label = "side",
        ) { what ->
            Column(Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (what == null) FriendsPage(vm) else {
                    Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                        PageTitle(if (what == CHAT) "Chat" else "Voice"); Spacer(Modifier.weight(1f))
                        PanelClose("Back to your friends", onClose)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().clip(soft(14.dp))) { if (what == CHAT) Chat(vm.party, Modifier.fillMaxSize(), tall = true) else com.xenoorigin.xenion.voice.VoicePanel(vm.voice, askMic, Modifier.fillMaxSize()) }
                }
            }
        }
    }
}

/** What is in a panel makes way for the next: in from [dir]'s side while the old fades. */
internal fun swap(still: Boolean, dir: Int): androidx.compose.animation.ContentTransform =
    if (still) fadeIn(tween(100)).togetherWith(fadeOut(tween(80)))
    else (fadeIn(tween(200, delayMillis = 60)) + slideInHorizontally(spring(0.9f, 380f)) { dir * it / 7 }).togetherWith(fadeOut(tween(100)) + slideOutHorizontally(tween(180)) { -dir * it / 12 })

@Composable
internal fun PanelClose(said: String, onClose: () -> Unit) = Box(
    Modifier.size(32.dp).clip(soft(11.dp)).background(Xc.faint(0.08f)).pressable(onClick = onClose).semantics { contentDescription = said }, contentAlignment = Alignment.Center,
) { PhosIcon(Phos.X, Xc.Text, Modifier.size(13.dp)) }

/**
 * Friends: your code and a box to add someone on top, then requests to answer, who stands in your lobby, who's online
 * and what they're playing. Tap a friend and their profile takes the list's place, with what you can do together.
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
    val here = vm.party.seats.filterNotNull()
    val shown = all.orEmpty().firstOrNull { it.id == vm.friendShown && it.state == "friend" } ?: here.firstOrNull { it.id == vm.friendShown }?.let { inLobby(vm, it) }
    AnimatedContent(
        shown, Modifier.fillMaxSize(), contentKey = { it?.id },
        transitionSpec = { swap(com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion, if (targetState != null) 1 else -1) }, label = "friend",
    ) { f -> if (f != null) FriendCard(vm, f, Modifier.fillMaxSize(), filled = false) { vm.friendShown = null } else FriendList(vm, all, here) }
}

@Composable
private fun FriendList(vm: LauncherViewModel, all: List<Friend>?, here: List<com.xenoorigin.xenion.cloud.Card>) {
    val lobby = here.map { it.id }.toSet()
    val friends = all.orEmpty().filter { it.state == "friend" && it.id !in lobby }
    val online = friends.filter { it.online }; val offline = friends.filter { !it.online }
    val requests = all.orEmpty().filter { it.state != "friend" }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
            PageTitle("Friends")
            Spacer(Modifier.weight(1f))
            // with nobody there yet the code is the big thing on the page instead
            if (all?.isEmpty() != true) vm.profile?.let { FriendCodeChip(it.friendCode, null) }
        }
        AddFriendBar(vm)
        when {
            all == null -> Middle { AqNote(if (vm.friendsOffline) "Couldn't reach Fenix. Friends need a connection." else "Loading your friends…", color = Quiet) }
            all.isEmpty() && here.isEmpty() -> Middle { NobodyYet(vm) }
            else -> Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (requests.isNotEmpty()) {
                    Section("Requests · ${requests.size}")
                    requests.forEach { Come(0, it.id) { RequestRow(vm, it) } }
                }
                if (here.isNotEmpty()) {
                    Section("In your lobby · ${here.size + 1} of 4")
                    here.forEachIndexed { i, c -> Come(requests.size + i, c.id) { FriendRow(vm, inLobby(vm, c), here = true) } }
                }
                if (online.isNotEmpty()) {
                    Section("Online · ${online.size}")
                    online.forEachIndexed { i, f -> Come(requests.size + here.size + i, f.id) { FriendRow(vm, f) } }
                }
                if (offline.isNotEmpty()) {
                    Section("Offline · ${offline.size}")
                    offline.forEachIndexed { i, f -> Come(requests.size + here.size + online.size + i, f.id) { FriendRow(vm, f) } }
                }
                AqNote(WHAT_THEY_SEE, Modifier.padding(top = 4.dp, start = 2.dp), color = Quiet)
            }
        }
    }
}

/** The [i]th row, which comes in after the ones above it. */
@Composable
private fun Come(i: Int, id: String, row: @Composable () -> Unit) = androidx.compose.runtime.key(id) { Box(Modifier.staggerIn(i)) { row() } }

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
private fun NobodyYet(vm: LauncherViewModel) = Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
) {
    ArtImage(com.xenoorigin.xenion.R.drawable.badge_party, Modifier.size(64.dp), androidx.compose.ui.layout.ContentScale.Fit)
    BasicText("No friends yet", style = Type.Title.copy(fontSize = 18.sp))
    BasicText("Send a friend your code, or add them by theirs.", style = Type.Body.copy(fontSize = 13.sp, color = Quiet, textAlign = androidx.compose.ui.text.style.TextAlign.Center))
    vm.profile?.let { FriendCodeChip(it.friendCode, null, big = true) }
    BasicText(WHAT_THEY_SEE, style = Type.Small.copy(fontSize = 11.sp, color = Quiet, textAlign = androidx.compose.ui.text.style.TextAlign.Center))
}

/** Someone's code or name, with the button that asks them inside the box. */
@Composable
private fun AddFriendBar(vm: LauncherViewModel) {
    var who by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val ready = !busy && who.length >= 3
    fun ask() { if (!ready) return; busy = true; msg = null; vm.addFriend(who) { m -> busy = false; msg = m; if (m.startsWith("Request") || m.startsWith("You're")) who = "" } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().height(42.dp).clip(soft(13.dp)).background(Xc.Ground.copy(alpha = 0.5f)).border(1.dp, Xc.faint(0.10f), soft(13.dp)).padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            PhosIcon(Phos.USER_PLUS, Quiet, Modifier.size(17.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (who.isEmpty()) BasicText("Add a friend by code or name", style = Type.Body.copy(fontSize = 13.sp, color = Quiet), maxLines = 1, overflow = TextOverflow.Ellipsis)
                androidx.compose.foundation.text.BasicTextField(
                    who, { t -> who = t.filter { c -> c.isLetterOrDigit() || c == '_' }.take(16) }, singleLine = true,
                    textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(autoCorrectEnabled = false, imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { ask() }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Friend's code or name" },
                )
            }
            RowButton(if (busy) "Sending…" else "Add", filled = true, enabled = ready, said = "Send a friend request") { ask() }
        }
        msg?.let { AqNote(it, color = Xc.Text) }
    }
}

/** A button that fits in a row of a list. */
@Composable
internal fun RowButton(label: String, filled: Boolean, enabled: Boolean = true, said: String = label, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.height(34.dp).clip(soft(11.dp)).then(if (filled) Modifier.background(Xc.aBase.copy(alpha = if (enabled) 1f else 0.4f)) else Modifier.background(Xc.faint(0.09f)))
        .border(1.dp, if (filled) Color.White.copy(alpha = 0.16f) else Xc.faint(0.12f), soft(11.dp))
        .pressable(enabled = enabled, onClick = onClick).semantics { contentDescription = said }.padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
) { BasicText(label, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = (if (filled) Xc.OnAccent else Xc.Text).copy(alpha = if (enabled) 1f else 0.6f)), maxLines = 1) }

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

/** What a row stands on: a little lighter than the panel. */
private fun Modifier.row(): Modifier = clip(soft(14.dp)).background(Xc.faint(0.065f))

/** Someone who asked to be your friend, or whom you asked. */
@Composable
private fun RequestRow(vm: LauncherViewModel, f: Friend) {
    val look = lookOf(f)
    Row(Modifier.fillMaxWidth().row().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Avatar(look, friendPictures(f.id, look, f.card?.skin), 36.dp)
        Who(f, Modifier.weight(1f).padding(start = 3.dp))
        if (f.state == "outgoing") RowButton("Cancel", filled = false, said = "Cancel request to ${f.name}") { vm.friendAction(f, "remove") }
        else {
            RowButton("Accept", filled = true, said = "Accept ${f.name}") { vm.friendAction(f, "accept") }
            Box(
                Modifier.size(34.dp).clip(soft(11.dp)).background(Xc.faint(0.09f)).border(1.dp, Xc.faint(0.12f), soft(11.dp)).pressable { vm.friendAction(f, "decline") }.semantics { contentDescription = "Decline ${f.name}" },
                contentAlignment = Alignment.Center,
            ) { PhosIcon(Phos.X, Xc.Text, Modifier.size(12.dp)) }
        }
    }
}

/** A name, and what they are up to. */
@Composable
private fun Who(f: Friend, modifier: Modifier) = Column(modifier) {
    BasicText(f.name, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
    BasicText(ActivityText.line(f), style = Type.Small.copy(color = Quiet), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** A friend: tap for their profile; on the right the one thing you'd most likely do. [here]: they stand in your lobby. */
@Composable
private fun FriendRow(vm: LauncherViewModel, f: Friend, here: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().row().pressable { vm.friendShown = f.id }.semantics { contentDescription = "${f.name}'s profile" }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val look = lookOf(f)
        Box {
            Avatar(look, friendPictures(f.id, look, f.card?.skin), 36.dp, Modifier.alpha(if (f.online || here) 1f else 0.6f))
            if (f.online || here) Box(Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(12.dp).clip(CircleShape).background(Xc.Ground).padding(2.dp).clip(CircleShape).background(ONLINE))
        }
        Who(f, Modifier.weight(1f))
        val host = ActivityText.joinable(f)
        if (here) Box(Modifier.size(34.dp).clip(soft(11.dp)).background(Xc.faint(0.07f)), contentAlignment = Alignment.Center) { PhosIcon(Phos.CHECK, Xc.Accent, Modifier.size(14.dp)) }
        else if (host != null) RowButton("Join", filled = true, said = "Play on $host with ${f.name}") { vm.joinFriend(f) }
        else if (f.lobby == "asked") RowButton("Asked", filled = false, enabled = false, said = "${f.name} was asked") { }
        else if (vm.party.canInvite) RowButton("Invite", filled = false, enabled = !vm.party.busy, said = "Invite ${f.name} to your lobby") { vm.party.invite(f.id, f.name) }
    }
}

/** Asks a friend into your lobby; shows when they were asked or are in it. Nothing while that can't be done. */
@Composable
private fun InviteButton(vm: LauncherViewModel, f: Friend, modifier: Modifier, main: Boolean = f.online) {
    when {
        f.lobby == "asked" -> AqButton("Asked", filled = false, enabled = false, said = "${f.name} was asked", modifier = modifier) { }
        vm.party.canInvite -> AqButton("Invite", filled = main, enabled = !vm.party.busy, said = "Invite ${f.name} to your lobby", modifier = modifier) { vm.party.invite(f.id, f.name) }
    }
}

/** Someone in your lobby whom you don't have as a friend: they came with whoever hosts it. */
private const val MET_HERE = "met"
/** The one in your lobby with card [c], as your friends list knows them, or as someone you only met here. */
internal fun inLobby(vm: LauncherViewModel, c: com.xenoorigin.xenion.cloud.Card): Friend =
    vm.friends.orEmpty().firstOrNull { it.id == c.id }?.let { it.copy(card = it.card ?: c) } ?: Friend(c.id, c.name, c.look.banner, MET_HERE, true, null, null, "mine", c)

/** A friend's profile, and what you can do together. [filled]: on a plate of its own. [onClose]: put it away. */
@Composable
internal fun FriendCard(vm: LauncherViewModel, f: Friend, modifier: Modifier, filled: Boolean = true, onClose: () -> Unit) {
    var asked by remember(f.id) { mutableStateOf<String?>(null) }
    var sure by remember(f.id) { mutableStateOf<String?>(null) }
    val look = lookOf(f); val c = f.card
    Column((if (filled) modifier.plate(14.dp) else modifier).verticalScroll(rememberScrollState()).padding(if (filled) 10.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
