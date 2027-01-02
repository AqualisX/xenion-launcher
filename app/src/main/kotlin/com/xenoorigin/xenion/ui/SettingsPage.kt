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

/** The parts of Settings, each with its icon, in the list on the left. */
internal enum class SettingsSection(val label: String, val glyph: Glyph) {
    APPEARANCE("Appearance", Glyph.PALETTE),
    GAME("Game", Glyph.GAMEPAD),
    GRAPHICS("Graphics", Glyph.DISPLAY),
    CONTROLS("Controls", Glyph.TOUCH),
    JAVA("Memory", Glyph.CHIP),
    PRIVACY("Privacy", Glyph.SHIELD),
    ABOUT("About", Glyph.INFO);

    companion object {
        /** Where a setting is listed. */
        fun of(s: Setting): SettingsSection = when {
            s === Setting.AutoUpdate -> ABOUT
            else -> when (s.tab) {
                Tab2.APPEARANCE -> APPEARANCE; Tab2.GAME -> GAME; Tab2.GRAPHICS -> GRAPHICS; Tab2.TOUCH -> CONTROLS; Tab2.JAVA -> JAVA
            }
        }
    }
}

/** A row that isn't a plain setting, with the words search finds it by. */
private class ExtraRow(val section: SettingsSection, val words: String, val content: @Composable () -> Unit)

/**
 * Settings: the sections down the left (icons only on a narrow screen), the picked section's
 * rows in tidy cards on the right, and a search box that looks through every section.
 */
@Composable
fun SettingsPage(vm: LauncherViewModel) {
    var section by rememberSaveable { mutableStateOf(SettingsSection.APPEARANCE) }
    var query by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    val totalRamMb = remember {
        ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }.totalMem / 1_048_576
    }
    vm.settingsRev.let { } // อ่านเพื่อให้หน้านี้วาดใหม่เมื่อค่าเปลี่ยน
    val names = vm.accounts.accounts.map { it.name }
    val extras = listOf(
        ExtraRow(SettingsSection.GAME, "music folder songs") { MusicFolderRow() },
        ExtraRow(SettingsSection.GAME, "lyrics notification access") { LyricsAccessRow() },
        ExtraRow(SettingsSection.GAME, "battery background") { BatteryRow() },
        ExtraRow(SettingsSection.GRAPHICS, "phone tuned performance") { PhoneRow(vm) },
        ExtraRow(SettingsSection.CONTROLS, "import controls layout pojav zalith fcl") { ControlsImportRow() },
        ExtraRow(SettingsSection.JAVA, "phone memory ram info") { InfoRows(totalRamMb) },
        ExtraRow(SettingsSection.PRIVACY, "delete my data privacy") { MyDataRow(vm) },
        ExtraRow(SettingsSection.PRIVACY, "terms privacy guide") { TermsRow(vm) },
        ExtraRow(SettingsSection.ABOUT, "update version check") { UpdateRow(vm) },
        ExtraRow(SettingsSection.ABOUT, "check this copy real official safe virus signed hash") { IntegrityRow() },
        ExtraRow(SettingsSection.ABOUT, "discord community help") { DiscordRow() },
        ExtraRow(SettingsSection.ABOUT, "game log") { GameLogRow("latestlog.txt", "Last game log", "No log yet. It appears after you play once.", names) },
        ExtraRow(SettingsSection.ABOUT, "crash report") { GameLogRow("latestcrash.txt", "Last crash report", "No crash report. Good news.", names) },
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < 560.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // the sections, shorter on a low screen so that the last one (About, with the logs) is never below the edge
            val count = SettingsSection.entries.size
            val gap = if (this@BoxWithConstraints.maxHeight < 44.dp * count + 4.dp * (count - 1)) 2.dp else 4.dp
            val tall = ((this@BoxWithConstraints.maxHeight - gap * (count - 1)) / count).coerceIn(32.dp, 44.dp)
            Column(Modifier.width(if (narrow) 46.dp else 168.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(gap)) {
                SettingsSection.entries.forEach { sec ->
                    val on = sec == section && query.isBlank()
                    val fill by androidx.compose.animation.animateColorAsState(if (on) Xc.Accent.copy(alpha = 0.16f) else Color.Transparent, androidx.compose.animation.core.tween(180), label = "sec")
                    Row(
                        Modifier.fillMaxWidth().height(tall).clip(soft(12.dp)).background(fill)
                            .pressable(role = androidx.compose.ui.semantics.Role.Tab) { section = sec; query = "" }
                            .semantics(mergeDescendants = true) { contentDescription = sec.label + if (on) ", selected" else "" }
                            .padding(horizontal = 13.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlyphIcon(sec.glyph, if (on) Xc.Accent else Xc.Muted, Modifier.size(20.dp))
                        if (!narrow) BasicText(sec.label, style = Type.Body.copy(fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) Xc.Text else Xc.Muted))
                    }
                }
            }
            // the rows
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsSearch(query) { query = it }
                val q = query.trim().lowercase()
                androidx.compose.animation.AnimatedContent(
                    if (q.isEmpty()) section.name else "?", Modifier.fillMaxWidth().weight(1f),
                    transitionSpec = {
                        // the new section comes from where it stands in the list
                        val at = { k: String -> SettingsSection.entries.indexOfFirst { it.name == k } }
                        val dir = if (at(targetState) >= at(initialState)) 1 else -1
                        if (com.xenoorigin.xenion.ui.pixel.PixelFx.reducedMotion) androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(120)).togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90)))
                        else (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200, delayMillis = 60)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(0.86f, 340f)) { dir * it / 9 })
                            .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90)) + androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(160)) { -dir * it / 20 })
                    },
                    label = "section",
                ) { key ->
                    val made = inSteps(8).let { if (it == 8) Int.MAX_VALUE else it * 3 } // three rows a frame, whatever is left in the last
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (key == "?") {
                            val hits = Setting.all.filter { (it.title + " " + it.help).lowercase().contains(q) }
                            val extraHits = extras.filter { it.words.contains(q) }
                            if (hits.isEmpty() && extraHits.isEmpty()) BasicText("Nothing matches \"${query.trim()}\".", style = Type.Small.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp))
                            if (hits.isNotEmpty()) SettingsGroup { hits.forEachIndexed { i, s -> if (i > 0) Divider(); SettingRow(vm, s, totalRamMb) } }
                            if (extraHits.isNotEmpty()) SettingsGroup { extraHits.forEachIndexed { i, e -> if (i > 0) Divider(); e.content() } }
                        } else {
                            val sec = SettingsSection.valueOf(key)
                            BasicText(sec.label, style = Type.Title.copy(fontSize = 20.sp))
                            if (sec == SettingsSection.APPEARANCE) AppearancePage(vm)
                            val rows = if (sec == SettingsSection.APPEARANCE) emptyList() else Setting.all.filter { SettingsSection.of(it) == sec }
                            if (rows.isNotEmpty()) SettingsGroup { rows.take(made).forEachIndexed { i, s -> if (i > 0) Divider(); SettingRow(vm, s, totalRamMb) } }
                            val more = extras.filter { it.section == sec }
                            if (more.isNotEmpty() && made > rows.size) SettingsGroup { more.take(made - rows.size).forEachIndexed { i, e -> if (i > 0) Divider(); e.content() } }
                            if (sec == SettingsSection.ABOUT) BasicText(
                                "Fenix Client ${com.xenoorigin.xenion.BuildConfig.VERSION_NAME}  ·  Fonts: Chakra Petch, Kanit, Poppins, Sora, Jersey 20, JetBrains Mono (SIL Open Font License 1.1)",
                                style = Type.Small, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Rows under each other, a thin line between them. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) { Column(Modifier.fillMaxWidth()) { content() } }

/** The search box at the top of Settings. */
@Composable
private fun SettingsSearch(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(soft(12.dp)).background(Xc.faint(0.06f)).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlyphIcon(Glyph.SEARCH, Xc.Muted, Modifier.size(18.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) BasicText("Search settings", style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted))
            androidx.compose.foundation.text.BasicTextField(
                value, { onChange(it.take(40)) }, singleLine = true,
                textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search settings" },
            )
        }
        if (value.isNotEmpty()) Box(Modifier.size(32.dp).clip(androidx.compose.foundation.shape.CircleShape).pressable { onChange("") }.semantics { contentDescription = "Clear search" }, contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.CLOSE, Xc.Muted, Modifier.size(14.dp))
        }
    }
}

@Composable
private fun SettingRow(vm: LauncherViewModel, s: Setting, totalRamMb: Long) {
    @Composable fun words() = Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        BasicText(s.title, style = Type.Body.copy(fontSize = 15.sp))
        if (s.help.isNotEmpty()) BasicText(s.help, style = Type.Small)
    }
    if (s is Setting.Toggle) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.weight(1f)) { words() }
        XSwitch(vm.settings.bool(s)) { vm.settings.set(s, it) }
    } else Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        words()
        when (s) {
            is Setting.Slider -> {
                val range = if (s === Setting.JavaMemory) Setting.javaMemoryRange(totalRamMb) else s.min..s.max
                XSlider(vm.settings.int(s).coerceIn(range), range.first, range.last, s.step, s.unit) { vm.settings.set(s, it) }
            }
            is Setting.Choice -> if (s === Setting.AccentColor) AccentDots(vm.settings.choice(s)) { vm.settings.set(s, it) }
                else Row(Modifier.horizontalScroll(rememberScrollState())) { Picks(s.options, vm.settings.choice(s)) { vm.settings.set(s, it) } }
            else -> {}
        }
    }
}

/** Round colour dots; the picked one has a ring. */
@Composable
internal fun AccentDots(picked: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Accent.entries.forEach { a ->
            val on = a.label == picked
            Box(
                Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .then(if (on) Modifier.border(2.dp, Xc.Text, androidx.compose.foundation.shape.CircleShape) else Modifier)
                    .pressable(role = androidx.compose.ui.semantics.Role.RadioButton) { onPick(a.label) }
                    .semantics { contentDescription = a.label + if (on) ", selected" else "" }
                    .padding(if (on) 5.dp else 4.dp)
                    .background(Brush.linearGradient(listOf(a.top, a.base)), androidx.compose.foundation.shape.CircleShape),
            )
        }
    }
}

@Composable
private fun UpdateRow(vm: LauncherViewModel) {
    val u = vm.update
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // tapping here 7 times turns "Test versions" on or off (places and versions still being tested)
            var taps by remember { mutableStateOf(0) }
            Column(Modifier.weight(1f).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                taps++
                if (taps >= 7) { taps = 0; vm.switchTestVersions(!vm.testVersions); vm.notice = if (vm.testVersions) "Test versions on." else "Test versions off." }
            }) {
                BasicText(if (u != null) "Update ready: ${u.title}" else "Updates", style = Type.Body.copy(fontSize = 15.sp))
                BasicText(
                    if (u != null) sizeLine(u.sizeBytes, u.versionCode)
                    else vm.updateStatus.ifEmpty { "You're on ${com.xenoorigin.xenion.BuildConfig.VERSION_NAME}. Fenix checks its official release page for new builds." },
                    style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (u != null) com.xenoorigin.xenion.ui.pixel.XenionButton(
                "What's new", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
            ) { vm.updatePrompt = true }
            com.xenoorigin.xenion.ui.pixel.XenionButton(
                if (u != null) "Update" else "Check now",
                variant = if (u != null) com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD else com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
                size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !vm.updateBusy, isLoading = vm.updateBusy && u == null,
            ) { if (u != null) vm.installUpdate() else vm.checkForUpdate(silent = false) }
        }
        UpdateBar(vm)
    }
}

/** "Check this copy": is this APK signed by Fenix and the same file as the GitHub release? */
@Composable
private fun IntegrityRow() {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var res by remember { mutableStateOf<com.xenoorigin.xenion.update.AppIntegrity.Result?>(null) }
    var failed by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText("Check this copy", style = Type.Body.copy(fontSize = 15.sp))
                BasicText(
                    "Checks who signed this app and compares it with the official build on GitHub.",
                    style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            com.xenoorigin.xenion.ui.pixel.XenionButton(
                "Check", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
                size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !busy, isLoading = busy,
            ) {
                busy = true; failed = false
                scope.launch {
                    val r = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.xenoorigin.xenion.update.AppIntegrity.check(ctx) } }
                    res = r.getOrNull(); failed = r.isFailure; busy = false
                }
            }
        }
        if (failed) BasicText("Couldn't read this app's file. Try again.", style = Type.Small.copy(color = Color(0xFFFF6B6B)))
        res?.let { r ->
            val (line, color) = when (r.verdict) {
                com.xenoorigin.xenion.update.AppIntegrity.Verdict.OFFICIAL ->
                    "Official Fenix build ${r.versionCode}: signed by Fenix and the same file as the GitHub release." to Xc.Accent
                com.xenoorigin.xenion.update.AppIntegrity.Verdict.OUR_KEY_NOT_PUBLISHED ->
                    "Signed by Fenix, but not a published build (a test build, or GitHub couldn't be reached)." to Xc.Text
                com.xenoorigin.xenion.update.AppIntegrity.Verdict.NOT_OURS ->
                    "Not signed by Fenix. Uninstall it and download Fenix from the official site." to Color(0xFFFF6B6B)
            }
            BasicText(line, style = Type.Body.copy(fontSize = 13.sp, color = color))
            BasicText("App SHA-256: ${r.apkSha.take(16)}…\nSigner SHA-256: ${r.certSha.take(16)}…", style = Type.Small.copy(fontFamily = MonoFont))
        }
    }
}

/** เปิดข้อตกลง + แนะนำการใช้งานอีกครั้ง (ต้องกดยอมรับใหม่) */
@Composable
private fun TermsRow(vm: LauncherViewModel) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText("Terms, privacy and guide", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(Legal.developerLine, style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton("Open", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            vm.settings.set(Setting.AcceptedTerms, 0)
        }
    }
}

/** Music while you play: a folder of songs the game plays itself (see engine/GameMusic). */
@Composable
private fun MusicFolderRow() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("xenion", 0) }
    var tree by remember { mutableStateOf(prefs.getString(com.xenoorigin.xenion.engine.GameMusic.PREF, null)) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            tree?.let { old -> if (old != uri.toString()) runCatching { ctx.contentResolver.releasePersistableUriPermission(android.net.Uri.parse(old), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            prefs.edit().putString(com.xenoorigin.xenion.engine.GameMusic.PREF, uri.toString()).apply()
            tree = uri.toString()
        }
    }
    val name = tree?.let { android.net.Uri.parse(it).lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BasicText("Music while you play", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(
                if (name != null) "Folder: $name. A music button shows in game; songs play inside the game, so Android doesn't stop them."
                else "Pick a folder of songs on your phone. They play inside the game, so they don't stop when memory runs low like another music app can.",
                style = Type.Small, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
        }
        if (tree != null) com.xenoorigin.xenion.ui.pixel.XenionButton("Remove", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            runCatching { ctx.contentResolver.releasePersistableUriPermission(android.net.Uri.parse(tree), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            prefs.edit().remove(com.xenoorigin.xenion.engine.GameMusic.PREF).apply()
            tree = null
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton(if (tree != null) "Change" else "Pick folder", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            runCatching { pick.launch(null) }
        }
    }
}

/** If another music app stops while you play: Android's battery settings, to let it run freely. */
@Composable
private fun BatteryRow() {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BasicText("Keep other music apps playing", style = Type.Body.copy(fontSize = 15.sp))
            BasicText("If songs from another app stop while you play, set that app (and Fenix) to not be battery optimised here. Low memory mode in Java helps too.", style = Type.Small, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton("Open", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                .recoverCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS)) }
        }
    }
}

/** เนื้อเพลงในเกม: ขอสิทธิ์ดูว่าเพลงอะไรกำลังเล่น (ปิดไว้จนกว่าผู้เล่นจะอนุญาต) */
@Composable
private fun LyricsAccessRow() {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(com.xenoorigin.xenion.engine.MediaAccess.granted(ctx)) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) granted = com.xenoorigin.xenion.engine.MediaAccess.granted(ctx)
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText("Lyrics", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(
                if (granted) "Music access is on. Turn on Lyrics in the Client menu (HUD) to see the words in game."
                else "Lets Fenix see which song is playing, for the Lyrics HUD. If Android says it's a restricted setting: App info > \u22EE > Allow restricted settings, then try again.",
                style = Type.Small, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton(if (granted) "Change" else "Allow", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            com.xenoorigin.xenion.engine.MediaAccess.ask(ctx)
        }
    }
}

/** ลิงก์ Discord ทางการของ Fenix */
@Composable
private fun DiscordRow() {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText("Fenix Discord", style = Type.Body.copy(fontSize = 15.sp))
            BasicText("The official server: news, help and other players.", style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton("Join", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            Links.open(ctx, Links.DISCORD)
        }
    }
}

/** What "Delete my data" did, in one or two sentences. */
internal fun myDataStatus(list: Deleted, coins: Deleted, account: Deleted? = null): String {
    if (account == Deleted.OFFLINE || list == Deleted.OFFLINE || coins == Deleted.OFFLINE) return "Couldn't reach Fenix online. Nothing that needs the internet was deleted. Check your connection and try again."
    val a = when (list) {
        Deleted.DONE -> "Your name is off the Fenix player list."
        Deleted.REFUSED -> "Your name wasn't on the player list any more."
        else -> "You never shared your name."
    }
    val b = if (coins == Deleted.DONE) " Your Fenix Coins wallet is deleted." else " You had no Fenix Coins wallet."
    val c = when (account) {
        Deleted.DONE -> " Your Fenix ID, with its coins, items, profile and friends, is deleted and you're signed out."
        Deleted.REFUSED -> " Your Fenix ID wasn't deleted (the server said no). Try again later."
        else -> ""
    }
    return "Deleted. $a$b$c Sharing is off."
}

/**
 * "Delete my Fenix data": removes the player's name from the Fenix player list (if they ever shared it),
 * forgets this phone's key and turns sharing off. Two taps, so it isn't done by mistake.
 */
@Composable
private fun MyDataRow(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText("My Fenix data", style = Type.Body.copy(fontSize = 15.sp))
                BasicText("Removes your name from the Fenix player list (if you shared it) and deletes your Fenix Coins wallet with the coins and items in it. If you're signed in, your Fenix ID, its profile, friends and saved settings go too. This can't be undone. Your game and settings stay.", style = Type.Small)
            }
            com.xenoorigin.xenion.ui.pixel.XenionButton(
                if (confirm) "Tap again to delete" else "Delete my data",
                variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !busy,
            ) {
                if (!confirm) { confirm = true; status = ""; return@XenionButton }
                confirm = false; busy = true
                scope.launch {
                    val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, "badge_share", "off") }
                        // signed in: the account first (it holds the wallet), then what this phone keeps
                        val account = if (com.xenoorigin.xenion.cloud.Cloud.enabled && com.xenoorigin.xenion.cloud.Cloud.current(ctx.filesDir) != null)
                            when (com.xenoorigin.xenion.cloud.Cloud.deleteAccount(ctx.filesDir)) {
                                true -> Deleted.DONE; false -> Deleted.REFUSED; null -> Deleted.OFFLINE
                            } else null
                        if (account == Deleted.OFFLINE) Triple(Deleted.NOTHING, Deleted.NOTHING, account)
                        else Triple(
                            com.xenoorigin.xenion.engine.AqualisList.deleteMyData(ctx.filesDir),
                            com.xenoorigin.xenion.engine.AquaCoins.deleteMyData(ctx.filesDir),
                            account,
                        )
                    }
                    if (r.second != Deleted.OFFLINE && r.third != Deleted.OFFLINE) vm.forgetWallet()
                    busy = false
                    status = myDataStatus(r.first, r.second, r.third)
                }
            }
        }
        if (status.isNotEmpty()) BasicText(status, style = Type.Small.copy(color = Xc.Accent))
    }
}

/** log ของการเล่นครั้งล่าสุด: ดูท้ายไฟล์ คัดลอก หรือแชร์เป็นข้อความ (ไม่ต้องเข้าโฟลเดอร์ Android/data) */
@Composable
private fun GameLogRow(name: String, title: String, empty: String, playerNames: List<String> = emptyList()) {
    val ctx = LocalContext.current
    val file = remember { java.io.File(ctx.getExternalFilesDir(null), name) }
    var text by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        // server addresses, IPs, chat, folders, tokens and names are taken out before anything is shown or shared
        text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { LogRedact.clean(file.readText(), playerNames) }.getOrNull() }
    }
    val log = text
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
                BasicText(status.ifEmpty { if (log == null) empty else "Send this to whoever helps you fix a crash." }, style = Type.Small)
            }
            if (log != null) {
                val tail = LogTail.last(log, 400)
                com.xenoorigin.xenion.ui.pixel.XenionButton("Copy", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText(name, tail))
                        status = "Copied the last ${tail.lines().size} lines."
                    }
                com.xenoorigin.xenion.ui.pixel.XenionButton("Share", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_SUBJECT, "Fenix $name")
                            .putExtra(android.content.Intent.EXTRA_TEXT, tail)
                        ctx.startActivity(android.content.Intent.createChooser(send, "Share $title"))
                    }
            }
        }
        if (log != null) BasicText("Server addresses, IPs, chat, file paths and player names are hidden here and when you copy or share.", style = Type.Small)
        if (log != null) BasicText(LogTail.last(log, 14), style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted))
    }
}

/** What the app knows about this phone, what it picked for it, and how long the last start took. */
@Composable
private fun PhoneRow(vm: LauncherViewModel) {
    val hw = vm.hardware
    val t = vm.tier
    vm.settingsRev.let { }
    val ctx = LocalContext.current
    val last = remember(vm.launchStatus) { com.xenoorigin.xenion.engine.LaunchTimes.last(ctx.filesDir) }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText("Your phone", style = Type.Body.copy(fontSize = 15.sp))
            BasicText(DeviceProfile.summary(hw), style = Type.Small)
            BasicText(
                "Picked for it: ${DeviceProfile.memoryMb(hw.totalRamMb).coerceIn(Setting.javaMemoryRange(hw.totalRamMb))} MB for the game · " +
                    "${DeviceProfile.resolutionPercent(t)}% resolution · steady clocks ${if (DeviceProfile.steadyClocks(t)) "on" else "off"} · " +
                    (DeviceProfile.options(t)["renderDistance"]?.let { "view distance $it" } ?: "view distance as you set it"),
                style = Type.Small,
            )
            if (last != null) BasicText("Last start (before the game window): $last", style = Type.Small)
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton(
            "Tune again", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
        ) { vm.tuneForPhone(force = true) }
    }
}

@Composable
private fun InfoRows(totalRamMb: Long) {
    val ctx = LocalContext.current
    val rows = listOf(
        "device ram" to "$totalRamMb MB",
        "android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "app" to (ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"),
        "core" to XenionCore.coreVersion(),
    )
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (k, v) -> Row { BasicText(k, style = Type.Mono.copy(fontSize = 13.sp, color = Xc.Muted), modifier = Modifier.width(130.dp)); BasicText(v, style = Type.Body) } }
    }
}


/** Button layout: import one from another launcher (Pojav, Amethyst, Mojo, Zalith 2, FCL) or go back to Fenix's. */
@Composable
private fun ControlsImportRow() {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var current by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        current = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.GameBridge.currentControls(ctx) }.getOrNull() }
    }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; status = "Reading the layout…"
        scope.launch {
            val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val name = ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "Imported.json"
                    val bytes = ctx.contentResolver.openInputStream(uri)?.use { i ->
                        val b = com.xenoorigin.xenion.core.Streams.readUpTo(i, 4_000_001); if (b.size > 4_000_000) throw com.xenoorigin.xenion.engine.ControlImport.ImportException("That file is too big to be a button layout."); b
                    } ?: throw IllegalStateException("Couldn't open the file")
                    com.xenoorigin.xenion.engine.GameBridge.importControls(ctx, String(bytes, Charsets.UTF_8), name)
                }
            }
            busy = false
            r.onSuccess { res ->
                current = res.name
                status = "Imported from ${res.format.label}: ${res.buttons} buttons" +
                    (if (res.joysticks > 0) ", ${res.joysticks} joystick" else "") +
                    (if (res.skipped > 0) ". ${res.skipped} hidden or unsupported buttons were left out" else "") +
                    ". It's used the next time you play; fine-tune it with Edit buttons in game."
            }.onFailure { e ->
                status = (e as? com.xenoorigin.xenion.engine.ControlImport.ImportException)?.message ?: "Couldn't import that file: ${e.message ?: "unknown error"}"
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                BasicText("Button layout", style = Type.Body.copy(fontSize = 15.sp))
                BasicText(
                    "In use: " + (current ?: "Fenix default") + ". Import a layout file from PojavLauncher, Amethyst, Mojo, Zalith 2 or Fold Craft Launcher.",
                    style = Type.Small,
                )
            }
            com.xenoorigin.xenion.ui.pixel.XenionButton("Import", size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !busy, enableParticles = false) {
                picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            if (current != null) com.xenoorigin.xenion.ui.pixel.XenionButton("Use default", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !busy, enableParticles = false) {
                scope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.GameBridge.resetControls(ctx) } }
                    current = null; status = "Back to the Fenix default layout."
                }
            }
        }
        if (status.isNotEmpty()) BasicText(status, style = Type.Small.copy(color = Xc.Accent))
    }
    Divider()
}
