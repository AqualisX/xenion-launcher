package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.engine.AqualisList.Deleted
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.togetherWith
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.key
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.xenoorigin.xenion.core.XenionCore
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState

@Composable
fun AccountsPage(vm: LauncherViewModel) {
    var addingOffline by remember { mutableStateOf(false) }
    var skinFor by remember { mutableStateOf<com.xenoorigin.xenion.account.Account?>(null) }
    val list = vm.accounts
    val gl = rememberGloves(vm)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        // in the app you stand in the lobby world beside this page; on its own (previews) it shows its own player
        if (com.xenoorigin.xenion.ui.world.LocalLobby.current == null) SkinView(Modifier.width(if (gl.wings) 290.dp else 190.dp).fillMaxHeight(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(list.activeAccount?.skinUrl), still = vm.settings.bool(Setting.ReduceMotion), cape = rememberCape(vm), gameDir = vm.gameDir, uuid = list.activeAccount?.uuid, refresh = vm.skinRev, stand = standPin(vm), gloves = gl.on, glovesAura = gl.aura, wings = gl.wings, wingsAura = gl.wingsMist)
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.accounts.isEmpty()) {
                BasicText("No accounts yet", style = Type.Body.copy(fontSize = 17.sp))
                BasicText("Add the Microsoft account that owns Minecraft: Java Edition, or an offline account.", style = Type.Small)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                list.accounts.forEach { acc -> key(acc.uuid) { AccountItem(vm, acc, acc.uuid == list.activeAccount?.uuid) { skinFor = acc } } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Add Microsoft account", primary = true) { vm.startMicrosoftLogin() }
                BigButton("Add offline account", primary = false) { addingOffline = true }
            }
            if (vm.loginStatus.isNotEmpty() && vm.deviceLogin == null) BasicText(vm.loginStatus, style = Type.Small)
            BasicText(
                "Capes and stands are in Cosmetics", style = Type.Body.copy(fontSize = 14.sp),
                modifier = Modifier.glassChip(10.dp).pressable { vm.tab = Tab.COSMETICS }.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
    if (addingOffline) OfflineDialog(vm) { addingOffline = false }
    skinFor?.let { OwnSkinDialog(vm, it) { skinFor = null } }
    vm.deviceLogin?.let { MicrosoftCodeDialog(vm, it) }
}

/** The cape texture the player wears (null for none), loaded again when the choice changes. */
@Composable
internal fun rememberCape(vm: LauncherViewModel): android.graphics.Bitmap? {
    val ctx = LocalContext.current
    val cape by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, vm.capeRev, vm.dataDir) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CapeArt.texture(ctx, vm.dataDir) }
    }
    return cape
}

/** Aqualis cape: off, an Aqualis design or your own picture. Saved for the game (Aqualis Client draws it). */
@Composable
internal fun CapePicker(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var rev by remember { mutableStateOf(0) }
    val values by androidx.compose.runtime.produceState(emptyMap<String, String>(), rev) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.read(vm.dataDir) }
    }
    val own by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, rev) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CapeArt.preview(vm.dataDir)?.asImageBitmap() }
    }
    val on = values["cape"] == "1"
    val style = CapeArt.style(values["cape_style"])
    fun choose(id: String?) {
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, "cape", id != null)
                if (id != null) com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, "cape_style", id)
            }
            rev++; vm.capeRev++
        }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CapeArt.save(ctx, uri, vm.dataDir) }
            if (ok) choose("custom") else vm.notice = "Couldn't use that picture as a cape."
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText("Aqualis cape", style = Type.Body.copy(fontSize = 15.sp))
        BasicText("Hangs and moves like real cloth. With the Aqualis player list on, other Aqualis players see the Aqualis cape; your own picture stays on this phone.", style = Type.Small)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item("off") { CapeTile("Off", !on, { choose(null) }) { BasicText("—", style = Type.Body.copy(color = Xc.Muted)) } }
            items(CapeArt.PRESETS, key = { it.id }) { p ->
                CapeTile(p.name, on && style == p.id, { choose(p.id) }) {
                    androidx.compose.foundation.Image(androidx.compose.ui.graphics.ImageBitmap.imageResource(p.art), null, Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                }
            }
            item("custom") {
                CapeTile(if (own != null) "Yours" else "Your picture", on && style == "custom", {
                    if (own != null && !(on && style == "custom")) choose("custom")
                    else pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    own?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium) }
                        ?: GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(16.dp))
                }
            }
            if (own != null) item("change") {
                CapeTile("New picture", false, {
                    pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { GlyphIcon(Glyph.IMAGE, Xc.Text, Modifier.size(16.dp)) }
            }
        }
    }
}

@Composable
private fun CapeTile(label: String, selected: Boolean, onClick: () -> Unit, art: @Composable () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.width(48.dp).height(76.dp).clip(shape).background(Xc.Text.copy(alpha = 0.06f))
                .border(if (selected) 2.dp else 1.dp, if (selected) Xc.Accent else Xc.Text.copy(alpha = 0.14f), shape)
                .pressable(onClick = onClick).semantics { contentDescription = "Cape: $label" + if (selected) ", chosen" else "" },
            contentAlignment = Alignment.Center,
        ) { art() }
        BasicText(label, style = Type.Small.copy(fontSize = 11.sp, color = if (selected) Xc.Text else Xc.Muted), maxLines = 1)
    }
}

@Composable
private fun AccountItem(vm: LauncherViewModel, acc: com.xenoorigin.xenion.account.Account, active: Boolean, onSkin: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glassChip(10.dp, active)
            .pressable { vm.selectAccount(acc.uuid) }.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(acc.name, style = Type.Mono.copy(fontSize = 16.sp))
            BasicText(
                (if (acc.type == com.xenoorigin.xenion.account.AccountType.MICROSOFT) "Microsoft" else "Offline") + if (active) " · active" else "",
                style = Type.Small,
            )
        }
        if (acc.type == com.xenoorigin.xenion.account.AccountType.OFFLINE) com.xenoorigin.xenion.ui.pixel.XenionButton(
            "SKIN", Modifier.padding(end = 6.dp).semantics { contentDescription = "Skin for ${acc.name}" },
            variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
        ) { onSkin() }
        com.xenoorigin.xenion.ui.pixel.XenionButton(
            "X", Modifier.padding(end = 6.dp).semantics { contentDescription = "Remove ${acc.name}" },
            variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.REDSTONE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
        ) { vm.removeAccount(acc.uuid) }
    }
}

@Composable
private fun BigButton(label: String, primary: Boolean, onClick: () -> Unit) =
    com.xenoorigin.xenion.ui.pixel.XenionButton(
        label.uppercase(),
        variant = if (primary) com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD else com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
        size = com.xenoorigin.xenion.ui.pixel.ButtonSize.MD, onClick = onClick,
    )

/** Pick the skin an offline account wears: a PNG from this phone, or a Minecraft player's skin by name. */
@Composable
private fun OwnSkinDialog(vm: LauncherViewModel, acc: com.xenoorigin.xenion.account.Account, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var rev by remember { mutableStateOf(0) }
    val has = remember(rev) { com.xenoorigin.xenion.ui.skin.OfflineSkin.has(ctx, acc.uuid) }
    val slim = remember(rev) { com.xenoorigin.xenion.ui.skin.OfflineSkin.slim(ctx, acc.uuid) }
    val io = kotlinx.coroutines.Dispatchers.IO
    fun done(error: String?) { msg = error ?: "Saved. You see it on this phone only."; busy = false; rev++; if (error == null) vm.skinRev++ }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { busy = true; scope.launch {
            val err = kotlinx.coroutines.withContext(io) {
                runCatching {
                    val bytes = ctx.contentResolver.openInputStream(uri)?.use { com.xenoorigin.xenion.core.Streams.readUpTo(it, 1_000_001) } ?: return@runCatching "Couldn't open that file."
                    com.xenoorigin.xenion.ui.skin.OfflineSkin.save(ctx, acc.uuid, bytes)
                }.getOrElse { "Couldn't read that file." }
            }
            done(err)
        } }
    }
    Dialog(close) {
        BasicText("~/skin", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
        BasicText("Skin for ${acc.name}", style = Type.Body.copy(fontSize = 16.sp))
        BasicText("Pick a skin and you see it in the launcher and in the game. Other players don't see it.", style = Type.Small)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Choose PNG file", primary = true) { if (!busy) pick.launch(arrayOf("image/png")) }
            if (has) BigButton("Remove", primary = false) {
                com.xenoorigin.xenion.ui.skin.OfflineSkin.remove(ctx, acc.uuid); rev++; vm.skinRev++; msg = "Skin removed."
            }
        }
        BasicText("Or take the skin of a Minecraft player", style = Type.Small)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(
                name, { name = it.take(16) },
                singleLine = true,
                textStyle = Type.Mono.copy(fontSize = 18.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
                modifier = Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(8.dp))
                    .background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).border(1.dp, com.xenoorigin.xenion.ui.pixel.Surf.Border, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 14.dp)
                    .semantics { contentDescription = "Minecraft player name" },
            )
            BigButton(if (busy) "Wait…" else "Get skin", primary = false) {
                if (busy) return@BigButton
                val n = name.trim()
                if (!com.xenoorigin.xenion.ui.skin.OfflineSkin.validName(n)) { msg = "Use 3–16 letters, numbers or _"; return@BigButton }
                busy = true; msg = null
                scope.launch {
                    val err = kotlinx.coroutines.withContext(io) {
                        val (f, why) = com.xenoorigin.xenion.ui.skin.OfflineSkin.fetch(n)
                        if (f == null) why else com.xenoorigin.xenion.ui.skin.OfflineSkin.save(ctx, acc.uuid, f.bytes, f.slim)
                    }
                    done(err)
                }
            }
        }
        if (has) {
            BasicText("Arms", style = Type.Small)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(if (!slim) "Classic ✓" else "Classic", primary = !slim) { com.xenoorigin.xenion.ui.skin.OfflineSkin.setSlim(ctx, acc.uuid, false); rev++; vm.skinRev++ }
                BigButton(if (slim) "Slim ✓" else "Slim", primary = slim) { com.xenoorigin.xenion.ui.skin.OfflineSkin.setSlim(ctx, acc.uuid, true); rev++; vm.skinRev++ }
            }
            BasicText("Classic = 4 px arms, Slim = 3 px arms. We guessed from the picture; switch if the arms look wrong.", style = Type.Small.copy(color = Xc.Muted))
        }
        msg?.let { BasicText(it, style = Type.Small.copy(color = if (it.startsWith("Saved") || it.endsWith("removed.")) Xc.Text else Color(0xFFFF9C9C))) }
        Row(Modifier.align(Alignment.End)) { BigButton("Done", primary = false, onClick = close) }
    }
}

@Composable
private fun OfflineDialog(vm: LauncherViewModel, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(close) {
        BasicText("~/offline", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
        BasicText("Player name", style = Type.Body.copy(fontSize = 16.sp))
        androidx.compose.foundation.text.BasicTextField(
            name, { name = it.take(16); error = null },
            singleLine = true,
            textStyle = Type.Mono.copy(fontSize = 18.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
            modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(8.dp))
                .background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).border(1.dp, com.xenoorigin.xenion.ui.pixel.Surf.Border, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 14.dp)
                .semantics { contentDescription = "Player name" },
        )
        BasicText(error ?: "3–16 letters, numbers or _. For players who own Minecraft: Java Edition.", style = Type.Small.copy(color = if (error != null) Color(0xFFFF9C9C) else Xc.Muted))
        Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Cancel", primary = false, onClick = close)
            BigButton("Add", primary = true) { error = vm.addOffline(name.trim()); if (error == null) close() }
        }
    }
}

@Composable
private fun MicrosoftCodeDialog(vm: LauncherViewModel, d: com.xenoorigin.xenion.account.DeviceLogin) {
    val ctx = LocalContext.current
    Dialog({ vm.cancelLogin() }) {
        BasicText("~/microsoft", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
        BasicText("Sign in on the Microsoft page and enter this code:", style = Type.Body)
        BasicText(d.userCode, style = Type.Mono.copy(fontSize = 34.sp, letterSpacing = 4.sp))
        BasicText(vm.loginStatus, style = Type.Small)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Copy code", primary = false) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("code", d.userCode))
                vm.notice = "Code copied."
            }
            BigButton("Open Microsoft page", primary = true) {
                runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(d.uri))) }
            }
            BigButton("Cancel", primary = false) { vm.cancelLogin() }
        }
    }
}

/** หน้าต่างกระจกทึบกลางจอ (แตะพื้นหลังเพื่อปิด) */
@Composable
private fun Dialog(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp
        Column(
            Modifier.width(540.dp).heightIn(max = maxH).clip(RoundedCornerShape(12.dp)).background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).padding(2.dp)
                .glassPanel(20.dp, 0.97f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

