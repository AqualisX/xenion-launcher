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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.drawscope.rotate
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
/** A small cartoon sticker for card titles: accent fill, ink outline and a little hard shadow. */
@Composable
internal fun StickerLabel(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(7.dp)
    Box(modifier.cartoon(shape, Xc.Accent, outline = 2.dp, shadow = 2.dp).padding(horizontal = 8.dp, vertical = 2.dp)) {
        BasicText(text, style = SectionLabel.copy(color = Xc.Stroke, fontWeight = FontWeight.Bold))
    }
}

internal val SectionLabel get() = Type.Small.copy(fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold)

/** "Good morning" until noon, "Good afternoon" until 5 pm, "Good evening" until 10 pm, then "Good night". */
internal fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

/**
 * Home (landscape), a lobby:
 * top = a greeting with your name and today's date, the picture button and your account;
 * left = On now: quick switches for the in-game Client mods, the ones that are on come first;
 * right = the stage: your 3D player on a podium under turning light rays, with the version and a big Play.
 * The 3D player hides while something covers the page (it is drawn above the app).
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    val ctx = LocalContext.current
    var choosingArt by remember { mutableStateOf(false) }
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    val skinVisible = showSkin && !choosingArt && !vm.launching && !(vm.updatePrompt && vm.update != null)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(start = 20.dp, end = 18.dp, top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Entrance(0, still, Modifier.fillMaxWidth()) { Greeting(vm) { choosingArt = true } }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Entrance(2, still, Modifier.weight(0.42f).fillMaxHeight()) { OnNowCard(vm, Modifier.fillMaxSize()) }
                Entrance(1, still, Modifier.weight(1f).fillMaxHeight()) { Stage(vm, stats, still, skinVisible) }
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
                style = Type.display(24), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                now.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.ENGLISH)) + "  ·  Ready when you are",
                style = Type.Small, maxLines = 1,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconChip(Glyph.IMAGE, "Change the player card picture", Modifier, onArt)
            AccountButton(vm, showName = true)
        }
    }
}

// ------------------------------------------------------------------------------------------------ player card

/**
 * The stage: the player card picture behind, light rays turning slowly behind your 3D player who
 * stands on a cartoon podium, and on the right the version, today's play time and a big Play.
 */
@Composable
private fun Stage(vm: LauncherViewModel, stats: PlayStats, still: Boolean, skinVisible: Boolean) {
    val ctx = LocalContext.current
    val art by produceState<Pair<ImageBitmap, Boolean>?>(null, vm.bannerRev) {
        value = withContext(Dispatchers.IO) { BannerArt.load(ctx)?.let { (b, own) -> b.asImageBitmap() to own } }
    }
    val acc = vm.accounts.activeAccount
    val shape = RoundedCornerShape(20.dp)
    BoxWithConstraints(Modifier.fillMaxSize().padding(end = 4.dp, bottom = 4.dp).hardShadow(shape, 4.dp, 4.dp).clip(shape).background(Surf.Panel)) {
        val playerW = maxWidth * 0.46f
        Crossfade(art, animationSpec = tween(if (still) 0 else 600), label = "art") { a ->
            if (a != null) Image(
                a.first, contentDescription = null, contentScale = ContentScale.Crop,
                filterQuality = if (a.second) FilterQuality.Medium else FilterQuality.Low,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.7f },
            )
        }
        // darker towards the right so the words and the button read well
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Surf.App.copy(alpha = 0.45f), 0.45f to Surf.App.copy(alpha = 0.6f), 1f to Surf.App.copy(alpha = 0.92f))))

        // the player's side: rays, spotlight, podium, the 3D player and a name tag
        Box(Modifier.width(playerW).fillMaxHeight()) {
            Sunburst(Modifier.fillMaxSize(), still)
            Column(Modifier.fillMaxSize().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                NameTag(acc?.name ?: "Player")
                Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 30.dp)) {
                    Podium(Modifier.fillMaxSize())
                    // the 3D player is drawn above the whole app, so a plain figure stands in while something covers the page
                    if (!skinVisible) PlayerSilhouette(Modifier.fillMaxHeight(0.86f).aspectRatio(0.5f).align(Alignment.TopCenter).padding(top = 8.dp))
                    else com.xenoorigin.xenion.ui.skin.SkinView(
                        Modifier.fillMaxSize(),
                        skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
                        still = still, tapRandom = true, cape = rememberCape(vm), gameDir = vm.gameDir, uuid = acc?.uuid,
                    )
                }
            }
        }
        BasicText(
            "Drag to spin  ·  tap for a move",
            style = Type.Small.copy(fontSize = 10.sp, color = OnArt.copy(alpha = 0.7f)),
            modifier = Modifier.align(Alignment.BottomStart).width(playerW).wrapContentWidth(Alignment.CenterHorizontally).padding(bottom = 9.dp),
        )

        // the right side: the version and Play
        Column(
            Modifier.align(Alignment.CenterEnd).width(maxWidth - playerW).fillMaxHeight().padding(start = 4.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            HeroInfo(vm, stats, Modifier.fillMaxWidth())
            PlayBlock(vm, still, Modifier.fillMaxWidth())
        }
        Box(Modifier.fillMaxSize().border(2.5.dp, Xc.Stroke, shape))
    }
}

/** Cartoon light rays behind the player, turning slowly (still with Reduce motion), and a soft spotlight. */
@Composable
private fun Sunburst(modifier: Modifier, still: Boolean) {
    val turn = if (still) null else rememberInfiniteTransition(label = "rays").animateFloat(
        0f, 360f, infiniteRepeatable(tween(60_000, easing = androidx.compose.animation.core.LinearEasing)), label = "a",
    )
    val accent = Xc.Accent
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height * 0.5f)
        val r = size.maxDimension * 1.2f
        val rays = 14
        val step = 360f / rays
        rotate(turn?.value ?: 0f, c) {
            for (k in 0 until rays) {
                val a0 = Math.toRadians((k * step).toDouble()); val a1 = Math.toRadians((k * step + step / 2f).toDouble())
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + r * kotlin.math.cos(a0).toFloat(), c.y + r * kotlin.math.sin(a0).toFloat())
                    lineTo(c.x + r * kotlin.math.cos(a1).toFloat(), c.y + r * kotlin.math.sin(a1).toFloat())
                    close()
                }
                drawPath(path, accent.copy(alpha = 0.11f))
            }
        }
        val rr = size.minDimension * 0.62f
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.38f), accent.copy(alpha = 0.08f), Color.Transparent), c, rr), rr, c)
    }
}

/**
 * A round cartoon podium under the player's feet: a thick disc with an ink outline and a hard shadow.
 * The 3D view keeps the feet about 90% of the way down, so the top of the disc sits there.
 */
@Composable
private fun Podium(modifier: Modifier) {
    val top = Surf.Card; val side = Xc.Accent; val ink = Xc.Stroke
    Canvas(modifier) {
        val w = (size.height * 0.62f).coerceAtMost(size.width * 0.9f)
        val eh = w * 0.24f
        val thick = 12.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height * 0.9f
        val left = cx - w / 2f
        val line = 2.5.dp.toPx()
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(line)
        drawOval(ink, Offset(left + 4.dp.toPx(), cy - eh / 2f + thick + 4.dp.toPx()), Size(w, eh))
        drawOval(side, Offset(left, cy - eh / 2f + thick), Size(w, eh))
        drawRect(side, Offset(left, cy), Size(w, thick))
        drawOval(ink, Offset(left, cy - eh / 2f + thick), Size(w, eh), style = stroke)
        drawLine(ink, Offset(left, cy), Offset(left, cy + thick), line)
        drawLine(ink, Offset(left + w, cy), Offset(left + w, cy + thick), line)
        drawOval(top, Offset(left, cy - eh / 2f), Size(w, eh))
        drawOval(Color.White.copy(alpha = 0.10f), Offset(left + w * 0.18f, cy - eh * 0.32f), Size(w * 0.64f, eh * 0.5f))
        drawOval(ink, Offset(left, cy - eh / 2f), Size(w, eh), style = stroke)
    }
}

/** "Name  You" over the player's head, like the game's own name tag. */
@Composable
private fun NameTag(name: String) {
    Row(
        Modifier.cartoon(RoundedCornerShape(9.dp), Surf.Card, outline = 2.dp, shadow = 3.dp)
            .padding(start = 9.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(name, style = Type.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Xc.Text), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
        BasicText(
            "You", style = Type.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Xc.Stroke),
            modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Xc.Accent).padding(horizontal = 5.dp, vertical = 1.dp),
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
            style = Type.display(30, Color.White).copy(shadow = TextShadow),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { vm.tab = Tab.PROFILES }
                .semantics { contentDescription = "Minecraft ${VersionLabel.gameVersion(p.versionId)}. Tap for versions." },
        )
        if (VersionLabel.gameVersion(p.versionId) == MainVersion.GAME) BasicText(MainVersion.NAME, style = Type.Body.copy(fontSize = 14.sp, color = OnArt, fontWeight = FontWeight.SemiBold), maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val streak = stats.streak(today)
            StatChip(Glyph.CLOCK, "Today " + PlayStats.formatDuration(stats.on(today)))
            if (stats.totalSeconds >= 60) StatChip(Glyph.STATS, PlayStats.formatDuration(stats.totalSeconds) + " total")
            if (streak > 0) StatChip(Glyph.CHECK, if (streak == 1) "Played today" else "$streak days in a row")
            else if (stats.lastPlayedMs > 0) StatChip(Glyph.CLOCK, "Last " + PlayStats.formatAgo(stats.lastPlayedMs, System.currentTimeMillis()).lowercase())
        }
    }
}

@Composable
private fun StatChip(glyph: Glyph, text: String) {
    Row(
        Modifier.padding(end = 2.dp, bottom = 2.dp).cartoon(RoundedCornerShape(8.dp), Surf.Card, outline = 2.dp, shadow = 2.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        GlyphIcon(glyph, Xc.Accent, Modifier.size(11.dp))
        BasicText(text, style = Type.Small.copy(fontSize = 11.sp, color = Xc.Text), maxLines = 1)
    }
}

@Composable
private fun PlayBlock(vm: LauncherViewModel, still: Boolean, modifier: Modifier) {
    val p = vm.selected
    val enabled = HomeRules.playEnabled(p.state)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.fillMaxWidth())
        XenionButton(
            when { enabled -> "Play"; p.state == InstallState.INSTALLING -> "Installing…"; else -> "Install" },
            Modifier.fillMaxWidth().playGlow(enabled && !vm.launching, still),
            variant = ButtonVariant.EMERALD,
            size = ButtonSize.HERO,
            icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
            enabled = p.state != InstallState.INSTALLING,
            isLoading = vm.launching && vm.launchStatus != null,
            enableHeroGlint = true,
        ) { vm.play() }
        BasicText(VersionLabel.title(p.versionId), style = Type.Small.copy(fontSize = 11.sp, color = OnArt.copy(alpha = 0.8f)), maxLines = 1)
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
        modifier.size(40.dp).cartoon(shape, Surf.Card, outline = 2.dp, shadow = 3.dp)
            .pressable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, Xc.Text, Modifier.size(16.dp)) }
}

// ------------------------------------------------------------------------------------------------ bottom cards

private fun Modifier.dashCard(): Modifier = this.glassPanel(16.dp, 0.8f).padding(12.dp)

/** Quick switches for the in-game Client mods: the ones that are on come first, tap to turn any on or off. */
@Composable
private fun OnNowCard(vm: LauncherViewModel, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val values by produceState(emptyMap<String, String>(), vm.tab, vm.launching, vm.clientRev) {
        value = withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.ClientTools.read(vm.gameDir) }.getOrDefault(emptyMap()) }
    }
    val tools = com.xenoorigin.xenion.engine.ClientTools.TOOLS
    val onCount = tools.count { values[it.key] == "1" }
    // the order is fixed once per visit, so a row does not jump away under your finger
    var order by remember { mutableStateOf<List<String>?>(null) }
    if (order == null && values.isNotEmpty()) order = tools.sortedByDescending { values[it.key] == "1" }.map { it.key }
    val rows = order?.mapNotNull { k -> tools.firstOrNull { it.key == k } } ?: tools
    Column(modifier.dashCard(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StickerLabel("ON NOW")
            Spacer(Modifier.weight(1f))
            BasicText("$onCount on", style = Type.Small.copy(fontSize = 11.sp, color = Xc.Muted))
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(rows, key = { it.key }) { t ->
                val isOn = values[t.key] == "1"
                Row(Modifier.animateItem().fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.xenoorigin.xenion.engine.ToolIcon(t.key, if (isOn) Xc.Accent else Xc.Muted, Modifier.size(16.dp))
                    BasicText(t.title, style = Type.Body.copy(fontSize = 12.sp, color = if (isOn) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(Modifier.graphicsLayer { scaleX = 0.72f; scaleY = 0.72f }) {
                        XSwitch(isOn) {
                            scope.launch {
                                withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.gameDir, t.key, !isOn) }
                                vm.clientRev++
                            }
                        }
                    }
                }
            }
        }
        XenionButton("All client mods", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM) { vm.tab = Tab.MODS }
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
            BasicText("PLAYER CARD PICTURE", style = SectionLabel.copy(color = Surf.Text))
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
