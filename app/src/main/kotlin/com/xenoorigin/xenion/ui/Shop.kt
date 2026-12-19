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
import androidx.compose.foundation.horizontalScroll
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

/** How long a Shop card shows the item on its own before showing it on you (and back). */
const val SHOWCASE_SWAP_MS = 3_500L

/** false = the item on its own, true = the item on your player; they take turns every [SHOWCASE_SWAP_MS]. */
fun showcaseOnPlayer(elapsedMs: Long): Boolean = (elapsedMs / SHOWCASE_SWAP_MS) % 2 == 1L

/**
 * The Shop tab, in two parts. Shop: a row of tall cards, one per thing you can get, each with a 3D
 * look that takes turns between the item on its own and the item on you. My stuff: a big 3D you,
 * the cape, and the things you own to wear or take off.
 */
@Composable
fun ShopPage(vm: LauncherViewModel) {
    LaunchedEffect(Unit) { vm.openShop() }
    val look = rememberGloves(vm)
    var mine by remember { mutableStateOf(false) }
    val worn = buildSet { if (look.on) add(GlovesGate.ITEM); if (look.wings) add(WingsGate.ITEM) }
    val freeOpen = !vm.glovesOwned && vm.shopState != LauncherViewModel.ShopState.OFF
    val cards = shopCards(vm.offers, vm.ownedItems, worn, freeGloves = freeOpen)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val kinds = shopCategories(cards)
        var kind by remember { mutableStateOf("all") }
        if (kind !in kinds) kind = "all"
        ShopHeader(vm, mine, onMine = { mine = it }, kinds = if (mine) emptyList() else kinds, kind = kind) { kind = it }
        if (!mine) ShopFloor(vm, cards.filter { inCategory(it, kind) }) { mine = true }
        else MyStuff(vm, look) { mine = false }
    }
}

/** Shop / My stuff, the kind filters, the countdown and Sign in, all on one line. */
@Composable
private fun ShopHeader(
    vm: LauncherViewModel, mine: Boolean, onMine: (Boolean) -> Unit,
    kinds: List<String>, kind: String, onKind: (String) -> Unit,
) {
    val loadedAt = remember(vm.offers) { System.currentTimeMillis() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.offers) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val next = vm.offers.minOfOrNull { it.nextInSeconds }?.let { (it - (now - loadedAt) / 1000).coerceAtLeast(0) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tab2("Shop", !mine, "Show the shop") { onMine(false) }
            Tab2("My stuff", mine, "Show my stuff") { onMine(true) }
            if (kinds.size > 2) {
                Box(Modifier.width(1.dp).height(22.dp).background(Color.White.copy(alpha = 0.12f)))
                kinds.forEach { k -> Chip(kindLabel(k), kind == k, "Show ${kindLabel(k).lowercase()} items") { onKind(k) } }
            }
            Box(Modifier.weight(1f))
            if (!mine && next != null && next > 0) Row(
                Modifier.glassChip(12.dp, false).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlyphIcon(Glyph.CLOCK, Xc.Accent, Modifier.size(13.dp))
                BasicText("New items in ${untilText(next)}", style = Type.Small.copy(color = Xc.Text))
            }
            if (vm.cloudOn && vm.account == null)
                ShopButton("Sign in", filled = true, said = "Sign in or create an Aqualis account", modifier = Modifier.width(96.dp)) { vm.signInOpen = true }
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

/** A big tab: the two parts of the Shop. */
@Composable
private fun Tab2(label: String, picked: Boolean, said: String, onClick: () -> Unit) {
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(12.dp))
            .then(if (picked) Modifier.background(Xc.Accent.copy(alpha = 0.18f)).border(1.dp, Xc.Accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                  else Modifier.glassChip(12.dp, false))
            .pressable(onClick = onClick).semantics { contentDescription = said }.padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (picked) Xc.Text else Xc.Muted))
    }
}

/** The cards in a row across the page, then how you earn coins. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ShopFloor(vm: LauncherViewModel, cards: List<ShopItem>, onMine: () -> Unit) {
    var picked by remember { mutableStateOf<String?>(null) }
    val pick = picked?.takeIf { id -> cards.any { it.id == id } } ?: cards.firstOrNull()?.id
    Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
            cards.isNotEmpty() -> Row(
                Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                cards.forEach { item -> ShowCard(vm, item, picked = item.id == pick, onPick = { picked = item.id }, onMine = onMine) }
            }
            vm.wallet == null && vm.shopState != LauncherViewModel.ShopState.OFFLINE -> {}
            else -> Note("Nothing on sale right now. Check back soon.")
        }
    }
    EarnRow(vm)
}

/**
 * One tall card: a 3D look on top (the item on its own, then on you, taking turns), then its kind,
 * name, price and button. The picked card moves; the others stand still to spare the phone.
 */
@Composable
private fun ShowCard(vm: LauncherViewModel, item: ShopItem, picked: Boolean, onPick: () -> Unit, onMine: () -> Unit) {
    val price = item.price ?: return
    val acc = vm.accounts.activeAccount
    val lift by animateFloatAsState(if (picked) 1f else 0f, label = "pick")
    var onYou by remember { mutableStateOf(false) }
    LaunchedEffect(item.id) {
        var shown = 0L
        while (true) { delay(SHOWCASE_SWAP_MS); shown += SHOWCASE_SWAP_MS; onYou = showcaseOnPlayer(shown) }
    }
    Column(
        Modifier.width(220.dp).fillMaxHeight().clip(RoundedCornerShape(18.dp))
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.02f))))
            .border(1.dp, Xc.Accent.copy(alpha = 0.12f + 0.5f * lift), RoundedCornerShape(18.dp))
            .pressable(onClick = onPick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Xc.Accent.copy(alpha = 0.16f + 0.1f * lift), Color.Transparent)))
                .semantics { contentDescription = "${item.title}, ${if (onYou) "on you" else "on its own"}" },
        ) {
            SkinView(
                Modifier.fillMaxSize(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
                still = !picked || vm.settings.bool(Setting.ReduceMotion), gameDir = vm.gameDir, uuid = acc?.uuid,
                refresh = vm.skinRev, stand = standPin(vm),
                gloves = item.id == GlovesGate.ITEM, wings = item.id == WingsGate.ITEM, itemOnly = !onYou,
            )
            BasicText(
                if (onYou) "ON YOU" else "ITEM",
                style = Type.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Xc.Muted),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.35f)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText(item.title, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, modifier = Modifier.weight(1f, fill = false))
            if (item.kind.isNotEmpty()) BasicText(kindLabel(item.kind).uppercase(), style = Type.Small.copy(fontSize = 10.sp, color = Xc.Accent, fontWeight = FontWeight.SemiBold))
        }
        when {
            item.owned -> ShopButton("Owned · wear it", filled = false, said = "You own ${item.title}. Open My stuff to wear it", onClick = onMine)
            price == 0 -> {
                if (vm.shopState == LauncherViewModel.ShopState.LOADING && vm.wallet == null) Note("Checking what you own…")
                else ShopButton(
                    if (vm.redeeming) "Getting it…" else "Free · Get it", filled = true,
                    enabled = !vm.redeeming && vm.shopState != LauncherViewModel.ShopState.OFFLINE,
                    said = "Get ${item.title} for free",
                ) { vm.redeemGloves() }
            }
            else -> {
                val online = vm.shopState == LauncherViewModel.ShopState.READY
                val short = (price - (vm.wallet?.balance ?: 0)).coerceAtLeast(0)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlyphIcon(Glyph.COIN, Xc.Accent, Modifier.size(14.dp))
                    BasicText("$price", style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.semantics { contentDescription = "Price: $price Aqua Coins" })
                    ShopButton(
                        when { vm.buying -> "Buying…"; !online -> "Offline"; short > 0 -> "$short more"; else -> "Buy" },
                        filled = true, enabled = online && !vm.buying && short == 0,
                        said = if (online && short > 0) "You need $short more Aqua Coins for ${item.title}" else "Buy ${item.title} for $price Aqua Coins",
                        modifier = Modifier.weight(1f),
                    ) { vm.buyItem(item.id) }
                }
            }
        }
    }
}

/** A big 3D you wearing what you have on; beside it the cape and your things. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.MyStuff(vm: LauncherViewModel, look: GlovesLook, onShop: () -> Unit) {
    val acc = vm.accounts.activeAccount
    val worn = buildSet { if (look.on) add(GlovesGate.ITEM); if (look.wings) add(WingsGate.ITEM) }
    val owned = shopItems(vm.offers, vm.ownedItems, worn).filter { it.owned }
    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.weight(0.38f).fillMaxHeight()) {
            SkinView(
                Modifier.fillMaxSize(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
                still = vm.settings.bool(Setting.ReduceMotion), cape = rememberCape(vm), gameDir = vm.gameDir, uuid = acc?.uuid,
                refresh = vm.skinRev, stand = standPin(vm),
                gloves = look.on, glovesAura = look.aura, wings = look.wings, wingsAura = look.wingsMist,
            )
        }
        Column(Modifier.weight(0.62f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CapePicker(vm)
            Owned(vm, look, owned, onTry = {}, onShop = onShop)
            Note(
                if (vm.account != null) "Your coins and items are kept in your Aqualis account."
                else "Your coins are kept on the Aqualis server under a random key made on this phone, not your name. \"Delete my Aqualis data\" in Settings removes them."
            )
        }
    }
}

@Composable
private fun Title(text: String) = BasicText(text, style = Type.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))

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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Note("Play to earn 1 coin a minute · today $today of ${AquaCoins.DAILY_CAP}")
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.08f))) {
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
