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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

/** เงาแข็งใต้ตัวหนังสือบนภาพ */
private val TextShadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 3f), 0f)
private val CardShape = RoundedCornerShape(14.dp)
private val Label = TextStyle(fontFamily = Silkscreen, fontSize = 10.sp, letterSpacing = 1.5.sp, color = Surf.Muted)
private val OnArt = Color(0xFFDCE7FA)

/** การ์ดพื้นทึบมุมมนขอบบาง (แบบเดียวกันทั้งหน้า) */
private fun Modifier.card(): Modifier = this.clip(CardShape).background(Surf.Panel).border(1.dp, Surf.Border, CardShape)

/**
 * หน้า Home (แนวนอน)
 * ซ้าย = แบนเนอร์ใหญ่: ภาพพื้นหลังที่เลือกเองได้ (ค่อยๆ ขยับช้าๆ) + Steve + บัญชี + เวอร์ชัน + ปุ่ม PLAY + เวลาเล่น
 * ขวา = "เล่นล่าสุด" (เลือกเวอร์ชันได้ในแตะเดียว) และข่าวอัปเดตของ Xenion
 * การ์ดทั้งสามเลื่อนขึ้นมาทีละใบแบบสปริงตอนเปิดหน้า; ลดการเคลื่อนไหว = แสดงทันที ภาพไม่ขยับ
 */
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    val ctx = LocalContext.current
    var picking by remember { mutableStateOf(false) }
    var choosingArt by remember { mutableStateOf(false) }
    var bannerIn by remember { mutableStateOf(still) }
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    val installed by produceState(emptyList<String>(), vm.installedRev) {
        value = withContext(Dispatchers.IO) { InstalledVersions.list(vm.gameDir, vm.javaOk) }
    }
    val news by produceState(News.BUILT_IN) {
        value = withContext(Dispatchers.IO) { News.load(ctx.cacheDir) }
    }
    val build = remember { runCatching { com.xenoorigin.xenion.update.Updater.currentVersionCode(ctx) }.getOrDefault(0) }

    Box(Modifier.fillMaxSize()) {
        Entrance(0, still, Modifier.fillMaxSize().padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), onDone = { bannerIn = true }, slide = false) {
            LobbyScene(
                vm, stats, still, news, build,
                skinOn = showSkin && bannerIn && !picking && !choosingArt && !vm.launching,
                onPick = { vm.tab = Tab.PROFILES }, onArt = { choosingArt = true },
            )
        }

        AnimatedVisibility(choosingArt, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            ArtSheet(vm, haze) { choosingArt = false }
        }
    }
}

/** การ์ดโผล่ขึ้นมาทีละใบ: เลื่อนขึ้น + ขยายจาก 97% + จางเข้า แบบสปริง (หน่วงตามลำดับ) */
@Composable
private fun Entrance(index: Int, still: Boolean, modifier: Modifier, onDone: () -> Unit = {}, slide: Boolean = true, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay(60L + 150L * index)
            p.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 140f))
        }
        onDone()
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = v.coerceIn(0f, 1f)
            // the picture slides in from the left, the cards on the right from the right, all rising a little
            if (slide) {
                translationX = (1f - v) * (if (index == 0) -48 else 56).dp.toPx()
                translationY = (1f - v) * 28.dp.toPx()
                rotationZ = (1f - v) * (if (index == 0) -1.2f else 1.2f)
            }
            val s = (if (slide) 0.94f else 0.97f) + (if (slide) 0.06f else 0.03f) * v
            scaleX = s; scaleY = s
        },
    ) { content() }
}

/** The lines over the picture come up one after another, after the card itself. */
private fun Modifier.rise(index: Int, still: Boolean): Modifier = composed {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) { delay(380L + 110L * index); p.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 180f)) }
    }
    graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * 18.dp.toPx() }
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
        for (i in 1..4) {
            val o = (i * 3f + k * 4f).dp.toPx()
            drawRoundRect(
                glow.copy(alpha = (0.16f - i * 0.03f) * (0.6f + 0.4f * k)),
                topLeft = Offset(-o, -o), size = Size(size.width + 2 * o, size.height + 2 * o), cornerRadius = CornerRadius(r + o),
            )
        }
    }
}

// ------------------------------------------------------------------------------------------------ แบนเนอร์

/**
 * The lobby: the whole Home is one living scene. The picture drifts slowly, light motes rise,
 * beams of light sway and water moves along the bottom. Your player stands big in the middle on a
 * glowing ring; tap them for a random move or pick one under their feet. Around them: account and
 * art at the top left, Play at the bottom left, the version and news on the right.
 */
@Composable
private fun LobbyScene(
    vm: LauncherViewModel, stats: PlayStats, still: Boolean, news: List<NewsItem>, build: Int,
    skinOn: Boolean, onPick: () -> Unit, onArt: () -> Unit,
) {
    val ctx = LocalContext.current
    val art by produceState<Pair<ImageBitmap, Boolean>?>(null, vm.bannerRev) {
        value = withContext(Dispatchers.IO) { BannerArt.load(ctx)?.let { (b, own) -> b.asImageBitmap() to own } }
    }
    var pose by remember { mutableStateOf<com.xenoorigin.xenion.ui.skin.PoseRequest?>(null) }
    BoxWithConstraints(Modifier.fillMaxSize().card()) {
        // ภาพพื้นหลัง: ขยับช้าๆ ไปมา (Ken Burns) 28 วิ/รอบ; เปลี่ยนภาพ = ค่อยๆ จางสลับ
        val drift = if (!still) rememberInfiniteTransition(label = "drift").animateFloat(
            0f, 1f, infiniteRepeatable(tween(28_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "kb",
        ) else null
        Crossfade(art, animationSpec = tween(if (still) 0 else 700), label = "art") { a ->
            if (a != null) Image(
                a.first, contentDescription = null, contentScale = ContentScale.Crop,
                filterQuality = if (a.second) FilterQuality.Medium else FilterQuality.Low,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val t = drift?.value ?: 0.5f
                    val s = 1.05f + 0.07f * t
                    scaleX = s; scaleY = s
                    translationX = (t - 0.5f) * size.width * 0.035f
                    translationY = (0.5f - t) * size.height * 0.015f
                },
            ) else Box(Modifier.fillMaxSize().background(Surf.Card))
        }
        // darker at the bottom and at both sides so the text and cards read well; the middle stays bright
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.55f), 0.36f to Color.Transparent, 0.66f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.5f),
        )))
        LobbyLights(still, Modifier.fillMaxSize())
        WaterLayer(still, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.24f))

        val sideL = (maxWidth * 0.34f).coerceIn(230.dp, 340.dp)
        val sideR = (maxWidth * 0.30f).coerceIn(230.dp, 320.dp)
        val middle = (maxWidth - sideL - sideR).coerceAtLeast(160.dp)
        val poseBar = 52.dp
        val playerH = (maxHeight - poseBar - 8.dp).coerceAtLeast(140.dp)

        // the player, centred between the left and right columns, on a glowing ring
        Box(Modifier.align(Alignment.BottomStart).offset(x = sideL).width(middle).fillMaxHeight()) {
            Pedestal(still, Modifier.align(Alignment.BottomCenter).padding(bottom = poseBar - 6.dp).width(middle * 0.8f).height(44.dp))
            if (skinOn) SkinView(
                skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
                still = vm.settings.bool(Setting.ReduceMotion),
                request = pose, tapRandom = true, fitMoves = true,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = poseBar + 2.dp).fillMaxWidth().height(playerH),
            )
            PoseBar(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(poseBar)) { a ->
                pose = com.xenoorigin.xenion.ui.skin.PoseRequest(a, (pose?.id ?: 0) + 1)
            }
        }

        Row(Modifier.align(Alignment.TopStart).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AccountPill(vm, Modifier)
            IconChip(Glyph.IMAGE, "Change background art", Modifier, onArt)
        }
        HeroBlock(vm, stats, still, onPick, Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 16.dp).width(sideL - 24.dp))

        // right column: the version card and what's new
        Column(
            Modifier.align(Alignment.TopEnd).width(sideR).fillMaxHeight().padding(top = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.fillMaxWidth().rise(1, still)) { MainVersionCard(vm, compact = true, Modifier.fillMaxWidth()) }
            Box(Modifier.fillMaxWidth().weight(1f).rise(2, still)) { NewsCard(news, build, glassy = true) }
        }
    }
}

/** Moves to pick under the player: Random first, then each move by name. */
@Composable
private fun PoseBar(modifier: Modifier, play: (com.xenoorigin.xenion.ui.skin.Action) -> Unit) {
    val random = remember { kotlin.random.Random(System.nanoTime()) }
    var last by remember { mutableStateOf<com.xenoorigin.xenion.ui.skin.Action?>(null) }
    LazyRow(
        modifier, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
    ) {
        item("random") {
            PoseChip("Random", accent = true) {
                val a = com.xenoorigin.xenion.ui.skin.Pose.next(random, last); last = a; play(a)
            }
        }
        items(com.xenoorigin.xenion.ui.skin.Pose.PICKABLE, key = { it.name }) { a ->
            PoseChip(a.label) { last = a; play(a) }
        }
    }
}

@Composable
private fun PoseChip(label: String, accent: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.height(40.dp).clip(shape)
            .background(if (accent) ButtonVariant.EMERALD.top.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.5f))
            .border(1.dp, Color.White.copy(alpha = if (accent) 0.3f else 0.14f), shape)
            .pressable(onClick = onClick).semantics { contentDescription = "Play move: $label" }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Body.copy(fontSize = 12.sp, color = Color.White), maxLines = 1) }
}

/** A glowing ring on the ground under the player that breathes slowly. */
@Composable
private fun Pedestal(still: Boolean, modifier: Modifier) {
    val k = if (still) null else rememberInfiniteTransition(label = "ped").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p",
    )
    val glow = Color(0xFF36C6FF)
    Canvas(modifier) {
        val v = k?.value ?: 0.5f
        drawOval(Brush.radialGradient(listOf(glow.copy(alpha = 0.32f + 0.12f * v), Color.Transparent), center = center, radius = size.width / 2f),
            topLeft = Offset.Zero, size = size)
        val inset = size.width * (0.18f - 0.03f * v)
        drawOval(glow.copy(alpha = 0.55f + 0.25f * v), topLeft = Offset(inset, size.height * 0.3f),
            size = Size(size.width - 2 * inset, size.height * 0.4f), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
    }
}

/** Light motes rising through the scene and soft beams of light swaying from the top. Still with "Reduce motion". */
@Composable
private fun LobbyLights(still: Boolean, modifier: Modifier) {
    val time by produceState(0f, still) {
        if (still) return@produceState
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { value = (it - start) / 1_000_000_000f }
    }
    val motes = remember { List(28) { i -> floatArrayOf(((i * 37) % 100) / 100f, 0.03f + ((i * 13) % 7) / 100f, 1f + ((i * 29) % 3), ((i * 61) % 100) / 100f) } }
    val light = Color(0xFFBFEFFF)
    Canvas(modifier) {
        val w = size.width; val h = size.height
        // beams
        for (b in 0..2) {
            val sway = kotlin.math.sin(time * 0.25f + b * 2.1f) * w * 0.03f
            val x = w * (0.28f + 0.22f * b) + sway
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x - w * 0.03f, 0f); lineTo(x + w * 0.03f, 0f)
                lineTo(x + w * 0.13f + sway, h); lineTo(x - w * 0.02f + sway, h); close()
            }
            val a = 0.05f + 0.025f * kotlin.math.sin(time * 0.5f + b)
            drawPath(path, Brush.verticalGradient(listOf(light.copy(alpha = a), Color.Transparent), startY = 0f, endY = h * 0.9f))
        }
        // motes
        for (m in motes) {
            val (x0, speed, r, phase) = m
            val p = ((time * speed + phase) % 1f)
            val y = h * (1f - p)
            val x = w * x0 + kotlin.math.sin(time * 0.8f + phase * 6.28f) * 10.dp.toPx()
            val fade = kotlin.math.sin(p * kotlin.math.PI.toFloat())
            drawCircle(light.copy(alpha = 0.45f * fade), radius = r.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
private fun HeroBlock(vm: LauncherViewModel, stats: PlayStats, still: Boolean, onPick: () -> Unit, modifier: Modifier) {
    val p = vm.selected
    val fabric = p.loader == "Fabric"
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = if (!fabric) 0 else withContext(Dispatchers.IO) { Mods.list(Mods.dir(vm.gameDir, VersionLabel.gameVersion(p.versionId))).count { it.enabled } }
    }
    val pack by produceState<String?>(null, vm.modsRev, vm.tab) {
        value = if (!fabric) null else withContext(Dispatchers.IO) { vm.activeModpackTitle() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.rise(0, still), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FabricPill()
            val line = when {
                p.state == InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                p.state == InstallState.NOT_INSTALLED -> "Not installed yet"
                fabric && pack != null -> "Modpack: $pack  ·  $modsOn mods"
                fabric -> "$modsOn mods on"
                vm.fabricFor(p.versionId) != null -> "Mods are in the Fabric version"
                else -> "No mods"
            }
            BasicText(line, style = Type.Body.copy(fontSize = 12.sp, color = OnArt, shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // ชื่อเวอร์ชันตัวใหญ่ แตะเพื่อเปลี่ยน; เปลี่ยนแล้วเลื่อนสลับขึ้นนุ่มๆ
        Row(
            Modifier.rise(1, still).clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { onPick() }
                .semantics { contentDescription = "Minecraft ${MainVersion.GAME}. Tap for version details." }
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnimatedContent(
                p.versionId,
                transitionSpec = {
                    if (still) EnterTransition.None togetherWith ExitTransition.None
                    else (slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(240))) togetherWith
                        (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(160)))
                },
                label = "title",
            ) { id ->
                BasicText(
                    VersionLabel.gameVersion(id),
                    style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, letterSpacing = (-0.5).sp, color = Color.White, shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 4f), 18f)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.rise(2, still)) { PlayTimeLine(stats, still, vm.settings.bool(Setting.PlayRecap)) }
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.padding(vertical = 2.dp))
        val enabled = HomeRules.playEnabled(p.state)
        XenionButton(
            when { enabled -> "Play"; p.state == InstallState.INSTALLING -> "Installing…"; else -> "Install ${MainVersion.GAME}" },
            Modifier.rise(3, still).padding(top = 4.dp).playGlow(enabled && !vm.launching, still).fillMaxWidth().widthIn(max = 300.dp),
            variant = ButtonVariant.EMERALD,
            size = ButtonSize.HERO,
            icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
            enabled = p.state != InstallState.INSTALLING,
            isLoading = vm.launching && vm.launchStatus != null,
            enableHeroGlint = true,
        ) { vm.play() }
    }
}

/** "14h 20m played · last 2h ago" ตัวเลขนับขึ้นตอนเปิดหน้า */
@Composable
private fun PlayTimeLine(stats: PlayStats, still: Boolean, recap: Boolean) {
    val minutes by animateIntAsState((stats.totalSeconds / 60).toInt(), if (still) snap() else tween(1100, easing = FastOutSlowInEasing), label = "mins")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        GlyphIcon(Glyph.CLOCK, ButtonVariant.EMERALD.top, Modifier.size(12.dp))
        val ago = if (stats.lastPlayedMs > 0) PlayStats.formatAgo(stats.lastPlayedMs, System.currentTimeMillis()).lowercase() else null
        val line = when {
            recap && stats.totalSeconds >= 60 -> "${PlayStats.formatDuration(minutes * 60L)} played" + (ago?.let { "  ·  last $it" } ?: "")
            ago != null -> "Last played $ago"
            else -> "Ready when you are"
        }
        BasicText(line, style = Type.Body.copy(fontSize = 12.sp, color = OnArt, shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** ป้ายบัญชีมุมซ้ายบนของแบนเนอร์ (แตะไปหน้าบัญชี) */
@Composable
private fun AccountPill(vm: LauncherViewModel, modifier: Modifier) {
    val acc = vm.accounts.activeAccount
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier.clip(shape).background(Color.Black.copy(alpha = 0.5f)).border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .pressable { vm.tab = Tab.SKINS }.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MaterialTile(ButtonVariant.PRISMARINE, Modifier.size(30.dp)) { GlyphIcon(Glyph.ACCOUNTS, Color.White, Modifier.size(12.dp)) }
        Column {
            BasicText(acc?.name ?: "Add account", style = Type.Body.copy(fontSize = 13.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                when (acc?.type) { AccountType.MICROSOFT -> "Microsoft"; AccountType.OFFLINE -> "Offline"; null -> "Tap to add" },
                style = Type.Small.copy(fontSize = 11.sp, color = OnArt.copy(alpha = 0.8f)),
            )
        }
    }
}

/** ปุ่มไอคอนสี่เหลี่ยมบนภาพ (44dp ตามขนาดแตะขั้นต่ำ) */
@Composable
private fun IconChip(glyph: Glyph, label: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier.size(44.dp).clip(shape).background(Color.Black.copy(alpha = 0.5f)).border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .pressable(onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, Color.White, Modifier.size(16.dp)) }
}

// ------------------------------------------------------------------------------------------------ เล่นล่าสุด

/** เวอร์ชันที่จะแสดง: ที่เคยเล่น (ล่าสุดก่อน) แล้วตามด้วยที่ติดตั้งแต่ยังไม่เคยเล่น */
internal fun lastPlayedRows(stats: PlayStats, installed: List<String>, limit: Int = 3): List<Pair<String, VersionPlay?>> {
    val played = stats.recent().filter { it.first in installed }
    val rest = installed.filter { id -> played.none { it.first == id } }.map { it to null }
    return (played + rest).take(limit)
}

// ------------------------------------------------------------------------------------------------ ข่าว

@Composable
private fun NewsCard(news: List<NewsItem>, build: Int, glassy: Boolean = false) {
    val shape = CardShape
    Column(
        Modifier.fillMaxSize().then(
            if (glassy) Modifier.clip(shape).background(Surf.Panel.copy(alpha = 0.78f)).border(1.dp, Color.White.copy(alpha = 0.12f), shape)
            else Modifier.card(),
        ).padding(start = 12.dp, end = 12.dp, top = 12.dp),
    ) {
        BasicText("WHAT'S NEW", style = Label, modifier = Modifier.padding(bottom = 6.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(news, key = { _, n -> n.build }) { i, n ->
                Column(Modifier.animateItem().fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tag = News.tag(n, build)
                        PixelBadge(tag.label, if (tag == NewsTag.NEW) ButtonVariant.EMERALD else ButtonVariant.SLATE)
                        BasicText("v${n.version}${if (n.date.isNotEmpty()) "  ·  ${n.date}" else ""}", style = Type.Mono.copy(fontSize = 11.sp, color = Surf.Muted), maxLines = 1)
                    }
                    BasicText(n.title, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (n.summary.isNotEmpty()) BasicText(n.summary, style = Type.Small.copy(fontSize = 12.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (i < news.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Surf.Border))
            }
        }
    }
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
            BasicText("BACKGROUND ART", style = Label.copy(fontSize = 11.sp, color = Surf.Text))
            BasicText("Pick a picture for your Home banner. It stays on this phone.", style = Type.Small)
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
