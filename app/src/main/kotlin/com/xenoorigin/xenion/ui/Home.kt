package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.account.AccountType
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.MaterialTile
import com.xenoorigin.xenion.ui.pixel.PixelBadge
import com.xenoorigin.xenion.ui.pixel.Silkscreen
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** เงาแข็งใต้แผง (ไม่เบลอ) ให้แผงดูลอยเหนือฉากโลก */
private fun Modifier.hardShadow(depth: Dp = 6.dp, radius: Dp = 12.dp) = drawBehind {
    drawRoundRect(Color.Black.copy(alpha = 0.38f), Offset(0f, depth.toPx()), size, CornerRadius(radius.toPx()))
}

/**
 * หน้า Home: ฉากโลกพิกเซลอยู่ด้านหลัง (วาดใน XenionApp)
 * ซ้ายบน = ป้ายข้อมูล (เวอร์ชัน, Fabric, ม็อด, เล่นล่าสุด, เวลาเล่นรวม)
 * ขวา = Steve ยืนบนเกาะลอยฟ้า
 * ล่าง = แท่นคำสั่ง: การ์ดลัด 3 ใบ + ปุ่ม PLAY
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    var shown by remember { mutableStateOf(still) }
    LaunchedEffect(Unit) { shown = true }
    val enter = if (still) 0 else 1
    BoxWithConstraints(Modifier.fillMaxSize().padding(end = 14.dp, top = 12.dp, bottom = 12.dp)) {
        val stageW = maxWidth * 0.36f
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedVisibility(
                    shown, Modifier.weight(1f),
                    enter = fadeIn(tween(360 * enter)) + slideInHorizontally(tween(460 * enter, easing = FastOutSlowInEasing)) { -it / 12 },
                ) { Box { InfoPlate(vm, haze, Modifier.fillMaxWidth(0.82f)) } }
                SteveStage(vm, showSkin, Modifier.width(stageW).fillMaxHeight())
            }
            AnimatedVisibility(
                shown,
                enter = fadeIn(tween(300 * enter)) + slideInVertically(tween(420 * enter, easing = FastOutSlowInEasing)) { it / 2 },
            ) { Dock(vm, haze) }
        }
    }
}

/** Steve บนเกาะลอยฟ้า: วางเท้าให้ตรงขอบบนของเกาะ */
@Composable
private fun SteveStage(vm: LauncherViewModel, showSkin: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        // เกาะเล็กพอให้ Steve ตัวใหญ่ แต่ไม่กว้างเกินกล่อง
        val block = minOf(maxWidth / 4.6f, maxHeight * 0.13f)
        val gap = 10.dp
        val islandTop = block * ISLAND_BLOCKS + gap
        // เท้าของโมเดลอยู่ราว 8.5% เหนือขอบล่างของภาพ OpenGL
        val skinH = ((maxHeight - islandTop) / 0.93f).coerceAtLeast(80.dp)
        FloatingIsland(block, gap, Modifier.fillMaxSize())
        // พื้นผิว OpenGL ลอยอยู่บนสุดเสมอ จึงซ่อนตอนฉากเปิดหรือหน้าเปิดเกมขึ้นมา
        if (showSkin && !vm.launching) SkinView(
            skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
            still = vm.settings.bool(Setting.ReduceMotion),
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = (islandTop - skinH * 0.085f).coerceAtLeast(0.dp))
                .fillMaxWidth().height(skinH),
        )
    }
}

@Composable
private fun InfoPlate(vm: LauncherViewModel, haze: HazeState, modifier: Modifier) {
    val ctx = LocalContext.current
    val p = vm.selected
    val acc = vm.accounts.activeAccount
    val fabric = p.loader == "Fabric"
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = withContext(Dispatchers.IO) { Mods.list(vm.gameDir).count { it.enabled } }
    }
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    Column(
        modifier.hardShadow().glass(haze, 12.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("~/home", style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Accent), modifier = Modifier.weight(1f))
            if (acc != null) BasicText(acc.name, style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText(
                VersionLabel.gameVersion(p.versionId),
                style = TextStyle(
                    fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Xc.Text,
                    shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.5f), Offset(0f, 6f), 0f),
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            PixelBadge(p.loader.uppercase(), if (fabric) ButtonVariant.COPPER else ButtonVariant.SLATE)
        }
        BasicText(
            when {
                p.state == InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                p.state == InstallState.NOT_INSTALLED -> "Not installed yet · open Versions to install"
                !fabric && vm.fabricFor(p.versionId) != null -> "Vanilla · mods are off · pick Fabric in Versions"
                fabric -> "$modsOn mods on · Fabric ${VersionLabel.loaderVersion(p.versionId) ?: ""}"
                else -> "Vanilla · no mods"
            },
            style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction)
        Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("LAST PLAYED", PlayStats.formatAgo(stats.lastPlayedMs, System.currentTimeMillis()))
            Stat("PLAY TIME", PlayStats.formatDuration(stats.totalSeconds))
        }
    }
}

@Composable
private fun RowScope.Stat(label: String, value: String) {
    Column(Modifier.weight(1f).glassChip(8.dp).padding(horizontal = 10.dp, vertical = 6.dp)) {
        BasicText(label, style = TextStyle(fontFamily = Silkscreen, fontSize = 9.sp, letterSpacing = 1.sp, color = Xc.Muted))
        BasicText(value, style = Type.Body.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** แท่นคำสั่งด้านล่าง: การ์ดลัด 3 ใบทางซ้าย ปุ่ม PLAY ใหญ่ทางขวา */
@Composable
private fun Dock(vm: LauncherViewModel, haze: HazeState) {
    val p = vm.selected
    val fabric = p.loader == "Fabric"
    val acc = vm.accounts.activeAccount
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = withContext(Dispatchers.IO) { Mods.list(vm.gameDir).count { it.enabled } }
    }
    Row(
        Modifier.fillMaxWidth().hardShadow().glass(haze, 12.dp).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickCard(Glyph.DOWNLOAD, ButtonVariant.EMERALD, "Version", VersionLabel.title(p.versionId)) { vm.tab = Tab.PROFILES }
        QuickCard(Glyph.MODS, ButtonVariant.COPPER, "Mods", if (fabric) "$modsOn on" else "Get mods") { vm.tab = Tab.MODS }
        QuickCard(
            Glyph.ACCOUNTS, ButtonVariant.PRISMARINE, "Account",
            when (acc?.type) { AccountType.MICROSOFT -> "Microsoft"; AccountType.OFFLINE -> "Offline"; null -> "Add one" },
        ) { vm.tab = Tab.SKINS }
        PlayButton(vm, Modifier.weight(1.5f))
    }
}

@Composable
private fun RowScope.QuickCard(glyph: Glyph, variant: ButtonVariant, label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.weight(1f).height(60.dp).glassChip(10.dp).pressable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MaterialTile(variant, Modifier.size(32.dp)) { GlyphIcon(glyph, Color.White, Modifier.size(14.dp)) }
        Column {
            BasicText(label.uppercase(), style = TextStyle(fontFamily = Silkscreen, fontSize = 9.sp, color = Xc.Muted))
            BasicText(value, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** ปุ่ม PLAY: emerald ขนาด hero มีแสงวาบทุก 3.8 วิ และป้ายรองบอกเวอร์ชัน (spec §7) */
@Composable
private fun PlayButton(vm: LauncherViewModel, modifier: Modifier) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    XenionButton(
        if (enabled) "PLAY" else "INSTALL FIRST",
        modifier,
        variant = ButtonVariant.EMERALD,
        size = ButtonSize.HERO,
        sublabel = if (enabled) VersionLabel.title(p.versionId) else null,
        icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
        enabled = enabled,
        isLoading = vm.launching && vm.launchStatus != null,
        enableHeroGlint = true,
    ) { vm.play() }
}
