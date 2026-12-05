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
    val systemReduced = remember {
        MotionPolicy.reduced(
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
        )
    }
    vm.settingsRev.let { }
    val reduced = systemReduced || vm.settings.bool(Setting.ReduceMotion)
    Xc.blurDp = vm.settings.int(Setting.BlurStrength)
    val haze = remember { HazeState() }
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        // ชั้นหลัง: โลก ASCII (กระจกจะเบลอชั้นนี้)
        Box(Modifier.fillMaxSize().haze(haze)) {
            if (vm.settings.bool(Setting.AsciiBackground) && vm.tab == Tab.HOME) AsciiBackground(Modifier.fillMaxSize(), reduced)
        }
        AnimatedContent(
            modifier = Modifier.fillMaxSize().padding(start = RailW + 14.dp),
            targetState = vm.tab,
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 14 })
                    .togetherWith(fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 20 })
            },
            label = "tab",
        ) { tab ->
            when (tab) {
                Tab.HOME -> HomeScreen(vm, haze)
                Tab.PROFILES -> Page(haze, "versions") { VersionsPage(vm) }
                Tab.SKINS -> Page(haze, "accounts") { AccountsPage(vm) }
                Tab.MODS -> Page(haze, "mods") { ModsPage(vm) }
                Tab.SETTINGS -> Page(haze, "settings") { SettingsPage(vm) }
            }
        }
        SideRail(vm, haze)
        LaunchOverlay(vm, haze)
        NoticeBar(vm, haze)
    }
}

private val RailW = 148.dp

/** แถบเมนูด้านซ้าย: จอแนวนอนของมือถือเตี้ย ย้ายเมนูมาด้านข้างเพื่อให้หน้าเนื้อหาใช้ความสูงได้เต็มจอ */
@Composable
private fun SideRail(vm: LauncherViewModel, haze: HazeState) {
    Column(
        Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp).width(RailW).fillMaxHeight()
            .glass(haze, 24.dp).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(ImageBitmap.imageResource(R.drawable.logo_mark), null, Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)), filterQuality = FilterQuality.Medium)
            BasicText("xenion", style = Type.Mono.copy(fontSize = 15.sp, letterSpacing = 1.sp))
        }
        RailItem(Glyph.PLAY, "Home", vm.tab == Tab.HOME) { vm.tab = Tab.HOME }
        RailItem(Glyph.DOWNLOAD, "Versions", vm.tab == Tab.PROFILES) { vm.tab = Tab.PROFILES }
        RailItem(Glyph.MODS, "Mods", vm.tab == Tab.MODS) { vm.tab = Tab.MODS }
        RailItem(Glyph.ACCOUNTS, "Accounts", vm.tab == Tab.SKINS) { vm.tab = Tab.SKINS }
        RailItem(Glyph.SETTINGS, "Settings", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
    }
}

@Composable
private fun RailItem(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateFloatAsState(if (selected) 0.14f else 0f, Ease, label = "sel")
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = bg))
            .pressable(role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlyphIcon(glyph, if (selected) Xc.Accent else Xc.Muted, Modifier.size(18.dp))
        BasicText(label, style = Type.Body.copy(fontSize = 15.sp, color = if (selected) Xc.Text else Xc.Muted), maxLines = 1)
    }
}

/** หน้าย่อย: กระจกใหญ่ใต้แถบบน หัวข้อเป็นตัว monospace แบบ ~/ชื่อหน้า */
@Composable
private fun Page(haze: HazeState, name: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(end = 14.dp, top = 12.dp, bottom = 12.dp)) {
        Column(Modifier.fillMaxSize().glass(haze, 24.dp).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText("~/$name", style = Type.Mono.copy(fontSize = 13.sp, color = Xc.Accent))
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
        // พื้นผิว OpenGL ลอยอยู่บนสุดเสมอ จึงซ่อนตอนหน้าเปิดเกมขึ้นมา ไม่ให้ทับหน้าต่างนั้น
        if (!vm.launching) SkinView(
            skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
            modifier = Modifier.align(Alignment.BottomStart)
                .offset(x = freeW * 0.62f - steveW / 2, y = (-10).dp)
                .size(steveW, steveH),
        )
        AnimatedVisibility(
            visible = shown,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = fadeIn(tween(380)) + slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 6 },
        ) {
            Column(
                Modifier.padding(end = 14.dp, top = 12.dp, bottom = 12.dp).width(panelW).fillMaxHeight()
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
            .pressable { vm.tab = Tab.SKINS }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(18.dp))
        }
        val acc = vm.accounts.activeAccount
        Column {
            BasicText(acc?.name ?: "Add account", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(
                when (acc?.type) {
                    com.xenoorigin.xenion.account.AccountType.MICROSOFT -> "Microsoft"
                    com.xenoorigin.xenion.account.AccountType.OFFLINE -> "Offline"
                    null -> "Microsoft or offline"
                },
                style = Type.Small,
            )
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
                    InstallState.INSTALLED ->
                        if (p.loader == "Vanilla" && vm.fabricFor(p.versionId) != null) "Vanilla · mods are off · tap to pick Fabric"
                        else "${p.loader} · ready"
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

