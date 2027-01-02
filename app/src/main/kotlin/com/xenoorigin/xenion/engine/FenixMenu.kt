package com.xenoorigin.xenion.engine

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.XenionMark
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pressable
import com.xenoorigin.xenion.ui.soft
import kotlinx.coroutines.delay

/** The pages of the one menu in the game. */
enum class MenuPage(val title: String, val about: String, val icon: String) {
    QUICK("Quick", "Things you do while playing", "home"),
    MODS("Mods", "Tap the switch to turn one on, tap its name for its settings", "mods"),
    BUTTONS("Buttons", "Where the buttons are and how they feel", "controls"),
    VIDEO("Video", "Speed, sharpness and heat", "screen"),
}

/**
 * The menu in the game: four pages on the left, each with an icon and its name, and the picked
 * page on the right. The Fenix button, the MENU button and the pause screen all open this one.
 */
@Composable
internal fun BoxScope.FenixMenu(state: PanelState, cine: CinemaScope, onClose: () -> Unit, page: @Composable (MenuPage) -> Unit) {
    val still = LocalCineStill.current
    BoxWithConstraints(Modifier.align(Alignment.Center).padding(horizontal = 14.dp, vertical = 14.dp).widthIn(max = 900.dp).fillMaxSize()) {
        val narrow = maxWidth < 620.dp
        Row(
            Modifier.fillMaxSize().then(cine.enter).glassPanel(18.dp, 0.965f).then(cine.sweep)
                // keep taps inside the panel from reaching the dark area behind it
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        ) {
            Column(
                Modifier.width(92.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.16f)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                XenionMark(24.dp, Modifier.padding(top = 6.dp, bottom = 8.dp).cineIn(0, from = CineFrom.LEFT))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MenuPage.entries.forEachIndexed { i, p -> RailItem(p, p == state.page, Modifier.cineIn(i + 1, from = CineFrom.LEFT)) { state.page = p; state.tool = null } }
                }
            }
            androidx.compose.animation.AnimatedContent(
                targetState = state.page, modifier = Modifier.weight(1f).fillMaxHeight(), label = "menu-page",
                transitionSpec = {
                    val dir = if (targetState >= initialState) 1 else -1
                    if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else (slideInVertically(tween(260)) { dir * it / 12 } + fadeIn(tween(220, delayMillis = 40))) togetherWith fadeOut(tween(110))
                },
            ) { p ->
                Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 14.dp, top = 12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            BasicText(p.title, style = Type.Title.copy(fontSize = 21.sp), maxLines = 1)
                            if (!narrow) BasicText(p.about, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BackToGame(!narrow, onClose)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) { page(p) }
                }
            }
        }
    }
}

@Composable
private fun BackToGame(words: Boolean, onClose: () -> Unit) = Row(
    Modifier.height(40.dp).widthIn(min = 40.dp).clip(soft(12.dp)).background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(Xc.aBase, Color.White, 0.16f), Xc.aBase)))
        .semantics { contentDescription = "Back to game" }.pressable(onClick = onClose).padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
) {
    ToolIcon("play", Color.White, Modifier.size(18.dp))
    if (words) BasicText("Back to game", style = Type.Label.copy(fontSize = 13.sp, color = Color.White), maxLines = 1)
}

@Composable
private fun RailItem(p: MenuPage, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val still = LocalCineStill.current
    val c by animateColorAsState(if (on) Color.White else Xc.Muted, tween(if (still) 0 else 200), label = "rail")
    val glow by animateColorAsState(Xc.aBase.copy(alpha = if (on) 0.85f else 0f), tween(if (still) 0 else 200), label = "rail-bg")
    Column(
        modifier.fillMaxWidth().heightIn(min = 60.dp).clip(soft(14.dp)).background(glow)
            .semantics { stateDescription = if (on) "Selected" else "Not selected" }.pressable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        ToolIcon(p.icon, c, Modifier.size(25.dp))
        BasicText(p.title, style = Type.Label.copy(fontSize = 12.sp, color = c), maxLines = 1)
    }
}

/** What a tile on the Quick page does. */
internal class Quick(val label: String, val icon: String, val run: () -> Unit)

/** Big tiles with an icon and plain words, and how the phone is doing on top. */
@Composable
internal fun QuickPage(state: PanelState, host: GameHost) {
    fun act(f: () -> Unit): () -> Unit = { close(state, host); f() }
    var stats by remember { mutableStateOf(host.statsLine()) }
    LaunchedEffect(Unit) { while (true) { delay(2000); stats = host.statsLine() } }
    QuickTiles(
        stats,
        buildList {
            add(Quick("Screenshot", "camera", act(host::screenshot)))
            add(Quick("Chat", "chat", act(host::openChat)))
            add(Quick("Keyboard", "keystrokes", act(host::toggleKeyboard)))
            if (state.clientOn && state.isOn("emotes")) add(Quick("Emotes", "emotes") { close(state, host); state.emotesOpen = true })
            if (state.clientOn) add(Quick("Waypoints", "waypoints") { close(state, host); state.waypointsOpen = true })
            add(Quick("Add a button", "plus") { close(state, host); state.addButton() })
            add(Quick("Move buttons", "move") { close(state, host); state.buttonsEdit = true })
            if (state.clientOn) add(Quick("Move HUD", "hitbox") { close(state, host); state.hudEdit = true })
            add(Quick("Hide HUD", "hide_scoreboard", act(host::toggleHud)))
            if (state.music != null) add(Quick("Music", "music") { close(state, host); state.musicOpen = true })
            add(Quick("Mouse pointer", "pointer", act(host::toggleMouse)))
            add(Quick("Debug screen", "debug", act(host::toggleDebug)))
            add(Quick("Game log", "log", act(host::openLog)))
        },
        onQuit = act(host::quit),
    )
}

@Composable
internal fun QuickTiles(stats: String, tiles: List<Quick>, onQuit: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = (maxWidth / 104.dp).toInt().coerceIn(3, 6)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (stats.isNotBlank()) Row(
                Modifier.fillMaxWidth().glassTile(10.dp).padding(horizontal = 12.dp, vertical = 7.dp).cineIn(0),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToolIcon("steady_fps", Xc.Accent, Modifier.size(16.dp))
                BasicText(stats, style = Type.Small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            var n = 0
            tiles.chunked(across).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { q -> QuickTile(q, Modifier.weight(1f).cineIn(++n)) }
                    repeat(across - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            Row(
                Modifier.fillMaxWidth().height(44.dp).cineIn(++n).clip(soft(12.dp)).background(PanelDanger.copy(alpha = 0.13f)).pressable(onClick = onQuit),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                ToolIcon("quit", PanelDanger, Modifier.size(19.dp))
                BasicText("Close Minecraft", style = Type.Label.copy(fontSize = 13.sp, color = PanelDanger))
            }
        }
    }
}

@Composable
private fun QuickTile(q: Quick, modifier: Modifier) = Column(
    modifier.heightIn(min = 82.dp).glassTile(14.dp).pressable(onClick = q.run).padding(horizontal = 6.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
) {
    IconTile(q.icon, 38.dp)
    BasicText(q.label, style = Type.Body.copy(fontSize = 12.sp, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
