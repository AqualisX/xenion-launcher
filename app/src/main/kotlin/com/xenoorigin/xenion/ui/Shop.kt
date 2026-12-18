package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.engine.AquaCoins

/**
 * Aqua Coins on the Shop page: how many you've earned. Nothing to spend them on yet; the coins are
 * kept on the Aqualis server for later. Opening this the first time makes your wallet.
 */
@Composable
internal fun ShopSection(vm: LauncherViewModel) {
    LaunchedEffect(Unit) { vm.openShop() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText("Aqua Coins", style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            vm.wallet?.let {
                GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(15.dp))
                BasicText("${it.balance}", style = Type.Body.copy(fontSize = 14.sp), modifier = Modifier.semantics { contentDescription = "${it.balance} Aqua Coins" })
            }
        }
        when (vm.shopState) {
            LauncherViewModel.ShopState.OFF -> Note("Coins aren't set up in this build.")
            LauncherViewModel.ShopState.OFFLINE -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Note("Couldn't reach Aqualis. Coins are kept online, so they need a connection.", Modifier.weight(1f))
                ShopButton("Try again", filled = false, said = "Try loading your coins again", modifier = Modifier.width(120.dp)) { vm.openShop() }
            }
            LauncherViewModel.ShopState.LOADING, LauncherViewModel.ShopState.IDLE -> if (vm.wallet == null) Note("Loading your coins…")
            LauncherViewModel.ShopState.READY -> {}
        }
        EarnRow(vm)
        Note("New items to spend them on are coming later.")
        Note("Your coins are kept on the Aqualis server under a random key made on this phone, not your name or account. \"Delete my Aqualis data\" in Settings removes them.")
    }
}

@Composable
private fun EarnRow(vm: LauncherViewModel) {
    val today = vm.wallet?.earnedToday ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText("Earn coins", style = Type.Body.copy(fontSize = 15.sp))
        Note("Play to earn 1 coin a minute, up to ${AquaCoins.DAILY_CAP} a day. Earned today: $today of ${AquaCoins.DAILY_CAP}.")
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.08f))) {
            Box(Modifier.fillMaxWidth(today / AquaCoins.DAILY_CAP.toFloat()).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Xc.Accent))
        }
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    BasicText(text, style = Type.Small.copy(color = Xc.Muted), modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun ShopButton(label: String, filled: Boolean, enabled: Boolean = true, said: String, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    Box(
        modifier.height(40.dp).clip(RoundedCornerShape(10.dp))
            .then(if (filled && enabled) Modifier.background(Xc.Accent) else Modifier.glassChip(10.dp, false))
            .pressable(enabled = enabled, onClick = onClick).semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (filled && enabled) Color(0xFF06121F) else if (enabled) Xc.Text else Xc.Muted),
        )
    }
}
