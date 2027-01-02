package com.xenoorigin.xenion.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What changed in Fenix Client: the newest version large at the top, older ones as single lines on a
 * thread below it. Tap a line to open it; one is open at a time.
 */
@Composable
fun NewsPage(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val items by produceState(News.BUILT_IN) { value = withContext(Dispatchers.IO) { runCatching { News.load(ctx.cacheDir) }.getOrDefault(News.BUILT_IN) } }
    var open by rememberSaveable { mutableStateOf(-1) }
    val newest = items.firstOrNull() ?: return
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        item("newest") {
            Column(Modifier.staggerIn(0).fillMaxWidth().glassChip(18.dp).padding(6.dp)) {
                UpdateCover(coverVersion(newest.version), Modifier.fillMaxWidth().aspectRatio(2.4f))
                Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BasicText(newest.title, style = Type.Title.copy(fontSize = 21.sp, lineHeight = 25.sp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VersionMark(newest.version, on = true)
                        BasicText(newest.date, style = Type.Small)
                        if (newest.build == BuildConfig.VERSION_CODE) BasicText("Your version", style = Type.Small.copy(color = Xc.Accent))
                    }
                    BasicText(newest.summary, style = Type.Body.copy(lineHeight = 19.sp, color = Xc.Text.copy(alpha = 0.84f)))
                }
            }
        }
        item("gap") { Box(Modifier.height(6.dp)) }
        itemsIndexed(items.drop(1), key = { _, n -> n.build }) { i, n ->
            val on = open == n.build
            Row(
                Modifier.staggerIn(i + 2).fillMaxWidth().clip(soft(12.dp)).pressable { open = if (on) -1 else n.build }
                    .semantics { stateDescription = if (on) "Open" else "Closed" }.padding(horizontal = 6.dp),
            ) {
                // the thread the versions hang on
                Box(Modifier.width(14.dp).height(44.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(1.dp).height(44.dp).background(Xc.faint(0.16f)))
                    Box(Modifier.width(7.dp).height(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (on) Xc.aTop else Xc.Muted))
                }
                Column(Modifier.weight(1f).padding(start = 10.dp, top = 11.dp, bottom = 11.dp).animateContentSize(spring(0.9f, 420f)), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText(n.title, style = Type.Label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        BasicText(n.version, style = Type.Small)
                    }
                    if (on) BasicText(n.summary, style = Type.Body.copy(lineHeight = 19.sp, color = Xc.Text.copy(alpha = 0.84f)))
                }
            }
        }
    }
}

@Composable
private fun VersionMark(version: String, on: Boolean) = BasicText(
    version, style = Type.Label.copy(fontSize = 12.sp, color = if (on) Xc.OnAccent else Xc.Text),
    modifier = Modifier.clip(soft(7.dp)).background(if (on) Xc.aBase else Xc.Fill).padding(horizontal = 8.dp, vertical = 3.dp),
)
