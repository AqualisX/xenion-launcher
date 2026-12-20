package com.xenoorigin.xenion.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** แท็บ Mods: "Installed" = ม็อดในเครื่อง, "Get mods" = ค้นหาและโหลดจาก Modrinth; แตะ Info = ข้อมูล + เลือกเวอร์ชัน */
@Composable
fun ModsPage(vm: LauncherViewModel) {
    var browse by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf("Mods") }
    val kind = PackKind.entries.firstOrNull { it.label == category }
    var pickTarget by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // one slim row: what to look at, installed or new, and the game it's for
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Chips(listOf("Mods") + PackKind.entries.map { it.label }, category, { category = it })
                if (kind == null && vm.mainFabric() != null) SegTabs(listOf("Installed", "Get mods"), if (browse) "Get mods" else "Installed") { browse = it == "Get mods" }
                TargetChip(vm) { pickTarget = true }
            }
            if (vm.mainFabric() == null) NeedFabric(vm)
            else if (kind != null) PacksPage(vm, kind)
            else if (browse) GetMods(vm) else InstalledMods(vm) { browse = true }
        }
        AnimatedVisibility(pickTarget, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            TargetSheet(vm) { pickTarget = false }
        }
        AnimatedVisibility(vm.modSheet != null, enter = fadeIn(tween(160)) + scaleIn(tween(220), initialScale = 0.97f), exit = fadeOut(tween(120))) {
            vm.modSheet?.let { ModSheet(vm, it) }
        }
    }
}

/** แท็บสลับแบบเม็ดยา */
@Composable
fun SegTabs(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.06f)).border(1.dp, Surf.Border, RoundedCornerShape(50)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.height(38.dp).clip(RoundedCornerShape(50))
                    .background(if (on) ButtonVariant.EMERALD.base else Color.Transparent)
                    .pressable(role = Role.Tab) { onSelect(o) }
                    .semantics { stateDescription = if (on) "Selected" else "Not selected" }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { BasicText(o, style = Type.Label.copy(fontSize = 13.sp, color = if (on) Color.White else Xc.Muted)) }
        }
    }
}

/** ปุ่มไอคอนกลม 40dp (พื้นที่แตะ 44dp) */
@Composable
fun IconButton(glyph: Glyph, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).pressable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)).border(1.dp, Surf.Border, CircleShape), contentAlignment = Alignment.Center) {
            GlyphIcon(glyph, Xc.Text, Modifier.size(17.dp))
        }
    }
}

@Composable
private fun NeedFabric(vm: LauncherViewModel) {
    Column(Modifier.fillMaxWidth().glassChip(12.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FabricIcon(22.dp, Xc.Text)
            BasicText("Install Fabric ${vm.version.id} first", style = Type.Label.copy(fontSize = 16.sp))
        }
        BasicText("Mods run on Fabric. One tap installs the game, Java and Fabric together.", style = Type.Small)
        val installing = vm.installingId == LauncherViewModel.mainKey(vm.version)
        if (installing) com.xenoorigin.xenion.ui.pixel.ExpBar(vm.progress?.fraction)
        XenionButton(if (installing) vm.progress?.label ?: "Installing…" else "Install Fabric ${vm.version.id}", size = ButtonSize.SM, enabled = vm.installingId == null, enableParticles = false) { vm.installMain() }
    }
}

/** ม็อดในเครื่อง: เปิด/ปิด, Info (ถ้ามาจาก Modrinth), เอาออก, หรือเพิ่มไฟล์ .jar เอง */
@Composable
private fun InstalledMods(vm: LauncherViewModel, onBrowse: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    var mods by remember { mutableStateOf<List<Pair<ModFile, Triple<String?, String?, String?>>>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<File?>(null) }
    // file name → what the mod check says (Modrinth + ModScan); filled in after the list shows
    var verdicts by remember { mutableStateOf<Map<String, com.xenoorigin.xenion.mods.ModGuard.Verdict>>(emptyMap()) }
    LaunchedEffect(rev, vm.modsRev) {
        mods = withContext(Dispatchers.IO) {
            val dir = vm.modsDir() ?: return@withContext emptyList()
            val index = ModIndex(dir)
            Mods.list(dir).map { m ->
                val pid = index.projectOf(m.file.name)
                m to Triple(pid, pid?.let { index.titleOf(it) }, pid?.let { index.iconOf(it) })
            }
        }
        val moved = withContext(Dispatchers.IO) {
            val dir = vm.modsDir() ?: return@withContext emptyList()
            val game = vm.dataDir
            runCatching {
                val all = com.xenoorigin.xenion.mods.ModGuard.check(game, dir)
                val out = com.xenoorigin.xenion.mods.ModGuard.quarantineDangerous(game, all)
                verdicts = all.associate { it.file.name to com.xenoorigin.xenion.mods.ModGuard.verdictOf(game, it) }
                out
            }.getOrDefault(emptyList())
        }
        if (moved.isNotEmpty()) {
            status = "Moved ${moved.joinToString { it.file.name }} to quarantine: it matched known malware."
            rev++
        }
    }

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

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.activeModpackTitle()?.let { pack ->
            item(key = "pack") {
                Row(Modifier.fillMaxWidth().glassChip(12.dp, selected = true).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlyphIcon(Glyph.INFO, Xc.Accent, Modifier.size(16.dp))
                    BasicText("You're playing with the modpack $pack, so these are its mods. Pick \"My mods\" in Modpacks to go back.", Modifier.weight(1f), style = Type.Small.copy(color = Xc.Text))
                }
            }
        }
        item(key = "head") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicText(
                    "${mods.count { it.first.enabled }} on · ${mods.size} mods" + (status.takeIf { it.isNotEmpty() }?.let { "  ·  $it" } ?: ""),
                    style = Type.Small.copy(fontSize = 13.sp, color = Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                XenionButton("Add .jar", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                    picker.launch(arrayOf("application/java-archive", "application/octet-stream", "application/zip"))
                }
            }
        }
        if (mods.isEmpty()) item(key = "empty") {
            Column(Modifier.fillMaxWidth().glassChip(12.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText("No mods yet", style = Type.Label)
                BasicText("Find mods on Modrinth, or add .jar files you downloaded.", style = Type.Small)
                XenionButton("Get mods", size = ButtonSize.SM, enableParticles = false, onClick = onBrowse)
            }
        }
        items(mods, key = { it.first.file.name }) { (m, info) ->
            val (pid, title0, icon) = info
            val builtIn = m.file.name.removeSuffix(".disabled") == com.xenoorigin.xenion.engine.ClientMod.FILE
            val title = if (builtIn) "Aqualis Client" else title0
            Row(
                Modifier.fillMaxWidth().glassChip(12.dp, selected = false)
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (builtIn) XenionMark(40.dp) else ModIcon(icon, 40.dp)
                Column(Modifier.weight(1f)) {
                    BasicText(title ?: m.name, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (m.enabled) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText((if (m.enabled) "On" else "Off") + when { builtIn -> "  ·  Built in: ${com.xenoorigin.xenion.engine.ClientTools.TOOLS.size} in-game mods"; title != null -> "  ·  ${m.name}"; else -> "" }, style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!builtIn) verdicts[m.file.name]?.let { ModVerdictBadge(it) }
                }
                if (pid != null) IconButton(Glyph.INFO, "About ${title ?: m.name}") { vm.openInstalledMod(pid, title ?: m.name, icon) }
                val confirming = confirmRemove == m.file
                if (!builtIn) XenionButton(if (confirming) "Tap to remove" else "Remove", variant = if (confirming) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                    if (!confirming) { confirmRemove = m.file; return@XenionButton }
                    confirmRemove = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { m.file.delete() }
                        status = if (ok) "Removed ${title ?: m.name}." else "Couldn't remove ${m.name}."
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

/** ค้นหาม็อดบน Modrinth (เฉพาะที่ใช้กับ Fabric 1.21.11 ได้) */
@Composable
private fun GetMods(vm: LauncherViewModel) {
    val gv = vm.version.id
    LaunchedEffect(Unit) { if (vm.modHits.isEmpty()) vm.searchMods() }
    val busy = vm.modBusy != null
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "pack") {
            Row(
                Modifier.fillMaxWidth().glassChip(12.dp, selected = true).padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText("FPS pack", style = Type.Label.copy(fontSize = 16.sp))
                    BasicText("Sodium, Lithium, Entity Culling, More Culling, ImmediatelyFast and 3 more, from Modrinth", style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                XenionButton(if (vm.modBusy == "pack") "Installing…" else "Install", size = ButtonSize.SM, enableParticles = false, enabled = !busy) {
                    vm.installMods(Modrinth.FPS_PACK, "pack", "FPS pack")
                }
            }
        }
        item(key = "search") {
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.25f))
                    .border(1.dp, Surf.Border, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(18.dp))
                BasicTextField(
                    vm.modQuery, { vm.modQuery = it.take(60); vm.modStatus = ""; vm.searchMods(debounce = true) },
                    singleLine = true,
                    textStyle = Type.Body.copy(fontSize = 15.sp),
                    cursorBrush = SolidColor(Xc.Accent),
                    modifier = Modifier.weight(1f).semantics { contentDescription = "Search mods" },
                    decorationBox = { inner ->
                        if (vm.modQuery.isEmpty()) BasicText("Search mods for Fabric $gv", style = Type.Body.copy(fontSize = 15.sp, color = Xc.Muted))
                        inner()
                    },
                )
                if (vm.modQuery.isNotEmpty()) Box(Modifier.size(32.dp).clip(CircleShape).pressable { vm.modQuery = ""; vm.searchMods() }.semantics { contentDescription = "Clear search" }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(14.dp))
                }
            }
        }
        item(key = "status") {
            val err = vm.modStatus.startsWith("Couldn't")
            BasicText(
                when {
                    vm.modStatus.isNotEmpty() -> vm.modStatus
                    vm.modError != null -> vm.modError!!
                    vm.modSearching -> "Searching Modrinth…"
                    vm.modQuery.isBlank() -> "Popular mods for Fabric $gv"
                    vm.modHits.isEmpty() -> "Nothing found for \"${vm.modQuery.trim()}\"."
                    vm.modPages > 1 -> "Page ${vm.modPage + 1} of ${vm.modPages}"
                    else -> "${vm.modHits.size} results"
                },
                style = Type.Small.copy(color = if (err || vm.modError != null) Color(0xFFFF9C9C) else if (vm.modStatus.isNotEmpty()) Xc.Accent else Xc.Muted),
            )
        }
        items(vm.modHits, key = { it.id }) { h ->
            val installed = vm.isModInstalled(h.id)
            Row(
                Modifier.fillMaxWidth().glassChip(12.dp).pressable { vm.openMod(h) }
                    .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModIcon(h.iconUrl, 48.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    BasicText(h.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText("by ${h.author}  ·  ${shortCount(h.downloads)} downloads", style = Type.Small.copy(fontSize = 11.sp), maxLines = 1)
                    BasicText(h.description, style = Type.Small.copy(color = Xc.Text.copy(alpha = 0.75f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(Glyph.INFO, "About ${h.title}") { vm.openMod(h) }
                if (installed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlyphIcon(Glyph.CHECK, Color(0xFF4ADE80), Modifier.size(14.dp))
                    BasicText("Installed", style = Type.Small.copy(color = Color(0xFF4ADE80)))
                } else XenionButton("Install", size = ButtonSize.SM, enableParticles = false, enabled = !busy) { vm.openMod(h) }
            }
        }
        if (vm.modPages > 1 && vm.modHits.isNotEmpty()) item(key = "pager") {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                XenionButton("‹ Back", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false,
                    enabled = vm.modPage > 0 && !vm.modSearching) { vm.searchMods(page = vm.modPage - 1) }
                BasicText("${vm.modPage + 1} / ${vm.modPages}", style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.widthIn(min = 64.dp).semantics { contentDescription = "Page ${vm.modPage + 1} of ${vm.modPages}" })
                XenionButton("Next ›", Modifier.width(120.dp), size = ButtonSize.SM, enableParticles = false,
                    enabled = vm.modPage + 1 < vm.modPages && !vm.modSearching) { vm.searchMods(page = vm.modPage + 1) }
            }
        }
    }
}

/** แผง Info: ข้อมูลม็อด (ซ้าย) + เวอร์ชันสำหรับ Fabric 1.21.11 ให้เลือกลง (ขวา) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModSheet(vm: LauncherViewModel, h: ModHit) {
    val ctx = LocalContext.current
    val installedFile = vm.installedFile(h.id)
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { vm.closeMod() },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxSize().padding(6.dp).glassPanel(20.dp, 0.97f)
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ซ้าย: ข้อมูล
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModIcon(h.iconUrl, 60.dp)
                    Column(Modifier.weight(1f)) {
                        BasicText(h.title, style = Type.Title.copy(fontSize = 20.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (h.author.isNotEmpty()) BasicText("by ${h.author}", style = Type.Small)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FabricPill()
                    if (h.downloads > 0) Stat("${shortCount(h.downloads)} downloads")
                    if (h.follows > 0) Stat("${shortCount(h.follows)} followers")
                    if (h.license.isNotEmpty()) Stat(h.license)
                    h.categories.take(4).forEach { Stat(it.replaceFirstChar { c -> c.uppercase() }) }
                }
                if (h.description.isNotEmpty()) BasicText(h.description, style = Type.Body.copy(fontSize = 14.sp, lineHeight = 20.sp))
                XenionButton("Open on Modrinth", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, icon = { GlyphIcon(Glyph.EXTERNAL, Color.White, Modifier.size(14.dp)) }) {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(h.pageUrl))) }
                }
            }
            // ขวา: เวอร์ชัน
            Column(Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        BasicText("Pick a version", style = Type.Label.copy(fontSize = 16.sp))
                        BasicText("Made for Fabric ${vm.version.id}. Required mods install with it.", style = Type.Small, maxLines = 2)
                    }
                    IconButton(Glyph.CLOSE, "Close") { vm.closeMod() }
                }
                val list = vm.sheetVersions
                when {
                    vm.sheetError != null -> BasicText(vm.sheetError!!, style = Type.Small.copy(color = Color(0xFFFF9C9C)))
                    list == null -> BasicText("Loading versions…", style = Type.Small)
                    list.isEmpty() -> BasicText("No Fabric ${vm.version.id} version yet. Check back later.", style = Type.Small)
                }
                if (vm.modBusy == h.id && vm.modStatus.isNotEmpty()) BasicText(vm.modStatus, style = Type.Small.copy(color = Xc.Accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(list.orEmpty().take(25), key = { it.id }) { v ->
                        val isThis = installedFile == v.file.filename
                        Row(
                            Modifier.fillMaxWidth().glassChip(10.dp, selected = isThis).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BasicText(v.number, style = Type.Mono.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    TypeTag(v.type)
                                }
                                BasicText(
                                    listOf(v.published, if (v.downloads > 0) "${shortCount(v.downloads)} downloads" else "").filter { it.isNotEmpty() }.joinToString("  ·  "),
                                    style = Type.Small.copy(fontSize = 11.sp), maxLines = 1,
                                )
                            }
                            if (isThis) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(end = 8.dp)) {
                                GlyphIcon(Glyph.CHECK, Color(0xFF4ADE80), Modifier.size(14.dp))
                                BasicText("Installed", style = Type.Small.copy(color = Color(0xFF4ADE80)))
                            } else XenionButton(
                                if (vm.modBusy == h.id) "…" else if (installedFile != null) "Switch" else "Install",
                                size = ButtonSize.SM, enableParticles = false, enabled = vm.modBusy == null,
                            ) { vm.installMods(listOf(h.id), h.id, h.title, pinned = v, meta = h) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(text: String) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        BasicText(text, style = Type.Small.copy(fontSize = 11.sp, color = Xc.Text.copy(alpha = 0.85f)))
    }
}

/** release = ไม่แสดงป้าย, beta/alpha = ป้ายสีส้ม */
@Composable
private fun TypeTag(type: String) {
    if (type == "release" || type.isEmpty()) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0x334ADE80)).padding(horizontal = 7.dp, vertical = 1.dp)) {
            BasicText("Release", style = Type.Small.copy(fontSize = 10.sp, color = Color(0xFF86EFAC)))
        }
        return
    }
    Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0x33F59E0B)).padding(horizontal = 7.dp, vertical = 1.dp)) {
        BasicText(type.replaceFirstChar { it.uppercase() }, style = Type.Small.copy(fontSize = 10.sp, color = Color(0xFFFCD34D)))
    }
}

/** 1234567 → "1.2M" */
internal fun shortCount(n: Long): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
    n >= 1_000 -> "%.1fK".format(n / 1_000.0)
    else -> n.toString()
}.replace(".0M", "M").replace(".0K", "K")

/** "Fabric 1.21.11 · My mods ▾": which game and mod set this page works on. Tap to change. */
@Composable
private fun TargetChip(vm: LauncherViewModel, onClick: () -> Unit) {
    val t = vm.currentModTarget()
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Surf.Border, RoundedCornerShape(50))
            .pressable(onClick = onClick)
            .semantics { contentDescription = "Mods for ${t?.label ?: vm.version.id}. Change game" }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FabricPill()
        BasicText(t?.label ?: vm.version.id, style = Type.Small.copy(color = Xc.Text, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
        BasicText("▾", style = Type.Small.copy(color = Xc.Muted))
    }
}

/** Every game and mod set; picking one points the Mods page, and Play, at it. */
@Composable
private fun TargetSheet(vm: LauncherViewModel, onClose: () -> Unit) {
    val targets = vm.modTargets()
    val cur = vm.currentModTarget()
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(16.dp)
                .background(Xc.Panel, RoundedCornerShape(16.dp)).border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(16.dp))
                .clickable(remember { MutableInteractionSource() }, indication = null) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicText("Which game?", style = Type.Label.copy(fontSize = 16.sp))
            BasicText("Mods you add or remove go to this one. Play opens it too.", style = Type.Small)
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.groupBy { it.gameVersion }.forEach { (gv, list) ->
                    BasicText("Fabric $gv", style = Type.Small.copy(color = Xc.Muted, fontSize = 12.sp), modifier = Modifier.padding(top = 6.dp))
                    list.forEach { t ->
                        val on = t == cur
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).glassChip(12.dp, selected = on)
                                .pressable(role = Role.RadioButton) { vm.pickModTarget(t); onClose() }
                                .semantics { stateDescription = if (on) "Selected" else "Not selected" }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BasicText(t.title, style = Type.Body.copy(fontSize = 14.sp, color = Xc.Text), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            BasicText(if (t.own) "Your mods" else "Modpack", style = Type.Small.copy(fontSize = 12.sp, color = Xc.Muted))
                            if (on) GlyphIcon(Glyph.CHECK, Xc.Accent, Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

/** One small line under a mod: what the mod check found. */
@Composable
private fun ModVerdictBadge(v: com.xenoorigin.xenion.mods.ModGuard.Verdict) {
    val (text, color) = when (v) {
        com.xenoorigin.xenion.mods.ModGuard.Verdict.VERIFIED -> "✓ Same file as on Modrinth, no malware signs" to Xc.Accent
        com.xenoorigin.xenion.mods.ModGuard.Verdict.CLEAN -> "Not on Modrinth · no malware signs found" to Xc.Muted
        com.xenoorigin.xenion.mods.ModGuard.Verdict.ALLOWED -> "Not on Modrinth · you chose to keep it" to Xc.Muted
        com.xenoorigin.xenion.mods.ModGuard.Verdict.SUSPICIOUS -> "Not on Modrinth · does unusual things, check where it came from" to Color(0xFFFFD166)
        com.xenoorigin.xenion.mods.ModGuard.Verdict.DANGEROUS -> "Matches known malware" to Color(0xFFFF6B6B)
    }
    BasicText(text, style = Type.Small.copy(fontSize = 11.sp, color = color), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
