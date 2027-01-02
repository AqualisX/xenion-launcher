package com.xenoorigin.xenion.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.engine.AquaCoins
import com.xenoorigin.xenion.engine.GlovesGate
import com.xenoorigin.xenion.engine.Wear
import com.xenoorigin.xenion.engine.WingsGate
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.world.LocalLobby
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One thing in the Shop: on sale today ([price] set) or already yours. */
data class ShopItem(val id: String, val kind: String, val title: String, val price: Int?, val owned: Boolean, val worn: Boolean)

private fun kindOf(id: String) = when (id) { WingsGate.ITEM -> "back"; GlovesGate.ITEM -> "hands"; in Wear.CAPE.items -> "cape"; in Wear.AURA.items -> "aura"; else -> "" }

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
    "all" -> "All"; "back" -> "Back"; "hands" -> "Hands"; "cape" -> "Capes"; "aura" -> "Auras"
    else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** "3h 12m" / "12m" / "1m". */
internal fun untilText(seconds: Long): String = when {
    seconds >= 3600 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    seconds >= 60 -> "${seconds / 60}m"
    else -> "1m"
}

/** Things worn on the back: to show them you turn round. */
internal fun onBack(id: String) = kindOf(id).let { it == "back" || it == "cape" }

/**
 * The Shop. There is no mannequin: you stand in your lobby beside it and try on whatever you touch.
 * "Yours" is your wardrobe: touch something to put it on or take it off.
 */
@Composable
fun ShopPage(vm: LauncherViewModel) {
    LaunchedEffect(Unit) { vm.openShop() }
    val lobby = LocalLobby.current
    val look = rememberGloves(vm)
    var mine by remember { mutableStateOf(false) }
    val capes = rememberCapes(vm)
    val worn = buildSet { if (look.on) add(GlovesGate.ITEM); if (look.wings) add(WingsGate.ITEM); look.shopAura?.let { add(it) }; capes.worn?.let { add(it) } }
    val cards = shopCards(vm.offers, vm.ownedItems, worn, freeGloves = !vm.glovesOwned && vm.shopState != LauncherViewModel.ShopState.OFF)
    var picked by remember { mutableStateOf<String?>(null) }
    val pick = picked?.takeIf { id -> cards.any { it.id == id } } ?: cards.firstOrNull()?.id
    // in the wardrobe you turn round for a moment when something on your back changes
    var turned by remember { mutableStateOf(0) }
    var peek by remember { mutableStateOf(false) }
    LaunchedEffect(turned) { if (turned > 0) { peek = true; delay(3200); peek = false } }
    val trying = pick.takeIf { !mine }
    val back = if (mine) peek else trying != null && onBack(trying)
    SideEffect { vm.trying = trying; lobby?.turnBack(back) }
    DisposableEffect(Unit) { onDispose { vm.trying = null; lobby?.turnBack(false) } }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            Part("Shop", !mine, "Show the shop") { mine = false }
            Spacer(Modifier.width(18.dp))
            Part("Yours", mine, "Show my stuff") { mine = true }
            Spacer(Modifier.weight(1f))
            if (!mine) Until(vm)
            if (AquaCoins.sandbox) BasicText("Test coins", Modifier.padding(start = 10.dp).semantics { contentDescription = "Test app: coins never run out, and what you get stays on this phone." }, style = Type.Small.copy(fontSize = 12.sp, color = Xc.Muted))
        }
        if (!mine) { Shelf(vm, cards, pick) { picked = it }; Earned(vm) } else Wardrobe(vm, look, capes, worn) { turned++ }
    }
}

/** Shop or Yours, as big as a page's name. */
@Composable
private fun Part(text: String, on: Boolean, said: String, onClick: () -> Unit) {
    val c by animateColorAsState(if (on) Xc.Text else Xc.Muted.copy(alpha = 0.75f), tween(160), label = "part")
    BasicText(text, style = Type.Title.copy(fontSize = 22.sp, color = c), modifier = Modifier.pressable(role = Role.Tab, onClick = onClick).semantics { contentDescription = said + if (on) ", selected" else "" })
}

/** How long today's things are still here. */
@Composable
private fun Until(vm: LauncherViewModel) {
    val loadedAt = remember(vm.offers) { System.currentTimeMillis() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.offers) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val left = vm.offers.minOfOrNull { it.nextInSeconds }?.let { (it - (now - loadedAt) / 1000).coerceAtLeast(0) } ?: return
    if (left <= 0) return
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "New items in ${untilText(left)}" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GlyphIcon(Glyph.CLOCK, Xc.Muted, Modifier.size(13.dp))
        BasicText(untilText(left), style = Type.Label.copy(fontSize = 13.sp, color = Xc.Muted))
    }
}

// ------------------------------------------------------------------------------------------------ the shop

@Composable
private fun ColumnScope.Shelf(vm: LauncherViewModel, cards: List<ShopItem>, pick: String?, onPick: (String) -> Unit) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (cards.isEmpty()) {
            Say(when {
                vm.shopState == LauncherViewModel.ShopState.OFF -> "Coins aren't set up in this build."
                vm.wallet == null && vm.shopState != LauncherViewModel.ShopState.OFFLINE -> "Opening…"
                else -> "Sold out. Come back soon."
            })
            return@BoxWithConstraints
        }
        // two fill the page; with more, the third looks in from the side
        val wide = if (cards.size <= 2) (maxWidth - 12.dp) / 2 else (maxWidth - 12.dp) * 0.44f
        Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            cards.forEach { c -> ForSale(vm, c, c.id == pick, Modifier.width(wide).fillMaxHeight()) { onPick(c.id) } }
        }
    }
}

/** One thing to get: its picture, its name, its price. Touch it to try it on. */
@Composable
private fun ForSale(vm: LauncherViewModel, item: ShopItem, on: Boolean, modifier: Modifier, onPick: () -> Unit) {
    val price = item.price ?: return
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(3000); sure = false } }
    Column(
        modifier.shopGround(on).pressable(onClick = onPick).semantics { contentDescription = item.title + if (on) ", on you" else ". Try it on"; stateDescription = if (on) "Selected" else "Not selected" },
    ) {
        ItemPicture(item.id, on, Modifier.weight(1f).fillMaxWidth())
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BasicText(item.title, style = Type.Title.copy(fontSize = 17.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (item.owned) {
                    GlyphIcon(Glyph.CHECK, Xc.aTop, Modifier.size(15.dp))
                    BasicText("Yours", style = Type.Label.copy(fontSize = 15.sp, color = Color.White))
                    return@Row
                }
                if (price > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlyphIcon(Glyph.COIN, Xc.aTop, Modifier.size(16.dp))
                    BasicText("$price", style = Type.Title.copy(fontSize = 17.sp, color = Color.White), modifier = Modifier.semantics { contentDescription = "Price: $price Fenix Coins" })
                } else BasicText("Free", style = Type.Title.copy(fontSize = 17.sp, color = Color.White))
                val online = vm.shopState == LauncherViewModel.ShopState.READY
                val short = if (vm.wallet?.endless == true) 0 else (price - (vm.wallet?.balance ?: 0)).coerceAtLeast(0)
                val busy = vm.buying || vm.redeeming
                if (price == 0) PlayButton("Get", Modifier.weight(1f).semantics { contentDescription = "Get ${item.title} for free" }, enabled = !busy && vm.shopState != LauncherViewModel.ShopState.OFFLINE, showIcon = false, height = 40.dp, solid = true) { onPick(); vm.redeemGloves() }
                else if (short > 0 && online) XenionButton("$short more", Modifier.weight(1f).semantics { contentDescription = "You need $short more Fenix Coins for ${item.title}" }, variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false, enabled = false) {}
                else PlayButton(if (sure) "Sure?" else "Buy", Modifier.weight(1f).semantics { contentDescription = "Buy ${item.title} for $price Fenix Coins" + if (sure) ". Touch again to buy it" else "" }, enabled = online && !busy, showIcon = false, height = 40.dp, solid = true) {
                    onPick(); if (sure) { sure = false; vm.buyItem(item.id) } else sure = true
                }
            }
        }
    }
}

/** The dark ground, in the app's colour, everything in the Shop stands on, with a line of light round what is picked. */
@Composable
private fun Modifier.shopGround(on: Boolean, radius: Dp = 18.dp): Modifier {
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "lit")
    val shape = soft(radius); val a = Xc.aBase
    return clip(shape).background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(Color(0xFF0B0C12), a, 0.20f), androidx.compose.ui.graphics.lerp(Color(0xFF07080C), a, 0.05f))))
        .drawBehind { drawRect(Brush.radialGradient(listOf(a.copy(alpha = 0.34f + 0.3f * lit), Color.Transparent), Offset(size.width / 2, size.height * 0.36f), size.maxDimension * 0.62f)) }
        .border((1f + 0.8f * lit).dp, androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.10f), Xc.aTop, lit), shape)
}

/** A thing on its own; the picked one comes a little closer. */
@Composable
private fun ItemPicture(id: String, on: Boolean, modifier: Modifier) {
    val near by animateFloatAsState(if (on) 1f else 0f, spring(0.62f, 260f), label = "near")
    Box(modifier.padding(top = 10.dp, start = 10.dp, end = 10.dp), contentAlignment = Alignment.Center) {
        val cape = CapeArt.of(id)
        if (cape != null) { CapePicture(Modifier.graphicsLayer { val s = 0.94f + 0.06f * near; scaleX = s; scaleY = s }) { ArtImage(cape.art, it) }; return@Box }
        val art = itemArt(id)
        val m = Modifier.fillMaxSize().graphicsLayer { val s = 0.92f + 0.08f * near; scaleX = s; scaleY = s; translationY = -4.dp.toPx() * near }
        if (art != null) ArtImage(art, m, ContentScale.Fit) else GlyphIcon(Glyph.STORE, Color.White.copy(alpha = 0.7f), Modifier.size(40.dp))
    }
}

/** Our pictures of the things themselves (drawn by WorldShots "item:"); null for one this version doesn't know. */
internal fun itemArt(id: String): Int? = when (id) {
    WingsGate.ITEM -> R.drawable.item_vampire_wings; GlovesGate.ITEM -> R.drawable.item_vampire_gloves
    "aura_embers" -> R.drawable.item_aura_embers; "aura_petals" -> R.drawable.item_aura_petals
    "aura_fireflies" -> R.drawable.item_aura_fireflies; "aura_frost" -> R.drawable.item_aura_frost
    else -> CapeArt.of(id)?.art
}

/** What playing earned you today; or what is wrong. */
@Composable
private fun Earned(vm: LauncherViewModel) {
    if (vm.shopState == LauncherViewModel.ShopState.OFFLINE) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Say("You're offline."); Spacer(Modifier.weight(1f))
            XenionButton("Try again", Modifier.semantics { contentDescription = "Try loading your coins again" }, variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { vm.openShop() }
        }
        return
    }
    val today = vm.wallet?.takeIf { !it.endless }?.earnedToday ?: return // nothing to earn when they never run out
    val part = (today / AquaCoins.DAILY_CAP.toFloat()).coerceIn(0f, 1f)
    Row(
        Modifier.fillMaxWidth().height(20.dp).semantics(mergeDescendants = true) { contentDescription = "Play to earn coins, one a minute. $today of ${AquaCoins.DAILY_CAP} today." },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText("Play to earn", style = Type.Small.copy(fontSize = 12.5.sp))
        Box(Modifier.weight(1f).height(5.dp).clip(soft(3.dp)).background(Xc.faint(0.10f))) { Box(Modifier.fillMaxWidth(part).fillMaxHeight().clip(soft(3.dp)).background(Xc.aBase)) }
        GlyphIcon(Glyph.COIN, Xc.aTop, Modifier.size(13.dp))
        BasicText("$today / ${AquaCoins.DAILY_CAP}", style = Type.Label.copy(fontSize = 12.5.sp))
    }
}

@Composable
private fun Say(text: String, modifier: Modifier = Modifier) =
    BasicText(text, style = Type.Small.copy(fontSize = 13.sp), modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })

// ------------------------------------------------------------------------------------------------ yours

/** Everything you have, as tiles: touch one to wear it, touch it again to take it off. */
@Composable
private fun ColumnScope.Wardrobe(vm: LauncherViewModel, look: GlovesLook, capes: Capes, worn: Set<String>, onTurn: () -> Unit) {
    val scope = rememberCoroutineScope()
    fun save(key: String, on: Boolean) {
        scope.launch { withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, key, if (on) "on" else "off") }; vm.capeRev++ }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val n = if (maxWidth > 330.dp) 4 else 3
        val w = (maxWidth - 10.dp * (n - 1)) / n
        val items = shopItems(vm.offers, vm.ownedItems, worn).filter { it.owned }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val tiles: List<@Composable () -> Unit> = CapeArt.PRESETS.map<_, @Composable () -> Unit> { p ->
                { Tile(p.name + " cape", capes.worn == p.id, w, { capes.wear(p.id.takeIf { capes.worn != p.id }); onTurn() }) { CapePicture { ArtImage(p.art, it) } } }
            } + items.map<_, @Composable () -> Unit> { i ->
                {
                    Tile(i.title, i.worn, w, {
                        vm.wear(i.id, !i.worn); if (onBack(i.id)) onTurn()
                    }) { ItemPicture(i.id, i.worn, Modifier.fillMaxSize()) }
                }
            } + listOf<@Composable () -> Unit> {
                val own = capes.own
                Tile(if (own == null) "Your cape" else "Your picture", capes.worn == "custom", w, {
                    if (own == null) capes.pick() else { capes.wear("custom".takeIf { capes.worn != "custom" }); onTurn() }
                }, onEdit = if (own == null) null else capes.pick) {
                    if (own != null) CapePicture { Image(own, null, it, contentScale = ContentScale.Crop) } else GlyphIcon(Glyph.PLUS, Color.White, Modifier.size(20.dp))
                }
            }
            tiles.chunked(n).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { it() } } }
            if (look.wings) Extra("Wing mist and bats", look.wingsMist) { save("wings_mist", it) }
            if (look.on) Extra("Glove mist and bats", look.aura) { save("gloves_aura", it) }
            if (capes.worn == "custom") Say("Only you see your own picture.")
        }
    }
    if (vm.cloudOn && vm.account == null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Say("Keep these on any phone."); Spacer(Modifier.weight(1f))
        XenionButton("Sign in", Modifier.semantics { contentDescription = "Sign in or create a Fenix ID" }, size = ButtonSize.SM, enableParticles = false) { vm.signInOpen = true }
    }
}

@Composable
private fun Extra(name: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    BasicText(name, style = Type.Body.copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
    Box(Modifier.semantics { contentDescription = name }) { XSwitch(on, onChange) }
}

/** One thing you have; a check in the corner while you wear it. */
@Composable
private fun Tile(name: String, on: Boolean, width: Dp, onClick: () -> Unit, onEdit: (() -> Unit)? = null, art: @Composable () -> Unit) {
    Column(Modifier.width(width), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.fillMaxWidth().height(width * 1.18f).shopGround(on, 14.dp).pressable(role = Role.Checkbox, onClick = onClick)
                .semantics { contentDescription = name; stateDescription = if (on) "Worn" else "Not worn" },
            contentAlignment = Alignment.Center,
        ) {
            art()
            if (on) Box(Modifier.align(Alignment.TopStart).padding(7.dp).size(20.dp).clip(soft(10.dp)).background(Xc.aBase), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.CHECK, Color.White, Modifier.size(11.dp)) }
            if (onEdit != null) Box(Modifier.align(Alignment.TopEnd).size(40.dp).pressable(onClick = onEdit).semantics { contentDescription = "Choose another picture" }, contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PENCIL, Color.White, Modifier.size(14.dp)) }
        }
        BasicText(name, style = Type.Small.copy(fontSize = 12.sp, color = if (on) Xc.Text else Xc.Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A cape hanging a little turned, so it reads as cloth and not as a card. */
@Composable
private fun CapePicture(modifier: Modifier = Modifier, art: @Composable (Modifier) -> Unit) = Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    art(Modifier.fillMaxHeight(0.8f).aspectRatio(0.625f).graphicsLayer { rotationY = -24f; rotationZ = 3f; cameraDistance = 9f * density }.clip(soft(3.dp)))
}
