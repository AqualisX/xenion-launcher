package com.xenoorigin.xenion.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.repeatOnLifecycle
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.cloud.DiscordLink
import com.xenoorigin.xenion.cloud.Look
import com.xenoorigin.xenion.cloud.Profiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shop item ids → the names players see. */
internal fun itemTitle(id: String): String = when (id) {
    "vampire_wings" -> "Vampire wings"
    "vampire_gloves" -> "Vampire gloves"
    "cape_ember" -> "Ember cape"; "cape_night" -> "Night cape"; "cape_forest" -> "Forest cape"; "cape_blossom" -> "Blossom cape"
    "aura_embers" -> "Phoenix embers"; "aura_petals" -> "Falling petals"; "aura_fireflies" -> "Fireflies"; "aura_frost" -> "Frost ring"
    else -> id.split('_').joinToString(" ").replaceFirstChar { it.uppercase() }
}

/** The name of your Fenix ID. Never the Minecraft one: that is another account. */
internal fun profileName(vm: LauncherViewModel) = if (vm.account == null) "Guest" else vm.profile?.name ?: "No name yet"

/**
 * Your profile, with or without a Fenix ID: how you look to friends, what you have achieved and what you own.
 */
@Composable
fun ProfilePage(vm: LauncherViewModel, head: @Composable () -> Unit = {}) {
    var editing by remember { mutableStateOf(false) }
    if (editing || vm.nameFenixId) { EditProfile(vm) { editing = false; vm.nameFenixId = false }; return }
    head()
    LaunchedEffect(vm.account?.userId) { vm.me.badges() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ProfileHead(profileName(vm), vm.me.look, myPictures(vm), corner = {
            Row(
                Modifier.height(34.dp).clip(soft(10.dp)).background(Color.Black.copy(alpha = 0.5f)).pressable { editing = true }
                    .semantics { contentDescription = "Edit profile" }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) { GlyphIcon(Glyph.PENCIL, Color.White, Modifier.size(15.dp)); BasicText("Edit", style = Type.Label.copy(fontSize = 13.sp, color = Color.White)) }
        })
        IdRow(vm)
        vm.account?.let { androidx.compose.runtime.key(it.userId) { DiscordRow(vm) } }
        Achievements(vm)
        val owned = vm.wallet?.owned.orEmpty()
        if (owned.isNotEmpty()) {
            BasicText("Your items", style = Type.Label.copy(fontSize = 15.sp))
            for (row in owned.chunked(5)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { id ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ArtImage(itemArt(id) ?: R.drawable.badge_dressed_up, Modifier.fillMaxWidth().height(58.dp), ContentScale.Fit)
                        BasicText(itemTitle(id), style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(5 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Who you are to Fenix: signed in, with your friend code and whether everything is safe; or the way in. */
@Composable
private fun IdRow(vm: LauncherViewModel) {
    val s = vm.account
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (s == null) {
            BasicText(
                when {
                    vm.cloudOn -> "Not signed in. A Fenix ID keeps your profile, settings and items, and lets you add friends."
                    else -> "Fenix ID isn't set up in this build."
                }, style = Type.Body.copy(color = Xc.Muted), modifier = Modifier.weight(1f),
            )
            if (vm.cloudOn) AqButton("Sign in", filled = true, said = "Sign in or create a Fenix ID", modifier = Modifier.width(120.dp)) { vm.signInOpen = true }
            return@Row
        }
        vm.profile?.let { FriendCodeChip(it.friendCode) }
        val (glyph, says) = when (vm.keeping) {
            LauncherViewModel.Keeping.KEPT -> Glyph.CHECK to "Settings saved"
            LauncherViewModel.Keeping.BUSY -> Glyph.UP to "Saving settings"
            LauncherViewModel.Keeping.OFFLINE -> Glyph.INFO to "Offline. Saved on this phone"
            LauncherViewModel.Keeping.OFF -> null to ""
        }
        Row(Modifier.weight(1f).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (glyph != null) { GlyphIcon(glyph, Xc.Muted, Modifier.size(14.dp)); BasicText(says, style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        BasicText("Sign out", style = Type.Label.copy(fontSize = 13.sp, color = Xc.Muted), modifier = Modifier.pressable { vm.signOut() }.padding(horizontal = 10.dp, vertical = 12.dp))
    }
}

/** Linking your Discord account: a code to give the bot, and what it's good for. Nothing until we know if it is linked. */
@Composable
private fun DiscordRow(vm: LauncherViewModel) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val files = ctx.filesDir
    var linked by remember { mutableStateOf<Boolean?>(null) }
    var code by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    // while a code is shown and the app is in front, look whether the bot has had it
    LaunchedEffect(code) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            do {
                withContext(Dispatchers.IO) { DiscordLink.linked(files) }?.let { now ->
                    if (now && code != null) { code = null; msg = null; vm.notice = "Your Discord is linked"; vm.refreshWallet() }
                    linked = now
                }
                delay(5_000)
            } while (code != null)
        }
    }
    val on = linked ?: return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                BasicText("Discord", style = Type.Label.copy(fontSize = 15.sp))
                BasicText(
                    when {
                        on && sure -> "Your coins and items stay. You won't get the daily coins."
                        on -> "Linked. Type /daily in our Discord for coins every day."
                        else -> "Link it for 100 coins now and more every day."
                    }, style = Type.Small,
                )
            }
            if (on) AqButton(if (busy) "Unlinking…" else if (sure) "Tap again to unlink" else "Unlink", filled = false, enabled = !busy, said = "Unlink Discord", modifier = Modifier.width(if (sure) 160.dp else 100.dp)) {
                if (!sure) { sure = true; return@AqButton }
                sure = false; busy = true; msg = null
                scope.launch {
                    if (withContext(Dispatchers.IO) { DiscordLink.unlink(files) }) linked = false else msg = "Couldn't reach Fenix. Check your connection."
                    busy = false
                }
            } else if (code == null) AqButton(if (busy) "Getting a code…" else "Link Discord", filled = true, enabled = !busy, said = "Link Discord", modifier = Modifier.width(150.dp)) {
                busy = true; msg = null
                scope.launch {
                    code = withContext(Dispatchers.IO) { DiscordLink.code(files) }
                    if (code == null) msg = "Couldn't get a code. Check your connection and try again."
                    busy = false
                }
            }
        }
        code?.let { c ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CopyChip(c, "Discord code")
                BasicText("In our Discord, type /link and give it this code. It works for 10 minutes.", style = Type.Small, modifier = Modifier.weight(1f))
                AqButton("Open Discord", filled = true, modifier = Modifier.width(130.dp)) { Links.open(ctx, Links.DISCORD) }
            }
        }
        msg?.let { AqNote(it, color = Xc.Accent) }
    }
}

/** Every achievement: the earned ones first and in colour, the rest with how far along they are. Tap one to see how. */
@Composable
private fun Achievements(vm: LauncherViewModel) {
    val got = vm.me.earned().toSet()
    var open by remember { mutableStateOf<String?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("Achievements", style = Type.Label.copy(fontSize = 15.sp))
        BasicText("${got.size}/${Quests.ALL.size}", style = Type.Mono.copy(color = Xc.Muted), modifier = Modifier.semantics { contentDescription = "${got.size} of ${Quests.ALL.size} earned" })
    }
    for (row in Quests.ALL.sortedBy { it.id !in got }.chunked(4)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { q -> AchievementTile(q, q.id in got, vm.me.count(q.id), open == q.id, Modifier.weight(1f)) { open = if (open == q.id) null else q.id } }
        }
        val q = row.firstOrNull { it.id == open }
        androidx.compose.animation.AnimatedVisibility(q != null) {
            var last by remember { mutableStateOf(q) }; if (q != null) last = q
            BasicText(last?.how.orEmpty(), style = Type.Body.copy(color = Xc.Muted), modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
}

@Composable
private fun AchievementTile(q: Quest, got: Boolean, n: Int, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(soft(12.dp)).background(Xc.faint(if (open) 0.10f else if (got) 0.06f else 0.025f)).pressable(onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${q.title}. " + (if (got) "Earned. " else if (q.goal > 1) "$n of ${q.goal}. " else "Not earned yet. ") + q.how }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            BadgePicture(q, got, Modifier.fillMaxSize())
            if (!got && q.goal > 1) BasicText("$n/${q.goal}", style = Type.Mono.copy(fontSize = 13.sp), modifier = Modifier.clearAndSetSemantics { })
        }
        BasicText(q.title, style = Type.Small.copy(color = if (got) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics { })
    }
}

@Composable
internal fun FriendCodeChip(code: String, label: String? = "Friend code", big: Boolean = false) = CopyChip(code, "Friend code", label, big)

/** A code you can tap to copy; [said] names it for a screen reader, [label] is written before it. */
@Composable
internal fun CopyChip(code: String, said: String, label: String? = null, big: Boolean = false) {
    val clip = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Row(
        Modifier.clip(soft(8.dp)).background(Xc.faint(0.06f))
            .pressable { clip.setText(AnnotatedString(code)); copied = true }
            .semantics { contentDescription = "$said $code. Tap to copy." }.padding(horizontal = if (big) 14.dp else 10.dp, vertical = if (big) 9.dp else 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label != null) BasicText(label, style = Type.Small.copy(color = Xc.Text.copy(alpha = 0.78f)), maxLines = 1)
        BasicText(code, style = Type.Mono.copy(fontSize = if (big) 20.sp else 13.sp, letterSpacing = if (big) 2.sp else 1.sp), maxLines = 1, softWrap = false)
        BasicText(if (copied) "Copied" else "Copy", style = Type.Small.copy(color = Xc.Accent, fontWeight = FontWeight.SemiBold), maxLines = 1)
    }
}

/** Changing how the profile looks: it stays in view while you try things. */
@Composable
private fun EditProfile(vm: LauncherViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val p = vm.profile
    var look by remember { mutableStateOf(vm.me.look) }
    var name by remember { mutableStateOf(p?.name.orEmpty()) }
    var show by remember { mutableStateOf(p?.showActivity ?: true) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf(if (vm.nameFenixId) "Pick a name for your Fenix ID. Friends find you by it, and it can differ from your Minecraft name." else null) }
    var forBanner by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true; msg = null
            val bmp = withContext(Dispatchers.IO) { Me.read(ctx, uri, if (forBanner) 2400 else 900) }
            if (bmp == null) msg = "Couldn't read that picture. Try another one."
            else { vm.me.picture(bmp, forBanner); look = if (forBanner) look.copy(banner = Profiles.CUSTOM) else look.copy(avatar = Look.CUSTOM) }
            busy = false
        }
    }
    fun own(banner: Boolean) { forBanner = banner; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    androidx.activity.compose.BackHandler(onBack = onClose)
    val pics = myPictures(vm)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileHead(if (p != null) name.ifEmpty { "Name" } else profileName(vm), look, pics, bannerHeight = 58.dp, picture = 72.dp, corner = {
            AqButton("Cancel", filled = false, modifier = Modifier.width(84.dp).background(Color.Black.copy(alpha = 0.5f), soft(11.dp)), onClick = onClose)
            AqButton(if (busy) "Saving…" else "Save", filled = true, enabled = !busy && (p == null || Profiles.validName(name)), modifier = Modifier.width(84.dp)) {
                busy = true; msg = null
                val l = look.copy(about = Look.about(look.about))
                vm.saveProfile(name, show) { bad ->
                    if (bad != null) { busy = false; msg = bad }
                    else vm.me.save(l) { m -> busy = false; if (m != null) vm.notice = m; onClose() }
                }
            }
        })
        msg?.let { AqNote(it, color = Xc.Accent) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (p != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AqField(name, { name = it.filter { c -> c.isLetterOrDigit() || c == '_' } }, "Name friends see", modifier = Modifier.weight(1f), max = 16)
                BasicText("Show what I play", style = Type.Body); XSwitch(show) { show = it }
            }
            AqField(look.about, { look = look.copy(about = it) }, "A line about you", max = Look.ABOUT)
            Choices("Picture") {
                (Look.AVATARS + Look.CUSTOM).forEach { id ->
                    val on = look.avatar == id
                    Choice(on, "Picture: ${AVATAR_NAMES[id]}", 52.dp, 52.dp, { if (id == Look.CUSTOM && (on || pics.avatar == null)) own(false) else look = look.copy(avatar = id) }) {
                        if (id == Look.CUSTOM && pics.avatar == null) GlyphIcon(Glyph.IMAGE, Xc.Text, Modifier.size(22.dp)) else Avatar(Look(avatar = id), pics, 52.dp)
                    }
                }
            }
            Choices("Frame") {
                Look.FRAMES.forEach { id ->
                    Choice(look.frame == id, "Frame: ${FRAME_NAMES[id]}", 62.dp, 62.dp, { look = look.copy(frame = id) }) { Avatar(look.copy(frame = id), pics, 42.dp) }
                }
            }
            Choices("Colour") {
                Look.ACCENTS.forEach { (id, c) ->
                    val on = look.accent == id
                    Box(
                        Modifier.size(40.dp).pressable { look = look.copy(accent = id) }.semantics { contentDescription = "Colour: $id" + if (on) ", selected" else "" },
                        contentAlignment = Alignment.Center,
                    ) { Box(Modifier.size(if (on) 32.dp else 26.dp).border(2.dp, if (on) Xc.Text else Color.Transparent, soft(9.dp)).padding(if (on) 4.dp else 0.dp).clip(soft(6.dp)).background(Color(c))) }
                }
            }
            Choices("Banner") {
                (Profiles.BANNERS + Profiles.CUSTOM).forEach { id ->
                    val on = look.banner == id
                    Choice(on, "Banner: ${BANNER_NAMES[id]}", 108.dp, 38.dp, { if (id == Profiles.CUSTOM && (on || pics.banner == null)) own(true) else look = look.copy(banner = id) }) {
                        if (id == Profiles.CUSTOM && pics.banner == null) GlyphIcon(Glyph.IMAGE, Xc.Text, Modifier.size(20.dp)) else ProfileBanner(id, pics.banner, Modifier.fillMaxSize())
                    }
                }
            }
            val got = vm.me.earned()
            if (got.isNotEmpty()) Choices("On show, up to ${Look.SHOWN}") {
                got.map(Quests::of).forEach { q ->
                    val on = q.id in look.shown
                    Choice(on, q.title, 52.dp, 52.dp, { look = look.copy(shown = if (on) look.shown - q.id else (look.shown + q.id).takeLast(Look.SHOWN)) }) { BadgePicture(q, true, Modifier.size(42.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(title: String, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    BasicText(title, style = Type.Label.copy(color = Xc.Muted, fontSize = 13.sp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Choice(on: Boolean, said: String, w: Dp, h: Dp, onClick: () -> Unit, content: @Composable () -> Unit) {
    val line by androidx.compose.animation.animateColorAsState(if (on) Xc.Accent else Color.Transparent, androidx.compose.animation.core.tween(140), label = "on")
    Box(
        Modifier.border(2.dp, line, soft(13.dp)).padding(4.dp).size(w, h).clip(soft(10.dp)).background(Xc.faint(0.05f))
            .pressable(onClick = onClick).semantics { contentDescription = said + if (on) ", selected" else "" },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The moment an achievement is earned: its picture and name, for a few seconds. Several wait their turn. */
@Composable
internal fun AchievementBanner(vm: LauncherViewModel, haze: GlassBackdrop) {
    val now = vm.me.fresh.firstOrNull()
    var last by remember { mutableStateOf(now) }; if (now != null) last = now
    var up by remember { mutableStateOf(false) }
    LaunchedEffect(now) {
        if (now == null) return@LaunchedEffect
        up = true; delay(3_600); up = false; delay(260)
        vm.me.fresh.remove(now)
    }
    Box(Modifier.fillMaxSize().padding(top = 66.dp), contentAlignment = Alignment.TopCenter) {
        androidx.compose.animation.AnimatedVisibility(
            up && now != null,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(0.7f, 300f)) { -it },
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160)) + androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(220)) { -it / 2 },
        ) {
            val q = last ?: return@AnimatedVisibility
            Row(
                Modifier.glass(haze, 14.dp).pressable { up = false; vm.tab = Tab.PROFILE }
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite; contentDescription = "Achievement earned: ${q.title}" }.padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BadgePicture(q, true, Modifier.size(50.dp))
                Column(Modifier.clearAndSetSemantics { }) {
                    BasicText("Achievement", style = Type.Small.copy(color = Xc.Accent))
                    BasicText(q.title, style = Type.Label.copy(fontSize = 16.sp))
                }
            }
        }
    }
}
