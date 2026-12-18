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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.xenoorigin.xenion.ui.skin.Cosmetic
import com.xenoorigin.xenion.ui.skin.SkinView
import kotlinx.coroutines.delay

/**
 * The Shop: today's three picks (each a live 3D player wearing it), what you own, and how to earn.
 * Coins and items live on the Aqualis server; opening this the first time makes your wallet.
 */
@Composable
internal fun ShopSection(vm: LauncherViewModel) {
    LaunchedEffect(Unit) { vm.openShop() }
    val still = vm.settings.bool(Setting.ReduceMotion)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val left by produceState(0, vm.lineupAt, vm.lineup) {
            while (true) {
                val first = vm.lineup.firstOrNull()?.nextInSeconds ?: 0
                value = first - ((android.os.SystemClock.elapsedRealtime() - vm.lineupAt) / 1000).toInt()
                if (value <= 0 && vm.lineup.isNotEmpty()) { vm.openShop(); break }
                delay(30_000)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText("Today's picks", style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            if (vm.lineup.isNotEmpty()) BasicText("New picks in ${ShopRules.countdown(left)}", style = Type.Small.copy(color = Xc.Muted))
        }
        when (vm.shopState) {
            LauncherViewModel.ShopState.OFF -> Note("The Shop isn't set up in this build.")
            LauncherViewModel.ShopState.OFFLINE -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Note("Couldn't reach the Shop. Coins and items are kept online, so it needs a connection.")
                ShopButton("Try again", filled = false, said = "Try loading the Shop again") { vm.openShop() }
            }
            LauncherViewModel.ShopState.LOADING, LauncherViewModel.ShopState.IDLE -> if (vm.lineup.isEmpty()) Note("Loading the Shop…")
            LauncherViewModel.ShopState.READY -> if (vm.lineup.isEmpty()) Note("Nothing in the Shop today. Check back tomorrow.")
        }
        if (vm.lineup.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            vm.lineup.forEachIndexed { i, offer -> OfferCard(vm, offer, still, Modifier.weight(1f).staggerIn(i)) }
            repeat(3 - vm.lineup.size) { Box(Modifier.weight(1f)) }
        }
        OwnedRow(vm)
        EarnRow(vm)
        Note("Buying coins with money: coming soon.")
        Note("Your coins and items are kept on the Aqualis server under a random key made on this phone, not your name or account. \"Delete my Aqualis data\" in Settings removes them.")
    }
}

@Composable
private fun OfferCard(vm: LauncherViewModel, offer: AquaCoins.Offer, still: Boolean, modifier: Modifier) {
    val c = Cosmetic.byId(offer.item)
    val acc = vm.accounts.activeAccount
    val owned = vm.wallet?.owned?.contains(offer.item) == true
    val wearing = c != null && c in vm.worn
    Column(modifier.glassPanel(16.dp, 0.8f).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.03f))) {
            SkinView(
                Modifier.fillMaxWidth().height(140.dp), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
                still = still, gameDir = vm.gameDir, uuid = acc?.uuid, refresh = vm.skinRev, stand = 0,
                cosmetics = setOfNotNull(c), turntable = true,
            )
        }
        BasicText(offer.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(15.dp))
            BasicText("${offer.price}", style = Type.Body.copy(fontSize = 14.sp))
            BasicText(if (c != null) " · ${ShopRules.slot(c).replaceFirstChar { it.uppercase() }}" else "", style = Type.Small.copy(color = Xc.Muted))
        }
        when {
            c == null -> Note("Update Aqualis to see this item.")
            owned -> ShopButton(if (wearing) "Wearing · take off" else "Wear", filled = !wearing, said = if (wearing) "Take off ${offer.title}" else "Wear ${offer.title}") {
                vm.wear(c, !wearing)
            }
            else -> {
                val busy = vm.buying == offer.item
                val short = (vm.wallet?.balance ?: 0) < offer.price
                ShopButton(
                    if (busy) "Buying…" else if (short) "Need ${offer.price - (vm.wallet?.balance ?: 0)} more" else "Buy for ${offer.price}",
                    filled = !short, enabled = vm.buying == null && vm.wallet != null,
                    said = "Buy ${offer.title} for ${offer.price} Aqua Coins",
                ) { vm.buy(offer) }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun OwnedRow(vm: LauncherViewModel) {
    val owned = vm.wallet?.owned?.mapNotNull { Cosmetic.byId(it) }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText("Your items", style = Type.Body.copy(fontSize = 15.sp))
        if (owned.isEmpty()) Note("Nothing yet. Items you buy stay yours, even after they leave today's picks.")
        else androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            owned.forEach { c ->
                val on = c in vm.worn
                BasicText(
                    c.title, style = Type.Body.copy(fontSize = 14.sp, color = if (on) Xc.Text else Xc.Muted),
                    modifier = Modifier.glassChip(10.dp, on).pressable { vm.wear(c, !on) }
                        .semantics { contentDescription = c.title + if (on) ", wearing. Tap to take off" else ". Tap to wear" }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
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
private fun Note(text: String) {
    BasicText(text, style = Type.Small.copy(color = Xc.Muted), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun ShopButton(label: String, filled: Boolean, enabled: Boolean = true, said: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp))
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
