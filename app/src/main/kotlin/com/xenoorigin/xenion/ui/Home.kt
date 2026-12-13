package com.xenoorigin.xenion.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.account.AccountType
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.MaterialTile
import com.xenoorigin.xenion.ui.pixel.PixelBadge
import com.xenoorigin.xenion.ui.pixel.Silkscreen
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val TextShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 8f)
private val OnArt = Color(0xFFDCE7FA)
private val SectionLabel get() = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Xc.Text)

/** "Good morning" until noon, "Good afternoon" until 5 pm, "Good evening" until 10 pm, then "Good night". */
internal fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

/**
 * Home (landscape), a dashboard:
 * top = a greeting with your name and today's date;
 * middle = your player card: your skin's face with a name tag, the version, today's time, streak and Play;
 * bottom = Client mods (how many are on, and switches for the ones that are on) and the newest note.
 * Cards rise in one after another; Reduce motion shows them at once.
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    val ctx = LocalContext.current
    var choosingArt by remember { mutableStateOf(false) }
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    val news by produceState(News.BUILT_IN) {
        value = withContext(Dispatchers.IO) { News.load(ctx.cacheDir) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Entrance(0, still, Modifier.fillMaxWidth()) { Greeting(vm) { choosingArt = true } }
            Entrance(1, still, Modifier.fillMaxWidth().weight(1.1f)) {
                HeroCard(vm, stats, still)
            }
            Entrance(2, still, Modifier.fillMaxWidth().weight(1f)) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ClientModsCard(vm, Modifier.weight(1f).fillMaxHeight())
                    NewsCard(news, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
        AnimatedVisibility(choosingArt, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            ArtSheet(vm, haze) { choosingArt = false }
        }
    }
}

/** Cards come in one by one: rise a little, grow from 96% and fade in, on a soft spring. */
@Composable
private fun Entrance(index: Int, still: Boolean, modifier: Modifier, onDone: () -> Unit = {}, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay(40L + 110L * index)
            p.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 170f))
        }
        onDone()
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * 22.dp.toPx()
            val s = 0.96f + 0.04f * v
            scaleX = s; scaleY = s
        },
    ) { content() }
}

// ------------------------------------------------------------------------------------------------ greeting

@Composable
private fun Greeting(vm: LauncherViewModel, onArt: () -> Unit) {
    val now = remember { java.time.LocalDateTime.now() }
    val name = vm.accounts.activeAccount?.name
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(
                greeting(now.hour) + (name?.let { ", $it" } ?: ""),
                style = Type.Title.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.ENGLISH)),
                style = Type.Small, maxLines = 1,
            )
        }
        IconChip(Glyph.IMAGE, "Change the player card picture", Modifier, onArt)
    }
}

// ------------------------------------------------------------------------------------------------ player card

@Composable
private fun HeroCard(vm: LauncherViewModel, stats: PlayStats, still: Boolean) {
    val ctx = LocalContext.current
    val art by produceState<Pair<ImageBitmap, Boolean>?>(null, vm.bannerRev) {
        value = withContext(Dispatchers.IO) { BannerArt.load(ctx)?.let { (b, own) -> b.asImageBitmap() to own } }
    }
    val shape = RoundedCornerShape(18.dp)
    BoxWithConstraints(Modifier.fillMaxSize().clip(shape).background(Surf.Panel)) {
        val cardW = maxWidth
        Crossfade(art, animationSpec = tween(if (still) 0 else 600), label = "art") { a ->
            if (a != null) Image(
                a.first, contentDescription = null, contentScale = ContentScale.Crop,
                filterQuality = if (a.second) FilterQuality.Medium else FilterQuality.Low,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // darker on the left so the words read well over the picture
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Surf.App.copy(alpha = 0.9f), 0.6f to Surf.App.copy(alpha = 0.6f), 1f to Surf.App.copy(alpha = 0.35f))))
        Box(Modifier.fillMaxSize().glassLight().border(1.dp, Color.White.copy(alpha = 0.08f), shape))

        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // the player's face, with a name tag over it
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp).fillMaxHeight().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                NameTag(vm.accounts.activeAccount?.name ?: "Player")
                val faceShape = RoundedCornerShape(16.dp)
                com.xenoorigin.xenion.ui.skin.SkinFaceImage(
                    com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
                    vm.accounts.activeAccount?.uuid, vm.gameDir,
                    Modifier.weight(1f, fill = false).aspectRatio(1f).sizeIn(maxWidth = 120.dp, maxHeight = 120.dp)
                        .clip(faceShape)
                        .semantics { contentDescription = "Your skin" }
                        .pressable { vm.tab = Tab.SKINS },
                    refresh = vm.installedRev to vm.skinRev,
                )
            }
            HeroInfo(vm, stats, Modifier.weight(1f).padding(vertical = 14.dp))
            PlayBlock(vm, still, Modifier.padding(end = 18.dp).width((cardW * 0.26f).coerceIn(170.dp, 280.dp)))
        }
    }
}

/** "Name  You" over the player's head, like the game's own name tag. */
@Composable
private fun NameTag(name: String) {
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(name, style = Type.Body.copy(fontSize = 12.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 110.dp))
        BasicText(
            "You", style = Type.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White),
            modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Xc.Accent.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun HeroInfo(vm: LauncherViewModel, stats: PlayStats, modifier: Modifier) {
    val p = vm.selected
    val fabric = p.loader == "Fabric"
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = if (!fabric) 0 else withContext(Dispatchers.IO) { Mods.list(Mods.dir(vm.gameDir, VersionLabel.gameVersion(p.versionId))).count { it.enabled } }
    }
    val pack by produceState<String?>(null, vm.modsRev, vm.tab) {
        value = if (!fabric) null else withContext(Dispatchers.IO) { vm.activeModpackTitle() }
    }
    val today = remember { java.time.LocalDate.now() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FabricPill()
            val line = when {
                p.state == InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                p.state == InstallState.NOT_INSTALLED -> "Not installed yet"
                fabric && pack != null -> "Modpack: $pack  ·  $modsOn mods"
                fabric -> "$modsOn mods on"
                vm.fabricFor(p.versionId) != null -> "Mods are in the Fabric version"
                else -> "No mods"
            }
            BasicText(line, style = Type.Small.copy(color = OnArt), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // the version, big; tap to see versions
        BasicText(
            "Minecraft " + VersionLabel.gameVersion(p.versionId),
            style = Type.Title.copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp, color = Color.White, shadow = TextShadow),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { vm.tab = Tab.PROFILES }
                .semantics { contentDescription = "Minecraft ${VersionLabel.gameVersion(p.versionId)}. Tap for versions." },
        )
        BasicText(playLine(stats, today), style = Type.Small.copy(fontSize = 13.sp, color = OnArt), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One short line about your play time: today, all time and the streak, only what has something to say. */
internal fun playLine(stats: PlayStats, today: java.time.LocalDate): String {
    if (stats.totalSeconds < 60) return "You haven't played yet"
    val parts = mutableListOf("${PlayStats.formatDuration(stats.on(today))} today", "${PlayStats.formatDuration(stats.totalSeconds)} in all")
    val streak = stats.streak(today)
    if (streak > 1) parts += "$streak days in a row"
    return parts.joinToString("  ·  ")
}

@Composable
private fun PlayBlock(vm: LauncherViewModel, still: Boolean, modifier: Modifier) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.fillMaxWidth())
        XenionButton(
            when { enabled -> "Play"; p.state == InstallState.INSTALLING -> "Installing…"; else -> "Install" },
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.EMERALD,
            size = ButtonSize.HERO,
            icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
            enabled = p.state != InstallState.INSTALLING,
            isLoading = vm.launching && vm.launchStatus != null,
        ) { vm.play() }
    }
}

/** A soft light that breathes around the Play button. */
private fun Modifier.playGlow(on: Boolean, still: Boolean): Modifier = composed {
    val breathe = if (on && !still) rememberInfiniteTransition(label = "glow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b",
    ) else null
    val glow = ButtonVariant.EMERALD.top
    drawBehind {
        if (!on) return@drawBehind
        val k = breathe?.value ?: 0.5f
        val r = 16.dp.toPx()
        for (i in 1..3) {
            val o = (i * 3f + k * 3f).dp.toPx()
            drawRoundRect(
                glow.copy(alpha = (0.14f - i * 0.03f) * (0.6f + 0.4f * k)),
                topLeft = Offset(-o, -o), size = Size(size.width + 2 * o, size.height + 2 * o), cornerRadius = CornerRadius(r + o),
            )
        }
    }
}

/** Round icon button (44dp, the smallest comfortable touch size). */
@Composable
private fun IconChip(glyph: Glyph, label: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.size(44.dp).clip(shape).background(Surf.Card).border(1.dp, Surf.Border, shape)
            .pressable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, Xc.Text, Modifier.size(16.dp)) }
}

// ------------------------------------------------------------------------------------------------ bottom cards

private fun Modifier.dashCard(): Modifier = this.glassPanel(16.dp, 0.8f).padding(12.dp)

/**
 * Client mods: how many are on, and the ones that are on with a switch to turn them off before
 * you play. Manage opens the Mods page for the rest.
 */
@Composable
private fun ClientModsCard(vm: LauncherViewModel, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val values by produceState(emptyMap<String, String>(), vm.tab, vm.launching, vm.clientRev) {
        value = withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.ClientTools.read(vm.gameDir) }.getOrDefault(emptyMap()) }
    }
    val tools = com.xenoorigin.xenion.engine.ClientTools.TOOLS
    val on = tools.filter { values[it.key] == "1" }
    Column(modifier.dashCard(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText("Client mods", style = SectionLabel)
            BasicText("  ${animatedCount(on.size.toLong())} of ${tools.size} on", style = Type.Small.copy(fontSize = 12.sp), modifier = Modifier.weight(1f))
            BasicText(
                "Manage", style = Type.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Xc.Accent),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).pressable { vm.tab = Tab.MODS }.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
        if (on.isEmpty()) BasicText("None are on. Turn some on in Mods or from the Client menu in game.", style = Type.Small.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 6.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(on, key = { _, t -> t.key }) { i, t ->
                Row(Modifier.animateItem().staggerIn(i).fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.xenoorigin.xenion.engine.ToolIcon(t.key, Xc.Muted, Modifier.size(16.dp))
                    BasicText(t.title, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(Modifier.graphicsLayer { scaleX = 0.72f; scaleY = 0.72f }) {
                        XSwitch(true) {
                            scope.launch {
                                withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.gameDir, t.key, false) }
                                vm.clientRev++
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The newest note from the news list: what changed in plain words. */
@Composable
private fun NewsCard(news: List<NewsItem>, modifier: Modifier) {
    val n = news.firstOrNull()
    Column(modifier.dashCard(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText("What's new", style = SectionLabel, modifier = Modifier.weight(1f))
            if (n != null) BasicText("${n.version}${if (n.date.isNotEmpty()) "  ·  ${n.date}" else ""}", style = Type.Small.copy(fontSize = 12.sp), maxLines = 1)
        }
        if (n != null) {
            BasicText(n.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (n.summary.isNotEmpty()) BasicText(n.summary, style = Type.Small.copy(fontSize = 12.sp, lineHeight = 17.sp), maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------------------------------------ เล่นล่าสุด

/** เวอร์ชันที่จะแสดง: ที่เคยเล่น (ล่าสุดก่อน) แล้วตามด้วยที่ติดตั้งแต่ยังไม่เคยเล่น */
internal fun lastPlayedRows(stats: PlayStats, installed: List<String>, limit: Int = 3): List<Pair<String, VersionPlay?>> {
    val played = stats.recent().filter { it.first in installed }
    val rest = installed.filter { id -> played.none { it.first == id } }.map { it to null }
    return (played + rest).take(limit)
}

// ------------------------------------------------------------------------------------------------ แผงเลือกเวอร์ชัน / ภาพพื้นหลัง

/** เลือกภาพแบนเนอร์: ภาพของ Xenion, รูปจากเครื่อง (ตัวเลือกรูปของระบบ ไม่ต้องขอสิทธิ์) หรือภาพหน้าจอจากเกม */
@Composable
private fun ArtSheet(vm: LauncherViewModel, haze: HazeState, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val own by produceState(false, vm.bannerRev) { value = withContext(Dispatchers.IO) { BannerArt.file(ctx.filesDir).isFile } }
    val shots by produceState(emptyList<File>()) { value = withContext(Dispatchers.IO) { BannerArt.screenshots(vm.gameDir) } }
    val defaultThumb by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching { android.graphics.BitmapFactory.decodeResource(ctx.resources, com.xenoorigin.xenion.R.drawable.banner_default)?.asImageBitmap() }.getOrNull()
        }
    }
    fun apply(work: () -> Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { work() }
            busy = false
            if (ok) { vm.bannerRev++; close() } else vm.notice = "Couldn't open that picture."
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) apply { BannerArt.saveFromUri(ctx, uri) }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { close() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth(0.86f).glass(haze, 14.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BasicText("Player card picture", style = SectionLabel)
            BasicText("Pick a picture for your player card on Home. It stays on this phone.", style = Type.Small)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item("xenion") {
                    ArtTile("Aqualis", selected = !own, onClick = { apply { BannerArt.reset(ctx); true } }) {
                        defaultThumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.None) }
                    }
                }
                item("photos") {
                    ArtTile("Photos", selected = false, onClick = {
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Box(Modifier.fillMaxSize().background(Surf.Card), contentAlignment = Alignment.Center) {
                            GlyphIcon(Glyph.PLUS, Surf.Text, Modifier.size(18.dp))
                        }
                    }
                }
                items(shots, key = { it.path }) { f ->
                    val thumb by produceState<ImageBitmap?>(null, f) { value = withContext(Dispatchers.IO) { BannerArt.thumb(f)?.asImageBitmap() } }
                    ArtTile("Screenshot", selected = false, onClick = { apply { BannerArt.saveFromFile(ctx, f) } }) {
                        thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
            if (shots.isEmpty()) BasicText("Tip: press F2 in the game to take a screenshot. It will show up here.", style = Type.Small.copy(fontSize = 11.sp))
            if (busy) ExpBar(null)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                XenionButton("Done", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
            }
        }
    }
}

@Composable
private fun ArtTile(label: String, selected: Boolean, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.width(132.dp).height(76.dp).clip(shape).background(Surf.Card)
                .border(if (selected) 2.dp else 1.dp, if (selected) ButtonVariant.EMERALD.top else Surf.Border, shape)
                .pressable(onClick = onClick).semantics { contentDescription = label },
            content = content,
        )
        BasicText(label, style = Type.Small.copy(fontSize = 11.sp, color = if (selected) Surf.Text else Surf.Muted))
    }
}
