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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.cloud.Profiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shop item ids → the names players see. */
internal fun itemTitle(id: String): String = when (id) {
    "vampire_wings" -> "Vampire wings"
    "vampire_gloves" -> "Vampire gloves"
    "cape_ember" -> "Ember cape"; "cape_night" -> "Night cape"; "cape_forest" -> "Forest cape"; "cape_blossom" -> "Blossom cape"
    "aura_embers" -> "Phoenix embers"; "aura_petals" -> "Falling petals"; "aura_fireflies" -> "Fireflies"; "aura_frost" -> "Frost ring"
    else -> id.split('_').joinToString(" ").replaceFirstChar { it.uppercase() }
}

/** Your own banner picture (when you picked one), fetched from the server and kept for a while. */
@Composable
internal fun myBannerPicture(vm: LauncherViewModel): ImageBitmap? {
    val ctx = LocalContext.current
    val uid = vm.account?.userId
    val custom = vm.profile?.banner == Profiles.CUSTOM
    val pic by produceState<ImageBitmap?>(null, uid, custom, vm.profileBannerRev) {
        value = if (uid == null || !custom) null else withContext(Dispatchers.IO) {
            Profiles.downloadBanner(ctx.filesDir, ctx.cacheDir, uid, fresh = vm.profileBannerRev > 0)?.asImageBitmap()
        }
    }
    return pic
}

/**
 * Your Fenix profile: your banner with your 3D player in front of it, the name friends see, your
 * friend code, and the Shop items you own. Signed out, it offers the (optional) account.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun ProfilePage(vm: LauncherViewModel) {
    var editing by remember { mutableStateOf(false) }
    val s = vm.account
    val p = vm.profile
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (s == null) {
                SignedOutCard(vm)
                return@Column
            }
            val acc = vm.accounts.activeAccount
            val banner = myBannerPicture(vm)
            Box(Modifier.fillMaxWidth()) {
                Column {
                    ProfileBanner(p?.banner ?: "tide", banner, Modifier.fillMaxWidth().aspectRatio(16f / 5f), soft(16.dp))
                    Box(Modifier.height(64.dp))
                }
                // the 3D player stands in front of the bottom of the banner, in its own box
                Box(Modifier.align(Alignment.BottomStart).padding(start = 18.dp).size(width = 104.dp, height = 150.dp)) {
                    if (com.xenoorigin.xenion.ui.world.LocalLobby.current == null) com.xenoorigin.xenion.ui.skin.SkinView(
                        Modifier.fillMaxSize(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
                        still = vm.settings.bool(Setting.ReduceMotion), gameDir = vm.gameDir, uuid = acc?.uuid, refresh = vm.skinRev, stand = 0,
                    )
                }
                Column(Modifier.align(Alignment.BottomStart).padding(start = 136.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(p?.name ?: "No name yet", style = Type.Title.copy(fontSize = 22.sp))
                    p?.let { FriendCodeChip(it.friendCode) }
                }
            }
            if (p == null) AqNote("Couldn't load your profile. Check your connection.")
            val owned = vm.wallet?.owned.orEmpty()
            BasicText("Your items", style = Type.Label)
            if (owned.isEmpty()) AqNote("Nothing yet. Shop items you get show here.")
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                owned.forEach { BasicText(itemTitle(it), style = Type.Body, modifier = Modifier.glassChip(10.dp, false).padding(horizontal = 12.dp, vertical = 8.dp)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AqButton("Edit profile", filled = true, enabled = p != null, modifier = Modifier.weight(1f)) { editing = true }
                AqButton("Minecraft accounts", filled = false, modifier = Modifier.weight(1f)) { vm.tab = Tab.SKINS }
                AqButton("Sign out", filled = false, modifier = Modifier.weight(1f)) { vm.signOut() }
            }
            AqNote("Signed in${s.email?.let { " as $it" } ?: ""}. Only you see your email.")
        }
        if (editing && p != null) EditProfileSheet(vm) { editing = false }
    }
}

@Composable
internal fun SignedOutCard(vm: LauncherViewModel) {
    Column(Modifier.fillMaxWidth().glassChip(14.dp, false).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfileBanner("tide", null, Modifier.fillMaxWidth().height(90.dp), soft(12.dp))
        BasicText("Make it yours", style = Type.Label.copy(fontSize = 16.sp))
        AqNote(
            if (vm.cloudOn) "A Fenix account (optional) keeps your Fenix Coins and items safe if you change phones, and gives you a profile with your own banner and a friends list."
            else if (com.xenoorigin.xenion.BuildConfig.SANDBOX) "Not in the test app. Accounts are only in the real Fenix app."
            else "Accounts aren't set up in this build.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.cloudOn) AqButton("Sign in or create account", filled = true, modifier = Modifier.weight(1f)) { vm.signInOpen = true }
            AqButton("Minecraft accounts", filled = false, modifier = Modifier.weight(1f)) { vm.tab = Tab.SKINS }
        }
    }
}

@Composable
internal fun FriendCodeChip(code: String) {
    val clip = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Row(
        Modifier.clip(soft(8.dp)).background(Xc.faint(0.06f))
            .pressable { clip.setText(AnnotatedString(code)); copied = true }
            .semantics { contentDescription = "Friend code $code. Tap to copy." }.padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("Friend code", style = Type.Small)
        BasicText(code, style = Type.Mono.copy(fontSize = 13.sp, letterSpacing = 1.5.sp))
        BasicText(if (copied) "Copied" else "Copy", style = Type.Small.copy(color = Xc.Accent, fontWeight = FontWeight.SemiBold))
    }
}

/** Change the name friends see, the banner (a preset or your own picture), and whether friends see what you play. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun EditProfileSheet(vm: LauncherViewModel, onClose: () -> Unit) {
    val p = vm.profile ?: return
    var name by remember { mutableStateOf(p.name ?: vm.accounts.activeAccount?.name?.takeIf { Profiles.validName(it) } ?: "") }
    var banner by remember { mutableStateOf(p.banner) }
    var show by remember { mutableStateOf(p.showActivity) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            busy = true; msg = "Uploading your picture…"
            vm.uploadBanner(uri) { m -> busy = false; msg = m; if (m == null) banner = Profiles.CUSTOM }
        }
    }
    val mine = myBannerPicture(vm)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).pressable(onClick = onClose).semantics { contentDescription = "Close" },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(soft(20.dp)).background(Xc.Panel).pressable {}
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Edit profile", style = Type.Title.copy(fontSize = 19.sp))
            AqField(name, { name = it.filter { c -> c.isLetterOrDigit() || c == '_' } }, "Name friends see", max = 16)
            BasicText("Banner", style = Type.Label)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (Profiles.BANNERS + Profiles.CUSTOM).forEach { id ->
                    val on = banner == id
                    Box(
                        Modifier.width(96.dp).height(32.dp).clip(soft(8.dp))
                            .border(2.dp, if (on) Xc.Accent else Color.Transparent, soft(8.dp))
                            .pressable(enabled = !busy) { if (id == Profiles.CUSTOM) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else banner = id }
                            .semantics { contentDescription = (BANNER_NAMES[id] ?: id) + if (on) ", selected" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (id == Profiles.CUSTOM && mine == null) {
                            Box(Modifier.fillMaxSize().background(Xc.faint(0.06f)))
                            BasicText("Your picture", style = Type.Small.copy(color = Xc.Text))
                        } else ProfileBanner(id, mine, Modifier.fillMaxSize())
                    }
                }
            }
            AqNote("Your picture is cut to a wide strip and only your friends can see it.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText("Show friends what I play", style = Type.Body.copy(fontSize = 14.sp))
                    AqNote("Off: friends don't see when you're online or what you play.")
                }
                XSwitch(show) { show = it }
            }
            msg?.let { AqNote(it, color = Xc.Accent) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AqButton("Cancel", filled = false, modifier = Modifier.weight(1f), onClick = onClose)
                AqButton(if (busy) "Saving…" else "Save", filled = true, enabled = !busy && Profiles.validName(name), modifier = Modifier.weight(1f)) {
                    busy = true; msg = null
                    vm.saveProfile(name, banner, show) { m -> busy = false; msg = m; if (m == null) onClose() }
                }
            }
        }
    }
}
