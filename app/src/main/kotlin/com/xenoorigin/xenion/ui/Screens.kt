package com.xenoorigin.xenion.ui

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.core.XenionCore
import com.xenoorigin.xenion.ui.ascii.AsciiBackground
import com.xenoorigin.xenion.ui.skin.MotionPolicy
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay

private val Ease = tween<Float>(320, easing = FastOutSlowInEasing)

@Composable
fun XenionApp(vm: LauncherViewModel) {
    val context = LocalContext.current
    val reduced = remember {
        MotionPolicy.reduced(
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
        )
    }
    val haze = remember { HazeState() }
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        // ชั้นหลัง: โลก ASCII (กระจกจะเบลอชั้นนี้)
        Box(Modifier.fillMaxSize().haze(haze)) {
            AsciiBackground(Modifier.fillMaxSize(), reduced)
        }
        AnimatedContent(
            targetState = vm.tab,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 14 })
                    .togetherWith(fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 20 })
            },
            label = "tab",
        ) { tab ->
            when (tab) {
                Tab.HOME -> HomeScreen(vm, haze)
                Tab.PROFILES -> Page(haze, "versions") { ProfilesScreen(vm, haze) }
                Tab.SKINS -> Page(haze, "accounts") {
                    InfoBlock("Sign in with your Microsoft account to play online and wear your own skin.", "Coming with Microsoft sign-in.")
                }
                Tab.MODS -> Page(haze, "mods") { InfoBlock("Install Fabric and Forge mods inside the app.", "Coming with the mods update.") }
                Tab.SETTINGS -> Page(haze, "settings") { SettingsScreen(vm) }
            }
        }
        TopBar(vm, haze)
        NoticeBar(vm, haze)
    }
}

@Composable
private fun TopBar(vm: LauncherViewModel, haze: HazeState) {
    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.glass(haze, 22.dp).pressable(role = androidx.compose.ui.semantics.Role.Tab) { vm.tab = Tab.HOME }
                .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(ImageBitmap.imageResource(R.drawable.logo_mark), null, Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)), filterQuality = FilterQuality.Medium)
            BasicText("xenion", style = Type.Mono.copy(fontSize = 17.sp, letterSpacing = 1.sp))
        }
        Box(Modifier.weight(1f))
        Row(Modifier.glass(haze, 26.dp).padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TopIcon(Glyph.FOLDER, "Game folder", false) { vm.notice = "Game files are kept in the app's private storage." }
            TopIcon(Glyph.ACCOUNTS, "Accounts", vm.tab == Tab.SKINS) { vm.tab = Tab.SKINS }
            TopIcon(Glyph.DOWNLOAD, "Versions", vm.tab == Tab.PROFILES) { vm.tab = Tab.PROFILES }
            TopIcon(Glyph.SETTINGS, "Settings", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
        }
    }
}

@Composable
private fun TopIcon(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateFloatAsState(if (selected) 0.16f else 0f, Ease, label = "sel")
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = bg))
            .semantics { contentDescription = label }.pressable(role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, Xc.Text, Modifier.size(22.dp)) }
}

/** หน้าย่อย: กระจกใหญ่ใต้แถบบน หัวข้อเป็นตัว monospace แบบ ~/ชื่อหน้า */
@Composable
private fun Page(haze: HazeState, name: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 76.dp, bottom = 14.dp)) {
        Column(Modifier.fillMaxSize().glass(haze, 28.dp).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BasicText("~/$name", style = Type.Mono.copy(fontSize = 15.sp, color = Xc.Accent))
            content()
        }
    }
}

@Composable
private fun HomeScreen(vm: LauncherViewModel, haze: HazeState) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panelW = 300.dp
        // Steve ตัวใหญ่: สูงราว 70% ของจอ วางกลางพื้นที่ว่างระหว่างโลกกับแผง
        val steveH = maxHeight * 0.72f
        val steveW = steveH * 0.62f
        val freeW = maxWidth - panelW - 14.dp
        SkinView(
            Modifier.align(Alignment.BottomStart)
                .offset(x = freeW * 0.62f - steveW / 2, y = (-10).dp)
                .size(steveW, steveH),
        )
        AnimatedVisibility(
            visible = shown,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = fadeIn(tween(380)) + slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 6 },
        ) {
            Column(
                Modifier.padding(end = 14.dp, top = 76.dp, bottom = 14.dp).width(panelW).fillMaxHeight()
                    .glass(haze, 28.dp).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AccountRow(vm)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
                VersionRow(vm)
                Box(Modifier.weight(1f))
                PlayButton(vm)
            }
        }
    }
}

@Composable
private fun AccountRow(vm: LauncherViewModel) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .pressable { vm.notice = "Microsoft sign-in arrives in the next milestone." }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(18.dp))
        }
        Column {
            BasicText("Add account", style = Type.Body.copy(fontSize = 15.sp))
            BasicText("Microsoft sign-in", style = Type.Small)
        }
    }
}

@Composable
private fun VersionRow(vm: LauncherViewModel) {
    val p = vm.selected
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.06f))
            .pressable { vm.tab = Tab.PROFILES }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(p.title, style = Type.Mono.copy(fontSize = 16.sp))
            BasicText(
                when (p.state) {
                    InstallState.INSTALLED -> "${p.loader} · ready"
                    InstallState.INSTALLING -> "installing…"
                    InstallState.NOT_INSTALLED -> "${p.loader} · not installed"
                    InstallState.UNAVAILABLE -> "coming soon"
                },
                style = Type.Small,
            )
        }
        GlyphIcon(Glyph.RIGHT, Xc.Muted, Modifier.size(16.dp))
    }
    if (p.state == InstallState.INSTALLING) {
        val target = vm.progress?.fraction ?: 0f
        val f by animateFloatAsState(target, tween(400), label = "progress")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.1f))) {
                Box(Modifier.fillMaxWidth(if (vm.progress?.fraction == null) 0.15f else f).fillMaxHeight().background(Xc.Accent))
            }
            BasicText(vm.progress?.label ?: "Starting…", style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PlayButton(vm: LauncherViewModel) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    val bgAlpha by animateFloatAsState(if (enabled) 1f else 0.14f, Ease, label = "play")
    Box(
        Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(20.dp))
            .background(Xc.Text.copy(alpha = bgAlpha))
            .pressable(enabled) { vm.play() },
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlyphIcon(Glyph.PLAY, Xc.Ground, Modifier.size(16.dp))
                BasicText("Play", style = Type.Body.copy(fontSize = 18.sp, color = Xc.Ground))
            }
        } else {
            BasicText(HomeRules.playLabel(p.state), style = Type.Body.copy(color = Xc.Muted))
        }
    }
}

@Composable
private fun ProfilesScreen(vm: LauncherViewModel, haze: HazeState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("Install a version, then tap it to use it on the home screen.", style = Type.Small)
        vm.profiles.forEach { p ->
            val sel = p.id == vm.selectedId
            val a by animateFloatAsState(if (sel) 0.12f else 0.05f, Ease, label = "row")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = a))
                    .pressable { vm.selectedId = p.id }.padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText(p.title, style = Type.Mono.copy(fontSize = 16.sp))
                    BasicText(
                        when (p.state) {
                            InstallState.INSTALLED -> "${p.loader} · installed"
                            InstallState.INSTALLING -> vm.progress?.label ?: "installing…"
                            InstallState.NOT_INSTALLED -> "${p.loader} · not installed"
                            InstallState.UNAVAILABLE -> "${p.loader} · coming soon"
                        },
                        style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                when (p.state) {
                    InstallState.NOT_INSTALLED -> Box(
                        Modifier.size(104.dp, 48.dp).clip(RoundedCornerShape(16.dp)).background(Xc.Text)
                            .pressable(!vm.installing) { vm.install(p) },
                        contentAlignment = Alignment.Center,
                    ) { BasicText("Install", style = Type.Body.copy(color = Xc.Ground)) }
                    InstallState.INSTALLED -> if (sel) BasicText("selected", style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Accent), modifier = Modifier.padding(12.dp))
                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun InfoBlock(body: String, status: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(body, style = Type.Body.copy(fontSize = 15.sp))
        BasicText(status, style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Accent))
    }
}

@Composable
private fun SettingsScreen(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val mem = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
    val freeMb = StatFs(ctx.filesDir.path).availableBytes / 1_000_000
    val rows = listOf(
        "app" to (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"),
        "core" to XenionCore.coreVersion(),
        "ram" to "${mem.totalMem / 1_048_576} MB",
        "storage free" to "$freeMb MB",
        "fonts" to "Inter, JetBrains Mono, Pixelify Sans (SIL OFL 1.1)",
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        UpdateCard(vm)
        Box(Modifier.height(6.dp))
        rows.forEach { (k, v) ->
            Row { BasicText(k, style = Type.Mono.copy(fontSize = 13.sp, color = Xc.Muted), modifier = Modifier.width(150.dp)); BasicText(v, style = Type.Body) }
        }
    }
}

@Composable
private fun NoticeBar(vm: LauncherViewModel, haze: HazeState) {
    val msg = vm.notice
    var last by remember { mutableStateOf("") }
    if (msg != null) last = msg
    LaunchedEffect(msg) { if (msg != null) { delay(4000); if (vm.notice == msg) vm.notice = null } }
    Box(Modifier.fillMaxSize().padding(bottom = 18.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = msg != null,
            enter = fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.94f),
            exit = fadeOut(tween(180)),
        ) {
            Box(Modifier.glass(haze, 18.dp).pressable { vm.notice = null }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                BasicText(last, style = Type.Body)
            }
        }
    }
}

@Composable
private fun UpdateCard(vm: LauncherViewModel) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.06f)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            BasicText("Updates", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(vm.updateStatus.ifEmpty { "Xenion updates itself from the official release page." }, style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val u = vm.update
        Box(
            Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(if (u != null) Xc.Text else Color.White.copy(alpha = 0.1f))
                .pressable(!vm.updateBusy) { if (u != null) vm.installUpdate() else vm.checkForUpdate(silent = false) }
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) { BasicText(if (u != null) "Update" else "Check", style = Type.Body.copy(color = if (u != null) Xc.Ground else Xc.Text)) }
    }
}
