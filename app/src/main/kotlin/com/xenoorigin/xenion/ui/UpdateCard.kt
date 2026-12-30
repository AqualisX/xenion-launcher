package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton

/**
 * "A new Fenix is ready" card. Opens by itself when the app finds a newer build on launch,
 * and from Settings > Updates. Shows what's new, the size, then the download bar.
 */
@Composable
fun UpdateCard(vm: LauncherViewModel, haze: GlassBackdrop) {
    val u = vm.update
    val open = vm.updatePrompt && u != null
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).pressable { if (!vm.updateBusy) vm.updatePrompt = false })
        }
        AnimatedVisibility(
            open,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(240)) + scaleIn(tween(320, easing = FastOutSlowInEasing), initialScale = 0.92f),
            exit = fadeOut(tween(160)) + scaleOut(tween(180), targetScale = 0.96f),
        ) {
            if (u != null) Row(
                Modifier.padding(horizontal = 24.dp).width(660.dp).glass(haze, 22.dp).background(Xc.Ground.copy(alpha = 0.72f)).pointerInput(Unit) { detectTapGestures { } }.padding(12.dp).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column(Modifier.weight(1.12f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    UpdateCover(coverVersion(u.title), Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    if (vm.updateProgress != null || vm.updateStatus.isNotEmpty()) UpdateBar(vm)
                }
                Column(Modifier.weight(1f).fillMaxHeight().padding(top = 8.dp, end = 8.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText(updateName(u.title), style = Type.Title.copy(fontSize = 20.sp, lineHeight = 24.sp))
                    BasicText(sizeLine(u.sizeBytes, u.versionCode), style = Type.Small)
                    Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                        if (u.notes.isNotBlank()) BasicText(cleanNotes(u.notes), style = Type.Body.copy(lineHeight = 19.sp, color = Xc.Text.copy(alpha = 0.84f)))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                        XenionButton("Later", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enabled = !vm.updateBusy) { vm.updateLater() }
                        XenionButton(
                            if (vm.updateProgress == null) "Update" else "Install",
                            variant = ButtonVariant.EMERALD, size = ButtonSize.SM,
                            enabled = !vm.updateBusy, isLoading = vm.updateBusy,
                        ) { vm.installUpdate() }
                    }
                }
            }
        }
    }
}

/** Download bar + status line; empty until the player taps Update. */
@Composable
fun UpdateBar(vm: LauncherViewModel) {
    val p = vm.updateProgress
    val shown by animateFloatAsState(p ?: 0f, tween(250), label = "update")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (p != null) Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Xc.Card)) {
            Box(Modifier.fillMaxWidth(shown.coerceIn(0.02f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Xc.Accent))
        }
        if (vm.updateStatus.isNotEmpty() && (p != null || vm.updateStatus.startsWith("Allow") || vm.updateStatus.startsWith("Update failed")))
            BasicText(vm.updateStatus, style = Type.Small, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

internal fun sizeLine(bytes: Long, code: Int): String {
    val mb = if (bytes > 0) " · %.0f MB".format(bytes / 1_048_576.0) else ""
    return "Build $code$mb"
}

/** "3.0.0: A new Fenix" -> "A new Fenix": the version is on the picture already. */
internal fun updateName(title: String): String = title.substringAfter(": ", title).trim()

/** GitHub release notes are Markdown: drop the heading marks and bullets' stars so they read as plain text. */
internal fun cleanNotes(md: String): String = md.lines().joinToString("\n") { line ->
    line.trimEnd().replace(Regex("""^#{1,6}\s*"""), "").replace(Regex("""^\s*[*-]\s+"""), "• ").replace("**", "")
}.trim()
