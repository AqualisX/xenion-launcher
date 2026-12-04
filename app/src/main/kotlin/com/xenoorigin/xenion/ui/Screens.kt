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
import androidx.compose.ui.res.imageResource
import com.xenoorigin.xenion.core.XenionCore
import kotlinx.coroutines.delay

@Composable
fun XenionApp(vm: LauncherViewModel) {
    Column(Modifier.fillMaxSize().background(Xc.Ground)) {
        TopBar(vm)
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
            when (vm.tab) {
                Tab.HOME -> HomeScreen(vm)
                Tab.PROFILES -> ProfilesScreen(vm)
                Tab.MODS -> InfoScreen("Mods", "Install Fabric and Forge mods right inside the app.", "Coming with the mods update.")
                Tab.SKINS -> InfoScreen("Accounts", "Sign in with your Microsoft account to play and to see your skin.", "Coming with Microsoft sign-in.")
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
    NoticeBar(vm)
}

@Composable
private fun TopIcon(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(RoundedCornerShape(26.dp))
            .background(if (selected) Color(0xFF2E2E2E) else Color.Transparent)
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, Xc.Text, Modifier.size(26.dp)) }
}

@Composable
private fun TopBar(vm: LauncherViewModel) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable { vm.tab = Tab.HOME }.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.graphics.ImageBitmap.imageResource(com.xenoorigin.xenion.R.mipmap.ic_launcher), null,
                Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)), filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
            )
            BasicText("Xenion", style = Type.Body.copy(fontSize = 21.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
        }
        Box(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TopIcon(Glyph.FOLDER, "Game folder", false) { vm.notice = "Game files live in the app's private storage for now." }
            TopIcon(Glyph.ACCOUNTS, "Accounts", vm.tab == Tab.SKINS) { vm.tab = Tab.SKINS }
            TopIcon(Glyph.DOWNLOAD, "Versions", vm.tab == Tab.PROFILES) { vm.tab = Tab.PROFILES }
            TopIcon(Glyph.SETTINGS, "Settings", vm.tab == Tab.SETTINGS) { vm.tab = Tab.SETTINGS }
        }
    }
}

@Composable
private fun PillCard(onClick: () -> Unit, top: Boolean, bottom: Boolean, content: @Composable () -> Unit) {
    val big = 28.dp; val small = 6.dp
    Box(
        Modifier.fillMaxWidth().height(64.dp)
            .clip(RoundedCornerShape(if (top) big else small, if (top) big else small, if (bottom) big else small, if (bottom) big else small))
            .background(Color(0xFF353535)).clickable(onClick = onClick).padding(horizontal = 22.dp),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

@Composable
private fun HomeScreen(vm: LauncherViewModel) {
    Row(Modifier.fillMaxSize().padding(bottom = 18.dp)) {
        Box(Modifier.weight(1f))
        Column(Modifier.width(290.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            com.xenoorigin.xenion.ui.skin.SkinView(Modifier.weight(1f).fillMaxWidth())
            Box(Modifier.height(10.dp))
            val p = vm.selected
            PillCard({ vm.notice = "Microsoft sign-in arrives in the next milestone." }, top = true, bottom = false) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(26.dp))
                    BasicText("Add Account", style = Type.Body.copy(fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
                }
            }
            Box(Modifier.height(4.dp))
            PillCard({ vm.tab = Tab.PROFILES }, top = false, bottom = p.state != InstallState.INSTALLED) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        when (p.state) {
                            InstallState.INSTALLED -> "${p.title} · ${p.loader}"
                            InstallState.INSTALLING -> "Installing ${p.title}…"
                            else -> "No installed versions"
                        },
                        style = Type.Body.copy(fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                        modifier = Modifier.weight(1f),
                    )
                    GlyphIcon(Glyph.RIGHT, Xc.Text, Modifier.size(18.dp))
                }
            }
            if (p.state == InstallState.INSTALLED) {
                Box(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(56.dp)
                        .clip(RoundedCornerShape(6.dp, 6.dp, 28.dp, 28.dp)).background(Xc.Text).clickable { vm.play() },
                    contentAlignment = Alignment.Center,
                ) { BasicText("Play", style = Type.Body.copy(fontSize = 17.sp, color = Xc.Ground)) }
            }
        }
    }
}

@Composable
private fun ProfileRow(vm: LauncherViewModel, p: Profile) {
    val selected = p.id == vm.selectedId
    Column(
        Modifier.fillMaxWidth().background(if (selected) Xc.theme.sel else Color.Transparent)
            .clickable { vm.selectedId = p.id }.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(p.title, style = Type.Body)
                BasicText(
                    when (p.state) {
                        InstallState.INSTALLED -> "${p.loader} · ready"
                        InstallState.INSTALLING -> "${p.loader} · installing…"
                        InstallState.NOT_INSTALLED -> "${p.loader} · not installed"
                        InstallState.UNAVAILABLE -> "Coming with mods"
                    }, style = Type.Small,
                )
            }
            when (p.state) {
                InstallState.NOT_INSTALLED -> BasicText("INSTALL", style = Type.Label.copy(color = Xc.theme.link),
                    modifier = Modifier.clickable(enabled = !vm.installing) { vm.install(p) }.padding(8.dp))
                InstallState.INSTALLED -> if (selected) BasicText("SELECTED", style = Type.Small)
                else -> {}
            }
        }
        if (p.state == InstallState.INSTALLING) {
            Box(Modifier.height(6.dp))
            PixelProgress(vm.progress?.fraction, Modifier.fillMaxWidth())
            BasicText(vm.progress?.label ?: "Starting…", style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        BasicText("Versions", style = Type.Body.copy(fontSize = 22.sp))
        BasicText("Install a version, then tap it to use it on the home screen.", style = Type.Small)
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
        BasicText(title, style = Type.Body.copy(fontSize = 22.sp))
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
        BasicText("Settings", style = Type.Body.copy(fontSize = 22.sp))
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
