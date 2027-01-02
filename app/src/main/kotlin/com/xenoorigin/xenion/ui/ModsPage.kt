package com.xenoorigin.xenion.ui

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.mods.ModGuard.Verdict
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Good get() = if (Xc.light) Color(0xFF1B7F45) else Color(0xFF6FCF8E)
private val Bad get() = if (Xc.light) Color(0xFFB92B2B) else Color(0xFFFF9C9C)
private val Warn get() = if (Xc.light) Color(0xFF8A5A00) else Color(0xFFFFD27A)

/**
 * Mods, texture packs, shaders and modpacks: a list on the left, and beside it everything about the one you
 * picked. Nothing on this page moves by itself. Installing or choosing a version asks its question on the right.
 */
@Composable
fun ModsPage(vm: LauncherViewModel, haze: GlassBackdrop) {
    Fetching(vm)
    Column(Modifier.fillMaxSize().padding(start = if (Xc.nav == NavPlace.SIDE) 0.dp else 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Parts(vm, haze)
            Row(Modifier.fillMaxHeight().glass(haze, 8.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                val room = vm.room
                Word("Get more", !room.yours) { room.yours = false; room.step = Showroom.Step.LIST }
                Word("Installed", room.yours) { room.yours = true; room.step = Showroom.Step.LIST }
            }
            Spacer(Modifier.weight(1f))
            ForGame(vm, haze)
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1.2f).fillMaxHeight().glass(haze, 12.dp).padding(horizontal = 8.dp)) { Shelves(vm) }
            if (vm.room.chosen != null || vm.room.step != Showroom.Step.LIST) Column(Modifier.weight(1f).fillMaxHeight().glass(haze, 12.dp)) {
                when (vm.room.step) {
                    Showroom.Step.LIST -> { val p = vm.room.chosen; if (p != null) androidx.compose.runtime.key(p.id) { About(vm, p) } }
                    Showroom.Step.VERSIONS -> Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Versions(vm) }
                    Showroom.Step.GAMES -> Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { WhichGame(vm) }
                }
            }
        }
    }
}

/** Reads what the player has and asks Modrinth for what there is to get. */
@Composable
private fun Fetching(vm: LauncherViewModel) {
    val room = vm.room; val h = room.hall
    LaunchedEffect(h, room.yours, vm.hallVersion()) { if (!room.yours) room.shelf.look() }
    LaunchedEffect(h, vm.modsRev, vm.hallGame?.id) { vm.readOwn(h) }
    // what happened is told until you go on to something else
    LaunchedEffect(h, room.yours, room.chosen?.id) { if (vm.working == null && vm.workedOn != room.chosen?.id) vm.workStatus = "" }
}

// ------------------------------------------------------------------------------------------------ over the list

/** Mods, Textures, Shaders, Packs. */
@Composable
private fun Parts(vm: LauncherViewModel, haze: GlassBackdrop) {
    val room = vm.room
    Row(Modifier.fillMaxHeight().glass(haze, 8.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Hall.entries.forEach { h -> Word(h.label, h == room.hall) { room.open(h) } }
    }
}

@Composable
private fun Word(text: String, on: Boolean, onClick: () -> Unit) =
    Box(Modifier.height(44.dp).pressable(role = Role.Tab, onClick = onClick).semantics { contentDescription = text + if (on) ", selected" else "" }, contentAlignment = Alignment.Center) {
        Box(Modifier.height(34.dp).clip(soft(11.dp)).background(if (on) Xc.aBase.copy(alpha = if (Xc.light) 0.16f else 0.42f) else Color.Transparent).padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
            BasicText(text, style = Type.Label.copy(fontSize = 14.sp, color = if (on) Xc.Text else Xc.Muted), maxLines = 1)
        }
    }

/** The game it is all for; tap to change it. */
@Composable
private fun ForGame(vm: LauncherViewModel, haze: GlassBackdrop) {
    val g = vm.hallGame ?: return; val room = vm.room
    Row(
        Modifier.fillMaxHeight().widthIn(max = 210.dp).glass(haze, 8.dp).pressable { room.asking = null; room.step = if (room.step == Showroom.Step.GAMES) Showroom.Step.LIST else Showroom.Step.GAMES }
            .semantics(mergeDescendants = true) { contentDescription = "For ${g.name}, Minecraft ${g.version.id}. Change game" }.padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PlanetPicture(g.planet, on = false, faded = false, Modifier.size(36.dp))
        Column(Modifier.weight(1f, fill = false)) {
            BasicText(g.name, style = Type.Label.copy(fontSize = 13.sp, lineHeight = 16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(g.version.id, style = Type.Small.copy(fontSize = 11.sp, lineHeight = 13.sp), maxLines = 1)
        }
        GlyphIcon(Glyph.UP, Xc.Muted, Modifier.size(12.dp).rotate(180f))
    }
}

// ------------------------------------------------------------------------------------------------ the list

@Composable
private fun ColumnScope.Shelves(vm: LauncherViewModel) {
    val room = vm.room; val shelf = room.shelf; val pieces = room.pieces
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!room.yours) SearchField(shelf, Modifier.weight(1f))
        else {
            val own = room.own(room.hall)
            val off = own.orEmpty().count { it.own?.on == false }
            BasicText(
                if (own == null) "Reading…" else "${own.size} ${room.hall.noun}${if (own.size == 1) "" else "s"}" + if (off > 0) " · $off off" else "",
                Modifier.weight(1f).padding(start = 8.dp), style = Type.Label.copy(fontSize = 14.sp), maxLines = 1,
            )
            if (room.hall != Hall.PACKS) AddFiles(vm, room.hall)
        }
    }
    // what happened to something that isn't the one on the right
    val told = vm.workStatus.takeIf { it.isNotEmpty() && (room.chosen == null || vm.workedOn != room.chosen?.id) }
    if (told != null) Say(told, if (told.startsWith("Couldn't")) Bad else Xc.Text)
    val list = remember(room.showing) { LazyListState(maxOf(0, room.at - 1)) }
    if (!room.yours) {
        val near by remember(list) { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 10 } }
        LaunchedEffect(near, pieces.size) { if (near && shelf.error == null) shelf.more() }
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, contentPadding = BELOW, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(pieces, key = { it.id }) { p -> Line(vm, p, p.id == room.chosen?.id) }
        item(key = "end") {
            when {
                room.yours -> if (pieces.isEmpty() && room.own(room.hall) != null) Say(if (vm.hallGame == null) "Get a Fenix Client game first." else "No ${room.hall.noun}s yet. Find some in Get more.", Xc.Muted)
                shelf.error != null -> Column(Modifier.padding(bottom = 8.dp)) {
                    Say(shelf.error!!, Bad)
                    XenionButton("Try again", Modifier.padding(start = 8.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { shelf.again() }
                }
                shelf.searching -> Say(if (pieces.isEmpty()) "Looking on Modrinth…" else "Loading more…", Xc.Muted)
                pieces.isEmpty() && shelf.list > 0 -> Say("Nothing found for “${shelf.query.trim()}”.", Xc.Muted)
            }
        }
    }
}

@Composable
private fun Say(text: String, colour: Color) = BasicText(text, Modifier.padding(horizontal = 8.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(fontSize = 13.sp, lineHeight = 18.sp, color = colour))

/** One row: what it is, and the one thing you most likely want to do with it. Tap it to read more. */
@Composable
private fun Line(vm: LauncherViewModel, p: Piece, on: Boolean) {
    val room = vm.room; val h = room.hall; val o = p.own; val mine = vm.working == p.id
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(soft(12.dp)).background(if (on) Xc.aBase.copy(alpha = if (Xc.light) 0.14f else 0.30f) else Xc.faint(0.045f))
            .then(if (on) Modifier.border(1.5.dp, Xc.Accent, soft(12.dp)) else Modifier)
            .pressable { room.pick(p) }.semantics { selected = on }.padding(start = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Mark(p)
        Column(Modifier.weight(1f)) {
            BasicText(p.title, style = Type.Label.copy(fontSize = 14.5.sp, color = if (o?.on == false) Xc.Muted else Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
            // ours is made by the app, so Modrinth never knows it
            val bad = o?.verdict == Verdict.DANGEROUS || o?.verdict == Verdict.SUSPICIOUS && !o.builtIn
            BasicText(
                if (bad) "Check this one" else if (o?.on == false) "Off" else p.by.ifEmpty { p.about }, style = Type.Small.copy(fontSize = 12.sp, color = if (bad) Warn else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            mine -> BasicText("Adding…", Modifier.padding(end = 8.dp), style = Type.Small.copy(fontSize = 13.sp, color = Xc.Text))
            o?.game != null -> {}
            o != null -> Box(Modifier.semantics { contentDescription = p.title }) { XSwitch(o.on) { room.pick(p); vm.switchOwn(h, p, it) } }
            room.has(h, p) -> Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                GlyphIcon(Glyph.CHECK, Good, Modifier.size(13.dp)); BasicText("Installed", style = Type.Small.copy(fontSize = 12.5.sp, color = Good), maxLines = 1)
            }
            else -> XenionButton("Install", variant = if (on) ButtonVariant.EMERALD else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = vm.working == null) { room.pick(p); vm.install(p) }
        }
    }
}

@Composable
private fun Mark(p: Piece) = when {
    p.bundle != null || p.own?.builtIn == true -> ModCover(Hall.MODS, p, Modifier.size(42.dp).clip(soft(10.dp)))
    else -> ModIcon(p.icon, 42.dp)
}

@Composable
private fun SearchField(shelf: Shelf, modifier: Modifier) {
    val keys = LocalFocusManager.current
    Row(modifier.fillMaxHeight().clip(soft(12.dp)).background(Xc.faint(0.07f)).border(1.dp, Xc.faint(0.10f), soft(12.dp)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(15.dp))
        BasicTextField(
            shelf.query, { shelf.query = it.take(60); shelf.look(typing = true) }, Modifier.weight(1f).semantics { contentDescription = "Search ${shelf.hall.noun}s" }, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = SolidColor(Xc.Accent), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keys.clearFocus() }),
            decorationBox = { inner -> if (shelf.query.isEmpty()) BasicText("Search ${shelf.hall.noun}s on Modrinth", style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted), maxLines = 1); inner() },
        )
        if (shelf.query.isNotEmpty()) Box(Modifier.size(44.dp).pressable { shelf.query = ""; shelf.look(); keys.clearFocus() }.semantics { contentDescription = "Clear search" }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(13.dp)) }
    }
}

@Composable
private fun AddFiles(vm: LauncherViewModel, h: Hall) {
    if (vm.hallGame == null || LocalActivityResultRegistryOwner.current == null) return
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) vm.addFiles(h, it) }
    XenionButton("Add files", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, icon = { GlyphIcon(Glyph.FOLDER, Xc.Text, Modifier.size(14.dp)) }) {
        picker.launch(if (h == Hall.MODS) arrayOf("application/java-archive", "application/octet-stream", "application/zip") else arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }
}

private fun verdict(v: Verdict): Pair<String, Color> = when (v) {
    Verdict.VERIFIED -> "Same file as on Modrinth, no malware signs." to Good
    Verdict.CLEAN -> "Not on Modrinth. No malware signs found." to Xc.Muted
    Verdict.ALLOWED -> "Not on Modrinth. You chose to keep it." to Xc.Muted
    Verdict.SUSPICIOUS -> "Not on Modrinth, and it does unusual things. Check where it came from." to Warn
    Verdict.DANGEROUS -> "Matches known malware." to Bad
}

// ------------------------------------------------------------------------------------------------ beside the list

/** The one big button; it lies still, like the rest of the page. */
@Composable
private fun RowScope.Main(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    XenionButton(text, Modifier.weight(1f).fillMaxHeight(), size = ButtonSize.MD, enableSheen = false, enableParticles = false, enabled = enabled, onClick = onClick)

/** Everything about the picked one: how it looks, what it is, and what to do with it. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.About(vm: LauncherViewModel, p: Piece) {
    val room = vm.room; val h = room.hall; val o = p.own; val ctx = LocalContext.current
    val have = o == null && room.has(h, p)
    val busy = vm.working != null; val mine = vm.working == p.id
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(3000); sure = false } }
    ModCover(h, p, Modifier.fillMaxWidth().weight(if (ModCovers.url(h, p) != null) 0.95f else 0.45f))
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 14.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText(p.title, style = Type.Title.copy(fontSize = 19.sp, lineHeight = 23.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (p.by.isNotEmpty()) BasicText(p.by, style = Type.Small.copy(fontSize = 12.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val told = vm.workStatus.takeIf { it.isNotEmpty() && vm.workedOn == p.id }
        if (told != null) BasicText(told, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(fontSize = 13.sp, lineHeight = 18.sp, color = if (told.startsWith("Couldn't")) Bad else Good))
        // ours comes with the app, so of course Modrinth doesn't have it
        if (o?.verdict != null && (!o.builtIn || o.verdict == Verdict.DANGEROUS)) verdict(o.verdict).let { (t, c) -> BasicText(t, style = Type.Small.copy(fontSize = 12.5.sp, lineHeight = 17.sp, color = c)) }
        val facts = listOfNotNull("Heavy on FPS".takeIf { h == Hall.SHADERS && p.hit != null }) +
            p.hit?.let { m -> listOfNotNull(if (m.follows > 0) "${shortCount(m.follows)} followers" else null, m.license.takeIf { it.isNotEmpty() && !it.startsWith("LicenseRef") }) + m.categories.take(3).map { c -> c.replaceFirstChar { it.uppercase() } } }.orEmpty()
        if (facts.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            facts.forEach { f -> Box(Modifier.height(24.dp).clip(soft(8.dp)).background(Xc.faint(0.08f)).padding(horizontal = 9.dp), contentAlignment = Alignment.Center) { BasicText(f, style = Type.Small.copy(fontSize = 11.5.sp, color = if (f == "Heavy on FPS") Warn else Xc.Text), maxLines = 1) } }
        }
        if (p.about.isNotEmpty()) BasicText(p.about, Modifier.padding(bottom = 6.dp), style = Type.Body.copy(fontSize = 13.sp, lineHeight = 19.sp))
        p.bundle?.let { b -> BasicText(b.mods.joinToString(", ") { m -> m.slug.split('-').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } } }, Modifier.padding(bottom = 6.dp), style = Type.Small.copy(fontSize = 12.sp, lineHeight = 17.sp)) }
    }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val id = p.hit?.id ?: o?.projectId
        when {
            o?.game != null -> Main("Open") { vm.showGame(o.game); vm.tab = Tab.GAMES }
            o?.builtIn == true -> {}
            o != null -> XenionButton(if (sure) "Sure?" else "Remove", Modifier.weight(1f), variant = if (sure) ButtonVariant.REDSTONE else ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !busy) { if (sure) vm.removeOwn(h, p) else sure = true }
            have -> {}
            else -> Main(if (mine) "Adding…" else "Install", !busy) { vm.install(p) }
        }
        if (id != null && o?.game == null && o?.builtIn != true) {
            XenionButton("Versions", if (have) Modifier.weight(1f) else Modifier, variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = !busy) { vm.openVersions(p) }
            Box(Modifier.size(44.dp).clip(soft(12.dp)).background(Xc.faint(0.08f)).pressable { Links.open(ctx, h.page(id)) }.semantics { contentDescription = "Open on Modrinth" }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.EXTERNAL, Xc.Text, Modifier.size(16.dp)) }
        }
    }
}

private val BELOW = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)

@Composable
private fun ColumnScope.Versions(vm: LauncherViewModel) {
    val room = vm.room; val p = remember { room.asking }
    StepTitle(p?.title.orEmpty()) { room.step = Showroom.Step.LIST }
    val l = vm.pieceVersions
    val say = vm.versionsError ?: if (l == null) "Loading versions…" else if (l.isEmpty()) "No version for ${vm.hallVersion()} yet." else null
    if (say != null) BasicText(say, Modifier.padding(horizontal = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.Small.copy(color = if (vm.versionsError != null) Bad else Xc.Muted))
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = BELOW, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items(l.orEmpty().take(40), key = { it.id }) { v ->
            val on = v.file.filename == vm.versionNow
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(soft(11.dp)).background(if (on) Xc.faint(0.11f) else Color.Transparent)
                    .pressable(enabled = !on && vm.working == null) { p?.let { vm.install(it, vm.hallGame, v) } }
                    .semantics(mergeDescendants = true) { contentDescription = "Version ${v.number}" + if (on) ", installed" else "" }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText(v.number, style = Type.Label.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(listOf(v.published, if (v.downloads > 0) "${shortCount(v.downloads)} downloads" else "").filter { it.isNotEmpty() }.joinToString("  ·  "), style = Type.Small.copy(fontSize = 11.5.sp), maxLines = 1)
                }
                if (v.type != "release" && v.type.isNotEmpty()) BasicText(v.type.replaceFirstChar { it.uppercase() }, style = Type.Small.copy(fontSize = 12.sp, color = Warn))
                GlyphIcon(if (on) Glyph.CHECK else Glyph.DOWNLOAD, if (on) Good else Xc.Text, Modifier.size(16.dp))
            }
        }
    }
}

/** "Install to which game?": your games as planets. The same list also changes which game the page is for. */
@Composable
private fun ColumnScope.WhichGame(vm: LauncherViewModel) {
    val room = vm.room; val p = remember { room.asking }
    val packs = p != null && room.hall == Hall.PACKS
    StepTitle(if (p == null) "Which game?" else if (packs) "Which version?" else "Install to") { room.step = Showroom.Step.LIST }
    if (p != null) BasicText(p.title, Modifier.padding(horizontal = 6.dp), style = Type.Small.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = BELOW, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items(if (packs) vm.targets(Hall.PACKS) else vm.targets(Hall.MODS), key = { it.id }) { g ->
            val on = g.id == vm.hallGame?.id
            Row(
                Modifier.fillMaxWidth().height(58.dp).clip(soft(11.dp)).background(if (on) Xc.faint(0.11f) else Color.Transparent)
                    .pressable(role = Role.RadioButton) { if (p != null) vm.install(p, g) else if (vm.useForHalls(g)) room.step = Showroom.Step.LIST }
                    .semantics(mergeDescendants = true) { contentDescription = (if (packs) "Minecraft ${g.version.id}" else "${g.name}, Minecraft ${g.version.id}") + if (on) ", the one you have open" else "" }.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlanetPicture(g.planet, on, faded = false, Modifier.size(42.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(if (packs) "Minecraft ${g.version.id}" else g.name, style = Type.Label.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(if (packs) "Becomes a game of its own" else "Minecraft ${g.version.id}", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1)
                }
                if (g.version.test) TestPill()
            }
        }
    }
}
