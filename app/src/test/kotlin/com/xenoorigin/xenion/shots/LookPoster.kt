package com.xenoorigin.xenion.shots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.*
import com.xenoorigin.xenion.ui.world.LobbyCamera
import com.xenoorigin.xenion.ui.world.LobbyStage

/** The app in small, for the picture of a ready-made look: you in its world, its tabs and one card, all made of the app's own parts. */
@Composable
internal fun LookPoster(vm: LauncherViewModel, lobby: LobbyStage) {
    vm.settingsRev.let { }
    applyLook(vm.settings)
    Xc.accent = Accent.of(vm.settings.choice(Setting.AccentColor)).takeIf { it != Accent.AQUALIS }
    AnimatedPalette(Xc.accent ?: Xc.theme.accent, true, Xc.theme)
    val haze = remember { GlassBackdrop() }
    val left = Xc.panelLeft
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassBackdrop(haze)) {
            LobbyBackdrop(vm, lobby, still = true, showPlayer = true, modifier = Modifier.fillMaxSize(), onFrame = haze::moved)
            SideEffect { lobby.world.target = LobbyCamera.CLOSE.copy(yaw = if (left) 6f else -34f, pitch = 10f, dist = 104f, shift = if (left) 0.4f else -0.4f) }
        }
        val side = Xc.nav == NavPlace.SIDE
        val glyphs: @Composable () -> Unit = {
            for (g in listOf(Glyph.HOME, Glyph.PLANET, Glyph.MODS, Glyph.STORE, Glyph.PEOPLE, Glyph.SETTINGS)) Box(
                Modifier.size(22.dp).clip(soft(7.dp)).background(if (g == Glyph.HOME) Xc.aBase.copy(alpha = if (Xc.light) 0.2f else 0.5f) else androidx.compose.ui.graphics.Color.Transparent),
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(g, if (g == Glyph.HOME) Xc.Text else Xc.Muted, Modifier.size(13.dp)) }
        }
        val bar = Modifier.padding(9.dp)
        when (Xc.nav) {
            NavPlace.SIDE -> Column(bar.align(Alignment.CenterStart).width(30.dp).glass(haze, 2.dp).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { glyphs() }
            else -> Row(bar.align(if (Xc.nav == NavPlace.TOP) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().height(30.dp).glass(haze, 2.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                XenionMark(17.dp, Modifier.padding(start = 4.dp)); Box(Modifier.weight(1f)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { glyphs() }
            }
        }
        Column(
            Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(start = 9.dp, end = 9.dp, top = if (Xc.nav == NavPlace.TOP) 30.dp else 0.dp, bottom = if (Xc.nav == NavPlace.BOTTOM) 30.dp else 0.dp)
                .width(152.dp).glass(haze, 5.dp).padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(26.dp).clip(soft(8.dp)).background(Xc.aBase.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PLANET, Xc.Text, Modifier.size(15.dp)) }
                BasicText("Fenix", style = Type.Title.copy(fontSize = 16.sp))
            }
            PlayButton("Play", Modifier.fillMaxWidth(), height = 34.dp) {}
        }
    }
}
