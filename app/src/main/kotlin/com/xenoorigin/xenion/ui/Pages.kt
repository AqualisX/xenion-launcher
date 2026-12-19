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

// ------------------------------------------------------------------ Settings

/** The parts of Settings, each with its icon, in the list on the left. */
internal enum class SettingsSection(val label: String, val glyph: Glyph, val about: String) {
    APPEARANCE("Appearance", Glyph.PALETTE, "Theme, colours and motion"),
    GAME("Game", Glyph.GAMEPAD, "Play time, music and the app"),
    GRAPHICS("Graphics", Glyph.DISPLAY, "How the game draws on your phone"),
    CONTROLS("Controls", Glyph.TOUCH, "On-screen buttons"),
    JAVA("Java", Glyph.CHIP, "Memory for Minecraft"),
    PRIVACY("Privacy", Glyph.SHIELD, "Your data and the terms"),
    ABOUT("About", Glyph.INFO, "Updates, logs and help");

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
        val narrow = maxWidth < 640.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // the sections
            Column(Modifier.width(if (narrow) 56.dp else 188.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingsSection.entries.forEach { sec ->
                    val on = sec == section && query.isBlank()
                    val fill by androidx.compose.animation.animateColorAsState(if (on) Xc.Accent.copy(alpha = 0.16f) else Color.Transparent, androidx.compose.animation.core.tween(180), label = "sec")
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(fill)
                            .pressable(role = androidx.compose.ui.semantics.Role.Tab) { section = sec; query = "" }
                            .semantics(mergeDescendants = true) { contentDescription = sec.label + if (on) ", selected" else "" }
                            .padding(horizontal = 14.dp),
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
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200, delayMillis = 40)) + androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(240)) { it / 16 })
                            .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)))
                    },
                    label = "section",
                ) { key ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (key == "?") {
                            val hits = Setting.all.filter { (it.title + " " + it.help).lowercase().contains(q) }
                            val extraHits = extras.filter { it.words.contains(q) }
                            if (hits.isEmpty() && extraHits.isEmpty()) BasicText("Nothing matches \"${query.trim()}\".", style = Type.Small.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp))
                            if (hits.isNotEmpty()) SettingsGroup { hits.forEachIndexed { i, s -> if (i > 0) Divider(); SettingRow(vm, s, totalRamMb) } }
                            if (extraHits.isNotEmpty()) SettingsGroup { extraHits.forEachIndexed { i, e -> if (i > 0) Divider(); e.content() } }
                        } else {
                            val sec = SettingsSection.valueOf(key)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BasicText(sec.label, style = Type.Title.copy(fontSize = 19.sp))
                                BasicText(sec.about, style = Type.Small.copy(fontSize = 12.sp))
                            }
                            val rows = Setting.all.filter { SettingsSection.of(it) == sec }
                            if (rows.isNotEmpty()) SettingsGroup { rows.forEachIndexed { i, s -> if (i > 0) Divider(); SettingRow(vm, s, totalRamMb) } }
                            val more = extras.filter { it.section == sec }
                            if (more.isNotEmpty()) SettingsGroup { more.forEachIndexed { i, e -> if (i > 0) Divider(); e.content() } }
                            if (sec == SettingsSection.ABOUT) BasicText(
                                "Aqualis ${com.xenoorigin.xenion.BuildConfig.VERSION_NAME}  ·  Fonts: Inter, JetBrains Mono, Pixelify Sans, Russo One — SIL Open Font License 1.1",
                                style = Type.Small, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Rows grouped on one soft card. */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.035f)).border(1.dp, Color.White.copy(alpha = 0.06f), shape).padding(horizontal = 16.dp, vertical = 2.dp)) {
        content()
    }
}

/** The search box at the top of Settings. */
@Composable
private fun SettingsSearch(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(23.dp)).background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(23.dp)).padding(horizontal = 16.dp),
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
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BasicText(s.title, style = Type.Body.copy(fontSize = 15.sp))
            BasicText(s.help, style = Type.Small)
            if (!s.live) PendingBadge()
        }
        when (s) {
            is Setting.Toggle -> XSwitch(vm.settings.bool(s)) { vm.settings.set(s, it) }
            is Setting.Slider -> {
                val range = if (s === Setting.JavaMemory) Setting.javaMemoryRange(totalRamMb) else s.min..s.max
                XSlider(vm.settings.int(s).coerceIn(range), range.first, range.last, s.step, s.unit) { vm.settings.set(s, it) }
            }
            is Setting.Choice -> if (s === Setting.AccentColor) AccentDots(vm.settings.choice(s)) { vm.settings.set(s, it) }
                else Chips(s.options, vm.settings.choice(s), { vm.settings.set(s, it) })
        }
    }
}

/** Round colour dots; the picked one has a ring. */
@Composable
internal fun AccentDots(picked: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Accent.entries.forEach { a ->
            val on = a.label == picked
            Box(
                Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .then(if (on) Modifier.border(2.dp, Color.White, androidx.compose.foundation.shape.CircleShape) else Modifier)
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
            // tapping here 7 times turns "Test versions" on or off (versions still being tested, like 26.3)
            var taps by remember { mutableStateOf(0) }
            Column(Modifier.weight(1f).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {
                taps++
                if (taps >= 7) { taps = 0; vm.switchTestVersions(!vm.testVersions); vm.notice = if (vm.testVersions) "Test versions on: 26.3 is in Versions." else "Test versions off." }
            }) {
                BasicText(if (u != null) "Update ready: ${u.title}" else "Updates", style = Type.Body.copy(fontSize = 15.sp))
                BasicText(
                    if (u != null) sizeLine(u.sizeBytes, u.versionCode)
                    else vm.updateStatus.ifEmpty { "You're on ${com.xenoorigin.xenion.BuildConfig.VERSION_NAME}. Aqualis checks its official release page for new builds." },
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

/** "Check this copy": is this APK signed by Aqualis and the same file as the GitHub release? */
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
                    "Official Aqualis build ${r.versionCode}: signed by Aqualis and the same file as the GitHub release." to Xc.Accent
                com.xenoorigin.xenion.update.AppIntegrity.Verdict.OUR_KEY_NOT_PUBLISHED ->
                    "Signed by Aqualis, but not a published build (a test build, or GitHub couldn't be reached)." to Xc.Text
                com.xenoorigin.xenion.update.AppIntegrity.Verdict.NOT_OURS ->
                    "Not signed by Aqualis. Uninstall it and download Aqualis from the official site." to Color(0xFFFF6B6B)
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
            BasicText("If songs from another app stop while you play, set that app (and Aqualis) to not be battery optimised here. Low memory mode in Java helps too.", style = Type.Small, maxLines = 3, overflow = TextOverflow.Ellipsis)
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
                else "Lets Aqualis see which song is playing, for the Lyrics HUD. If Android says it's a restricted setting: App info > \u22EE > Allow restricted settings, then try again.",
                style = Type.Small, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton(if (granted) "Change" else "Allow", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            com.xenoorigin.xenion.engine.MediaAccess.ask(ctx)
        }
    }
}

/** ลิงก์ Discord ทางการของ Aqualis */
@Composable
private fun DiscordRow() {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText("Aqualis Discord", style = Type.Body.copy(fontSize = 15.sp))
            BasicText("The official server: news, help and other players.", style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        com.xenoorigin.xenion.ui.pixel.XenionButton("Join", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM) {
            Links.open(ctx, Links.DISCORD)
        }
    }
}

/** What "Delete my data" did, in one or two sentences. */
internal fun myDataStatus(list: Deleted, coins: Deleted, account: Deleted? = null): String {
    if (account == Deleted.OFFLINE || list == Deleted.OFFLINE || coins == Deleted.OFFLINE) return "Couldn't reach Aqualis online. Nothing that needs the internet was deleted. Check your connection and try again."
    val a = when (list) {
        Deleted.DONE -> "Your name is off the Aqualis player list."
        Deleted.REFUSED -> "Your name wasn't on the player list any more."
        else -> "You never shared your name."
    }
    val b = if (coins == Deleted.DONE) " Your Aqua Coins wallet is deleted." else " You had no Aqua Coins wallet."
    val c = when (account) {
        Deleted.DONE -> " Your Aqualis account, with its coins, items, profile and friends, is deleted and you're signed out."
        Deleted.REFUSED -> " Your Aqualis account wasn't deleted (the server said no). Try again later."
        else -> ""
    }
    return "Deleted. $a$b$c Sharing is off."
}

/**
 * "Delete my Aqualis data": removes the player's name from the Aqualis player list (if they ever shared it),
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
                BasicText("My Aqualis data", style = Type.Body.copy(fontSize = 15.sp))
                BasicText("Removes your name from the Aqualis player list (if you shared it) and deletes your Aqua Coins wallet with the coins and items in it. If you're signed in, your Aqualis account, profile and friends go too. This can't be undone. Your game and settings stay.", style = Type.Small)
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
                            .putExtra(android.content.Intent.EXTRA_SUBJECT, "Aqualis $name")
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

// ------------------------------------------------------------------ Accounts

@Composable
fun AccountsPage(vm: LauncherViewModel) {
    var addingOffline by remember { mutableStateOf(false) }
    var skinFor by remember { mutableStateOf<com.xenoorigin.xenion.account.Account?>(null) }
    val list = vm.accounts
    val gl = rememberGloves(vm)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        SkinView(Modifier.width(if (gl.wings) 290.dp else 190.dp).fillMaxHeight(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(list.activeAccount?.skinUrl), still = vm.settings.bool(Setting.ReduceMotion), cape = rememberCape(vm), gameDir = vm.gameDir, uuid = list.activeAccount?.uuid, refresh = vm.skinRev, stand = standPin(vm), gloves = gl.on, glovesAura = gl.aura, wings = gl.wings, wingsAura = gl.wingsMist)
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (list.accounts.isEmpty()) {
                BasicText("No accounts yet", style = Type.Body.copy(fontSize = 17.sp))
                BasicText("Add the Microsoft account that owns Minecraft: Java Edition, or an offline account.", style = Type.Small)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                list.accounts.forEach { acc -> key(acc.uuid) { AccountItem(vm, acc, acc.uuid == list.activeAccount?.uuid) { skinFor = acc } } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Add Microsoft account", primary = true) { vm.startMicrosoftLogin() }
                BigButton("Add offline account", primary = false) { addingOffline = true }
            }
            if (vm.loginStatus.isNotEmpty() && vm.deviceLogin == null) BasicText(vm.loginStatus, style = Type.Small)
            BasicText(
                "Capes and stands are in Cosmetics", style = Type.Body.copy(fontSize = 14.sp),
                modifier = Modifier.glassChip(10.dp).pressable { vm.tab = Tab.COSMETICS }.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
    if (addingOffline) OfflineDialog(vm) { addingOffline = false }
    skinFor?.let { OwnSkinDialog(vm, it) { skinFor = null } }
    vm.deviceLogin?.let { MicrosoftCodeDialog(vm, it) }
}

/** The cape texture the player wears (null for none), loaded again when the choice changes. */
@Composable
internal fun rememberCape(vm: LauncherViewModel): android.graphics.Bitmap? {
    val ctx = LocalContext.current
    val cape by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, vm.capeRev, vm.dataDir) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CapeArt.texture(ctx, vm.dataDir) }
    }
    return cape
}

/** Aqualis cape: off, an Aqualis design or your own picture. Saved for the game (Aqualis Client draws it). */
@Composable
internal fun CapePicker(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var rev by remember { mutableStateOf(0) }
    val values by androidx.compose.runtime.produceState(emptyMap<String, String>(), rev) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.read(vm.dataDir) }
    }
    val own by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, rev) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CapeArt.preview(vm.dataDir)?.asImageBitmap() }
    }
    val on = values["cape"] == "1"
    val style = CapeArt.style(values["cape_style"])
    fun choose(id: String?) {
        scope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, "cape", id != null)
                if (id != null) com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, "cape_style", id)
            }
            rev++; vm.capeRev++
        }
    }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CapeArt.save(ctx, uri, vm.dataDir) }
            if (ok) choose("custom") else vm.notice = "Couldn't use that picture as a cape."
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText("Aqualis cape", style = Type.Body.copy(fontSize = 15.sp))
        BasicText("Hangs and moves like real cloth. With the Aqualis player list on, other Aqualis players see the Aqualis cape; your own picture stays on this phone.", style = Type.Small)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item("off") { CapeTile("Off", !on, { choose(null) }) { BasicText("—", style = Type.Body.copy(color = Xc.Muted)) } }
            items(CapeArt.PRESETS, key = { it.id }) { p ->
                CapeTile(p.name, on && style == p.id, { choose(p.id) }) {
                    androidx.compose.foundation.Image(androidx.compose.ui.graphics.ImageBitmap.imageResource(p.art), null, Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                }
            }
            item("custom") {
                CapeTile(if (own != null) "Yours" else "Your picture", on && style == "custom", {
                    if (own != null && !(on && style == "custom")) choose("custom")
                    else pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    own?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium) }
                        ?: GlyphIcon(Glyph.PLUS, Xc.Text, Modifier.size(16.dp))
                }
            }
            if (own != null) item("change") {
                CapeTile("New picture", false, {
                    pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { GlyphIcon(Glyph.IMAGE, Xc.Text, Modifier.size(16.dp)) }
            }
        }
    }
}

@Composable
private fun CapeTile(label: String, selected: Boolean, onClick: () -> Unit, art: @Composable () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            Modifier.width(48.dp).height(76.dp).clip(shape).background(Xc.Text.copy(alpha = 0.06f))
                .border(if (selected) 2.dp else 1.dp, if (selected) Xc.Accent else Xc.Text.copy(alpha = 0.14f), shape)
                .pressable(onClick = onClick).semantics { contentDescription = "Cape: $label" + if (selected) ", chosen" else "" },
            contentAlignment = Alignment.Center,
        ) { art() }
        BasicText(label, style = Type.Small.copy(fontSize = 11.sp, color = if (selected) Xc.Text else Xc.Muted), maxLines = 1)
    }
}

@Composable
private fun AccountItem(vm: LauncherViewModel, acc: com.xenoorigin.xenion.account.Account, active: Boolean, onSkin: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glassChip(10.dp, active)
            .pressable { vm.selectAccount(acc.uuid) }.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(acc.name, style = Type.Mono.copy(fontSize = 16.sp))
            BasicText(
                (if (acc.type == com.xenoorigin.xenion.account.AccountType.MICROSOFT) "Microsoft" else "Offline") + if (active) " · active" else "",
                style = Type.Small,
            )
        }
        if (acc.type == com.xenoorigin.xenion.account.AccountType.OFFLINE) com.xenoorigin.xenion.ui.pixel.XenionButton(
            "SKIN", Modifier.padding(end = 6.dp).semantics { contentDescription = "Skin for ${acc.name}" },
            variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
        ) { onSkin() }
        com.xenoorigin.xenion.ui.pixel.XenionButton(
            "X", Modifier.padding(end = 6.dp).semantics { contentDescription = "Remove ${acc.name}" },
            variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.REDSTONE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
        ) { vm.removeAccount(acc.uuid) }
    }
}

@Composable
private fun BigButton(label: String, primary: Boolean, onClick: () -> Unit) =
    com.xenoorigin.xenion.ui.pixel.XenionButton(
        label.uppercase(),
        variant = if (primary) com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD else com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
        size = com.xenoorigin.xenion.ui.pixel.ButtonSize.MD, onClick = onClick,
    )

/** Pick the skin an offline account wears: a PNG from this phone, or a Minecraft player's skin by name. */
@Composable
private fun OwnSkinDialog(vm: LauncherViewModel, acc: com.xenoorigin.xenion.account.Account, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var rev by remember { mutableStateOf(0) }
    val has = remember(rev) { com.xenoorigin.xenion.ui.skin.OfflineSkin.has(ctx, acc.uuid) }
    val slim = remember(rev) { com.xenoorigin.xenion.ui.skin.OfflineSkin.slim(ctx, acc.uuid) }
    val io = kotlinx.coroutines.Dispatchers.IO
    fun done(error: String?) { msg = error ?: "Saved. You see it on this phone only."; busy = false; rev++; if (error == null) vm.skinRev++ }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { busy = true; scope.launch {
            val err = kotlinx.coroutines.withContext(io) {
                runCatching {
                    val bytes = ctx.contentResolver.openInputStream(uri)?.use { com.xenoorigin.xenion.core.Streams.readUpTo(it, 1_000_001) } ?: return@runCatching "Couldn't open that file."
                    com.xenoorigin.xenion.ui.skin.OfflineSkin.save(ctx, acc.uuid, bytes)
                }.getOrElse { "Couldn't read that file." }
            }
            done(err)
        } }
    }
    Dialog(close) {
        BasicText("~/skin", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
        BasicText("Skin for ${acc.name}", style = Type.Body.copy(fontSize = 16.sp))
        BasicText("Pick a skin and you see it in the launcher and in the game. Other players don't see it.", style = Type.Small)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Choose PNG file", primary = true) { if (!busy) pick.launch(arrayOf("image/png")) }
            if (has) BigButton("Remove", primary = false) {
                com.xenoorigin.xenion.ui.skin.OfflineSkin.remove(ctx, acc.uuid); rev++; vm.skinRev++; msg = "Skin removed."
            }
        }
        BasicText("Or take the skin of a Minecraft player", style = Type.Small)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(
                name, { name = it.take(16) },
                singleLine = true,
                textStyle = Type.Mono.copy(fontSize = 18.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
                modifier = Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(8.dp))
                    .background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).border(1.dp, com.xenoorigin.xenion.ui.pixel.Surf.Border, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 14.dp)
                    .semantics { contentDescription = "Minecraft player name" },
            )
            BigButton(if (busy) "Wait…" else "Get skin", primary = false) {
                if (busy) return@BigButton
                val n = name.trim()
                if (!com.xenoorigin.xenion.ui.skin.OfflineSkin.validName(n)) { msg = "Use 3–16 letters, numbers or _"; return@BigButton }
                busy = true; msg = null
                scope.launch {
                    val err = kotlinx.coroutines.withContext(io) {
                        val (f, why) = com.xenoorigin.xenion.ui.skin.OfflineSkin.fetch(n)
                        if (f == null) why else com.xenoorigin.xenion.ui.skin.OfflineSkin.save(ctx, acc.uuid, f.bytes, f.slim)
                    }
                    done(err)
                }
            }
        }
        if (has) {
            BasicText("Arms", style = Type.Small)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(if (!slim) "Classic ✓" else "Classic", primary = !slim) { com.xenoorigin.xenion.ui.skin.OfflineSkin.setSlim(ctx, acc.uuid, false); rev++; vm.skinRev++ }
                BigButton(if (slim) "Slim ✓" else "Slim", primary = slim) { com.xenoorigin.xenion.ui.skin.OfflineSkin.setSlim(ctx, acc.uuid, true); rev++; vm.skinRev++ }
            }
            BasicText("Classic = 4 px arms, Slim = 3 px arms. We guessed from the picture; switch if the arms look wrong.", style = Type.Small.copy(color = Xc.Muted))
        }
        msg?.let { BasicText(it, style = Type.Small.copy(color = if (it.startsWith("Saved") || it.endsWith("removed.")) Xc.Text else Color(0xFFFF9C9C))) }
        Row(Modifier.align(Alignment.End)) { BigButton("Done", primary = false, onClick = close) }
    }
}

@Composable
private fun OfflineDialog(vm: LauncherViewModel, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(close) {
        BasicText("~/offline", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
        BasicText("Player name", style = Type.Body.copy(fontSize = 16.sp))
        androidx.compose.foundation.text.BasicTextField(
            name, { name = it.take(16); error = null },
            singleLine = true,
            textStyle = Type.Mono.copy(fontSize = 18.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Xc.Accent),
            modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(8.dp))
                .background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).border(1.dp, com.xenoorigin.xenion.ui.pixel.Surf.Border, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 14.dp)
                .semantics { contentDescription = "Player name" },
        )
        BasicText(error ?: "3–16 letters, numbers or _. For players who own Minecraft: Java Edition.", style = Type.Small.copy(color = if (error != null) Color(0xFFFF9C9C) else Xc.Muted))
        Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Cancel", primary = false, onClick = close)
            BigButton("Add", primary = true) { error = vm.addOffline(name.trim()); if (error == null) close() }
        }
    }
}

@Composable
private fun MicrosoftCodeDialog(vm: LauncherViewModel, d: com.xenoorigin.xenion.account.DeviceLogin) {
    val ctx = LocalContext.current
    Dialog({ vm.cancelLogin() }) {
        BasicText("~/microsoft", style = Type.Mono.copy(fontSize = 14.sp, color = Xc.Accent))
        BasicText("Sign in on the Microsoft page and enter this code:", style = Type.Body)
        BasicText(d.userCode, style = Type.Mono.copy(fontSize = 34.sp, letterSpacing = 4.sp))
        BasicText(vm.loginStatus, style = Type.Small)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("Copy code", primary = false) {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("code", d.userCode))
                vm.notice = "Code copied."
            }
            BigButton("Open Microsoft page", primary = true) {
                runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(d.uri))) }
            }
            BigButton("Cancel", primary = false) { vm.cancelLogin() }
        }
    }
}

/** หน้าต่างกระจกทึบกลางจอ (แตะพื้นหลังเพื่อปิด) */
@Composable
private fun Dialog(onDismiss: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val maxH = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp
        Column(
            Modifier.width(540.dp).heightIn(max = maxH).clip(RoundedCornerShape(12.dp)).background(com.xenoorigin.xenion.ui.pixel.Surf.Outline).padding(2.dp)
                .glassPanel(20.dp, 0.97f).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

// ------------------------------------------------------------------ Mod check before Play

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

/** Button layout: import one from another launcher (Pojav, Amethyst, Mojo, Zalith 2, FCL) or go back to Aqualis's. */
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
                    "In use: " + (current ?: "Aqualis default") + ". Import a layout file from PojavLauncher, Amethyst, Mojo, Zalith 2 or Fold Craft Launcher.",
                    style = Type.Small,
                )
            }
            com.xenoorigin.xenion.ui.pixel.XenionButton("Import", size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !busy, enableParticles = false) {
                picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            if (current != null) com.xenoorigin.xenion.ui.pixel.XenionButton("Use default", variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enabled = !busy, enableParticles = false) {
                scope.launch {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.GameBridge.resetControls(ctx) } }
                    current = null; status = "Back to the Aqualis default layout."
                }
            }
        }
        if (status.isNotEmpty()) BasicText(status, style = Type.Small.copy(color = Xc.Accent))
    }
    Divider()
}
