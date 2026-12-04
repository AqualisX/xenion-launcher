package com.xenoorigin.xenion.ui

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.core.XenionCore
import kotlinx.coroutines.delay

@Composable
fun XenionApp(vm: LauncherViewModel) {
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        Row(Modifier.fillMaxSize()) {
            NavRail(vm)
            Box(Modifier.weight(1f).fillMaxHeight().padding(14.dp)) {
                when (vm.tab) {
                    Tab.HOME -> HomeScreen(vm)
                    Tab.PROFILES -> ProfilesScreen(vm)
                    Tab.MODS -> InfoScreen("MODS", "Install Fabric and Forge mods right inside the app.", "Coming with the mods update.")
                    Tab.SKINS -> InfoScreen("SKINS", "Sign in with your Minecraft account to see and change your skin.", "Coming with Microsoft sign-in.")
                    Tab.SETTINGS -> SettingsScreen()
                }
            }
        }
        NoticeBar(vm)
    }
}

@Composable
private fun NavRail(vm: LauncherViewModel) {
    Column(
        Modifier.width(64.dp).fillMaxHeight().background(Xc.Rail).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(Xc.OrangeLip).padding(bottom = 4.dp)
                .clip(RoundedCornerShape(6.dp)).background(Xc.Orange).semantics { contentDescription = "Xenion" },
            contentAlignment = Alignment.Center,
        ) { BasicText("X", style = Type.Title.copy(color = Xc.Ink, fontSize = 24.sp)) }
        Box(Modifier.height(6.dp))
        RailButton(Glyph.HOME, "Home", vm.tab == Tab.HOME) { vm.tab = Tab.HOME }
        RailButton(Glyph.PROFILES, "Profiles", vm.tab == Tab.PROFILES) { vm.tab = Tab.PROFILES }
        RailButton(Glyph.MODS, "Mods", vm.tab == Tab.MODS) { vm.tab = Tab.MODS }
        RailButton(Glyph.SKINS, "Skins", vm.tab == Tab.SKINS) { vm.tab = Tab.SKINS }
        Box(Modifier.weight(1f))
        RailButton(Glyph.SETTINGS, "Settings", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
    }
}

@Composable
private fun HomeScreen(vm: LauncherViewModel) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).border(2.dp, Xc.CardLine, RoundedCornerShape(12.dp)),
        ) {
            PixelScene(Modifier.fillMaxSize())
            Column(Modifier.padding(16.dp)) {
                BasicText("Welcome to Xenion", style = Type.Title.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF3B2A1A), androidx.compose.ui.geometry.Offset(4f, 4f))))
                BasicText("Not signed in · offline preview", style = Type.Body.copy(color = Color(0xFF3B2A1A)))
            }
            PlayerSilhouette(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp).size(52.dp, 86.dp)
                    .semantics { contentDescription = "Player preview. Your skin appears after sign-in." },
            )
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val p = vm.selected
                ChunkyButton(Xc.Orange, Xc.OrangeLip, { vm.play() }, Modifier.size(210.dp, 58.dp), outline = Xc.Ink) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicText("PLAY", style = Type.Title.copy(color = Xc.Ink, fontSize = 24.sp, letterSpacing = 1.5.sp))
                        BasicText("${p.title} · ${p.loader}", style = Type.Small.copy(color = Xc.Ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
                    }
                }
                ChunkyButton(Xc.Orange, Xc.OrangeLip, { vm.tab = Tab.PROFILES }, Modifier.size(50.dp, 58.dp), outline = Xc.Ink, description = "Choose profile") {
                    GlyphIcon(Glyph.UP, Xc.Ink, Modifier.size(18.dp))
                }
            }
        }
        Column(Modifier.width(248.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AccountCard()
            BasicText("PROFILES", style = Type.Label.copy(color = Color(0xFFD8D2C8)))
            vm.profiles.forEach { ProfileCard(vm, it) }
            Box(Modifier.weight(1f))
            ChunkyButton(Xc.Card, Xc.CardLine, { vm.tab = Tab.PROFILES }, Modifier.fillMaxWidth().height(44.dp), lipDepth = 3.dp) {
                BasicText("MANAGE PROFILES", style = Type.Label.copy(color = Xc.Orange))
            }
        }
    }
}

@Composable
private fun AccountCard() {
    XCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).background(Xc.Shade))
            Column(Modifier.weight(1f)) {
                BasicText("No account", style = Type.Body)
                BasicText("Sign-in arrives in the next milestone", style = Type.Small, maxLines = 2)
            }
        }
    }
}

@Composable
private fun ProfileCard(vm: LauncherViewModel, p: Profile) {
    XCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText(p.title, style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(
                        when (p.state) {
                            InstallState.INSTALLED -> "${p.loader} · installed"
                            InstallState.INSTALLING -> "${p.loader} · installing…"
                            InstallState.NOT_INSTALLED -> "${p.loader} · not installed"
                            InstallState.UNAVAILABLE -> "${p.loader} · coming soon"
                        },
                        style = Type.Small,
                    )
                }
                when (p.state) {
                    InstallState.INSTALLED -> ChunkyButton(Xc.Green, Xc.GreenLip, { vm.selectedId = p.id; vm.play(p) }, Modifier.size(84.dp, 44.dp), lipDepth = 3.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(14.dp)); Box(Modifier.width(4.dp))
                            BasicText("PLAY", style = Type.Label.copy(color = Color.White))
                        }
                    }
                    InstallState.NOT_INSTALLED -> ChunkyButton(Xc.CardLine, Color(0xFF1F1D1A), { vm.install(p) }, Modifier.size(92.dp, 44.dp), lipDepth = 3.dp, enabled = !vm.installing) {
                        BasicText("INSTALL", style = Type.Label)
                    }
                    InstallState.INSTALLING -> Box(Modifier.size(92.dp, 44.dp), contentAlignment = Alignment.Center) {
                        BasicText("…", style = Type.Label.copy(color = Xc.Orange))
                    }
                    InstallState.UNAVAILABLE -> Box(Modifier.size(92.dp, 44.dp), contentAlignment = Alignment.Center) {
                        BasicText("SOON", style = Type.Label.copy(color = Xc.Muted))
                    }
                }
            }
            if (p.state == InstallState.INSTALLING) {
                val pr = vm.progress
                Box(Modifier.height(6.dp))
                PixelProgress(pr?.fraction, Modifier.fillMaxWidth())
                Box(Modifier.height(4.dp))
                BasicText(pr?.label ?: "Starting…", style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun ProfilesScreen(vm: LauncherViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("PROFILES", style = Type.Title.copy(fontSize = 22.sp))
        BasicText("Tap PLAY or INSTALL. The selected profile is used by the big PLAY button on Home.", style = Type.Small)
        vm.profiles.forEach { p ->
            Box(
                Modifier.fillMaxWidth().clickable { vm.selectedId = p.id }
                    .then(if (p.id == vm.selectedId) Modifier.border(2.dp, Xc.Orange, RoundedCornerShape(10.dp)) else Modifier),
            ) { ProfileCard(vm, p) }
        }
    }
}

@Composable
private fun InfoScreen(title: String, body: String, status: String) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText(title, style = Type.Title.copy(fontSize = 22.sp))
        XCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(body, style = Type.Body)
                BasicText(status, style = Type.Small.copy(color = Xc.Orange))
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    val ctx = LocalContext.current
    val mem = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }
    val freeMb = StatFs(ctx.filesDir.path).availableBytes / 1_000_000
    val rows = listOf(
        "App version" to (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"),
        "Core version" to XenionCore.coreVersion(),
        "Device RAM" to "${mem.totalMem / 1_048_576} MB",
        "Free storage" to "$freeMb MB",
        "Fonts" to "Pixelify Sans, Inter (SIL Open Font License 1.1)",
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("SETTINGS", style = Type.Title.copy(fontSize = 22.sp))
        XCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (k, v) ->
                    Row { BasicText(k, style = Type.Small, modifier = Modifier.width(140.dp)); BasicText(v, style = Type.Body) }
                }
            }
        }
        BasicText("Renderer, Java memory and controls settings arrive with the game engine.", style = Type.Small)
    }
}

@Composable
private fun NoticeBar(vm: LauncherViewModel) {
    val msg = vm.notice ?: return
    LaunchedEffect(msg) { delay(4500); if (vm.notice == msg) vm.notice = null }
    Box(Modifier.fillMaxSize().padding(bottom = 18.dp), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.clip(RoundedCornerShape(8.dp)).background(Xc.Text).clickable { vm.notice = null }
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) { BasicText(msg, style = Type.Body.copy(color = Xc.Ink)) }
    }
}
