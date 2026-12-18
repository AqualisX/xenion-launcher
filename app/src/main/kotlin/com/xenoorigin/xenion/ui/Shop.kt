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
import kotlinx.coroutines.launch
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
 * Aqua Coins on the Shop page: how many you've earned and what they buy (the vampire wings).
 * Coins and what you own are kept on the Aqualis server. Opening this the first time makes your wallet.
 */
@Composable
internal fun ShopSection(vm: LauncherViewModel, look: GlovesLook) {
    LaunchedEffect(Unit) { vm.openShop() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText("Aqua Coins", style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            vm.wallet?.let {
                GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(15.dp))
                BasicText("${it.balance}", style = Type.Body.copy(fontSize = 14.sp), modifier = Modifier.semantics { contentDescription = "${it.balance} Aqua Coins" })
            }
        }
        if (com.xenoorigin.xenion.engine.AquaCoins.sandbox) Note("Test app: coins never run out and everything you buy stays on this phone. Other players don't see it, and it isn't in your real Aqualis app.")
        when (vm.shopState) {
            LauncherViewModel.ShopState.OFF -> Note("Coins aren't set up in this build.")
            LauncherViewModel.ShopState.OFFLINE -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Note("Couldn't reach Aqualis. Coins are kept online, so they need a connection.", Modifier.weight(1f))
                ShopButton("Try again", filled = false, said = "Try loading your coins again", modifier = Modifier.width(120.dp)) { vm.openShop() }
            }
            LauncherViewModel.ShopState.LOADING, LauncherViewModel.ShopState.IDLE -> if (vm.wallet == null) Note("Loading your coins…")
            LauncherViewModel.ShopState.READY -> {}
        }
        WingsCard(vm, look)
        EarnRow(vm)
        Note("Your coins are kept on the Aqualis server under a random key made on this phone, not your name or account. \"Delete my Aqualis data\" in Settings removes them.")
    }
}

/** The vampire wings: a live 3D look at them, then buy (600 coins), or wear them once they're yours. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun WingsCard(vm: LauncherViewModel, look: GlovesLook) {
    val acc = vm.accounts.activeAccount
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Row(
        Modifier.fillMaxWidth().glassChip(14.dp, false).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        com.xenoorigin.xenion.ui.skin.SkinView(
            Modifier.width(170.dp).height(170.dp), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
            still = vm.settings.bool(Setting.ReduceMotion), gameDir = vm.gameDir, uuid = acc?.uuid, refresh = vm.skinRev,
            stand = 0, wings = true,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText("Vampire wings", style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            Note("Bat wings with glossy black bones, claws, a blood gem and blood-red skin that glows at the edge. Red mist drips off them and two bats circle them. They move with you: beating hard as you fly, spreading as you glide or fall, folding as you sneak, sprint or swim, and flapping when you jump or get hit. Other Aqualis players see them too.")
            val offer = vm.wingsOffer
            val balance = vm.wallet?.balance
            when {
                vm.wingsOwned -> {
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Off", !look.wings, "Wings: off") { vm.setWings(false) }
                        Chip("Wear", look.wings, "Wings: wear") { vm.setWings(true) }
                        if (look.wings) Chip(if (look.wingsMist) "Mist and bats: on" else "Mist and bats: off", look.wingsMist, "Red mist and bats round the wings") {
                            scope.launch {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, "wings_mist", if (look.wingsMist) "off" else "on")
                                }
                                vm.capeRev++
                            }
                        }
                    }
                }
                vm.wallet == null -> {}
                offer == null -> Note("Not on sale yet. Check back soon.")
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(14.dp))
                        BasicText("${offer.price}", style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.semantics { contentDescription = "Price: ${offer.price} Aqua Coins" })
                    }
                    val short = (offer.price - (balance ?: 0)).coerceAtLeast(0)
                    ShopButton(
                        when { vm.buying -> "Buying…"; short > 0 -> "$short more coins needed"; else -> "Buy for ${offer.price}" },
                        filled = true, enabled = !vm.buying && short == 0,
                        said = if (short > 0) "You need $short more Aqua Coins for the vampire wings" else "Buy the vampire wings for ${offer.price} Aqua Coins",
                        modifier = Modifier.width(210.dp),
                    ) { vm.buyWings() }
                }
            }
        }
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
