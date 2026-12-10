package com.xenoorigin.xenion.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

private val Good = Color(0xFF4ADE80)
private val Bad = Color(0xFFFF9C9C)
private val Warn = Color(0xFFFFD27A)

/** Texture packs, Shaders or Modpacks: what you have, and more from Modrinth. */
@Composable
fun PacksPage(vm: LauncherViewModel, kind: PackKind) {
    val m = vm.packs
    var browse by rememberSaveable(kind) { mutableStateOf(false) }
    LaunchedEffect(kind) { m.status = ""; m.query = "" }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SegTabs(listOf("Installed", "Get more"), if (browse) "Get more" else "Installed") { browse = it == "Get more" }
            BasicText(
                m.status.ifEmpty { kind.hint },
                Modifier.weight(1f),
                style = Type.Small.copy(color = when { m.status.startsWith("Couldn't") -> Bad; m.status.isNotEmpty() -> Xc.Accent; else -> Xc.Muted }),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (browse) GetPacks(vm, kind) else when (kind) {
            PackKind.MODPACK -> InstalledModpacks(vm) { browse = true }
            else -> InstalledPacks(vm, kind) { browse = true }
        }
    }
}

private val PackKind.hint get() = when (this) {
    PackKind.RESOURCE -> "Texture packs change how blocks and items look."
    PackKind.SHADER -> "Shaders add light, shadows and water. They need Iris."
    PackKind.MODPACK -> "A modpack is a ready-made set of mods. Yours stay safe."
}

private val PackKind.noun get() = when (this) {
    PackKind.RESOURCE -> "texture pack"
    PackKind.SHADER -> "shader"
    PackKind.MODPACK -> "modpack"
}

/** Texture packs (switches) and shaders (pick one). */
@Composable
private fun InstalledPacks(vm: LauncherViewModel, kind: PackKind, onBrowse: () -> Unit) {
    val m = vm.packs
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<PackItem>>(emptyList()) }
    var confirmRemove by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(kind, m.rev) { items = withContext(Dispatchers.IO) { m.list(kind) } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val (ok, bad) = withContext(Dispatchers.IO) {
                var ok = 0; var bad = 0
                val dir = m.folder(kind).apply { mkdirs() }
                for (u in uris) {
                    val name = ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    val safe = Packs.safeName(name, ".zip")
                    if (safe == null) { bad++; continue }
                    val tmp = File(dir, "$safe.part")
                    val copied = runCatching {
                        ctx.contentResolver.openInputStream(u)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                        tmp.renameTo(File(dir, safe))
                    }.getOrDefault(false)
                    if (copied) ok++ else { tmp.delete(); bad++ }
                }
                ok to bad
            }
            m.status = buildString {
                if (ok > 0) append("Added $ok ${kind.noun}${if (ok > 1) "s" else ""}. ")
                if (bad > 0) append("Skipped $bad file${if (bad > 1) "s" else ""} that weren't .zip.")
            }.trim()
            m.changed()
        }
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (kind == PackKind.SHADER) item(key = "iris") { IrisCard(vm) }
        item(key = "head") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BasicText(
                    if (kind == PackKind.RESOURCE) "${items.count { it.active }} on · ${items.size} packs" else "${items.size} shaders",
                    Modifier.weight(1f), style = Type.Label.copy(fontSize = 16.sp),
                )
                XenionButton("Add .zip", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                    picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }
            }
        }
        if (kind == PackKind.SHADER) item(key = "off") {
            val none = items.none { it.active }
            ChoiceRow(none, "Off", "Play without shaders", null) { m.pickShader(null) }
        }
        if (items.isEmpty()) item(key = "empty") {
            Column(Modifier.fillMaxWidth().glassChip(12.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText("No ${kind.noun}s yet", style = Type.Label)
                BasicText("Find one on Modrinth, or add a .zip you downloaded.", style = Type.Small)
                XenionButton("Get ${kind.noun}s", size = ButtonSize.SM, enableParticles = false, onClick = onBrowse)
            }
        }
        items(items, key = { it.file }) { p ->
            val confirming = confirmRemove == p.file
            val remove: () -> Unit = {
                if (!confirming) confirmRemove = p.file else { confirmRemove = null; m.remove(p) }
            }
            if (kind == PackKind.RESOURCE) Row(
                Modifier.fillMaxWidth().glassChip(12.dp).padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ModIcon(p.iconUrl, 40.dp)
                Column(Modifier.weight(1f)) {
                    BasicText(p.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (p.active) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText((if (p.active) "On" else "Off") + "  ·  ${p.file}", style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RemoveButton(confirming, remove)
                XSwitch(p.active) { on -> m.toggleResource(p, on) }
            } else ChoiceRow(p.active, p.title, p.file, p.iconUrl, trailing = { RemoveButton(confirming, remove) }) { m.pickShader(p.file) }
        }
        if (kind == PackKind.RESOURCE && items.isNotEmpty()) item(key = "foot") {
            BasicText("The last pack you turn on goes on top.", style = Type.Small)
        }
    }
}

@Composable
private fun RemoveButton(confirming: Boolean, onClick: () -> Unit) =
    XenionButton(if (confirming) "Tap to remove" else "Remove", variant = if (confirming) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, onClick = onClick)

/** Shaders need Iris: says whether it's there, and installs it. */
@Composable
private fun IrisCard(vm: LauncherViewModel) {
    val m = vm.packs
    val ok = m.irisInstalled()
    Column(Modifier.fillMaxWidth().glassChip(12.dp, selected = !ok).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlyphIcon(if (ok) Glyph.CHECK else Glyph.INFO, if (ok) Good else Xc.Accent, Modifier.size(18.dp))
            Column(Modifier.weight(1f)) {
                BasicText(if (ok) "Iris is installed" else "Shaders need Iris", style = Type.Label.copy(fontSize = 15.sp))
                BasicText(
                    if (ok) "Turn shaders on or off here, or in the game: Options → Video → Shader Packs."
                    else "Iris (with Sodium) loads shaders. It's a mod from Modrinth.",
                    style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (!ok) XenionButton(if (m.busy == "iris") "Installing…" else "Install Iris", size = ButtonSize.SM, enableParticles = false, enabled = m.busy == null) { m.installIris() }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlyphIcon(Glyph.INFO, Warn, Modifier.size(14.dp))
            BasicText("Shaders are heavy on phones: expect lower FPS, and some may not work on every GPU.", style = Type.Small.copy(color = Warn))
        }
    }
}

/** A row you pick one of (shaders, modpacks). */
@Composable
private fun ChoiceRow(
    on: Boolean, title: String, sub: String, iconUrl: String?,
    trailing: @Composable () -> Unit = {}, icon: (@Composable () -> Unit)? = null, onPick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().glassChip(12.dp, selected = on)
            .pressable(role = Role.RadioButton, onClick = onPick)
            .semantics { stateDescription = if (on) "Selected" else "Not selected" }
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Radio(on)
        when {
            icon != null -> icon()
            iconUrl != null || title != "Off" -> ModIcon(iconUrl, 40.dp)
        }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            BasicText(title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) Xc.Text else Xc.Text.copy(alpha = 0.85f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(sub, style = Type.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
private fun Radio(on: Boolean) {
    val ring by animateColorAsState(if (on) Xc.Accent else Xc.Muted, label = "radio")
    Box(Modifier.size(22.dp).border(2.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(Xc.Accent))
    }
}

/** "My mods" or one of the modpacks. */
@Composable
private fun InstalledModpacks(vm: LauncherViewModel, onBrowse: () -> Unit) {
    val m = vm.packs
    val gv = vm.modGameVersion()
    val active = m.activeSet()
    val packs = m.modpacks()
    var confirmRemove by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "head") {
            BasicText("Play with", style = Type.Label.copy(fontSize = 16.sp))
        }
        item(key = "mine") {
            ChoiceRow(active == gv, "My mods", "The mods in the Mods tab", null, icon = {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.MODS, Xc.Text, Modifier.size(20.dp))
                }
            }) { gv?.let { m.useSet(it) } }
        }
        items(packs, key = { it.key }) { p ->
            val confirming = confirmRemove == p.key
            ChoiceRow(active == p.key, p.title, "Modpack · its own mods and settings", p.iconUrl, trailing = {
                RemoveButton(confirming) { if (!confirming) confirmRemove = p.key else { confirmRemove = null; m.removeModpack(p) } }
            }) { m.useSet(p.key) }
        }
        if (packs.isEmpty()) item(key = "empty") {
            Column(Modifier.fillMaxWidth().glassChip(12.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BasicText("No modpacks yet", style = Type.Label)
                BasicText("A modpack installs many mods at once, in its own set. Your own mods stay as they are.", style = Type.Small)
                XenionButton("Get modpacks", size = ButtonSize.SM, enableParticles = false, onClick = onBrowse)
            }
        }
        item(key = "foot") {
            BasicText("Big modpacks can be slow on phones. Aqualis Client is added to every set.", style = Type.Small)
        }
    }
}

/** Search Modrinth for this kind. */
@Composable
private fun GetPacks(vm: LauncherViewModel, kind: PackKind) {
    val m = vm.packs
    val gv = MainVersion.GAME
    LaunchedEffect(kind) { if (m.hitsKind != kind || m.hits.isEmpty()) m.search(kind) }
    val hits = if (m.hitsKind == kind) m.hits else emptyList()
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (kind == PackKind.SHADER) item(key = "iris") { IrisCard(vm) }
        item(key = "search") {
            Row(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.25f))
                    .border(1.dp, Surf.Border, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(18.dp))
                BasicTextField(
                    m.query, { m.query = it.take(60); m.status = ""; m.search(kind, debounce = true) },
                    singleLine = true,
                    textStyle = Type.Body.copy(fontSize = 15.sp),
                    cursorBrush = SolidColor(Xc.Accent),
                    modifier = Modifier.weight(1f).semantics { contentDescription = "Search ${kind.noun}s" },
                    decorationBox = { inner ->
                        if (m.query.isEmpty()) BasicText("Search ${kind.noun}s" + if (kind == PackKind.SHADER) "" else " for $gv", style = Type.Body.copy(fontSize = 15.sp, color = Xc.Muted))
                        inner()
                    },
                )
                if (m.query.isNotEmpty()) Box(Modifier.size(32.dp).clip(CircleShape).pressable { m.query = ""; m.search(kind) }.semantics { contentDescription = "Clear search" }, contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(14.dp))
                }
            }
        }
        item(key = "state") {
            BasicText(
                when {
                    m.error != null -> m.error!!
                    m.searching -> "Searching Modrinth…"
                    m.query.isBlank() -> "Popular ${kind.noun}s on Modrinth"
                    hits.isEmpty() -> "Nothing found for \"${m.query.trim()}\"."
                    else -> "${hits.size} results"
                },
                style = Type.Small.copy(color = if (m.error != null) Bad else Xc.Muted),
            )
        }
        items(hits, key = { it.id }) { h ->
            val installed = m.isInstalled(kind, h.id)
            Row(
                Modifier.fillMaxWidth().glassChip(12.dp).padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModIcon(h.iconUrl, 48.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    BasicText(h.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText("by ${h.author}  ·  ${shortCount(h.downloads)} downloads", style = Type.Small.copy(fontSize = 11.sp), maxLines = 1)
                    BasicText(h.description, style = Type.Small.copy(color = Xc.Text.copy(alpha = 0.75f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (installed) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    GlyphIcon(Glyph.CHECK, Good, Modifier.size(14.dp))
                    BasicText("Installed", style = Type.Small.copy(color = Good))
                } else XenionButton(if (m.busy == h.id) "Installing…" else "Install", size = ButtonSize.SM, enableParticles = false, enabled = m.busy == null) { m.install(kind, h) }
            }
        }
    }
}
