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
private val OnArt = Color(0xFFD5DAD7)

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
        Row(
            Modifier.fillMaxSize().padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Entrance(0, still, Modifier.weight(1.55f).fillMaxHeight(), onDone = { bannerIn = true }) {
                BannerCard(
                    vm, stats, still,
                    skinOn = showSkin && bannerIn && !picking && !choosingArt && !vm.launching,
                    onPick = { picking = true }, onArt = { choosingArt = true },
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
                // จอเตี้ย (มือถือแนวนอน) แสดง 2 แถว ข่าวจะได้มีที่; แท็บเล็ตแสดง 3
                val rowsShown = if (maxHeight < 400.dp) 2 else 3
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Entrance(1, still, Modifier.fillMaxWidth()) { LastPlayedCard(vm, stats, installed, still, rowsShown) }
                    Entrance(2, still, Modifier.fillMaxWidth().weight(1f)) { NewsCard(news, build) }
                }
            }
        }

        AnimatedVisibility(picking, enter = fadeIn(tween(140)), exit = fadeOut(tween(100))) {
            VersionPicker(vm, haze, installed) { picking = false }
        }
        AnimatedVisibility(choosingArt, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            ArtSheet(vm, haze) { choosingArt = false }
        }
    }
}

/** การ์ดโผล่ขึ้นมาทีละใบ: เลื่อนขึ้น + ขยายจาก 97% + จางเข้า แบบสปริง (หน่วงตามลำดับ) */
@Composable
private fun Entrance(index: Int, still: Boolean, modifier: Modifier, onDone: () -> Unit = {}, content: @Composable () -> Unit) {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay(40L + 90L * index)
            p.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 170f))
        }
        onDone()
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            alpha = v.coerceIn(0f, 1f)
            translationY = (1f - v) * 36.dp.toPx()
            val s = 0.97f + 0.03f * v
            scaleX = s; scaleY = s
        },
    ) { content() }
}

// ------------------------------------------------------------------------------------------------ แบนเนอร์

@Composable
private fun BannerCard(vm: LauncherViewModel, stats: PlayStats, still: Boolean, skinOn: Boolean, onPick: () -> Unit, onArt: () -> Unit) {
    val ctx = LocalContext.current
    val art by produceState<Pair<ImageBitmap, Boolean>?>(null, vm.bannerRev) {
        value = withContext(Dispatchers.IO) { BannerArt.load(ctx)?.let { (b, own) -> b.asImageBitmap() to own } }
    }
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
        // เงาให้ตัวหนังสืออ่านง่าย: มืดลงด้านล่างและด้านซ้าย
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.5f), 0.62f to Color.Transparent)))

        // Steve ยืนด้านขวาบนแนวหญ้าของภาพเริ่มต้น (เท้าอยู่ราว 8.5% เหนือขอบล่างของภาพ OpenGL)
        val skinH = (maxHeight * 0.76f).coerceAtLeast(120.dp)
        if (skinOn) SkinView(
            skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
            still = vm.settings.bool(Setting.ReduceMotion),
            modifier = Modifier.align(Alignment.BottomEnd)
                .offset(y = skinH * 0.085f - 24.dp).width(maxWidth * 0.4f).height(skinH),
        )

        AccountPill(vm, Modifier.align(Alignment.TopStart).padding(12.dp))
        IconChip(Glyph.IMAGE, "Change background art", Modifier.align(Alignment.TopEnd).padding(12.dp), onArt)

        HeroBlock(vm, stats, still, onPick, Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 16.dp).width(maxWidth * 0.58f))
    }
}

@Composable
private fun HeroBlock(vm: LauncherViewModel, stats: PlayStats, still: Boolean, onPick: () -> Unit, modifier: Modifier) {
    val p = vm.selected
    val fabric = p.loader == "Fabric"
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = if (!fabric) 0 else withContext(Dispatchers.IO) { Mods.list(Mods.dir(vm.gameDir, VersionLabel.gameVersion(p.versionId))).count { it.enabled } }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelBadge(p.loader.uppercase(), if (fabric) ButtonVariant.COPPER else ButtonVariant.SLATE)
            val line = when {
                p.state == InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
                p.state == InstallState.NOT_INSTALLED -> "Not installed yet"
                fabric -> "$modsOn mods on"
                vm.fabricFor(p.versionId) != null -> "Mods are in the Fabric version"
                else -> "No mods"
            }
            BasicText(line, style = Type.Body.copy(fontSize = 12.sp, color = OnArt, shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // ชื่อเวอร์ชันตัวใหญ่ แตะเพื่อเปลี่ยน; เปลี่ยนแล้วเลื่อนสลับขึ้นนุ่มๆ
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { onPick() }
                .semantics { contentDescription = "Version ${VersionLabel.title(p.versionId)}. Tap to change." }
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
                    style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = Color.White, shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 6f), 0f)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                GlyphIcon(Glyph.UP, Color.White, Modifier.size(11.dp))
            }
        }
        PlayTimeLine(stats, still)
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.padding(vertical = 2.dp))
        val enabled = HomeRules.playEnabled(p.state)
        XenionButton(
            if (enabled) "PLAY" else "INSTALL FIRST",
            Modifier.padding(top = 4.dp).fillMaxWidth().widthIn(max = 300.dp),
            variant = ButtonVariant.EMERALD,
            size = ButtonSize.HERO,
            icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, Color.White, Modifier.size(16.dp)) }) else null,
            enabled = enabled,
            isLoading = vm.launching && vm.launchStatus != null,
            enableHeroGlint = true,
        ) { vm.play() }
    }
}

/** "14h 20m played · last 2h ago" ตัวเลขนับขึ้นตอนเปิดหน้า */
@Composable
private fun PlayTimeLine(stats: PlayStats, still: Boolean) {
    val minutes by animateIntAsState((stats.totalSeconds / 60).toInt(), if (still) snap() else tween(1100, easing = FastOutSlowInEasing), label = "mins")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        GlyphIcon(Glyph.CLOCK, ButtonVariant.EMERALD.top, Modifier.size(12.dp))
        val played = if (stats.totalSeconds < 60) "No play time yet" else "${PlayStats.formatDuration(minutes * 60L)} played"
        val last = if (stats.lastPlayedMs > 0) "  ·  last ${PlayStats.formatAgo(stats.lastPlayedMs, System.currentTimeMillis()).lowercase()}" else ""
        BasicText(played + last, style = Type.Body.copy(fontSize = 12.sp, color = OnArt, shadow = TextShadow), maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                when (acc?.type) { AccountType.MICROSOFT -> "MICROSOFT"; AccountType.OFFLINE -> "OFFLINE"; null -> "TAP TO ADD" },
                style = TextStyle(fontFamily = Silkscreen, fontSize = 9.sp, letterSpacing = 1.sp, color = Color(0xFFB7BDBA)),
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

@Composable
private fun LastPlayedCard(vm: LauncherViewModel, stats: PlayStats, installed: List<String>, still: Boolean, limit: Int) {
    Column(Modifier.fillMaxWidth().card().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("LAST PLAYED", style = Label, modifier = Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(6.dp)).pressable { vm.tab = Tab.PROFILES }
                    .semantics { contentDescription = "All versions" }.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BasicText("ALL", style = Label.copy(color = ButtonVariant.EMERALD.top))
                GlyphIcon(Glyph.RIGHT, ButtonVariant.EMERALD.top, Modifier.size(9.dp))
            }
        }
        val rows = lastPlayedRows(stats, installed, limit)
        if (rows.isEmpty()) {
            BasicText("Nothing installed yet. Pick a version to get started.", style = Type.Small)
            XenionButton("GET A VERSION", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { vm.tab = Tab.PROFILES }
        }
        val now = remember(stats) { System.currentTimeMillis() }
        rows.forEach { (id, play) ->
            ProfileRow(id, play, now, selected = id == vm.selectedVersion, still = still) { vm.selectVersion(id) }
        }
    }
}

@Composable
private fun ProfileRow(id: String, play: VersionPlay?, now: Long, selected: Boolean, still: Boolean, onClick: () -> Unit) {
    val bar by animateDpAsState(if (selected) 22.dp else 0.dp, if (still) snap() else spring(dampingRatio = 0.6f, stiffness = 400f), label = "bar")
    val bg by animateColorAsState(if (selected) Color(0xFF2B3036) else Surf.Card, tween(if (still) 0 else 220), label = "bg")
    val shape = RoundedCornerShape(9.dp)
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(shape).background(bg)
            .border(1.dp, if (selected) ButtonVariant.EMERALD.base.copy(alpha = 0.55f) else Surf.Border, shape)
            .pressable(role = Role.RadioButton) { onClick() }
            .semantics { contentDescription = "${VersionLabel.title(id)}${if (selected) ", selected" else ""}" }
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(3.dp).height(bar).clip(RoundedCornerShape(2.dp)).background(ButtonVariant.EMERALD.top))
        VersionTile(id, Modifier.size(30.dp))
        Column(Modifier.weight(1f)) {
            val title = if (VersionLabel.isFabric(id)) "Fabric ${VersionLabel.gameVersion(id)}" else "Vanilla $id"
            BasicText(title, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = if (play == null) "Never played" else
                "${PlayStats.formatAgo(play.lastPlayedMs, now)}${if (play.seconds >= 60) " · ${PlayStats.formatDuration(play.seconds)}" else ""}"
            BasicText(sub, style = Type.Small.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AnimatedVisibility(selected, enter = if (still) EnterTransition.None else scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(), exit = fadeOut(tween(120))) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(ButtonVariant.EMERALD.top))
        }
    }
}

/** ไอคอนเวอร์ชัน: บล็อกหญ้าพิกเซล (Vanilla) หรือก้อนทองแดง (Fabric) */
@Composable
private fun VersionTile(id: String, modifier: Modifier) {
    if (VersionLabel.isFabric(id)) {
        MaterialTile(ButtonVariant.COPPER, modifier) { GlyphIcon(Glyph.MODS, Color.White, Modifier.size(12.dp)) }
        return
    }
    Canvas(modifier.clip(RoundedCornerShape(7.dp))) {
        val n = 8
        val c = size.minDimension / n
        val rnd = java.util.Random(id.hashCode().toLong())
        val grass = listOf(Color(0xFF5CA03C), Color(0xFF6DB646), Color(0xFF4E8B33))
        val dirt = listOf(Color(0xFF79553A), Color(0xFF6A4A32), Color(0xFF8A6446))
        for (y in 0 until n) for (x in 0 until n) {
            val pal = if (y < 2 || (y == 2 && rnd.nextBoolean())) grass else dirt
            drawRect(pal[rnd.nextInt(pal.size)], Offset(x * c, y * c), Size(c + 0.5f, c + 0.5f))
        }
    }
}

// ------------------------------------------------------------------------------------------------ ข่าว

@Composable
private fun NewsCard(news: List<NewsItem>, build: Int) {
    Column(Modifier.fillMaxSize().card().padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        BasicText("XENION NEWS", style = Label, modifier = Modifier.padding(bottom = 6.dp))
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

/** เลือกเวอร์ชันที่ติดตั้งแล้วได้จากหน้า Home เลย (แผงเด้งขึ้นเหนือปุ่ม PLAY) */
@Composable
private fun VersionPicker(vm: LauncherViewModel, haze: HazeState, ids: List<String>, close: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close") { close() },
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            Modifier.padding(start = 30.dp, bottom = 92.dp).width(290.dp).glass(haze, 12.dp)
                .clickable(remember { MutableInteractionSource() }, indication = null) { }.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BasicText("INSTALLED", style = Label, modifier = Modifier.padding(start = 4.dp))
            if (ids.isEmpty()) BasicText("Nothing installed yet.", style = Type.Small, modifier = Modifier.padding(4.dp))
            LazyColumn(Modifier.heightIn(max = 190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ids, key = { it }) { id ->
                    val sel = id == vm.selectedVersion
                    Row(
                        Modifier.fillMaxWidth().height(44.dp).glassChip(8.dp, sel).pressable { vm.selectVersion(id); close() }.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VersionTile(id, Modifier.size(24.dp))
                        BasicText(VersionLabel.title(id), style = Type.Mono.copy(fontSize = 14.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (VersionLabel.isFabric(id)) PixelBadge("FABRIC", ButtonVariant.COPPER)
                    }
                }
            }
            XenionButton("ALL VERSIONS", Modifier.fillMaxWidth(), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) {
                close(); vm.tab = Tab.PROFILES
            }
        }
    }
}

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
                    ArtTile("Xenion", selected = !own, onClick = { apply { BannerArt.reset(ctx); true } }) {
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
                XenionButton("DONE", Modifier.width(120.dp), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { close() }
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
