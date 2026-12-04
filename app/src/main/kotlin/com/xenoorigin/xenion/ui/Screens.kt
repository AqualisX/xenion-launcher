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
    Box(Modifier.fillMaxSize().background(Xc.Ground)) {
        if (vm.tab == Tab.HOME) {
            HomeScreen(vm)
        } else {
            Box(Modifier.fillMaxSize().padding(start = 78.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
                when (vm.tab) {
                    Tab.PROFILES -> ProfilesScreen(vm)
                    Tab.MODS -> InfoScreen("MODS", "Install Fabric and Forge mods right inside the app.", "Coming with the mods update.")
                    Tab.SKINS -> InfoScreen("SKINS", "Sign in with your Minecraft account to see and change your skin.", "Coming with Microsoft sign-in.")
                    else -> SettingsScreen()
                }
            }
        }
        NavRail(vm)
        NoticeBar(vm)
    }
}

@Composable
private fun NavRail(vm: LauncherViewModel) {
    Column(
        Modifier.width(64.dp).fillMaxHeight().background(Xc.Rail).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.graphics.ImageBitmap.imageResource(com.xenoorigin.xenion.R.mipmap.ic_launcher), "Xenion",
            Modifier.size(36.dp), filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
        )
        Box(Modifier.height(12.dp))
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
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // ฉากพิกเซล 422×195 ขยายเต็มจอแบบ crop; หาตำแหน่งเกาะ (x=165, y=103) เพื่อวาง Steve ให้ยืนบนเกาะพอดี
        val sw = 422f; val sh = 195f
        val scale = maxOf(maxWidth.value / sw, maxHeight.value / sh)
        val ox = (maxWidth.value - sw * scale) / 2f; val oy = (maxHeight.value - sh * scale) / 2f
        androidx.compose.foundation.Image(
            androidx.compose.ui.graphics.ImageBitmap.imageResource(Xc.theme.scene), null, Modifier.fillMaxSize(),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
        )
        val islandX = ox + 165f * scale; val islandY = oy + 103f * scale
        val steveH = 46f * scale; val steveW = steveH * 0.8f
        com.xenoorigin.xenion.ui.skin.SkinView(
            Modifier.padding(start = (islandX - steveW / 2).dp, top = (islandY - steveH).dp).size(steveW.dp, steveH.dp),
        )
        BasicText("XENION", style = Type.Title.copy(fontSize = 18.sp, letterSpacing = 3.sp, color = Xc.theme.logo),
            modifier = Modifier.padding(start = 84.dp, top = 16.dp))
        // แผงขวา
        Column(
            Modifier.align(Alignment.CenterEnd).width(268.dp).fillMaxHeight().background(Xc.theme.panel)
                .border(1.dp, Xc.theme.line).padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(32.dp).background(Xc.theme.line))
                Column(Modifier.weight(1f)) {
                    BasicText("Not signed in", style = Type.Body)
                    BasicText("Your skin shows up after sign-in", style = Type.Small)
                }
                BasicText("Sign in", style = Type.Body.copy(color = Xc.theme.link),
                    modifier = Modifier.clickable { vm.notice = "Microsoft sign-in arrives in the next milestone." }.padding(vertical = 12.dp, horizontal = 4.dp))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Xc.theme.line))
            BasicText("PROFILES", style = Type.Small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = 1.5.sp))
            vm.profiles.forEach { ProfileRow(vm, it) }
        }
        // ปุ่ม PLAY กลางพื้นที่ว่าง
        val freeCenter = (64f + (maxWidth.value - 268f)) / 2f
        val p = vm.selected
        ChunkyButton(Xc.theme.face, Xc.theme.lip, { vm.play() },
            Modifier.padding(start = (freeCenter - 118f).dp).align(Alignment.BottomStart).padding(bottom = 22.dp).size(236.dp, 52.dp),
            lipDepth = 4.dp) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(Xc.theme.ink), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PLAY, Xc.theme.face, Modifier.size(14.dp)) }
                Column {
                    BasicText("PLAY", style = Type.Title.copy(fontSize = 20.sp, letterSpacing = 1.6.sp, color = Xc.theme.ink))
                    BasicText("${p.title} · ${p.loader}", style = Type.Small.copy(color = Xc.theme.sub))
                }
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
        BasicText("THEME", style = Type.Label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            XTheme.values().forEach { t ->
                val on = Xc.theme == t
                Box(
                    Modifier.height(44.dp).width(110.dp).background(if (on) Xc.theme.face else Xc.theme.sel)
                        .clickable { Xc.theme = t; ctx.getSharedPreferences("xenion", 0).edit().putString("theme", t.name).apply() },
                    contentAlignment = Alignment.Center,
                ) { BasicText(t.label, style = Type.Label.copy(color = if (on) Xc.theme.ink else Xc.Text)) }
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
