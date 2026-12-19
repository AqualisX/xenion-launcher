package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.engine.AquaCoins
import com.xenoorigin.xenion.engine.GlovesGate
import com.xenoorigin.xenion.engine.WingsGate
import com.xenoorigin.xenion.ui.skin.SkinView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One thing in the Shop: on sale today ([price] set) or already yours. */
data class ShopItem(val id: String, val kind: String, val title: String, val price: Int?, val owned: Boolean, val worn: Boolean)

private fun kindOf(id: String) = when (id) { WingsGate.ITEM -> "back"; GlovesGate.ITEM -> "hands"; else -> "" }

/** Today's lineup first (marked when you own it), then the rest of what you own. */
fun shopItems(lineup: List<AquaCoins.Offer>, owned: List<String>, worn: Set<String>): List<ShopItem> {
    val sale = lineup.map { ShopItem(it.item, it.kind.ifEmpty { kindOf(it.item) }, itemTitle(it.item), it.price, it.item in owned, it.item in worn) }
    val rest = owned.distinct().filter { id -> lineup.none { it.item == id } }
        .map { ShopItem(it, kindOf(it), itemTitle(it), null, true, it in worn) }
    return sale + rest
}

/**
 * The cards in the shop: today's lineup, then the vampire gloves as a free card ([freeGloves]: the free
 * offer is open here) until you own them.
 */
fun shopCards(lineup: List<AquaCoins.Offer>, owned: List<String>, worn: Set<String>, freeGloves: Boolean): List<ShopItem> {
    val sale = shopItems(lineup, owned, worn).filter { it.price != null }
    val free = GlovesGate.ITEM !in owned && sale.none { it.id == GlovesGate.ITEM } && freeGloves
    return if (free) sale + ShopItem(GlovesGate.ITEM, kindOf(GlovesGate.ITEM), itemTitle(GlovesGate.ITEM), 0, false, false) else sale
}

/** "all", then each kind on sale, in the order they first show up. */
fun shopCategories(cards: List<ShopItem>): List<String> = listOf("all") + cards.map { it.kind }.filter { it.isNotEmpty() }.distinct()

fun inCategory(item: ShopItem, category: String) = category == "all" || item.kind == category

internal fun kindLabel(kind: String) = when (kind) {
    "all" -> "All"; "back" -> "Back"; "hands" -> "Hands"
    else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** "3h 12m" / "12m" / "under a minute". */
internal fun untilText(seconds: Long): String = when {
    seconds >= 3600 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    seconds >= 60 -> "${seconds / 60}m"
    else -> "under a minute"
}

/**
 * The Shop tab, in two parts. Shop: only what's for sale (today's lineup and the free gloves), by kind.
 * My stuff: the cape and the things you own, to wear or take off. A big 3D you on the left for both.
 */
@Composable
fun ShopPage(vm: LauncherViewModel) {
    LaunchedEffect(Unit) { vm.openShop() }
    val acc = vm.accounts.activeAccount
    val look = rememberGloves(vm)
    var mine by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<ShopItem?>(null) }
    var previewAura by remember { mutableStateOf(true) }
    val worn = buildSet { if (look.on) add(GlovesGate.ITEM); if (look.wings) add(WingsGate.ITEM) }
    val freeOpen = !vm.glovesOwned && vm.shopState != LauncherViewModel.ShopState.OFF
    val cards = shopCards(vm.offers, vm.ownedItems, worn, freeGloves = freeOpen)
    val owned = shopItems(vm.offers, vm.ownedItems, worn).filter { it.owned }
    val tryWings = preview?.id == WingsGate.ITEM
    val tryGloves = preview?.id == GlovesGate.ITEM
    val onTry: (ShopItem) -> Unit = { preview = if (preview?.id == it.id) null else it }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.weight(0.4f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                SkinView(
                    Modifier.fillMaxSize(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
                    still = vm.settings.bool(Setting.ReduceMotion), cape = rememberCape(vm), gameDir = vm.gameDir, uuid = acc?.uuid,
                    refresh = vm.skinRev, stand = standPin(vm),
                    gloves = look.on || tryGloves, glovesAura = if (tryGloves) previewAura else look.aura,
                    wings = look.wings || tryWings, wingsAura = if (tryWings) previewAura else look.wingsMist,
                )
            }
            preview?.let { p ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    BasicText("Trying on: ${p.title}", style = Type.Small.copy(color = Xc.Text), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if (p.id == WingsGate.ITEM || p.id == GlovesGate.ITEM)
                        Chip(if (previewAura) "Mist and bats: on" else "Mist and bats: off", previewAura, "Mist and bats on the preview") { previewAura = !previewAura }
                    Chip("Stop", false, "Stop trying on ${p.title}") { preview = null }
                }
            }
        }
        Column(Modifier.weight(0.6f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BalanceHeader(vm, mine) { mine = it; preview = null }
            if (!mine) {
                if (vm.cloudOn && vm.account == null) SignInCard(vm)
                Today(vm, cards, preview, onTry) { mine = true }
                EarnRow(vm)
                Note(
                    if (vm.account != null) "Your coins and items are kept in your Aqualis account."
                    else "Your coins are kept on the Aqualis server under a random key made on this phone, not your name. \"Delete my Aqualis data\" in Settings removes them."
                )
            } else {
                CapePicker(vm)
                Owned(vm, look, owned, onTry) { mine = false }
            }
        }
    }
}

@Composable
private fun BalanceHeader(vm: LauncherViewModel, mine: Boolean, onMine: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Shop", !mine, "Show the shop") { onMine(false) }
            Chip("My stuff", mine, "Show my stuff") { onMine(true) }
        }
        if (AquaCoins.sandbox) Note("Test app: coins never run out and everything you buy stays on this phone. Other players don't see it, and it isn't in your real Aqualis app.")
        when (vm.shopState) {
            LauncherViewModel.ShopState.OFF -> Note("Coins aren't set up in this build.")
            LauncherViewModel.ShopState.OFFLINE -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Note("You're offline. You can look and wear what you own; buying needs a connection.", Modifier.weight(1f))
                ShopButton("Try again", filled = false, said = "Try loading your coins again", modifier = Modifier.width(120.dp)) { vm.openShop() }
            }
            LauncherViewModel.ShopState.LOADING, LauncherViewModel.ShopState.IDLE -> if (vm.wallet == null) Note("Loading your coins…")
            LauncherViewModel.ShopState.READY -> {}
        }
    }
}

@Composable
private fun SignInCard(vm: LauncherViewModel) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Xc.Panel)
            .border(1.dp, Xc.Accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlyphIcon(Glyph.SHIELD, Xc.Accent, Modifier.size(18.dp))
        Note("Sign in to keep your coins and items if you change phones.", Modifier.weight(1f))
        ShopButton("Sign in", filled = true, said = "Sign in or create an Aqualis account", modifier = Modifier.width(110.dp)) { vm.signInOpen = true }
    }
}

@Composable
private fun Title(text: String) = BasicText(text, style = Type.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))

/** Today's lineup and the free gloves, as cards you can filter by kind. Tapping a card tries it on. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun Today(vm: LauncherViewModel, cards: List<ShopItem>, preview: ShopItem?, onTry: (ShopItem) -> Unit, onMine: () -> Unit) {
    // Seconds left until the lineup changes, counted from when it was loaded.
    val loadedAt = remember(vm.offers) { System.currentTimeMillis() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.offers) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val next = vm.offers.minOfOrNull { it.nextInSeconds }?.let { (it - (now - loadedAt) / 1000).coerceAtLeast(0) }
    val kinds = shopCategories(cards)
    var kind by remember { mutableStateOf("all") }
    if (kind !in kinds) kind = "all"
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Title("Today")
            if (next != null && next > 0) Note("New items in ${untilText(next)}")
        }
        if (kinds.size > 2) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            kinds.forEach { k -> Chip(kindLabel(k), kind == k, "Show ${kindLabel(k).lowercase()} items") { kind = k } }
        }
        when {
            cards.isNotEmpty() -> FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cards.filter { inCategory(it, kind) }.forEach { SaleCard(vm, it, picked = preview?.id == it.id, onTry = { onTry(it) }, onMine = onMine) }
            }
            vm.wallet == null && vm.shopState != LauncherViewModel.ShopState.OFFLINE -> {}
            else -> Note("Nothing on sale right now. Check back soon.")
        }
    }
}

@Composable
private fun SaleCard(vm: LauncherViewModel, item: ShopItem, picked: Boolean, onTry: () -> Unit, onMine: () -> Unit) {
    val price = item.price ?: return
    val lift by animateFloatAsState(if (picked) 1f else 0f, label = "pick")
    Column(
        Modifier.width(220.dp).clip(RoundedCornerShape(14.dp))
            .glassChip(14.dp, picked)
            .border(1.dp, Xc.Accent.copy(alpha = 0.15f + 0.45f * lift), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).pressable(onClick = onTry)
                .semantics { contentDescription = "Try on ${item.title}" },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (item.kind.isNotEmpty()) BasicText(kindLabel(item.kind).uppercase(), style = Type.Small.copy(color = Xc.Accent, fontWeight = FontWeight.SemiBold))
            BasicText(item.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            Note(if (picked) "On your player now. Tap again to stop." else "Tap to try it on")
        }
        if (item.owned) {
            ShopButton("Owned · wear it", filled = false, said = "You own ${item.title}. Open My stuff to wear it", onClick = onMine)
            return@Column
        }
        if (price == 0) {
            BasicText("Free", style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Xc.Accent))
            if (vm.shopState == LauncherViewModel.ShopState.LOADING && vm.wallet == null) Note("Checking what you own…")
            else ShopButton(
                if (vm.redeeming) "Getting it…" else "Get free", filled = true,
                enabled = !vm.redeeming && vm.shopState != LauncherViewModel.ShopState.OFFLINE,
                said = "Get ${item.title} for free",
            ) { vm.redeemGloves() }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(14.dp))
            BasicText("$price", style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.semantics { contentDescription = "Price: $price Aqua Coins" })
        }
        val online = vm.shopState == LauncherViewModel.ShopState.READY
        val short = (price - (vm.wallet?.balance ?: 0)).coerceAtLeast(0)
        ShopButton(
            when { vm.buying -> "Buying…"; !online -> "Offline"; short > 0 -> "$short more coins"; else -> "Buy for $price" },
            filled = true, enabled = online && !vm.buying && short == 0,
            said = if (online && short > 0) "You need $short more Aqua Coins for ${item.title}" else "Buy ${item.title} for $price Aqua Coins",
        ) { vm.buyItem(item.id) }
    }
}

/** What you own, each with Off / Wear and its mist and bats. Tapping the name tries it on. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun Owned(vm: LauncherViewModel, look: GlovesLook, owned: List<ShopItem>, onTry: (ShopItem) -> Unit, onShop: () -> Unit) {
    if (owned.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title("Items")
            Note("Nothing here yet. Things you buy or get free in the Shop show up here, ready to wear.")
            ShopButton("Go to the shop", filled = false, said = "Go to the shop", modifier = Modifier.width(160.dp), onClick = onShop)
        }
        return
    }
    val scope = rememberCoroutineScope()
    fun save(key: String, value: String) {
        scope.launch {
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, key, value) }
            vm.capeRev++
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title("Items")
        owned.forEach { item ->
            Column(Modifier.fillMaxWidth().glassChip(14.dp, item.worn).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(item.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.pressable { onTry(item) }.semantics { contentDescription = "Try on ${item.title}" })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (item.id) {
                        GlovesGate.ITEM -> {
                            Chip("Off", !look.on, "Gloves: off") { vm.setGloves(false) }
                            Chip("Wear", look.on, "Gloves: wear") { vm.setGloves(true) }
                            if (look.on) Chip(if (look.aura) "Mist and bats: on" else "Mist and bats: off", look.aura, "Mist and bats round the gloves") {
                                save("gloves_aura", if (look.aura) "off" else "on")
                            }
                        }
                        WingsGate.ITEM -> {
                            Chip("Off", !look.wings, "Wings: off") { vm.setWings(false) }
                            Chip("Wear", look.wings, "Wings: wear") { vm.setWings(true) }
                            if (look.wings) Chip(if (look.wingsMist) "Mist and bats: on" else "Mist and bats: off", look.wingsMist, "Red mist and bats round the wings") {
                                save("wings_mist", if (look.wingsMist) "off" else "on")
                            }
                        }
                        else -> Note("Coming to the game soon.")
                    }
                }
            }
        }
    }
}

@Composable
private fun EarnRow(vm: LauncherViewModel) {
    val today = vm.wallet?.earnedToday ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Title("Earn coins")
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
