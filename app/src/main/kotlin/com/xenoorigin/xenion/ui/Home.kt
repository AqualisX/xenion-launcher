package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import com.xenoorigin.xenion.voice.micTouch
import com.xenoorigin.xenion.ui.pixel.PixelFx
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.ExpBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Little chips over the player card: dark glass in dark mode, white glass in light mode. */
private object OnStage {
    val bg get() = if (Xc.light) Color.White.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.45f)
    val rim get() = if (Xc.light) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)
    val text get() = if (Xc.light) Color(0xFF14161B) else Color.White
}

private val TextShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 8f)
private val OnArt = Color(0xFFF3ECEE)
internal val SectionLabel get() = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Xc.Text)

/**
 * Home (landscape): your player standing in the world with a name tag (drag to turn, tap to see them
 * up close); your friends and the ways to talk to them in one bottom corner; the picked game and Play in the
 * other, on the side the player picked in Appearance. With [friends] the same place has the friends list
 * in Play's stead. What is in the corners rises in one after another; Reduce motion shows it at once.
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: GlassBackdrop, showSkin: Boolean, still: Boolean, friends: Boolean = false) {
    // what is open over the lobby: someone's profile (their id), the chat, or nothing
    var open by remember { mutableStateOf<String?>(null) }
    val who = vm.party.seats.firstOrNull { it != null && it.id == open }
    if (open != null && who == null && !((open == CHAT || open == VOICE) && vm.party.together)) open = null // they left
    LaunchedEffect(open) { vm.party.reading = open == CHAT }
    val askMic = micAsker(vm)
    // everyone moves over a little for what is open, so it covers nobody; with the friends list there it opens inside that
    LaunchedEffect(open, friends) { vm.lobbyOpen = open != null && !friends }
    androidx.compose.runtime.DisposableEffect(vm) { onDispose { vm.party.reading = false; vm.lobbyOpen = false } }
    androidx.activity.compose.BackHandler(open != null || friends) { if (open != null) open = null else if (vm.friendShown != null) vm.friendShown = null else vm.tab = Tab.HOME }
    Box(Modifier.fillMaxSize()) {
        // you, standing in the world
        LobbyPlayer(vm, showSkin, still, quiet = open == CHAT) { id -> if (friends) { open = null; vm.friendShown = id } else open = id }
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            val side = (maxWidth * 0.31f).coerceIn(232.dp, 290.dp)
            // Play sits on the side the player picked; everything else mirrors round it
            val left = Xc.panelLeft
            val near = if (left) Alignment.BottomStart else Alignment.BottomEnd; val far = if (left) Alignment.BottomEnd else Alignment.BottomStart
            if (!friends) Entrance(1, still, Modifier.align(if (left) Alignment.TopEnd else Alignment.TopStart).width(side)) {
                if (showSkin) AccountReminder(vm, haze, Modifier.fillMaxWidth())
            }
            // the bar at the edge of the screen has no room for it
            if (Xc.nav == NavPlace.SIDE) OpenNow(vm, Modifier.align(if (left) Alignment.TopStart else Alignment.TopEnd))
            Entrance(2, still, Modifier.align(far)) {
                SocialBar(vm, haze, friends, open == CHAT, askMic, { open = if (open == VOICE) null else VOICE }) { open = if (open == CHAT) null else CHAT }
            }
            if (!friends) LobbyPanel(vm, haze, open == CHAT, open == VOICE, who, still, Modifier.align(far), askMic) { open = null }
            val from = if (left) -1 else 1
            AnimatedVisibility(
                !friends, Modifier.align(near).width(side),
                enter = fadeIn(tween(200, delayMillis = 90)) + if (still) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInVertically(spring(0.85f, 300f)) { it / 3 },
                exit = fadeOut(tween(110)) + if (still) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutVertically(tween(180)) { it / 4 },
            ) {
                Entrance(3, still, Modifier.fillMaxWidth()) {
                    PlayPanel(vm, haze, Modifier.fillMaxWidth()) {
                        // out to space: the game first, then the world. A mode with a server of its own goes straight there
                        if (ServerModes.joinAddress(vm.serverMode) == null && vm.selected.state == InstallState.INSTALLED) { vm.showGame(vm.game); vm.tab = Tab.GAMES } else vm.play()
                    }
                }
            }
            AnimatedVisibility(
                friends, Modifier.align(near).width((maxWidth * 0.375f).coerceIn(300.dp, 380.dp)),
                enter = fadeIn(tween(220, delayMillis = 60)) + if (still) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.slideInHorizontally(spring(0.86f, 260f)) { from * it / 3 },
                exit = fadeOut(tween(140)) + if (still) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.slideOutHorizontally(tween(220)) { from * it / 4 },
            ) { FriendsPanel(vm, haze, open, still, askMic) { open = null } }
        }
    }
}

/** Cards come in one by one: rise a little, grow from 96% and fade in, on a soft spring. */
@Composable
private fun Entrance(index: Int, still: Boolean, modifier: Modifier, onDone: () -> Unit = {}, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay(40L + 110L * index)
            p.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 170f))
        }
        onDone()
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * 22.dp.toPx()
            val s = 0.96f + 0.04f * v
            scaleX = s; scaleY = s
        },
    ) { content() }
}

// ------------------------------------------------------------------------------------------------ the lobby

/**
 * You, standing in the lobby world (drawn behind the page by [com.xenoorigin.xenion.ui.world.LobbyWorld]):
 * your name over your head, and a spot round you that takes the finger: drag to turn, tap to change
 * how you stand. The spot follows where the camera shows you.
 */
@Composable
private fun LobbyPlayer(vm: LauncherViewModel, showSkin: Boolean, still: Boolean, quiet: Boolean, onFriend: (String) -> Unit) {
    val lobby = com.xenoorigin.xenion.ui.world.LocalLobby.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    var root by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(
        Modifier.fillMaxSize().onGloballyPositioned { c ->
            origin = c.positionInRoot()
            val r = c.findRootCoordinates().size
            root = androidx.compose.ui.geometry.Size(r.width.toFloat(), r.height.toFloat())
        },
    ) {
        // where the camera shows your feet and the top of your head, in this box
        val shot = homeShot(vm)
        val f = com.xenoorigin.xenion.ui.world.Islands.FEET
        val aspect = if (root.height > 0f) root.width / root.height else 2f
        fun at(y: Float, x: Float = f[0], z: Float = f[2]): Offset? = com.xenoorigin.xenion.ui.world.LobbyCamera.onScreen(shot, aspect, x, y, z)
            ?.let { (x, yy) -> if (root.width > 0f) Offset(x * root.width - origin.x, yy * root.height - origin.y) else null }
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val feet = at(f[1]) ?: Offset(w / 2f, h * 0.7f)
        val head = at(f[1] + 36f) ?: Offset(w / 2f, h * 0.35f)
        val tall = (feet.y - head.y).coerceAtLeast(with(density) { 90.dp.toPx() })
        val acc = vm.accounts.activeAccount
        var standShown by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(standShown) { if (standShown != null) { delay(1400); standShown = null } }
        // names wait until the camera has come to where they belong
        var there by remember { mutableStateOf(!vm.party.together) }
        LaunchedEffect(shot) { if (!vm.party.together) { there = true; return@LaunchedEffect }; there = false; delay(if (still) 0 else 900); there = true }
        // your own name comes in softly once you stand still: the camera has a way to go, further from space
        val named = remember { Animatable(if (still) 1f else 0f) }
        LaunchedEffect(showSkin, shot) {
            if (!showSkin) { if (!still) named.snapTo(0f); return@LaunchedEffect }
            if (!still && named.value > 0f) named.animateTo(0f, tween(90))
            if (named.value < 1f) { delay(150); var waited = 0; while (lobby?.world?.flying == true && waited < 4_000) { delay(40); waited += 40 }; named.animateTo(1f, tween(360, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        }
        with(density) {
            if (showSkin && there) FriendTags(vm, onFriend, quiet) { i, up -> com.xenoorigin.xenion.ui.world.LobbyCamera.SPOTS[i].let { s -> at(f[1] + up, s.x, s.z) } }
            if (showSkin) Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset((head.x - 60.dp.toPx()).toInt(), (head.y - (if (vm.party.together) 26 else 30).dp.toPx()).toInt()) }
                    .width(120.dp).graphicsLayer { alpha = named.value; translationY = (1f - named.value) * 8.dp.toPx() },
                contentAlignment = Alignment.Center,
            ) { NameTag(acc?.name ?: "Add account") { vm.tab = Tab.SKINS } }
            if (showSkin && there && !quiet) SaidOver(vm.party.lines.lastOrNull { it.mine }, still, head.x, head.y - (if (vm.party.together) 26 else 30).dp.toPx(), lean = -0.3f)
            // the spot that takes the finger, round where you stand
            if (showSkin) Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset((feet.x - tall * 0.45f).toInt(), (feet.y - tall).toInt()) }
                    .size((tall * 0.9f).toDp(), (tall + 8.dp.toPx()).toDp())
                    .semantics {
                        contentDescription = "Player model. Tap to see your look up close, hold to change how you stand, drag to turn."
                        onClick(label = "See up close") { vm.tab = Tab.SKINS; true }
                        onLongClick(label = "Change stand") { standShown = vm.nextStand(); true }
                    }
                    .pointerInput(lobby) {
                        detectTapGestures(onLongPress = { standShown = vm.nextStand() }) { vm.tab = Tab.SKINS }
                    }
                    .pointerInput(lobby) {
                        var speed = 0f; var last = 0L
                        detectHorizontalDragGestures(
                            onDragStart = { lobby?.grab(); speed = 0f; last = System.currentTimeMillis() },
                            onDragEnd = { lobby?.letGo(if (System.currentTimeMillis() - last > 80L) 0f else speed) },
                            onDragCancel = { lobby?.letGo(0f) },
                        ) { _, dx ->
                            lobby?.turn(dx)
                            val now = System.currentTimeMillis(); val dt = (now - last).coerceAtLeast(1L)
                            speed = speed * 0.4f + (dx * 0.5f * 1000f / dt) * 0.6f; last = now
                        }
                    },
            )
            val label = standShown ?: if (!vm.standHintSeen && showSkin) "Hold to change how you stand" else null
            androidx.compose.animation.AnimatedVisibility(
                label != null && !vm.lobbyOpen && (vm.tab == Tab.HOME || standShown != null),
                Modifier.offset { androidx.compose.ui.unit.IntOffset((feet.x - 110.dp.toPx()).toInt(), (feet.y + 3.dp.toPx()).toInt()) }.width(220.dp),
                enter = fadeIn(tween(140)), exit = fadeOut(tween(260)),
            ) {
                var last by remember { mutableStateOf("") }
                label?.let { last = it }
                Box(contentAlignment = Alignment.Center) {
                    BasicText(
                        last, style = Type.Small.copy(fontSize = 12.sp, color = OnStage.text, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(OnStage.bg).padding(horizontal = 12.dp, vertical = 5.dp)
                            .semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite },
                    )
                }
            }
        }
    }
}

/** Asks for the mic, the first time you want to talk. */
@Composable
private fun micAsker(vm: LauncherViewModel): () -> Unit {
    if (androidx.activity.compose.LocalActivityResultRegistryOwner.current == null) return {}
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) vm.notice = "Without the mic you can still listen. Allow it in your phone's settings to talk."
    }
    return { ask.launch(android.Manifest.permission.RECORD_AUDIO) }
}

/** One thing to press in the lobby's bar: its icon, and its name when there is room for it ([label]). */
@Composable
private fun BarButton(icon: Phos, label: String?, said: String, color: Color = Xc.Text, dim: Boolean = false, count: Int = 0, on: Boolean = false, onClick: () -> Unit) = Row(
    Modifier.height(36.dp).then(if (label == null) Modifier.width(40.dp) else Modifier).clip(soft(12.dp))
        .then(if (on) Modifier.background(Xc.aBase.copy(alpha = 0.34f)) else if (label != null) Modifier.background(Xc.faint(0.09f)) else Modifier)
        .then(if (label != null) Modifier.border(1.dp, if (on) Xc.Accent.copy(alpha = 0.55f) else Xc.faint(0.10f), soft(12.dp)) else Modifier)
        .pressable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = said }
        .padding(horizontal = if (label == null) 0.dp else 12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
) {
    Box {
        PhosIcon(icon, color.copy(alpha = if (dim) 0.5f else 0.92f), Modifier.size(19.dp))
        if (count > 0) BasicText(
            if (count > 9) "9+" else "$count", style = Type.Small.copy(fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, color = Xc.OnAccent),
            modifier = Modifier.align(Alignment.TopEnd).offset(7.dp, (-5).dp).clip(CircleShape).background(Xc.aBase).padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
    if (label != null) BasicText(label, style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = color.copy(alpha = if (dim) 0.55f else 1f)), maxLines = 1)
}

/**
 * The lobby's bar. On Home: your friends' faces (those online first), a plus for the next one, and talking. With the
 * friends list open: talking, standing another way and leaving, each with its name.
 */
@Composable
private fun SocialBar(vm: LauncherViewModel, haze: GlassBackdrop, friends: Boolean, chatOpen: Boolean, askMic: () -> Unit, onVoice: () -> Unit, onChat: () -> Unit) {
    val together = vm.party.together; val talks = together && vm.party.talks
    val here = vm.party.seats.mapNotNull { it?.id }
    val faces = vm.friends.orEmpty().filter { it.state == "friend" }.sortedWith(compareBy({ it.id !in here }, { !it.online })).take(if (together) 3 else 4)
    val alone = { vm.notice = "Invite a friend to your lobby first. Then you can talk here." }
    Row(
        Modifier.height(48.dp).glass(haze, 9.dp).padding(horizontal = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!friends) {
            faces.forEach { f ->
                val look = f.card?.look ?: com.xenoorigin.xenion.cloud.Look(banner = f.banner)
                Box(
                    Modifier.size(34.dp, 40.dp).pressable(role = Role.Button) { vm.friendShown = f.id; vm.tab = Tab.FRIENDS }
                        .semantics(mergeDescendants = true) { contentDescription = "${f.name}: ${if (f.id in here) "here with you" else if (f.online) "online" else "offline"}. Opens Friends." },
                    contentAlignment = Alignment.Center,
                ) {
                    Box {
                        Avatar(look.copy(frame = "none"), friendPictures(f.id, look, f.card?.skin), 32.dp, Modifier.graphicsLayer { alpha = if (f.online) 1f else 0.5f })
                        if (f.online) Box(Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(11.dp).clip(CircleShape).background(Xc.Ground).padding(2.dp).clip(CircleShape).background(if (f.id in here) Xc.Accent else ONLINE))
                    }
                }
            }
            val line = Xc.Text.copy(alpha = 0.5f)
            Row(
                Modifier.height(40.dp).pressable(role = Role.Button) { vm.friendShown = null; vm.tab = Tab.FRIENDS }
                    .semantics(mergeDescendants = true) { contentDescription = "Friends. Add or invite someone." },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    Modifier.padding(horizontal = 1.dp).size(32.dp).drawBehind {
                        val w = 1.4.dp.toPx(); val r = 9.dp.toPx()
                        drawRoundRect(line, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), androidx.compose.ui.geometry.CornerRadius(r), androidx.compose.ui.graphics.drawscope.Stroke(w, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                    },
                    contentAlignment = Alignment.Center,
                ) { PhosIcon(Phos.PLUS, Xc.Text, Modifier.size(14.dp)) }
                if (faces.isEmpty()) BasicText("Friends", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(end = 4.dp))
            }
            Box(Modifier.padding(horizontal = 2.dp).size(1.dp, 22.dp).background(Xc.faint(0.18f)))
        }
        if (!together || talks) BarButton(
            Phos.CHAT_CIRCLE_DOTS, if (friends) "Chat" else null, if (chatOpen) "Close the chat" else if (vm.party.unread > 0) "Chat, ${vm.party.unread} new" else "Chat",
            dim = !talks, count = if (chatOpen) 0 else vm.party.unread, on = chatOpen, onClick = if (talks) onChat else alone,
        )
        if (!together) BarButton(Phos.MICROPHONE, if (friends) "Talk" else null, "Voice", dim = true, onClick = alone)
        else if (talks) Row(
            Modifier.height(36.dp).then(if (friends) Modifier else Modifier.width(40.dp)).clip(soft(12.dp))
                .then(if (vm.voice.voice.mic) Modifier.background(Xc.aBase) else if (friends) Modifier.background(Xc.faint(0.09f)) else Modifier)
                .then(if (friends) Modifier.border(1.dp, Xc.faint(0.10f), soft(12.dp)) else Modifier)
                .micTouch(vm.voice, askMic, onVoice).padding(horizontal = if (friends) 12.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        ) {
            com.xenoorigin.xenion.voice.MicFace(vm.voice, Modifier.size(19.dp))
            if (friends) BasicText("Talk", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (vm.voice.voice.mic) Xc.OnAccent else Xc.Text))
        }
        if (friends) BarButton(Phos.SMILEY_WINK, "Pose", "Stand another way") { vm.notice = vm.nextStand() }
        if (together) BarButton(Phos.SIGN_OUT, if (friends) (if (vm.party.hosting) "Close" else "Leave") else null, if (vm.party.hosting) "Close your lobby" else "Leave the lobby", color = if (Xc.light) Color(0xFFC2283B) else Color(0xFFFF9D9D)) { vm.party.leave() }
    }
}

/** "Name  You" over the player's head, like the game's own name tag. */
@Composable
private fun NameTag(name: String, you: Boolean = true, talk: com.xenoorigin.xenion.voice.Voice.Person? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.clip(soft(11.dp)).background(OnStage.bg)
            .border(if (talk?.loud == true) 2.dp else 1.dp, if (talk?.loud == true) com.xenoorigin.xenion.voice.TALKING else OnStage.rim, soft(11.dp))
            .then(if (onClick != null) Modifier.pressable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = "$name, you. Opens Accounts." } else Modifier)
            .padding(start = 9.dp, end = if (you) 5.dp else 9.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(name, style = Type.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnStage.text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = if (you) 110.dp else 78.dp))
        // in voice with you; the edge goes green while they talk
        if (talk?.at == com.xenoorigin.xenion.voice.Voice.At.ON) GlyphIcon(if (talk.muted) Glyph.MIC_OFF else Glyph.MIC, OnStage.text, Modifier.size(12.dp))
        if (you) BasicText(
            "You", style = Type.Small.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, color = OnStage.text),
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Xc.aBase.copy(alpha = if (Xc.light) 0.2f else 0.36f)).border(1.dp, Xc.Accent.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

internal val ONLINE = Color(0xFF3BE48A)

/** Names over the friends beside you (tap: their card), and a plus where the next one can stand. [at]: place i, that high up, on this box. */
@Composable
private fun FriendTags(vm: LauncherViewModel, onFriend: (String) -> Unit, quiet: Boolean, at: (Int, Float) -> Offset?) {
    val seats = vm.party.seats
    val density = androidx.compose.ui.platform.LocalDensity.current
    val free = if (vm.party.canInvite && vm.friends.orEmpty().any { it.state == "friend" }) seats.indexOf(null) else -1
    with(density) {
        seats.forEachIndexed { i, c ->
            val head = at(i, 36f) ?: return@forEachIndexed; val feet = at(i, 0f) ?: return@forEachIndexed
            if (c != null) {
                val tall = feet.y - head.y
                Box(
                    Modifier.offset { androidx.compose.ui.unit.IntOffset((head.x - tall * 0.35f).toInt(), head.y.toInt()) }.size((tall * 0.7f).toDp(), tall.toDp())
                        .pointerInput(c.id) { detectTapGestures { onFriend(c.id) } }
                        .semantics { contentDescription = "${c.name}, in your lobby. Opens their profile."; onClick { onFriend(c.id); true } },
                )
                Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((head.x - 60.dp.toPx()).toInt(), (head.y - 24.dp.toPx()).toInt()) }.width(120.dp), contentAlignment = Alignment.Center) { NameTag(c.name, you = false, talk = vm.voice.voice.takeIf { it.on }?.people?.firstOrNull { it.id == c.id }) }
                if (!quiet) SaidOver(vm.party.lines.lastOrNull { it.from == c.id }, false, head.x, head.y - 24.dp.toPx(), lean = if (i == 1) -0.34f else 0.34f)
            } else if (i == free) Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset((head.x - 24.dp.toPx()).toInt(), ((head.y + feet.y) / 2 - 24.dp.toPx()).toInt()) }
                    .size(48.dp).pressable(role = Role.Button) { vm.friendShown = null; vm.tab = Tab.FRIENDS }.semantics { contentDescription = "Invite a friend to your lobby" },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(OnStage.bg).border(1.dp, OnStage.rim, CircleShape), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(12.dp)) {
                        val w = 2.dp.toPx(); val m = size.width / 2
                        drawLine(OnStage.text, Offset(m, 0f), Offset(m, size.height), w); drawLine(OnStage.text, Offset(0f, m), Offset(size.width, m), w)
                    }
                }
            }
        }
    }
}

/** How many have Fenix open right now. */
@Composable
private fun OpenNow(vm: LauncherViewModel, modifier: Modifier) {
    val n = vm.openNow ?: return
    if (n < 1) return
    Row(
        modifier.padding(top = 8.dp).height(32.dp).clip(soft(12.dp)).background(OnStage.bg).border(1.dp, OnStage.rim, soft(12.dp)).padding(horizontal = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$n playing with Fenix Client now" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(ONLINE))
        BasicText("%,d online".format(java.util.Locale.US, n), style = Type.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnStage.text), maxLines = 1)
    }
}

// ------------------------------------------------------------------------------------------------ the side column

/**
 * The game Play opens, on the picture Mojang made for its version (tap for all your games), and the big Play button.
 * A mode with its own server always goes there, so it shows just its name.
 */
@Composable
private fun PlayPanel(vm: LauncherViewModel, haze: GlassBackdrop, modifier: Modifier, onPlay: () -> Unit) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    val installing = p.state == InstallState.INSTALLING
    val busy = busyWith(vm)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        val mode = vm.serverMode.takeIf { ServerModes.joinAddress(it) != null }
        val g = vm.game
        val facts by androidx.compose.runtime.produceState<LauncherViewModel.GameFacts?>(null, g.id, g.ready, vm.launching) { value = if (g.ready) vm.gameFacts(g) else null }
        val line = when {
            mode != null -> mode.tagline
            installing -> vm.progress?.label ?: "Installing…"
            !enabled -> "Minecraft ${g.version.id} · Not installed"
            (facts?.lastPlayed ?: 0L) > 0L -> "${g.version.id} · Played ${com.xenoorigin.xenion.quick.playedAgo(facts!!.lastPlayed)}"
            else -> "Minecraft ${g.version.id}"
        }
        Box(
            Modifier.fillMaxWidth().glass(haze, 9.dp).then(if (mode == null) Modifier.pressable { vm.tab = Tab.GAMES } else Modifier)
                .semantics(mergeDescendants = true) { contentDescription = "${mode?.name ?: g.name}, $line." + if (mode == null) " Opens your games." else "" }.padding(5.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(88.dp).clip(soft(12.dp))) {
                androidx.compose.animation.Crossfade(g.version, animationSpec = tween(if (PixelFx.reducedMotion) 0 else 300), label = "art") { v -> VersionPicture(v, Modifier.fillMaxSize().graphicsLayer { alpha = if (enabled || installing) 1f else 0.55f }) }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color(0xE005091A), 0.55f to Color(0x8005091A), 1f to Color(0x1005091A))))
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xA005091A))))
                Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 9.dp)) {
                    BasicText(mode?.name ?: g.name, style = Type.Title.copy(fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = Color.White, shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(line, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xFFD6DEEC), shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (installing) ExpBar(vm.progress?.fraction, Modifier.padding(top = 5.dp).fillMaxWidth())
                }
                if (mode == null) Box(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).clip(soft(8.dp)).background(Color(0x8C05091A)),
                    contentAlignment = Alignment.Center,
                ) { PhosIcon(Phos.CARET_RIGHT, Color.White, Modifier.size(12.dp)) }
            }
        }
        PlayButton(
            busy ?: if (enabled) ServerModes.playLabel(vm.serverMode) else if (installing) "Installing…" else "Install",
            Modifier.fillMaxWidth().playGlow(enabled && !vm.launching, still = PixelFx.reducedMotion),
            enabled = !installing && !vm.launching && busy == null, showIcon = enabled, height = 54.dp,
        ) { onPlay() }
    }
}

/** A soft light that breathes around the Play button, in the button's own cut shape. */
private fun Modifier.playGlow(on: Boolean, still: Boolean): Modifier = composed {
    val breathe = if (on && !still) rememberInfiniteTransition(label = "glow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
    ) else null
    val glow = Xc.aTop
    drawBehind {
        if (!on) return@drawBehind
        val k = breathe?.value ?: 0.5f
        for (i in 1..3) {
            val o = (i * 3f + k * 3f).dp.toPx()
            val ring = blade(Size(size.width + 2 * o, size.height + 2 * o), 14.dp.toPx() + o * 0.6f, 6.dp.toPx() + o)
            ring.translate(Offset(-o, -o))
            drawPath(ring, glow.copy(alpha = (0.15f - i * 0.035f) * (0.6f + 0.4f * k)))
        }
    }
}

// ------------------------------------------------------------------------------------------------ bottom cards

private fun Modifier.dashCard(haze: GlassBackdrop): Modifier = this.glass(haze, 8.dp).padding(12.dp)

/**
 * Now and then (at most once every 3 days, only while signed out): a small card at the top of the
 * side column saying an account keeps your coins safe. "Not now" hides it until next time.
 */
@Composable
private fun AccountReminder(vm: LauncherViewModel, haze: GlassBackdrop, modifier: Modifier) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(vm.account, vm.cloudOn) {
        if (!vm.cloudOn || vm.account != null) { show = false; return@LaunchedEffect }
        delay(2500) // after the account is read back
        val due = withContext(Dispatchers.IO) {
            com.xenoorigin.xenion.cloud.Reminder.due(com.xenoorigin.xenion.cloud.Reminder.lastShown(ctx.filesDir), System.currentTimeMillis(), vm.account != null)
        }
        if (due && vm.account == null) {
            show = true
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Reminder.shown(ctx.filesDir, System.currentTimeMillis()) }
        }
    }
    AnimatedVisibility(show && vm.account == null, modifier, enter = fadeIn(tween(220)), exit = fadeOut(tween(160))) {
        Column(Modifier.fillMaxWidth().dashCard(haze), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlyphIcon(Glyph.SHIELD, Xc.Accent, Modifier.size(16.dp))
                BasicText("Keep your settings, coins and items with a Fenix ID", style = Type.Body.copy(fontSize = 12.sp, lineHeight = 16.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    "Sign in", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Xc.OnAccent),
                    modifier = Modifier.clip(soft(12.dp)).background(Xc.aBase).pressable { show = false; vm.signInOpen = true }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
                BasicText(
                    "Not now", style = Type.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Xc.Muted),
                    modifier = Modifier.clip(soft(12.dp)).pressable { show = false }.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
    }
}
