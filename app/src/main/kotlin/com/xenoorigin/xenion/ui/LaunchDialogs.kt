package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.engine.AqualisList.Deleted
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.key
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.Brush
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

/** Shown when the mod check moved files out or found something the player should decide on. */
@Composable
fun ModCheckDialog(vm: LauncherViewModel) {
    val c = vm.modCheck ?: return
    val danger = c.ask.any { it.level == com.xenoorigin.xenion.mods.ModScan.Level.DANGEROUS }
    androidx.compose.ui.window.Dialog(onDismissRequest = { vm.modCheckCancel() }) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.width(500.dp).heightIn(max = 520.dp).clip(shape).background(Xc.Panel).border(1.dp, Color.White.copy(alpha = 0.12f), shape)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText(if (c.moved.isNotEmpty() || danger) "Harmful mod found" else "Check these mods", style = Type.Label.copy(fontSize = 17.sp))
            if (c.moved.isNotEmpty()) {
                BasicText(
                    "These matched known malware, so Aqualis moved them out of your mods into xenion-mods/quarantine. They won't load.",
                    style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp),
                )
                c.moved.forEach { ModCheckLine(it, Color(0xFFFF6B6B)) }
            }
            if (c.ask.isNotEmpty()) {
                BasicText(
                    if (danger) "These also matched known malware but couldn't be moved. Delete them from the mods folder before playing."
                    else "These aren't on Modrinth and do things most mods don't. They may be fine. Keep them only if you trust where you got them.",
                    style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp),
                )
                c.ask.forEach { ModCheckLine(it, if (it.level == com.xenoorigin.xenion.mods.ModScan.Level.DANGEROUS) Color(0xFFFF6B6B) else Color(0xFFFFD166)) }
            }
            BasicText(
                "Checked: Modrinth's list of hosted files, and known malware signs inside each mod. This lowers the risk but can't promise a mod is safe.",
                style = Type.Small.copy(fontSize = 11.sp, lineHeight = 16.sp, color = Xc.Muted),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                val btn = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM
                val slate = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE
                val go = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD
                when {
                    danger -> com.xenoorigin.xenion.ui.pixel.XenionButton("Close", variant = slate, size = btn, enableParticles = false) { vm.modCheckCancel() }
                    c.ask.isEmpty() -> {
                        com.xenoorigin.xenion.ui.pixel.XenionButton("Close", variant = slate, size = btn, enableParticles = false) { vm.modCheckCancel() }
                        com.xenoorigin.xenion.ui.pixel.XenionButton("Play", variant = go, size = btn, enableParticles = false) { vm.modCheckCancel(); vm.play() }
                    }
                    else -> {
                        com.xenoorigin.xenion.ui.pixel.XenionButton("Keep & play", variant = slate, size = btn, enableParticles = false) { vm.modCheckKeep() }
                        com.xenoorigin.xenion.ui.pixel.XenionButton("Move out & play", variant = go, size = btn, enableParticles = false) { vm.modCheckMoveOut(play = true) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModCheckLine(c: com.xenoorigin.xenion.mods.ModGuard.Checked, color: Color) {
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, color.copy(alpha = 0.5f), shape).padding(horizontal = 14.dp, vertical = 10.dp)) {
        BasicText(c.file.name, style = Type.Body.copy(fontSize = 14.sp, color = Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (c.note.isNotEmpty()) BasicText(c.note, style = Type.Small.copy(fontSize = 11.sp, color = color), maxLines = 2, overflow = TextOverflow.Ellipsis)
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
            Column(Modifier.width(520.dp).glass(haze, 12.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    st != null -> { BasicText(st, style = Type.Small); com.xenoorigin.xenion.ui.pixel.ExpBar(null) }
                    else -> BasicText("Opening the game screen…", style = Type.Small)
                }
                if (st == null) com.xenoorigin.xenion.ui.pixel.XenionButton(
                    "Close", Modifier.align(Alignment.End), variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.MD,
                ) { vm.closeLaunch() }
            }
        }
        LaunchedEffect(Unit) { com.xenoorigin.xenion.ui.pixel.PixelSfx.launchReady(); (ctx as? android.app.Activity)?.let { vm.startGame(it, totalRamMb) } }
    }
}
