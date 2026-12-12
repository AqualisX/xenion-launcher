package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.pixel.Surf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle as DateStyle
import java.util.Locale

/** How long you play, from files/playstats.txt. Nothing here leaves the phone. */
@Composable
fun StatsPage(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val stats by produceState(PlayStats(), vm.tab, vm.launching) {
        value = withContext(Dispatchers.IO) { PlayStats.read(PlayStats.file(ctx.filesDir)) }
    }
    vm.settingsRev.let { }
    val counting = vm.settings.bool(Setting.PlayRecap)
    val today = remember { LocalDate.now() }
    val week = stats.lastDays(today, 7).sumOf { it.second }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BasicText("Kept on this phone only.", style = Type.Small)
        if (!counting) Row(
            Modifier.fillMaxWidth().glassChip(10.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText("Play time isn't being counted. Turn on Play recap to fill this page.", style = Type.Body, modifier = Modifier.weight(1f))
            com.xenoorigin.xenion.ui.pixel.XenionButton("Turn on", size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enableParticles = false) {
                vm.settings.set(Setting.PlayRecap, true)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // the numbers count up when the page opens
            Tile("Today", PlayStats.formatDuration(animatedCount(stats.on(today).toLong())), Modifier.weight(1f).staggerIn(0))
            Tile("This week", PlayStats.formatDuration(animatedCount(week.toLong())), Modifier.weight(1f).staggerIn(1))
            Tile("Total", PlayStats.formatDuration(animatedCount(stats.totalSeconds.toLong())), Modifier.weight(1f).staggerIn(2))
            Tile("Sessions", animatedCount(stats.sessions.toLong()).toString(), Modifier.weight(1f).staggerIn(3))
            Tile("Day streak", animatedCount(stats.streak(today).toLong()).let { if (it == 1L) "1 day" else "$it days" }, Modifier.weight(1f).staggerIn(4))
        }
        Row(Modifier.fillMaxWidth().height(200.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Card("Last 14 days", Modifier.weight(1.25f).staggerIn(5)) { DayBars(stats.lastDays(today, 14), today) }
            Card("Activity", Modifier.weight(1f).staggerIn(6)) { Heatmap(stats, today) }
        }
        Card("Most played", Modifier.fillMaxWidth().staggerIn(7)) {
            val rows = stats.recent().sortedByDescending { it.second.seconds }.take(5)
            if (rows.isEmpty()) BasicText("Play once and your versions show up here.", style = Type.Small)
            val top = rows.maxOfOrNull { it.second.seconds }?.coerceAtLeast(1) ?: 1
            rows.forEach { (id, p) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BasicText(VersionLabel.title(id), style = Type.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.9f))
                    Box(Modifier.weight(1.6f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Surf.Card)) {
                        Box(Modifier.fillMaxWidth(p.seconds.toFloat() / top).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Xc.Accent))
                    }
                    BasicText(PlayStats.formatDuration(p.seconds), style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted), modifier = Modifier.weight(0.45f))
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Column(modifier.glassChip(10.dp).padding(horizontal = 12.dp, vertical = 10.dp).semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BasicText(label, style = Type.Small.copy(fontSize = 11.sp), maxLines = 1)
        BasicText(value, style = Type.Title.copy(fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun Card(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.glassChip(10.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
        content()
    }
}

/** A bar for each day; today's bar is brighter. */
@Composable
private fun DayBars(days: List<Pair<LocalDate, Long>>, today: LocalDate) {
    val accent = Xc.Accent
    val max = days.maxOf { it.second }.coerceAtLeast(60)
    Column(Modifier.fillMaxSize()) {
        Canvas(
            Modifier.fillMaxWidth().weight(1f).semantics {
                contentDescription = "Play time for the last 14 days: " + days.joinToString { "${it.first.dayOfMonth}: ${PlayStats.formatDuration(it.second)}" }
            },
        ) {
            val gap = 5.dp.toPx()
            val bw = (size.width - gap * (days.size - 1)) / days.size
            days.forEachIndexed { i, (d, secs) ->
                val x = i * (bw + gap)
                drawRoundRect(Color.White.copy(alpha = 0.06f), Offset(x, 0f), Size(bw, size.height), CornerRadius(4.dp.toPx()))
                if (secs > 0) {
                    val h = (size.height * secs / max).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(accent.copy(alpha = if (d == today) 1f else 0.6f), Offset(x, size.height - h), Size(bw, h), CornerRadius(4.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            days.forEach { (d, _) ->
                BasicText(
                    d.dayOfWeek.getDisplayName(DateStyle.NARROW, Locale.ENGLISH),
                    style = Type.Small.copy(fontSize = 10.sp, color = if (d == today) Xc.Text else Xc.Muted),
                    modifier = Modifier.weight(1f), softWrap = false,
                )
            }
        }
        BasicText("Top day: ${PlayStats.formatDuration(days.maxOf { it.second })}", style = Type.Small.copy(fontSize = 11.sp), modifier = Modifier.padding(top = 2.dp))
    }
}

/** One square per day for the last 17 weeks, Monday on top; brighter = played longer. */
@Composable
private fun Heatmap(stats: PlayStats, today: LocalDate) {
    val accent = Xc.Accent
    val weeks = 17
    val start = today.minusDays((today.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong()).minusWeeks((weeks - 1).toLong())
    val active = remember(stats) { (0 until weeks * 7).count { stats.on(start.plusDays(it.toLong())) > 0 } }
    Column(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxWidth().weight(1f).semantics { contentDescription = "$active days played in the last $weeks weeks" }) {
            val gap = 3.dp.toPx()
            val cell = minOf((size.width - gap * (weeks - 1)) / weeks, (size.height - gap * 6) / 7)
            val left = (size.width - (cell * weeks + gap * (weeks - 1))) / 2
            for (w in 0 until weeks) for (d in 0 until 7) {
                val day = start.plusDays((w * 7 + d).toLong())
                if (day.isAfter(today)) continue
                val m = stats.on(day) / 60
                val c = when {
                    m <= 0 -> Color.White.copy(alpha = 0.07f)
                    m < 15 -> accent.copy(alpha = 0.3f)
                    m < 45 -> accent.copy(alpha = 0.5f)
                    m < 90 -> accent.copy(alpha = 0.75f)
                    else -> accent
                }
                drawRoundRect(c, Offset(left + w * (cell + gap), d * (cell + gap)), Size(cell, cell), CornerRadius(2.dp.toPx()))
            }
        }
        BasicText("$active days played in ${weeks} weeks", style = Type.Small.copy(fontSize = 11.sp), modifier = Modifier.padding(top = 4.dp))
    }
}
