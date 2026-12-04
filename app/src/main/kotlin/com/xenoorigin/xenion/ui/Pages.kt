package com.xenoorigin.xenion.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

// ------------------------------------------------------------------ Settings

private val TAB_NAMES = mapOf(Tab2.APPEARANCE to "Appearance", Tab2.GAME to "Game", Tab2.GRAPHICS to "Graphics", Tab2.TOUCH to "Touch", Tab2.JAVA to "Java")

@Composable
fun SettingsPage(vm: LauncherViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab2.APPEARANCE) }
    val ctx = LocalContext.current
    val totalRamMb = remember {
        ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }.totalMem / 1_048_576
    }
    vm.settingsRev.let { } // อ่านเพื่อให้หน้านี้วาดใหม่เมื่อค่าเปลี่ยน
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Chips(TAB_NAMES.values.toList(), TAB_NAMES.getValue(tab), { n -> tab = TAB_NAMES.entries.first { it.value == n }.key },
            Modifier.horizontalScroll(rememberScrollState()))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (tab == Tab2.GAME) { UpdateRow(vm); Divider(); GameLogRow("latestlog.txt", "Last game log", "No log yet. It appears after you play once."); Divider()
                GameLogRow("latestcrash.txt", "Last crash report", "No crash report. Good news."); Divider() }
            Setting.all.filter { it.tab == tab }.forEach { s ->
                SettingRow(vm, s, totalRamMb)
                Divider()
            }
            if (tab == Tab2.JAVA) InfoRows(totalRamMb)
            if (tab == Tab2.APPEARANCE) {
                BasicText("Fonts: Inter, JetBrains Mono, Pixelify Sans — SIL Open Font License 1.1", style = Type.Small, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun SettingRow(vm: LauncherViewModel, s: Setting, totalRamMb: Long) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BasicText(s.title, style = Type.Body.copy(fontSize = 15.sp))
            BasicText(s.help, style = Type.Small)
            if (!s.live) PendingBadge()
        }
        when (s) {
            is Setting.Toggle -> XSwitch(vm.settings.bool(s)) { vm.settings.set(s, it) }
            is Setting.Slider -> {
                val range = if (s === Setting.JavaMemory) Setting.javaMemoryRange(totalRamMb) else s.min..s.max
                XSlider(vm.settings.int(s).coerceIn(range), range.first, range.last, s.step, s.unit) { vm.settings.set(s, it) }
            }
            is Setting.Choice -> Chips(s.options, vm.settings.choice(s), { vm.settings.set(s, it) })
        }
    }
}

@Composable
private fun UpdateRow(vm: LauncherViewModel) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText("Updates", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(vm.updateStatus.ifEmpty { "Xenion updates itself from its official release page." }, style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val u = vm.update
        Box(
            Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(if (u != null) Xc.Text else Color.White.copy(alpha = 0.1f))
                .pressable(!vm.updateBusy) { if (u != null) vm.installUpdate() else vm.checkForUpdate(silent = false) }.padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) { BasicText(if (u != null) "Update" else "Check now", style = Type.Body.copy(color = if (u != null) Xc.Ground else Xc.Text)) }
    }
}

/** log ของการเล่นครั้งล่าสุด: ดูท้ายไฟล์ คัดลอก หรือแชร์เป็นข้อความ (ไม่ต้องเข้าโฟลเดอร์ Android/data) */
@Composable
private fun GameLogRow(name: String, title: String, empty: String) {
    val ctx = LocalContext.current
    val file = remember { java.io.File(ctx.getExternalFilesDir(null), name) }
    var text by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { file.readText() }.getOrNull() }
    }
    val log = text
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
                BasicText(status.ifEmpty { if (log == null) empty else "Send this to whoever helps you fix a crash." }, style = Type.Small)
            }
            if (log != null) {
                val tail = LogTail.last(log, 400)
                Box(Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f))
                    .pressable {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText(name, tail))
                        status = "Copied the last ${tail.lines().size} lines."
                    }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { BasicText("Copy", style = Type.Body) }
                Box(Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f))
                    .pressable {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_SUBJECT, "Xenion $name")
                            .putExtra(android.content.Intent.EXTRA_TEXT, tail)
                        ctx.startActivity(android.content.Intent.createChooser(send, "Share $title"))
                    }.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { BasicText("Share", style = Type.Body) }
            }
        }
        if (log != null) BasicText(LogTail.last(log, 14), style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted))
    }
}

@Composable
private fun InfoRows(totalRamMb: Long) {
    val ctx = LocalContext.current
    val rows = listOf(
        "device ram" to "$totalRamMb MB",
        "android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "app" to (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"),
        "core" to XenionCore.coreVersion(),
    )
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (k, v) -> Row { BasicText(k, style = Type.Mono.copy(fontSize = 13.sp, color = Xc.Muted), modifier = Modifier.width(130.dp)); BasicText(v, style = Type.Body) } }
    }
}

// ------------------------------------------------------------------ Versions

@Composable
fun VersionsPage(vm: LauncherViewModel) {
    var kind by rememberSaveable { mutableStateOf("Release") }
    LaunchedEffect(Unit) { if (vm.versions == null) vm.loadVersions() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Chips(listOf("Release", "Snapshot", "Installed"), kind, { kind = it })
        val list = vm.versions
        val ids: List<String> = when (kind) {
            "Release" -> list?.releases ?: emptyList()
            "Snapshot" -> list?.snapshots ?: emptyList()
            else -> InstalledVersions.list(vm.gameDir, vm.javaOk).also { vm.installedRev.let { } }
        }
        when {
            kind != "Installed" && vm.versionsLoading -> BasicText("Loading versions from Mojang…", style = Type.Small)
            kind != "Installed" && list?.error != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicText("Couldn't load versions: ${list.error}", style = Type.Small, modifier = Modifier.weight(1f))
                Box(Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f)).pressable { vm.loadVersions() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    BasicText("Retry", style = Type.Body)
                }
            }
            ids.isEmpty() && kind == "Installed" -> BasicText("Nothing installed yet. Pick a release and tap Install.", style = Type.Small)
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ids, key = { it }) { id -> VersionItem(vm, id) }
        }
    }
}

@Composable
private fun VersionItem(vm: LauncherViewModel, id: String) {
    val installed = vm.isInstalled(id)
    val fabricRow = VersionLabel.isFabric(id)
    val installingFabric = vm.installingId == vm.fabricKey(id)
    val installing = vm.installingId == id || installingFabric
    val fabric = if (installed && !fabricRow) vm.fabricFor(id) else null
    val sel = vm.selectedVersion == id
    val a by animateFloatAsState(if (sel) 0.13f else 0.05f, tween(220), label = "ver")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = a))
            .pressable(installed) { vm.selectVersion(id) }.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText(VersionLabel.title(id), style = Type.Mono.copy(fontSize = 16.sp))
                BasicText(
                    when {
                        installing -> vm.progress?.label ?: "installing…"
                        installed && sel -> "installed · selected"
                        fabricRow && installed -> "Fabric ${VersionLabel.loaderVersion(id)} · mods on"
                        installed && fabric != null -> "installed · Fabric too"
                        installed -> "installed"
                        else -> "not installed"
                    },
                    style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            val free = vm.installingId == null
            when {
                !installed && !installing -> RowButton("Install", primary = free, enabled = free) { vm.installVersion(id) }
                installed && !fabricRow && fabric == null && !installing -> RowButton("+ Fabric", primary = false, enabled = free) { vm.installFabric(id) }
                else -> Box(Modifier.size(1.dp, 48.dp))
            }
        }
        if (installing) {
            val f by animateFloatAsState(vm.progress?.fraction ?: 0f, tween(400), label = "p")
            Box(Modifier.padding(top = 4.dp, end = 8.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.1f))) {
                Box(Modifier.fillMaxWidth(if (vm.progress?.fraction == null) 0.15f else f).fillMaxHeight().background(Xc.Accent))
            }
        }
    }
}

@Composable
private fun RowButton(label: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(104.dp, 48.dp).clip(RoundedCornerShape(16.dp))
            .background(if (primary && enabled) Xc.Text else Color.White.copy(alpha = 0.1f))
            .pressable(enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Body.copy(color = if (!enabled) Xc.Muted else if (primary) Xc.Ground else Xc.Text)) }
}

// ------------------------------------------------------------------ Accounts

@Composable
fun AccountsPage(vm: LauncherViewModel) {
    var addingOffline by remember { mutableStateOf(false) }
    val list = vm.accounts
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        SkinView(Modifier.width(190.dp).fillMaxHeight(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(list.activeAccount?.skinUrl))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.accounts.isEmpty()) {
                BasicText("No accounts yet", style = Type.Body.copy(fontSize = 17.sp))
                BasicText("Add the Microsoft account that owns Minecraft: Java Edition, or an offline account.", style = Type.Small)
            }
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(list.accounts, key = { it.uuid }) { acc -> AccountItem(vm, acc, acc.uuid == list.activeAccount?.uuid) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Add Microsoft account", primary = true) { vm.startMicrosoftLogin() }
                BigButton("Add offline account", primary = false) { addingOffline = true }
            }
            if (vm.loginStatus.isNotEmpty() && vm.deviceLogin == null) BasicText(vm.loginStatus, style = Type.Small)
        }
    }
    if (addingOffline) OfflineDialog(vm) { addingOffline = false }
    vm.deviceLogin?.let { MicrosoftCodeDialog(vm, it) }
}

@Composable
private fun AccountItem(vm: LauncherViewModel, acc: com.xenoorigin.xenion.account.Account, active: Boolean) {
    val a by animateFloatAsState(if (active) 0.13f else 0.05f, tween(220), label = "acc")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = a))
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
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).pressable { vm.removeAccount(acc.uuid) }
                .semantics { contentDescription = "Remove ${acc.name}" },
            contentAlignment = Alignment.Center,
        ) { BasicText("×", style = Type.Mono.copy(fontSize = 20.sp, color = Xc.Muted)) }
    }
}

@Composable
private fun BigButton(label: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(52.dp).clip(RoundedCornerShape(18.dp)).background(if (primary) Xc.Text else Color.White.copy(alpha = 0.1f))
            .pressable(onClick = onClick).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Body.copy(color = if (primary) Xc.Ground else Xc.Text)) }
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
            modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 14.dp)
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
        Column(
            Modifier.width(540.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xF2101218))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

// ------------------------------------------------------------------ Launch overlay

@Composable
fun LaunchOverlay(vm: LauncherViewModel, haze: HazeState) {
    val ctx = LocalContext.current
    AnimatedVisibility(vm.launching, enter = fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.97f), exit = fadeOut(tween(160))) {
        val totalRamMb = remember {
            ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }.totalMem / 1_048_576
        }
        val p = vm.selected
        val mem = vm.settings.int(Setting.JavaMemory).coerceIn(Setting.javaMemoryRange(totalRamMb))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pressable { }, contentAlignment = Alignment.Center) {
            Column(Modifier.width(520.dp).glass(haze, 28.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText("~/launch", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
                BasicText("Minecraft ${p.title}", style = Type.Body.copy(fontSize = 22.sp))
                listOf(
                    "renderer" to vm.settings.choice(Setting.Renderer),
                    "memory" to "$mem MB of $totalRamMb MB",
                    "resolution" to "${vm.settings.int(Setting.ResolutionScale)}%",
                    "java" to "${p.javaMajor}",
                    "device" to "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}",
                ).forEach { (k, v) -> Row { BasicText(k, style = Type.Mono.copy(fontSize = 13.sp, color = Xc.Muted), modifier = Modifier.width(110.dp)); BasicText(v, style = Type.Body) } }
                Divider()
                val err = vm.launchError
                val st = vm.launchStatus
                when {
                    err != null -> BasicText("Couldn't start: $err", style = Type.Small.copy(color = Color(0xFFFF9A8F)))
                    st != null -> BasicText(st, style = Type.Small)
                    else -> BasicText("Opening the game screen…", style = Type.Small)
                }
                if (st == null) Box(
                    Modifier.align(Alignment.End).height(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f))
                        .pressable { vm.closeLaunch() }.padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) { BasicText("Close", style = Type.Body) }
            }
        }
        LaunchedEffect(Unit) { (ctx as? android.app.Activity)?.let { vm.startGame(it, totalRamMb) } }
    }
}
