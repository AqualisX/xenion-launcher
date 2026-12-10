package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.xenoorigin.xenion.ui.pixel.Silkscreen
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.SkinView
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Caps = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.4.sp, color = Surf.Muted)

/**
 * Home, kept quiet: the player stands in the middle; on the left your account, the game version and
 * a big Play; on the right a short list of what's new. No background picture, no glows.
 * Things fade in once when the page opens; with Reduce motion they are simply there.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(vm: LauncherViewModel, haze: HazeState, showSkin: Boolean, still: Boolean) {
    val ctx = LocalContext.current
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    val news by produceState(News.BUILT_IN) {
        value = withContext(Dispatchers.IO) { News.load(ctx.cacheDir) }
    }
    val build = remember { runCatching { com.xenoorigin.xenion.update.Updater.currentVersionCode(ctx) }.getOrDefault(0) }

    BoxWithConstraints(Modifier.fillMaxSize().padding(end = 12.dp, top = 12.dp, bottom = 12.dp)) {
        val left = (maxWidth * 0.36f).coerceIn(230.dp, 330.dp)
        val right = (maxWidth * 0.27f).coerceIn(200.dp, 300.dp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.width(left).fillMaxHeight().appear(0, still).padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AccountRow(vm)
                Spacer(Modifier.weight(1f))
                GameBlock(vm, stats)
            }
            // the player, with a soft shadow on the floor
            Box(Modifier.weight(1f).fillMaxHeight().appear(1, still)) {
                Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).fillMaxWidth(0.62f).height(26.dp)) {
                    drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), center = center, radius = size.width / 2f))
                }
                if (showSkin && !vm.launching) SkinView(
                    skinHash = com.xenoorigin.xenion.account.Account.skinHash(vm.accounts.activeAccount?.skinUrl),
                    still = vm.settings.bool(Setting.ReduceMotion),
                    cape = rememberCape(vm), tapRandom = true, fitMoves = true,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).fillMaxWidth().fillMaxHeight(0.96f),
                )
            }
            NewsList(news, build, Modifier.width(right).fillMaxHeight().appear(2, still))
        }
    }
}

/** Fades and rises a few dp once when the page opens, one part after another. */
private fun Modifier.appear(index: Int, still: Boolean): Modifier = composed {
    val p = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) { delay(70L * index); p.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) }
    }
    graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 10.dp.toPx() }
}

/** Who is playing: a small square, the name and the account type. Tap to manage accounts. */
@Composable
private fun AccountRow(vm: LauncherViewModel) {
    val acc = vm.accounts.activeAccount
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).pressable { vm.tab = Tab.SKINS }
            .semantics { contentDescription = "Account: ${acc?.name ?: "none"}. Tap to manage accounts." }
            .padding(end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Surf.Border, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(Glyph.ACCOUNTS, Surf.Text, Modifier.size(15.dp)) }
        Column {
            BasicText(acc?.name ?: "Add an account", style = Type.Body.copy(fontSize = 14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                when (acc?.type) { AccountType.MICROSOFT -> "Microsoft"; AccountType.OFFLINE -> "Offline"; null -> "Tap to add" },
                style = Type.Small.copy(fontSize = 11.sp),
            )
        }
    }
}

/** The version (tap for details), what's on, play time and the Play button. */
@Composable
private fun GameBlock(vm: LauncherViewModel, stats: PlayStats) {
    val p = vm.selected
    val fabric = p.loader == "Fabric"
    val modsOn by produceState(0, vm.modsRev, vm.tab) {
        value = if (!fabric) 0 else withContext(Dispatchers.IO) { Mods.list(Mods.dir(vm.gameDir, VersionLabel.gameVersion(p.versionId))).count { it.enabled } }
    }
    val pack by produceState<String?>(null, vm.modsRev, vm.tab) {
        value = if (!fabric) null else withContext(Dispatchers.IO) { vm.activeModpackTitle() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BasicText("MINECRAFT JAVA", style = Caps)
        Box(
            Modifier.clip(RoundedCornerShape(8.dp)).pressable(role = Role.Button) { vm.tab = Tab.PROFILES }
                .semantics { contentDescription = "Minecraft ${MainVersion.GAME}. Tap for version details." },
        ) {
            AnimatedContent(p.versionId, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "ver") { id ->
                BasicText(
                    VersionLabel.gameVersion(id),
                    style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1).sp, color = Surf.Text),
                    maxLines = 1,
                )
            }
        }
        val line = when {
            p.state == InstallState.INSTALLING -> vm.progress?.label ?: "Installing…"
            p.state == InstallState.NOT_INSTALLED -> "Not installed yet"
            fabric && pack != null -> "Fabric  ·  $pack  ·  $modsOn mods"
            fabric -> "Fabric  ·  $modsOn mods on"
            else -> "Vanilla"
        }
        BasicText(line, style = Type.Body.copy(fontSize = 12.sp, color = Surf.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val ago = if (stats.lastPlayedMs > 0) PlayStats.formatAgo(stats.lastPlayedMs, System.currentTimeMillis()).lowercase() else null
        val time = when {
            vm.settings.bool(Setting.PlayRecap) && stats.totalSeconds >= 60 -> "${PlayStats.formatDuration(stats.totalSeconds)} played" + (ago?.let { "  ·  last $it" } ?: "")
            ago != null -> "Last played $ago"
            else -> null
        }
        if (time != null) BasicText(time, style = Type.Small.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (p.state == InstallState.INSTALLING) ExpBar(vm.progress?.fraction, Modifier.padding(top = 6.dp))
        val enabled = HomeRules.playEnabled(p.state)
        XenionButton(
            when { enabled -> "Play"; p.state == InstallState.INSTALLING -> "Installing…"; else -> "Install ${MainVersion.GAME}" },
            Modifier.padding(top = 10.dp).fillMaxWidth(),
            variant = ButtonVariant.EMERALD,
            size = ButtonSize.HERO,
            icon = if (enabled) ({ GlyphIcon(Glyph.PLAY, ButtonVariant.EMERALD.ink, Modifier.size(14.dp)) }) else null,
            enabled = p.state != InstallState.INSTALLING,
            isLoading = vm.launching && vm.launchStatus != null,
        ) { vm.play() }
    }
}

/** "What's new": version, title and one line each, divided by thin lines. */
@Composable
private fun NewsList(news: List<NewsItem>, build: Int, modifier: Modifier) {
    Column(modifier.glassPanel(12.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
        BasicText("WHAT'S NEW", style = Caps, modifier = Modifier.padding(bottom = 4.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(news, key = { _, n -> n.build }) { i, n ->
                Column(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (News.tag(n, build) == NewsTag.NEW) Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(Xc.Accent))
                        BasicText("v${n.version}${if (n.date.isNotEmpty()) "  ·  ${n.date}" else ""}", style = Type.Mono.copy(fontSize = 10.sp, color = Surf.Muted), maxLines = 1)
                    }
                    BasicText(n.title, style = Type.Body.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (n.summary.isNotEmpty()) BasicText(n.summary, style = Type.Small.copy(fontSize = 11.sp, lineHeight = 15.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (i < news.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Surf.Border))
            }
        }
    }
}

/** Versions to list: played ones (latest first), then installed ones not played yet. */
internal fun lastPlayedRows(stats: PlayStats, installed: List<String>, limit: Int = 3): List<Pair<String, VersionPlay?>> {
    val played = stats.recent().filter { it.first in installed }
    val rest = installed.filter { id -> played.none { it.first == id } }.map { it to null }
    return (played + rest).take(limit)
}
