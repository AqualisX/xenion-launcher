package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.account.AccountType
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import java.util.Calendar

/**
 * หน้า Home: ซ้ายคือแผงกระจกใหญ่ (ทักทาย, ชื่อเวอร์ชันตัวใหญ่, การ์ดลัด 3 ใบ, ปุ่ม Play เรืองแสง)
 * ขวาคือ Steve ยืนบนแท่นแสง
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    BoxWithConstraints(Modifier.fillMaxSize().padding(end = 14.dp, top = 12.dp, bottom = 12.dp)) {
        val steveW = maxWidth * 0.32f
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnimatedVisibility(
                shown, Modifier.weight(1f).fillMaxHeight(),
                enter = fadeIn(tween(420)) + slideInHorizontally(tween(520, easing = FastOutSlowInEasing)) { -it / 10 },
            ) { HeroPanel(vm, haze, still) }
            Box(Modifier.width(steveW).fillMaxHeight()) {
                SkinPlatform(Modifier.fillMaxSize(), still)
                // พื้นผิว OpenGL ลอยอยู่บนสุดเสมอ จึงซ่อนตอนฉากเปิดหรือหน้าเปิดเกมขึ้นมา
                if (showSkin && !vm.launching) SkinView(
                    skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).fillMaxWidth().fillMaxHeight(0.9f),
                )
            }
        }
    }
}

/** แท่นใต้เท้า Steve: บล็อกหญ้าพิกเซล 3 ก้อน (ลวดลายสุ่มแบบคงที่) */
@Composable
private fun SkinPlatform(modifier: Modifier, @Suppress("UNUSED_PARAMETER") still: Boolean) {
    Canvas(modifier) {
        val px = kotlin.math.floor(size.width / 3f / 16f).coerceAtLeast(1f) // 1 พิกเซลเท็กซ์เจอร์
        val block = px * 16
        val total = block * 3
        val x0 = kotlin.math.floor((size.width - total) / 2); val y0 = size.height - block * 0.75f
        val rnd = java.util.Random(7)
        val grass = listOf(Color(0xFF5CA03C), Color(0xFF6DB646), Color(0xFF4E8B33), Color(0xFF7BC452))
        val dirt = listOf(Color(0xFF79553A), Color(0xFF6A4A32), Color(0xFF8A6446), Color(0xFF5B3F2A))
        for (b in 0 until 3) for (y in 0 until 12) for (x in 0 until 16) {
            val grassDepth = 3 + (if (rnd.nextInt(3) == 0) 1 else 0)
            val pal = if (y < grassDepth) grass else dirt
            drawRect(pal[rnd.nextInt(pal.size)], Offset(x0 + b * block + x * px, y0 + y * px), androidx.compose.ui.geometry.Size(px, px))
        }
        // ขอบ obsidian รอบแท่น
        drawRect(com.xenoorigin.xenion.ui.pixel.Surf.Outline, Offset(x0 - px, y0 - px), androidx.compose.ui.geometry.Size(total + 2 * px, 12 * px + 2 * px), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
    }
}

@Composable
private fun HeroPanel(vm: LauncherViewModel, haze: HazeState, still: Boolean) {
    val p = vm.selected
    val acc = vm.accounts.activeAccount
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = kotlinx.coroutines.withContext(Dispatchers.IO) { Mods.list(vm.gameDir).count { it.enabled } }
    }
    val fabric = p.loader == "Fabric"
    Column(Modifier.fillMaxSize().glass(haze, 12.dp).padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("~/home", style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Accent), modifier = Modifier.weight(1f))
            if (acc != null) BasicText(acc.name, style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText(
                VersionLabel.gameVersion(p.versionId),
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = com.xenoorigin.xenion.ui.pixel.Silkscreen, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = Xc.Text,
                    shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 6f), 0f),
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            com.xenoorigin.xenion.ui.pixel.PixelBadge(
                p.loader.uppercase(),
                if (fabric) com.xenoorigin.xenion.ui.pixel.ButtonVariant.COPPER else com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
            )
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
        if (p.state == InstallState.INSTALLING) com.xenoorigin.xenion.ui.pixel.ExpBar(vm.progress?.fraction)
        Box(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickCard(Glyph.DOWNLOAD, com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD, "Version", VersionLabel.title(p.versionId)) { vm.tab = Tab.PROFILES }
            QuickCard(Glyph.MODS, com.xenoorigin.xenion.ui.pixel.ButtonVariant.COPPER, "Mods", if (fabric) "$modsOn on" else "Get mods") { vm.tab = Tab.MODS }
            QuickCard(
                Glyph.ACCOUNTS, com.xenoorigin.xenion.ui.pixel.ButtonVariant.PRISMARINE, "Account",
                when (acc?.type) { AccountType.MICROSOFT -> "Microsoft"; AccountType.OFFLINE -> "Offline"; null -> "Add one" },
            ) { vm.tab = Tab.SKINS }
        }
        Box(Modifier.height(4.dp))
        PlayButton(vm, still)
    }
}

@Composable
private fun RowScope.QuickCard(glyph: Glyph, variant: com.xenoorigin.xenion.ui.pixel.ButtonVariant, label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.weight(1f).height(56.dp).glassChip(10.dp).pressable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        com.xenoorigin.xenion.ui.pixel.MaterialTile(variant, Modifier.size(32.dp)) { GlyphIcon(glyph, Color.White, Modifier.size(14.dp)) }
        Column {
            BasicText(label.uppercase(), style = androidx.compose.ui.text.TextStyle(fontFamily = com.xenoorigin.xenion.ui.pixel.Silkscreen, fontSize = 9.sp, color = Xc.Muted))
            BasicText(value, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** ปุ่ม PLAY: emerald ขนาด hero มีแสงวาบทุก 3.8 วิ และป้ายรองบอกเวอร์ชัน (spec §7) */
@Composable
private fun PlayButton(vm: LauncherViewModel, @Suppress("UNUSED_PARAMETER") still: Boolean) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    com.xenoorigin.xenion.ui.pixel.XenionButton(
        if (enabled) "PLAY" else HomeRules.playLabel(p.state).uppercase(),
        Modifier.fillMaxWidth(),
        variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD,
        size = com.xenoorigin.xenion.ui.pixel.ButtonSize.HERO,
        sublabel = if (enabled) VersionLabel.title(p.versionId) else null,
        icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
        enabled = enabled,
        isLoading = vm.launching && vm.launchStatus != null,
        enableHeroGlint = true,
    ) { vm.play() }
}
