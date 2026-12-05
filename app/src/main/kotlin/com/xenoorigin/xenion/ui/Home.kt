package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

/** แท่นใต้เท้า Steve: บล็อกหญ้าพิกเซล 3 ก้อน (ลายคงที่) ขอบ obsidian */
@Composable
private fun GrassPlatform(block: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val px = kotlin.math.floor(block.toPx() / 16f).coerceAtLeast(1f)
        val total = px * 48
        val x0 = kotlin.math.floor((size.width - total) / 2); val y0 = size.height - px * 12
        val rnd = java.util.Random(7)
        val grass = listOf(Color(0xFF5CA03C), Color(0xFF6DB646), Color(0xFF4E8B33), Color(0xFF7BC452))
        val dirt = listOf(Color(0xFF79553A), Color(0xFF6A4A32), Color(0xFF8A6446), Color(0xFF5B3F2A))
        drawRect(com.xenoorigin.xenion.ui.pixel.Surf.Outline, Offset(x0 - px, y0 - px), androidx.compose.ui.geometry.Size(total + 2 * px, px * 13))
        for (y in 0 until 12) for (x in 0 until 48) {
            val depth = 3 + (if (rnd.nextInt(3) == 0) 1 else 0)
            val pal = if (y < depth) grass else dirt
            drawRect(pal[rnd.nextInt(pal.size)], Offset(x0 + x * px, y0 + y * px), androidx.compose.ui.geometry.Size(px, px))
        }
    }
}

/** เงาแข็งใต้ตัวหนังสือ */
private val TextShadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 4f), 0f)

/**
 * หน้า Home แบบเรียบ: พื้น deepslate ทึบ แทบไม่มีกล่อง
 * ซ้ายล่าง = ชื่อเวอร์ชันตัวใหญ่ + ข้อมูลบรรทัดเดียว + ปุ่มเลือกเวอร์ชัน + ปุ่ม PLAY
 * ขวา = Steve ตัวใหญ่ยืนบนบล็อกหญ้า 3 ก้อน, มุมขวาบน = บัญชี
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    var shown by remember { mutableStateOf(still) }
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val enter = if (still) 0 else 1
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Steve ยืนบนบล็อกหญ้า 3 ก้อนมุมขวาล่าง: เท้าอยู่ราว 8.5% เหนือขอบล่างของภาพ OpenGL
        val stageW = maxWidth * 0.32f
        val block = stageW * 0.9f / 3f
        val platformH = block * 0.75f
        val bottomGap = 16.dp
        val skinH = ((maxHeight - 72.dp - platformH - bottomGap) / 0.93f).coerceAtLeast(80.dp)
        Box(Modifier.align(Alignment.BottomEnd).padding(end = maxWidth * 0.04f, bottom = bottomGap).width(stageW).height(platformH + skinH)) {
            GrassPlatform(block, Modifier.align(Alignment.BottomCenter).width(block * 3).height(platformH))
            if (showSkin && !vm.launching && !picking) SkinView(
                skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
                still = vm.settings.bool(Setting.ReduceMotion),
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = (platformH - skinH * 0.085f).coerceAtLeast(0.dp))
                    .fillMaxWidth().height(skinH),
            )
        }

        AccountChip(vm, Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 16.dp))

        AnimatedVisibility(
            shown, Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 16.dp).fillMaxWidth(0.62f),
            enter = fadeIn(tween(380 * enter)) + slideInHorizontally(tween(480 * enter, easing = FastOutSlowInEasing)) { -it / 10 },
        ) { HeroBlock(vm) { picking = true } }

        AnimatedVisibility(picking, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
            VersionPicker(vm, haze) { picking = false }
        }
    }
}

@Composable
private fun HeroBlock(vm: LauncherViewModel, onPick: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.selected
    val fabric = p.loader == "Fabric"
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = withContext(Dispatchers.IO) { Mods.list(vm.gameDir).count { it.enabled } }
    }
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelBadge(p.loader.uppercase(), if (fabric) ButtonVariant.COPPER else ButtonVariant.SLATE)
            val line = buildList {
                when {
                    p.state == InstallState.INSTALLING -> add(vm.progress?.label ?: "Installing…")
                    p.state == InstallState.NOT_INSTALLED -> add("Not installed yet")
                    fabric -> add("$modsOn mods")
                    vm.fabricFor(p.versionId) != null -> add("mods off · pick Fabric")
                    else -> add("no mods")
                }
                if (stats.totalSeconds >= 60) add("${PlayStats.formatDuration(stats.totalSeconds)} played")
                if (stats.lastPlayedMs > 0) add("last ${PlayStats.formatAgo(stats.lastPlayedMs, System.currentTimeMillis()).lowercase()}")
            }.joinToString("  ·  ")
            BasicText(line, style = Type.Body.copy(fontSize = 13.sp, color = Xc.Text, shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicText(
            VersionLabel.gameVersion(p.versionId),
            style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 50.sp, color = Color.White, shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 9f), 0f)),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.padding(bottom = 4.dp))
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            XenionButton(
                VersionLabel.title(p.versionId).uppercase(), Modifier.width(190.dp),
                variant = ButtonVariant.SLATE, size = ButtonSize.MD,
                icon = { GlyphIcon(Glyph.UP, Color.White, Modifier.size(12.dp)) },
                enableParticles = false,
            ) { onPick() }
            val enabled = HomeRules.playEnabled(p.state)
            XenionButton(
                if (enabled) "PLAY" else "INSTALL FIRST",
                Modifier.weight(1f),
                variant = ButtonVariant.EMERALD,
                size = ButtonSize.HERO,
                icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
                enabled = enabled,
                isLoading = vm.launching && vm.launchStatus != null,
                enableHeroGlint = true,
            ) { vm.play() }
        }
    }
}

@Composable
private fun AccountChip(vm: LauncherViewModel, modifier: Modifier) {
    val acc = vm.accounts.activeAccount
    Row(
        modifier.glassChip(10.dp).pressable { vm.tab = Tab.SKINS }.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MaterialTile(ButtonVariant.PRISMARINE, Modifier.size(28.dp)) { GlyphIcon(Glyph.ACCOUNTS, Color.White, Modifier.size(12.dp)) }
        Column {
            BasicText(acc?.name ?: "Add account", style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                when (acc?.type) { AccountType.MICROSOFT -> "MICROSOFT"; AccountType.OFFLINE -> "OFFLINE"; null -> "TAP TO ADD" },
                style = TextStyle(fontFamily = Silkscreen, fontSize = 9.sp, color = Xc.Muted),
            )
        }
    }
}

/** เลือกเวอร์ชันที่ติดตั้งแล้วได้จากหน้า Home เลย (แผงเด้งขึ้นเหนือปุ่ม) */
@Composable
private fun VersionPicker(vm: LauncherViewModel, haze: HazeState, close: () -> Unit) {
    val ids by produceState(emptyList<String>(), vm.installedRev) {
        value = withContext(Dispatchers.IO) { InstalledVersions.list(vm.gameDir, vm.javaOk) }
    }
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { close() },
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            Modifier.padding(start = 8.dp, bottom = 96.dp).width(280.dp).glass(haze, 12.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText("INSTALLED", style = TextStyle(fontFamily = Silkscreen, fontSize = 10.sp, letterSpacing = 1.sp, color = Xc.Muted), modifier = Modifier.padding(start = 4.dp))
            if (ids.isEmpty()) BasicText("Nothing installed yet.", style = Type.Small, modifier = Modifier.padding(4.dp))
            LazyColumn(Modifier.heightIn(max = 190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ids, key = { it }) { id ->
                    val sel = id == vm.selectedVersion
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).glassChip(8.dp, sel).pressable { vm.selectVersion(id); close() }.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BasicText(VersionLabel.title(id), style = Type.Mono.copy(fontSize = 14.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (VersionLabel.isFabric(id)) PixelBadge("FABRIC", ButtonVariant.COPPER)
                    }
                }
            }
            XenionButton("ALL VERSIONS", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                close(); vm.tab = Tab.PROFILES
            }
        }
    }
}
