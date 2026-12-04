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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** ม็อดของ Fabric: เพิ่มไฟล์ .jar จากเครื่อง เปิด/ปิด หรือเอาออก (ทุกเวอร์ชัน Fabric ใช้โฟลเดอร์ mods เดียวกัน) */
@Composable
fun ModsPage(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    var mods by remember { mutableStateOf<List<ModFile>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var confirmRemove by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(rev) { mods = withContext(Dispatchers.IO) { Mods.list(vm.gameDir) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val (added, skipped) = withContext(Dispatchers.IO) {
                var ok = 0; var bad = 0
                val dir = Mods.dir(vm.gameDir).apply { mkdirs() }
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText("${mods.count { it.enabled }} on · ${mods.size} mods", style = Type.Body.copy(fontSize = 17.sp))
                BasicText(
                    status.ifEmpty {
                        if (hasFabric) "Mods load when you play a Fabric version. Pick ones made for Fabric and your game version."
                        else "Install Fabric first: Versions → an installed version → + Fabric."
                    },
                    style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (!hasFabric) SmallButton("Versions", primary = false) { vm.tab = Tab.PROFILES }
            SmallButton("Add mods", primary = true) { picker.launch(arrayOf("application/java-archive", "application/octet-stream", "application/zip")) }
        }
        Divider()
        if (mods.isEmpty()) BasicText("No mods yet. Tap Add mods and choose .jar files you downloaded.", style = Type.Small)
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(mods, key = { it.file.name }) { m ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = if (m.enabled) 0.08f else 0.04f))
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        BasicText(m.name, style = Type.Mono.copy(fontSize = 15.sp, color = if (m.enabled) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(if (m.enabled) "on" else "off", style = Type.Small)
                    }
                    val confirming = confirmRemove == m.file
                    SmallButton(if (confirming) "Tap to remove" else "Remove", primary = false) {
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
}

@Composable
private fun SmallButton(label: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(48.dp).clip(RoundedCornerShape(16.dp)).background(if (primary) Xc.Text else Color.White.copy(alpha = 0.1f))
            .pressable { onClick() }.padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Body.copy(color = if (primary) Xc.Ground else Xc.Text)) }
}
