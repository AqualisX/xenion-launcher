package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.XenionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** เวอร์ชันที่ Fenix รองรับตอนนี้ (ทดสอบบนมือถือแล้ว) */
object MainVersion {
    /** The picture on a version's card until Mojang's own is there (see [VersionPicture]): one of our islands. */
    fun art(v: GameVersion) = when (v.id) {
        "26.4.1" -> R.drawable.world_pines_night
        "26.3" -> R.drawable.world_autumn_sunset
        "26.2" -> R.drawable.world_oasis_day
        else -> R.drawable.world_meadow_day
    }
}

/**
 * The picture Mojang made for the update, loaded once and then kept on the phone. Until it is there, or without
 * internet, one of our islands stands in its place. In a tall card the picture can take only the upper [share], so that more
 * of it is seen; below, it goes on as if mirrored in water, for words to stand on.
 */
@Composable
internal fun VersionPicture(v: GameVersion, modifier: Modifier, share: Float = 1f, side: Int = ModCovers.FULL) {
    val ctx = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val art = v.art
    val pic by androidx.compose.runtime.produceState(art?.let { ModCovers.cached(it.url, side) }?.asImageBitmap(), art) {
        if (value == null && art != null) value = withContext(Dispatchers.IO) { ModCovers.load(art.url, ctx, side) }?.asImageBitmap()
    }
    val there by animateFloatAsState(if (pic != null) 1f else 0f, tween(260), label = "art")
    Box(modifier.clipToBounds()) {
        if (there < 1f) ArtImage(MainVersion.art(v), Modifier.fillMaxSize())
        val p = pic
        if (p != null && art != null) Canvas(Modifier.fillMaxSize()) {
            val high = size.height * share; val (at, part) = artWindow(art, p.width, p.height, size.width / high)
            fun draw() = drawImage(p, at, part, dstSize = IntSize(size.width.roundToInt(), high.roundToInt()), alpha = there, filterQuality = FilterQuality.Medium)
            draw(); if (share < 1f) scale(1f, -1f, Offset(0f, high.roundToInt().toFloat())) { draw() }
        }
    }
}

/** The biggest part of a [w] x [h] picture that has the shape [aspect] and keeps to what [art] wants shown. */
internal fun artWindow(art: VersionArt, w: Int, h: Int, aspect: Float): Pair<IntOffset, IntSize> {
    val band = h * (art.bottom - art.top)
    val high = minOf(band, w / aspect); val wide = minOf(high * aspect, w.toFloat())
    val x = (w * art.x - wide / 2f).coerceIn(0f, w - wide); val y = h * art.top + (band * art.y - high / 2f).coerceIn(0f, band - high)
    return IntOffset(x.toInt(), y.toInt()) to IntSize(wide.toInt().coerceAtLeast(1), high.toInt().coerceAtLeast(1))
}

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

/** A version still being tested. */
@Composable
fun TestPill(modifier: Modifier = Modifier) =
    Pill("Testing", Color(0xFFFFB26B), modifier) { GlyphIcon(Glyph.INFO, Color(0xFFFFB26B), Modifier.size(12.dp)) }

/** Pick which worlds go in, then where the .zip goes. Mods, mod settings and packs always go. */
@Composable
internal fun ExportDialog(vm: LauncherViewModel, v: GameVersion, close: () -> Unit) {
    var worlds by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<List<GameExport.World>?>(null) }
    var picked by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptySet<String>()) }
    var parts by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(SettingsBundle.Part.entries.toSet()) }
    androidx.compose.runtime.LaunchedEffect(v.id) { worlds = vm.exportWorlds(v) }
    val save = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportGame(uri, v, picked, parts)
        close()
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = close) {
        val shape = soft(18.dp)
        val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp
        Column(
            Modifier.width(460.dp).heightIn(max = maxH).clip(shape).background(Xc.Panel).border(1.dp, Xc.faint(0.12f), shape).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Export Minecraft ${v.id}", style = Type.Label.copy(fontSize = 17.sp))
            BasicText(
                "Makes a .zip you can import in Fenix or another launcher. Your mods, mod settings, resource packs and shaders go in. " +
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
                    save.launch("Fenix-${v.id}-${java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())}.zip")
                }
            }
        }
    }
}

private val SETTING_PARTS = listOf(
    SettingsBundle.Part.CONTROLS to "Game buttons (layout, keys and look)",
    SettingsBundle.Part.CLIENT to "Fenix Client (tools, HUD, waypoints)",
    SettingsBundle.Part.LAUNCHER to "Launcher settings (theme, memory, graphics)",
)

/** After importing a game made with Export: pick which of its settings to use here. */
@Composable
fun ImportedSettingsDialog(vm: LauncherViewModel) {
    val p = vm.pendingSettings ?: return
    var chosen by androidx.compose.runtime.remember(p) { androidx.compose.runtime.mutableStateOf(p.parts) }
    androidx.compose.ui.window.Dialog(onDismissRequest = { vm.dismissImportedSettings() }) {
        val shape = soft(18.dp)
        Column(
            Modifier.width(460.dp).clip(shape).background(Xc.Panel).border(1.dp, Xc.faint(0.12f), shape).padding(20.dp),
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
    val shape = soft(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = if (on) 0.10f else 0.04f))
            .border(1.dp, if (on) Xc.Accent else Xc.faint(0.08f), shape)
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

internal fun sizeText(b: Long): String = when {
    b >= 1L shl 30 -> String.format(java.util.Locale.US, "%.1f GB", b / 1073741824.0)
    b >= 1L shl 20 -> String.format(java.util.Locale.US, "%.0f MB", b / 1048576.0)
    else -> "${(b / 1024).coerceAtLeast(1)} KB"
}
