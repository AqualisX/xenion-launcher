package com.xenoorigin.xenion.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** แท็บ Mods: "Installed" = ม็อดในเครื่อง, "Get mods" = ค้นหาและโหลดจาก Modrinth */
@Composable
fun ModsPage(vm: LauncherViewModel) {
    var browse by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Installed", primary = !browse) { browse = false }
            SmallButton("Get mods", primary = browse) { browse = true }
        }
        if (browse) GetMods(vm) else InstalledMods(vm)
    }
}

/** ม็อดของ Fabric: เพิ่มไฟล์ .jar จากเครื่อง เปิด/ปิด หรือเอาออก (ของเกมเวอร์ชันที่เลือกอยู่ แต่ละเวอร์ชันแยกกัน) */
@Composable
private fun InstalledMods(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    var mods by remember { mutableStateOf<List<ModFile>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<File?>(null) }
    val gv = vm.modGameVersion()
    LaunchedEffect(rev, vm.modsRev, gv) { mods = withContext(Dispatchers.IO) { vm.modsDir()?.let { Mods.list(it) } ?: emptyList() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val (added, skipped) = withContext(Dispatchers.IO) {
                var ok = 0; var bad = 0
                val dir = vm.modsDir()?.apply { mkdirs() } ?: return@withContext 0 to uris.size
                for (u in uris) {
                    val name = ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    val safe = Mods.safeName(name)
                    if (safe == null) { bad++; continue }
                    val dest = File(dir, safe)
                    val tmp = File(dir, "$safe.part")
                    val copied = runCatching {
                        ctx.contentResolver.openInputStream(u)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                        tmp.renameTo(dest)
                    }.getOrDefault(false)
                    if (copied) ok++ else { tmp.delete(); bad++ }
                }
                ok to bad
            }
            status = buildString {
                if (added > 0) append("Added $added mod${if (added > 1) "s" else ""}. ")
                if (skipped > 0) append("Skipped $skipped file${if (skipped > 1) "s" else ""} that weren't .jar mods.")
            }.trim()
            rev++
        }
    }

    val hasFabric = vm.fabricFor(LauncherViewModel.M1_VERSION) != null ||
        InstalledVersions.list(vm.gameDir, vm.javaOk).any { VersionLabel.isFabric(it) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item(key = "head") { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText("${mods.count { it.enabled }} on · ${mods.size} mods", style = Type.Body.copy(fontSize = 17.sp))
                BasicText(
                    status.ifEmpty {
                        if (hasFabric && gv != null) "Mods for Fabric $gv. Each game version keeps its own mods."
                        else "Install Fabric first: Versions → an installed version → + Fabric."
                    },
                    style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (!hasFabric) SmallButton("Versions", primary = false) { vm.tab = Tab.PROFILES }
            SmallButton("Add mods", primary = false, variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.COPPER) { picker.launch(arrayOf("application/java-archive", "application/octet-stream", "application/zip")) }
        } }
        if (mods.isEmpty()) item(key = "empty") { BasicText("No mods yet. Tap Get mods, or Add mods to pick .jar files you downloaded.", style = Type.Small) }
            items(mods, key = { it.file.name }) { m ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (m.enabled) com.xenoorigin.xenion.ui.pixel.Surf.Card else com.xenoorigin.xenion.ui.pixel.Surf.Panel)
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        BasicText(m.name, style = Type.Mono.copy(fontSize = 15.sp, color = if (m.enabled) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(if (m.enabled) "on" else "off", style = Type.Small)
                    }
                    val confirming = confirmRemove == m.file
                    SmallButton(if (confirming) "Tap to remove" else "Remove", primary = false, variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.REDSTONE) {
                        if (!confirming) { confirmRemove = m.file; return@SmallButton }
                        confirmRemove = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { m.file.delete() }
                            status = if (ok) "Removed ${m.name}." else "Couldn't remove ${m.name}."
                            rev++
                        }
                    }
                    XSwitch(m.enabled) { on ->
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { Mods.setEnabled(m, on) }
                            if (r == null) status = "Couldn't switch ${m.name}: a file with that name already exists."
                            rev++
                        }
                    }
                }
            }
    }
}

@Composable
private fun GetMods(vm: LauncherViewModel) {
    val gv = vm.modGameVersion()
    if (gv == null) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicText("Install Fabric first: Versions → an installed version → + Fabric. Then you can get mods here.", style = Type.Small)
            SmallButton("Versions", primary = true) { vm.tab = Tab.PROFILES }
        }
        return
    }
    LaunchedEffect(gv) { if (vm.modHits.isEmpty()) vm.searchMods() }
    val busy = vm.modBusy != null
    // ทั้งหน้าเลื่อนได้ในรายการเดียว: จอแนวนอนเตี้ย ถ้าแยกส่วนบนไว้นิ่งๆ รายการม็อดจะไม่มีที่แสดง
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "pack") {
            Row(
                Modifier.fillMaxWidth().glassChip(10.dp, selected = true)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText("FPS pack", style = Type.Body.copy(fontSize = 16.sp))
                    BasicText("Sodium, Lithium, FerriteCore, ImmediatelyFast + Fabric API", style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                SmallButton(if (vm.modBusy == "pack") "Installing…" else "Install", primary = true) {
                    if (!busy) vm.installMods(Modrinth.FPS_PACK, "pack", "FPS pack")
                }
            }
        }
        item(key = "search") {
            androidx.compose.foundation.text.BasicTextField(
                vm.modQuery, { vm.modQuery = it.take(60); vm.modStatus = ""; vm.searchMods(debounce = true) },
                singleLine = true,
                textStyle = Type.Mono.copy(fontSize = 16.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
                modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp))
                    .background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).padding(horizontal = 14.dp, vertical = 13.dp)
                    .semantics { contentDescription = "Search mods" },
                decorationBox = { inner ->
                    if (vm.modQuery.isEmpty()) BasicText("Search mods for $gv Fabric…", style = Type.Mono.copy(fontSize = 16.sp, color = Xc.Muted))
                    inner()
                },
            )
        }
        item(key = "status") {
            val err = vm.modStatus.startsWith("Couldn't")
            BasicText(
                when {
                    vm.modStatus.isNotEmpty() -> vm.modStatus
                    vm.modError != null -> vm.modError!!
                    vm.modSearching -> "Searching Modrinth…"
                    vm.modQuery.isBlank() -> "Popular mods for $gv Fabric"
                    vm.modHits.isEmpty() -> "Nothing found for \"${vm.modQuery.trim()}\"."
                    else -> "${vm.modHits.size} results"
                },
                style = Type.Small.copy(color = if (err || vm.modError != null) Color(0xFFFF9C9C) else if (vm.modStatus.isNotEmpty()) Xc.Accent else Xc.Muted),
            )
        }
        items(vm.modHits, key = { it.id }) { h ->
            val installed = vm.isModInstalled(h.id)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(com.xenoorigin.xenion.ui.pixel.Surf.Card)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText(h.title, style = Type.Body.copy(fontSize = 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText("${h.author} · ${shortCount(h.downloads)} downloads", style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted), maxLines = 1)
                    BasicText(h.description, style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                SmallButton(
                    when { vm.modBusy == h.id -> "Installing…"; installed -> "Installed"; else -> "Install" },
                    primary = !installed,
                ) { if (!busy && !installed) vm.installMods(listOf(h.id), h.id, h.title) }
            }
        }
    }
}

/** 1234567 → "1.2M" */
internal fun shortCount(n: Long): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
    n >= 1_000 -> "%.1fK".format(n / 1_000.0)
    else -> n.toString()
}.replace(".0M", "M").replace(".0K", "K")

@Composable
private fun SmallButton(
    label: String, primary: Boolean,
    variant: com.xenoorigin.xenion.ui.pixel.ButtonVariant = if (primary) com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD else com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
    onClick: () -> Unit,
) = com.xenoorigin.xenion.ui.pixel.XenionButton(label.uppercase(), variant = variant, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, onClick = onClick)
