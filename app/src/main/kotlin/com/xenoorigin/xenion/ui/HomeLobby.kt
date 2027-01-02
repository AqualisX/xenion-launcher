package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.xenoorigin.xenion.ui.skin.FramePace
import com.xenoorigin.xenion.ui.skin.SkinView
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.LobbyStage
import com.xenoorigin.xenion.ui.world.LobbyWorld
import com.xenoorigin.xenion.ui.world.Sky

/**
 * Home's world: a small floating island in a cherry grove, drawn in 3D, with you standing on it in
 * everything you wear. The camera holds still up high; petals fall, leaves and grass sway and the pond
 * moves (all still with reduce motion). Block pictures come from the game on this phone when it is
 * installed. A light shade on top keeps the panels easy to read.
 */
@Composable
fun LobbyBackdrop(vm: LauncherViewModel, stage: LobbyStage, still: Boolean, showPlayer: Boolean, modifier: Modifier = Modifier, onFrame: (() -> Unit)? = null) {
    val day = Xc.day
    Box(modifier.background(Xc.Ground)) {
        val gl = rememberGloves(vm).with(vm.trying)
        val acc = vm.accounts.activeAccount
        val cape = rememberCape(vm)
        val stand = standPin(vm)
        val glow = if (vm.settings.bool(Setting.PlayerGlow)) Xc.Accent.toArgb() else 0
        val dust = Xc.aBase
        val ctx = LocalContext.current
        val pace = remember { FramePace.kept(ctx.applicationContext) }
        val easy = vm.settings.bool(Setting.SimpleWorld) || vm.settings.bool(Setting.LowMemory)
        androidx.compose.runtime.SideEffect { pace.easy = easy; stage.world.tint = floatArrayOf(dust.red * 0.62f, dust.green * 0.62f, dust.blue * 0.62f) }
        LobbyWorld(stage, Modifier.fillMaxSize(), still, island = stage.visit?.island ?: Island.of(vm.settings.choice(Setting.WorldPlace)), sky = stage.visit?.sky ?: Sky.of(vm.settings.choice(Setting.WorldTime)).resolve(dark = !day),
            gameBlocks = vm.settings.choice(Setting.WorldBlocks) == "Game", rich = !vm.settings.bool(Setting.SimpleWorld), showPlayer = showPlayer, gameDir = vm.gameDir, refresh = vm.installedRev) { renderer, m ->
            SkinView(
                m, skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl), still = still,
                cape = cape, gameDir = vm.gameDir, uuid = acc?.uuid, refresh = vm.installedRev to vm.skinRev, stand = stand,
                gloves = gl.on, glovesAura = gl.aura, wings = gl.wings, wingsAura = gl.wingsMist, shopAura = gl.shopAura, outline = glow,
                renderer = renderer, interactive = false, pace = pace, onFrame = onFrame,
            )
        }
        stage.cover.Draw(Modifier.fillMaxSize())
        FriendsInLobby(stage, vm.party.seats)
        Box(
            Modifier.fillMaxSize().drawBehind {
                val k = Xc.sLight.value
                if (k > 0f) drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.42f * k), 0.26f to Color.Transparent, 0.72f to Color.Transparent, 1f to Color.White.copy(alpha = 0.25f * k)))
                if (k < 1f) drawRect(Brush.verticalGradient(0f to Color(0xFF04070F).copy(alpha = 0.55f * (1f - k)), 0.26f to Color.Transparent, 0.66f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f * (1f - k))))
            },
        )
    }
}
