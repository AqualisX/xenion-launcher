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

/** ข้อความทักตามเวลาของเครื่อง */
internal fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late night session"
}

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

/** แท่นแสงใต้เท้า Steve: วงรีเรืองแสงสีแบรนด์ หายใจช้าๆ */
@Composable
private fun SkinPlatform(modifier: Modifier, still: Boolean) {
    val pulse by if (still) remember { mutableStateOf(0.5f) } else rememberInfiniteTransition(label = "platform")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    Canvas(modifier) {
        val cx = size.width / 2; val cy = size.height - 26.dp.toPx()
        val rx = size.width * 0.46f
        // ลำแสงจากพื้นขึ้นไป
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Aurora.Violet.copy(alpha = 0.10f + 0.06f * pulse)), cy - size.height * 0.7f, cy),
            Offset(cx - rx * 0.7f, cy - size.height * 0.7f), androidx.compose.ui.geometry.Size(rx * 1.4f, size.height * 0.7f),
        )
        drawOval(
            Brush.radialGradient(listOf(Aurora.Blue.copy(alpha = 0.55f + 0.2f * pulse), Aurora.Violet.copy(alpha = 0.25f), Color.Transparent), Offset(cx, cy), rx),
            Offset(cx - rx, cy - rx * 0.22f), androidx.compose.ui.geometry.Size(rx * 2, rx * 0.44f),
        )
        drawOval(
            Color.White.copy(alpha = 0.35f + 0.25f * pulse),
            Offset(cx - rx * 0.62f, cy - rx * 0.09f), androidx.compose.ui.geometry.Size(rx * 1.24f, rx * 0.18f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()),
        )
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
    Column(Modifier.fillMaxSize().glass(haze, 26.dp).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("~/home", style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Accent), modifier = Modifier.weight(1f))
            BasicText(greeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) + (acc?.let { ", ${it.name}" } ?: ""), style = Type.Small)
        }
        BasicText("READY TO PLAY", style = Type.Mono.copy(fontSize = 10.sp, letterSpacing = 3.sp, color = Xc.Muted))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText(
                VersionLabel.gameVersion(p.versionId),
                style = Type.Body.copy(fontSize = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            LoaderPill(p.loader)
        }
        BasicText(
            when {
                p.state == InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                p.state == InstallState.NOT_INSTALLED -> "Not installed yet · tap Versions to install"
                !fabric && vm.fabricFor(p.versionId) != null -> "Vanilla · mods are off · tap Versions to pick Fabric"
                fabric -> "$modsOn mods on · Fabric ${VersionLabel.loaderVersion(p.versionId) ?: ""}"
                else -> "Vanilla · no mods"
            },
            style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (p.state == InstallState.INSTALLING) {
            val f by animateFloatAsState(vm.progress?.fraction ?: 0.1f, tween(400), label = "progress")
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.1f))) {
                Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Aurora.brand))
            }
        }
        Box(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickCard(Glyph.DOWNLOAD, "Version", VersionLabel.title(p.versionId)) { vm.tab = Tab.PROFILES }
            QuickCard(Glyph.MODS, "Mods", if (fabric) "$modsOn on" else "Get mods") { vm.tab = Tab.MODS }
            QuickCard(
                Glyph.ACCOUNTS, "Account",
                when (acc?.type) { AccountType.MICROSOFT -> "Microsoft"; AccountType.OFFLINE -> "Offline"; null -> "Add one" },
            ) { vm.tab = Tab.SKINS }
        }
        Box(Modifier.height(2.dp))
        PlayButton(vm, still)
    }
}

@Composable
private fun LoaderPill(loader: String) {
    val fabric = loader == "Fabric"
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (fabric) Aurora.brand else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.08f))))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) { BasicText(loader.uppercase(), style = Type.Mono.copy(fontSize = 11.sp, letterSpacing = 2.sp, color = Color.White)) }
}

@Composable
private fun RowScope.QuickCard(glyph: Glyph, label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.weight(1f).height(58.dp).glassChip(16.dp).pressable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Aurora.brand), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, Color.White, Modifier.size(16.dp))
        }
        Column {
            BasicText(label, style = Type.Mono.copy(fontSize = 10.sp, letterSpacing = 1.sp, color = Xc.Muted))
            BasicText(value, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** ปุ่ม Play: แก้วสีแบรนด์ เรืองแสงเป็นจังหวะ มีแสงวิ่งผ่านผิวเป็นระยะ */
@Composable
private fun PlayButton(vm: LauncherViewModel, still: Boolean) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    val inf = rememberInfiniteTransition(label = "play")
    val glow by if (still || !enabled) remember { mutableStateOf(0.5f) } else
        inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")
    val shine by if (still || !enabled) remember { mutableStateOf(-1f) } else
        inf.animateFloat(-0.6f, 1.8f, infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "shine")
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.fillMaxWidth().height(60.dp)
            .graphicsLayer { }
            .then(if (enabled) Modifier.shadow((10 + 10 * glow).dp, shape, ambientColor = Aurora.Violet, spotColor = Aurora.Blue) else Modifier)
            .clip(shape)
            .background(if (enabled) Aurora.brand else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.05f))))
            .then(Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.12f)))))
            .then(
                if (enabled) Modifier.background(
                    Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                        Offset(shine * 900f - 120f, 0f), Offset(shine * 900f + 120f, 200f),
                    ),
                ) else Modifier,
            )
            .pressable(enabled) { vm.play() },
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(18.dp))
            BasicText("PLAY", style = Type.Body.copy(fontSize = 20.sp, letterSpacing = 4.sp, color = Color.White))
            BasicText(VersionLabel.title(p.versionId), style = Type.Mono.copy(fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f)))
        } else BasicText(HomeRules.playLabel(p.state), style = Type.Body.copy(color = Xc.Muted))
    }
}
