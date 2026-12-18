package com.xenoorigin.xenion.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.XenionButton

/** เวอร์ชันที่ Aqualis รองรับตอนนี้ (ทดสอบบนมือถือแล้ว) */
object MainVersion {
    /** The picture on a version's card. */
    fun art(v: GameVersion) = when (v.id) {
        "26.3" -> R.drawable.version_wilderness_bound
        else -> R.drawable.version_mounts_of_mayhem
    }
}

private val TestedGreen = Color(0xFF4ADE80)

/** ไอคอน loader Fabric (จาก Modrinth) */
@Composable
fun FabricIcon(size: Dp, tint: Color = Color.White, modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.ic_loader_fabric), null, modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

/** ป้ายเม็ดยา: ไอคอน + ข้อความ บนพื้นโปร่ง */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.clip(shape).background(Color.Black.copy(alpha = 0.35f)).background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), shape).padding(start = 7.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        icon()
        BasicText(text, style = Type.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White))
    }
}

@Composable
fun FabricPill(modifier: Modifier = Modifier) =
    Pill("Fabric", Color(0xFFDBD0B4), modifier) { FabricIcon(13.dp, Color(0xFFF1E9D2)) }

@Composable
fun TestedPill(modifier: Modifier = Modifier) =
    Pill("Tested", TestedGreen, modifier) { GlyphIcon(Glyph.CHECK, TestedGreen, Modifier.size(12.dp)) }

/** A version still being tested (only shown with Test versions on). */
@Composable
fun TestPill(modifier: Modifier = Modifier) =
    Pill("Test", Color(0xFFFFB26B), modifier) { GlyphIcon(Glyph.INFO, Color(0xFFFFB26B), Modifier.size(12.dp)) }

/**
 * การ์ดเวอร์ชันหลัก: ภาพอัปเดต + ชื่อ + ป้าย Tested/Fabric; แบบเต็มมีปุ่มติดตั้งและแถบความคืบหน้า
 * compact = การ์ดเล็กบนหน้า Home (แตะเพื่อไปหน้า Versions)
 */
@Composable
fun MainVersionCard(vm: LauncherViewModel, compact: Boolean, modifier: Modifier = Modifier, v: GameVersion = vm.version) {
    val p = vm.profileFor(v)
    val installing = p.state == InstallState.INSTALLING
    val ready = p.state == InstallState.INSTALLED
    val shape = RoundedCornerShape(if (compact) 18.dp else 22.dp)
    var exporting by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(
        modifier.clip(shape).background(Color.White.copy(alpha = 0.05f)).border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            .then(if (compact) Modifier.pressable { vm.tab = Tab.PROFILES } else Modifier)
            .semantics { contentDescription = "Minecraft ${v.id}, ${v.name}, Fabric, " + if (v.test) "test version" else "tested" },
    ) {
        Box(Modifier.fillMaxWidth().height(if (compact) 96.dp else 190.dp)) {
            Image(painterResource(MainVersion.art(v)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color(0xE6050A17))))
            Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (v.test) TestPill() else TestedPill(); FabricPill()
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
                BasicText(
                    v.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = Type.Title.copy(fontSize = if (compact) 17.sp else 24.sp, color = Color.White),
                )
                BasicText(
                    "Minecraft ${v.id}" + if (compact) "" else "  ·  Released ${v.released}",
                    style = Type.Small.copy(color = Color.White.copy(alpha = 0.78f)),
                )
            }
        }
        val status = when {
            installing -> vm.progress?.label ?: "Installing…"
            ready -> "Installed and ready to play"
            else -> "Not installed yet"
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ready) GlyphIcon(Glyph.CHECK, TestedGreen, Modifier.size(14.dp))
                BasicText(status, Modifier.weight(1f), style = Type.Body.copy(color = if (ready) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!compact && ready) XenionButton("Export", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = vm.exportStatus == null && !vm.launching) { exporting = true }
                if (!compact) when {
                    ready -> XenionButton("Play", variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false) { vm.selectGame(v); vm.tab = Tab.HOME; vm.play() }
                    !installing -> XenionButton("Install", variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false, enabled = vm.installingId == null) { vm.selectGame(v); vm.installMain(v) }
                }
            }
            if (installing) ExpBar(vm.progress?.fraction)
            if (!compact) vm.exportStatus?.let { BasicText(it, style = Type.Small.copy(color = Xc.Text), modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }) }
        }
    }
    if (exporting) ExportDialog(vm, v) { exporting = false }
}

/** Pick which worlds go in, then where the .zip goes. Mods, mod settings and packs always go. */
@Composable
private fun ExportDialog(vm: LauncherViewModel, v: GameVersion, close: () -> Unit) {
    var worlds by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<List<GameExport.World>?>(null) }
    var picked by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptySet<String>()) }
    var parts by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(SettingsBundle.Part.entries.toSet()) }
    androidx.compose.runtime.LaunchedEffect(v.id) { worlds = vm.exportWorlds(v) }
    val save = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportGame(uri, v, picked, parts)
        close()
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = close) {
        val shape = RoundedCornerShape(18.dp)
        val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp
        Column(
            Modifier.width(460.dp).heightIn(max = maxH).clip(shape).background(Xc.Panel).border(1.dp, Color.White.copy(alpha = 0.12f), shape).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Export Minecraft ${v.id}", style = Type.Label.copy(fontSize = 17.sp))
            BasicText(
                "Makes a .zip you can import in Aqualis Test or another launcher. Your mods, mod settings, resource packs and shaders go in. " +
                    "Pick the worlds and settings to bring. Your account and coins never go in.",
                style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp),
            )
            val list = worlds
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText("SETTINGS", style = Type.Small.copy(fontSize = 11.sp, color = Xc.Muted, letterSpacing = 1.sp))
                SETTING_PARTS.forEach { (part, label) ->
                    val on = part in parts
                    WorldRow(label, null, on) { parts = if (on) parts - part else parts + part }
                }
                BasicText("WORLDS", Modifier.padding(top = 6.dp), style = Type.Small.copy(fontSize = 11.sp, color = Xc.Muted, letterSpacing = 1.sp))
                when {
                    list == null -> BasicText("Looking for worlds…", style = Type.Small.copy(color = Xc.Muted))
                    list.isEmpty() -> BasicText("No worlds in this game yet.", style = Type.Small.copy(color = Xc.Muted))
                    else -> {
                        val all = picked.size == list.size
                        WorldRow(if (all) "Clear all" else "Pick all", null, all) { picked = if (all) emptySet() else list.map { it.name }.toSet() }
                        list.forEach { w ->
                            val on = w.name in picked
                            WorldRow(w.name, sizeText(w.bytes), on) { picked = if (on) picked - w.name else picked + w.name }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                XenionButton("Cancel", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
                XenionButton("Save .zip", variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false, enabled = list != null) {
                    save.launch("Aqualis-${v.id}-${java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())}.zip")
                }
            }
        }
    }
}

private val SETTING_PARTS = listOf(
    SettingsBundle.Part.CONTROLS to "Game buttons (layout, keys and look)",
    SettingsBundle.Part.CLIENT to "Aqualis Client (tools, HUD, waypoints)",
    SettingsBundle.Part.LAUNCHER to "Launcher settings (theme, memory, graphics)",
)

/** After importing a game made with Export: pick which of its settings to use here. */
@Composable
fun ImportedSettingsDialog(vm: LauncherViewModel) {
    val p = vm.pendingSettings ?: return
    var chosen by androidx.compose.runtime.remember(p) { androidx.compose.runtime.mutableStateOf(p.parts) }
    androidx.compose.ui.window.Dialog(onDismissRequest = { vm.dismissImportedSettings() }) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.width(460.dp).clip(shape).background(Xc.Panel).border(1.dp, Color.White.copy(alpha = 0.12f), shape).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Use its settings too?", style = Type.Label.copy(fontSize = 17.sp))
            BasicText(
                "This game came with settings. Pick the ones to use on this phone. What they replace is saved in a backup first.",
                style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp),
            )
            SETTING_PARTS.filter { it.first in p.parts }.forEach { (part, label) ->
                val on = part in chosen
                WorldRow(label, null, on) { chosen = if (on) chosen - part else chosen + part }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                XenionButton("Keep mine", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { vm.dismissImportedSettings() }
                XenionButton("Use picked", variant = ButtonVariant.EMERALD, size = ButtonSize.SM, enableParticles = false, enabled = chosen.isNotEmpty()) {
                    vm.applyImportedSettings(chosen)
                }
            }
        }
    }
}

@Composable
private fun WorldRow(name: String, size: String?, on: Boolean, toggle: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = if (on) 0.10f else 0.04f))
            .border(1.dp, if (on) Xc.Accent else Color.White.copy(alpha = 0.08f), shape)
            .pressable(role = androidx.compose.ui.semantics.Role.Checkbox) { toggle() }
            .semantics { stateDescription = if (on) "Picked" else "Not picked" }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(if (on) Xc.Accent else Color.Transparent).border(1.5.dp, if (on) Xc.Accent else Xc.Muted, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
            if (on) GlyphIcon(Glyph.CHECK, Color.Black, Modifier.size(12.dp))
        }
        BasicText(name, Modifier.weight(1f), style = Type.Body.copy(color = Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (size != null) BasicText(size, style = Type.Small.copy(color = Xc.Muted))
    }
}

private fun sizeText(b: Long): String = when {
    b >= 1L shl 30 -> String.format(java.util.Locale.US, "%.1f GB", b / 1073741824.0)
    b >= 1L shl 20 -> String.format(java.util.Locale.US, "%.0f MB", b / 1048576.0)
    else -> "${(b / 1024).coerceAtLeast(1)} KB"
}

/** หน้า Versions: ตอนนี้มีแค่ Fabric 1.21.11 */
@Composable
fun VersionsPage(vm: LauncherViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 620.dp
        val cardW = if (wide) (maxWidth * 0.48f).coerceAtMost(440.dp) else maxWidth * 0.86f
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            vm.testVersions.let { } // re-draw when Test versions is switched
            // the games side by side; slide sideways for more
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val games = GameVersions.offered(vm.testVersions)
                games.forEachIndexed { i, gv ->
                    Box(Modifier.width(cardW).staggerIn(i)) { MainVersionCard(vm, compact = false, Modifier.fillMaxWidth(), v = gv) }
                }
                if (wide) Box(Modifier.width(cardW * 0.62f).staggerIn(games.size)) { AboutVersions(tall = true) }
            }
            if (!wide) AboutVersions()
            ImportGame(vm)
            ImportedSettingsDialog(vm)
        }
    }
}

@Composable
private fun AboutVersions(tall: Boolean = false) {
    val shape = RoundedCornerShape(if (tall) 20.dp else 14.dp)
    val body = "Aqualis is tuned for Minecraft ${GameVersions.DEFAULT.id} with Fabric, so mods and the in-game tools work out of the box. " +
        "Install downloads the game from Mojang, then Java and the Fabric loader, in one go."
    if (tall) Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.035f)).border(1.dp, Color.White.copy(alpha = 0.06f), shape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlyphIcon(Glyph.INFO, Xc.Accent, Modifier.size(22.dp))
        BasicText("One version, done well", style = Type.Label.copy(fontSize = 16.sp))
        BasicText(body, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp))
        BasicText("More versions come after we test them on phones.", style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp, color = Xc.Accent))
    } else Row(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.035f)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlyphIcon(Glyph.INFO, Xc.Accent, Modifier.size(18.dp))
        BasicText("$body More versions come after we test them on phones.", style = Type.Small.copy(fontSize = 12.sp, lineHeight = 17.sp), modifier = Modifier.weight(1f))
    }
}

/** Bring a game in from another launcher: its mods become a mod set of their own, worlds and packs come along. */
@Composable
private fun ImportGame(vm: LauncherViewModel) {
    val folder = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.importGame(uri, tree = true)
    }
    val file = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importGame(uri, tree = false)
    }
    val shape = RoundedCornerShape(14.dp)
    val busy = vm.importStatus
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.035f)).border(1.dp, Color.White.copy(alpha = 0.06f), shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlyphIcon(Glyph.DOWNLOAD, Xc.Accent, Modifier.size(20.dp))
            BasicText("Import a game", style = Type.Label.copy(fontSize = 16.sp))
        }
        BasicText(
            "Bring your game over from PojavLauncher, Amethyst, Zalith, FCL or any .minecraft folder. Its mods become their own set, " +
                "and its worlds, resource packs, shaders and mod settings come too. Your own mods and options stay as they are.",
            style = Type.Small.copy(fontSize = 12.sp, lineHeight = 18.sp),
        )
        if (busy != null) {
            com.xenoorigin.xenion.ui.pixel.ExpBar(null)
            BasicText(busy, style = Type.Small.copy(color = Xc.Text), modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite })
        } else Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            XenionButton("Pick a folder", size = ButtonSize.SM, enableParticles = false, enabled = !vm.launching) { folder.launch(null) }
            XenionButton("Pick a .zip or .mrpack", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !vm.launching) {
                file.launch(arrayOf("application/zip", "application/x-modrinth-modpack+zip", "application/octet-stream"))
            }
        }
        BasicText(
            "Minecraft ${GameVersions.offered(vm.testVersions).joinToString(" or ") { it.id }} with Fabric only. CurseForge packs aren't supported. " +
                "Android 11 and newer don't let apps open Android/data, so if your launcher keeps the game there, export a .zip from it first. " +
                "From Aqualis, use Export on the game's card above.",
            style = Type.Small.copy(fontSize = 11.sp, lineHeight = 16.sp, color = Xc.Muted),
        )
    }
}
