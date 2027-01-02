package com.xenoorigin.xenion.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    "all" -> "All"; "back" -> "Wings"; "hands" -> "Gloves"; "cape" -> "Capes"; "aura" -> "Auras"
    else -> kind.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/** What one of them is, under its name. */
internal fun kindName(kind: String) = when (kind) { "cape" -> "Cape"; "aura" -> "Aura"; else -> kindLabel(kind) }

/** What it looks like on you, in a few words. */
private fun lineAbout(id: String): String = when (id) {
    WingsGate.ITEM -> "Big red wings with mist and bats"; GlovesGate.ITEM -> "For both hands, with mist and bats"
    "aura_embers" -> "Glowing embers rise around you"; "aura_petals" -> "Pink petals drift around you"
    "aura_fireflies" -> "Little lights circle you"; "aura_frost" -> "Ice turns around you in a ring"
    else -> if (kindOf(id) == "cape") "Hangs from your shoulders and swings as you walk" else "Try it on in your world"
}

/** The colour of the light behind it. */
private fun tintOf(id: String): Color = when (id) {
    WingsGate.ITEM, GlovesGate.ITEM -> Color(0xFFC4142E); "aura_petals", "cape_blossom" -> Color(0xFFE07FA6)
    "aura_embers", "cape_ember" -> Color(0xFFE0691E); "aura_frost" -> Color(0xFF3F9BD8); "aura_fireflies", "cape_forest" -> Color(0xFF5FA832)
    "cape_night" -> Color(0xFF6A5BD6); else -> Color(0xFF2F6BE0)
}

/** "3h 12m" / "12m" / "1m". */
internal fun untilText(seconds: Long): String = when {
    seconds >= 3600 -> "${seconds / 3600}h" + ((seconds % 3600) / 60).let { if (it > 0) " ${it}m" else "" }
    seconds >= 60 -> "${seconds / 60}m"
    else -> "1m"
}

/** Things worn on the back: to show them you turn round. */
internal fun onBack(id: String) = kindOf(id).let { it == "back" || it == "cape" }

/** How much of the page is the window onto your world with you in it. */
internal const val SHOP_WINDOW = 0.47f

/** How far the camera moves over so that you stand in the middle of that window, on a screen [wide] dp wide. */
internal fun shopShift(wide: Float, rail: Boolean, left: Boolean): Float {
    val from = 16f + if (rail) RailW.value + 10f else 0f; val to = wide - 16f
    val half = (to - from - 12f) * SHOP_WINDOW / 2
    return 2f * (if (left) to - half else from + half) / wide - 1f
}

/**
 * The Shop. One side is a window onto your own world, where you wear whatever you touch; the other has everything on sale
 * today as big tiles. "Yours" shows what you have instead: touch something to put it on or take it off.
 */
@Composable
fun ShopPage(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean = false) {
    LaunchedEffect(Unit) { vm.openShop() }
    val lobby = LocalLobby.current
    val look = rememberGloves(vm)
    var mine by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf("all") }
    val capes = rememberCapes(vm)
    val worn = buildSet { if (look.on) add(GlovesGate.ITEM); if (look.wings) add(WingsGate.ITEM); look.shopAura?.let { add(it) }; capes.worn?.let { add(it) } }
    val cards = shopCards(vm.offers, vm.ownedItems, worn, freeGloves = !vm.glovesOwned && vm.shopState != LauncherViewModel.ShopState.OFF)
    var picked by remember { mutableStateOf<String?>(null) }
    val item = cards.firstOrNull { it.id == picked } ?: cards.firstOrNull()
    // a moment without it, to see what it changes
    var bare by remember(item?.id) { mutableStateOf(false) }
    // in the wardrobe you turn round for a moment when something on your back changes
    var turned by remember { mutableStateOf(0) }
    var peek by remember { mutableStateOf(false) }
    LaunchedEffect(turned) { if (turned > 0) { peek = true; delay(3200); peek = false } }
    val trying = item?.id.takeIf { !mine && !bare }
    val back = if (mine) peek else item != null && onBack(item.id)
    SideEffect { vm.trying = trying; lobby?.turnBack(back) }
    DisposableEffect(Unit) { onDispose { vm.trying = null; lobby?.turnBack(false) } }
    // sparks when something new is on you, and more when it is yours
    val owned = item != null && item.owned
    var before by remember { mutableStateOf(item?.id to owned) }
    LaunchedEffect(item?.id, owned) {
        if (!mine && item != null && before.first != null && before != item.id to owned) lobby?.cheer(before.first == item.id && owned)
        before = item?.id to owned
    }

    val left = Xc.panelLeft
    val shade = if (Xc.light) Color(0xFF0A1428).copy(alpha = 0.16f) else Color(0xFF04070F).copy(alpha = 0.42f)
    Row(
        Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val share = Modifier.weight(SHOP_WINDOW).fillMaxHeight()
        val window = @Composable {
            Window(lobby, share) {
                if (mine || item == null) YourLook(vm, look, capes, worn, still) else ForSale(vm, item, bare, still, { bare = it }) { on -> vm.wear(item.id, on); lobby?.cheer() }
            }
        }
        if (!left) window()
        Column(Modifier.weight(1f - SHOP_WINDOW).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val things = if (mine) mineOf(vm, capes, worn) else cards
            val kinds = shopCategories(things)
            if (kind !in kinds) kind = "all"
            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (kinds.size > 1) kinds.forEach { k ->
                        KindChip(haze, kindLabel(k), k == kind) { kind = k; if (!mine && item != null && !inCategory(item, k)) picked = cards.first { inCategory(it, k) }.id }
                    }
                }
                if (AquaCoins.sandbox) BasicText("Test coins", Modifier.semantics { contentDescription = "Test app: coins never run out, and what you get stays on this phone." }, style = Type.Small.copy(fontSize = 12.sp, color = Xc.Muted))
                Swap(haze, mine, mineOf(vm, capes, worn).count { it.id != OWN_CAPE }) { mine = !mine; kind = "all" }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val shown = things.filter { inCategory(it, kind) }
                if (shown.isEmpty()) Box(Modifier.fillMaxSize().clip(soft(18.dp)).background(shade), contentAlignment = Alignment.Center) {
                    Say(when {
                        vm.shopState == LauncherViewModel.ShopState.OFF -> "Coins aren't set up in this build."
                        vm.shopState == LauncherViewModel.ShopState.OFFLINE -> "You're offline."
                        vm.wallet == null -> "Opening…"
                        else -> "Sold out. Come back soon."
                    })
                } else Shelf(shown, mine, kind, still) { t, m ->
                    if (!mine) Tile(t.id, t.title, kindName(t.kind), t.id == item?.id, m, t.title + if (t.id == item?.id) ", on you" else ". Try it on", if (t.id == item?.id) "Selected" else "Not selected", Role.Button, { picked = t.id }, still) { Price(t) }
                    else {
                        val own = t.id == OWN_CAPE
                        Tile(
                            t.id, t.title, kindName(t.kind), t.worn, m, t.title, if (t.worn) "Worn" else "Not worn", Role.Checkbox,
                            {
                                when {
                                    own && capes.own == null -> capes.pick()
                                    own -> { capes.wear("custom".takeIf { !t.worn }); turned++ }
                                    CapeArt.PRESETS.any { it.id == t.id } -> { capes.wear(t.id.takeIf { !t.worn }); turned++ }
                                    else -> { vm.wear(t.id, !t.worn); if (onBack(t.id)) turned++ }
                                }
                                if (!t.worn && !(own && capes.own == null)) lobby?.cheer()
                            },
                            still, own = capes.own.takeIf { own }, empty = own && capes.own == null, onEdit = capes.pick.takeIf { own && capes.own != null },
                        ) { if (t.worn) On() }
                    }
                }
            }
            if (mine) SignInNote(vm, haze) else Earned(vm, haze)
        }
        if (left) window()
    }
}

/** Your own picture as a cape. */
private const val OWN_CAPE = "custom"

/** Everything you have: our free cape first, then what you got here, then your own picture. */
private fun mineOf(vm: LauncherViewModel, capes: Capes, worn: Set<String>): List<ShopItem> =
    CapeArt.PRESETS.map { ShopItem(it.id, "cape", it.name + " cape", null, true, capes.worn == it.id) } +
        shopItems(vm.offers, vm.ownedItems, worn).filter { it.owned } +
        ShopItem(OWN_CAPE, "cape", if (capes.own == null) "Your cape" else "Your picture", null, true, capes.worn == OWN_CAPE)

// ------------------------------------------------------------------------------------------------ the window

/** A frame round the part of the world you stand in. Drag in it to turn yourself. */
@Composable
private fun Window(lobby: com.xenoorigin.xenion.ui.world.LobbyStage?, modifier: Modifier, words: @Composable BoxScope.() -> Unit) {
    val round = 22.dp * Xc.corners.times
    Box(modifier.clip(RoundedCornerShape(round)).drawWithContent {
        drawRect(Brush.verticalGradient(0f to Ink.copy(alpha = 0.34f), 0.24f to Color.Transparent, 0.46f to Color.Transparent, 1f to Ink.copy(alpha = 0.88f)))
        drawContent()
        val w = 1.2.dp.toPx(); val r = CornerRadius(round.toPx() - w / 2)
        drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.46f), 0.3f to Color.White.copy(alpha = 0.16f), 1f to Color.White.copy(alpha = 0.10f)), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, style = Stroke(w))
    }) {
        if (lobby != null) LobbyTurnSpot(lobby, Modifier.fillMaxSize())
        words()
    }
}

private val Ink = Color(0xFF04070F)
private val OnInk = Color(0xFFF1F5FC)
private val InkShadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 2f), 12f)

@Composable
private fun InkChip(text: String, lit: Boolean, modifier: Modifier = Modifier) {
    val shape = soft(9.dp)
    Box(
        modifier.height(26.dp).clip(shape).background(if (lit) Xc.aBase.copy(alpha = 0.45f) else Color(0x8C0A101E)).border(1.dp, if (lit) Xc.aTop.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f), shape).padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(text, style = Type.Small.copy(fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = OnInk), maxLines = 1) }
}

/** The big words in the window: a [name], a line [about] it, and what you can do. */
@Composable
private fun Words(key: Any, name: String, about: String, still: Boolean, modifier: Modifier, more: (@Composable () -> Unit)? = null) {
    AnimatedContent(Triple(key, name, about), modifier, contentKey = { it.first }, contentAlignment = Alignment.BottomStart, label = "words", transitionSpec = otherWords(still)) { (_, n, a) ->
        Column {
            val big = when { n.length <= 15 -> 32; n.length <= 22 -> 27; else -> 22 }
            BasicText(n, line(0, still), style = Type.Title.copy(fontSize = big.sp, lineHeight = (big * 1.14f).sp, fontWeight = FontWeight.Bold, color = OnInk, shadow = InkShadow), maxLines = 2, overflow = TextOverflow.Ellipsis)
            BasicText(a, line(1, still).padding(top = 4.dp), style = Type.Body.copy(fontSize = 13.sp, lineHeight = 17.sp, color = OnInk.copy(alpha = 0.86f), shadow = InkShadow), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (more != null) Box(line(2, still)) { more() }
        }
    }
}

/** The thing you are trying on: what it is, and getting it. */
@Composable
private fun BoxScope.ForSale(vm: LauncherViewModel, item: ShopItem, bare: Boolean, still: Boolean, onBare: (Boolean) -> Unit, wear: (Boolean) -> Unit) {
    val price = item.price ?: 0
    var sure by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(3000); sure = false } }
    val online = vm.shopState == LauncherViewModel.ShopState.READY
    val short = if (vm.wallet?.endless == true) 0 else (price - (vm.wallet?.balance ?: 0)).coerceAtLeast(0)
    val busy = vm.buying || vm.redeeming
    val poor = !item.owned && short > 0 && online
    Until(vm, Modifier.align(Alignment.TopStart).padding(14.dp))
    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Words(item.id, item.title, if (poor) "$short more coins to go. Playing earns one a minute." else lineAbout(item.id), still, Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val wide = Modifier.weight(1f, fill = false).width(196.dp)
            when {
                item.owned -> PlayButton(if (item.worn) "Take off" else "Put on", wide.semantics { contentDescription = (if (item.worn) "Take off " else "Put on ") + item.title }, showIcon = true, height = 46.dp, solid = !item.worn, glyph = if (item.worn) Glyph.CHECK else Glyph.SKINS) { wear(!item.worn) }
                busy -> PlayButton("Getting it", wide, enabled = false, showIcon = false, height = 46.dp, solid = true) {}
                price == 0 -> PlayButton("Get for free", wide.semantics { contentDescription = "Get ${item.title} for free" }, enabled = vm.shopState != LauncherViewModel.ShopState.OFFLINE, height = 46.dp, solid = true, glyph = Glyph.COIN) { vm.redeemGloves() }
                poor -> PlayButton("$price", wide.semantics { contentDescription = "You need $short more Fenix Coins for ${item.title}" }, enabled = false, height = 46.dp, solid = true, glyph = Glyph.COIN) {}
                else -> PlayButton(if (sure) "Sure?" else "Get for $price", wide.semantics { contentDescription = "Buy ${item.title} for $price Fenix Coins" + if (sure) ". Touch again to buy it" else "" }, enabled = online, showIcon = !sure, height = 46.dp, solid = true, glyph = Glyph.COIN) {
                    if (sure) { sure = false; vm.buyItem(item.id) } else sure = true
                }
            }
            if (!item.owned) InkButton(Phos.EYE, if (bare) "Try on" else "Take off", if (bare) "Try ${item.title} on" else "See yourself without ${item.title}") { onBare(!bare) }
        }
    }
}

/** All you have on, and how much mist goes with it. */
@Composable
private fun BoxScope.YourLook(vm: LauncherViewModel, look: GlovesLook, capes: Capes, worn: Set<String>, still: Boolean) {
    val scope = rememberCoroutineScope()
    fun save(key: String, on: Boolean) {
        scope.launch { withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, key, if (on) "on" else "off") }; vm.capeRev++ }
    }
    val names = mineOf(vm, capes, worn).filter { it.worn }.map { it.title }
    InkChip(if (names.isEmpty()) "Nothing on" else "Wearing ${names.size}", names.isNotEmpty(), Modifier.align(Alignment.TopStart).padding(14.dp))
    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Words("look", "Your look", if (names.isEmpty()) "Touch something to put it on" else names.joinToString(" · ") + if (capes.worn == OWN_CAPE) ". Only you see your own picture." else "", still, Modifier.fillMaxWidth())
        if (look.wings || look.on) Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            if (look.wings) MistButton("Wing mist", "Wing mist and bats", look.wingsMist) { save("wings_mist", it) }
            if (look.on) MistButton("Glove mist", "Glove mist and bats", look.aura) { save("gloves_aura", it) }
        }
    }
}

@Composable
private fun InkButton(icon: Phos, label: String, said: String, onClick: () -> Unit) = Row(
    Modifier.height(46.dp).pressable(onClick = onClick).clip(soft(14.dp)).background(Color(0x730A101E)).border(1.dp, Color.White.copy(alpha = 0.18f), soft(14.dp)).semantics(mergeDescendants = true) { contentDescription = said }.padding(horizontal = 15.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
) { PhosIcon(icon, OnInk, Modifier.size(17.dp)); BasicText(label, style = Type.Label.copy(fontSize = 13.5.sp, color = OnInk), maxLines = 1) }

@Composable
private fun MistButton(label: String, said: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val k by animateFloatAsState(if (on) 1f else 0f, tween(180), label = "mist")
    val a = Xc.aBase; val line = Xc.aTop
    Row(
        Modifier.height(40.dp).pressable(role = Role.Switch) { onChange(!on) }.clip(soft(13.dp)).background(androidx.compose.ui.graphics.lerp(Color(0x730A101E), a.copy(alpha = 0.5f), k)).border(1.dp, androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.16f), line.copy(alpha = 0.75f), k), soft(13.dp))
            .semantics(mergeDescendants = true) { contentDescription = said; stateDescription = if (on) "On" else "Off" }.padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) { PhosIcon(if (on) Phos.CHECK else Phos.SPARKLE, OnInk, Modifier.size(14.dp)); BasicText(label, style = Type.Label.copy(fontSize = 13.sp, color = OnInk), maxLines = 1) }
}

/** How long today's things are still here. */
@Composable
private fun Until(vm: LauncherViewModel, modifier: Modifier) {
    val loadedAt = remember(vm.offers) { System.currentTimeMillis() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.offers) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    val left = vm.offers.minOfOrNull { it.nextInSeconds }?.let { (it - (now - loadedAt) / 1000).coerceAtLeast(0) } ?: return
    if (left > 0) InkChip("Today · ${untilText(left)} left", true, modifier.semantics(mergeDescendants = true) { contentDescription = "New items in ${untilText(left)}" })
}

// ------------------------------------------------------------------------------------------------ the tiles

@Composable
private fun KindChip(haze: GlassBackdrop, label: String, on: Boolean, onClick: () -> Unit) {
    val k by animateFloatAsState(if (on) 1f else 0f, tween(180), label = "kind")
    val fill = Xc.aBase; val line = Xc.Accent; val shape = soft(12.dp)
    Box(
        Modifier.height(36.dp).pressable(role = Role.Tab, onClick = onClick).glass(haze, 4.dp).background(fill.copy(alpha = 0.34f * k)).border(1.dp, line.copy(alpha = 0.6f * k), shape)
            .semantics { contentDescription = label + if (on) ", selected" else "" }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Label.copy(fontSize = 13.sp, color = androidx.compose.ui.graphics.lerp(Xc.Muted, Xc.Text, 0.35f + 0.65f * k)), maxLines = 1) }
}

/** Between the shop and what is yours. */
@Composable
private fun Swap(haze: GlassBackdrop, mine: Boolean, have: Int, onClick: () -> Unit) = Row(
    Modifier.height(36.dp).pressable(onClick = onClick).glass(haze, 4.dp).semantics(mergeDescendants = true) { contentDescription = if (mine) "Show the shop" else "Show my stuff" }.padding(horizontal = 13.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
) {
    if (mine) GlyphIcon(Glyph.STORE, Xc.Text, Modifier.size(16.dp)) else PhosIcon(Phos.COAT_HANGER, Xc.Text, Modifier.size(16.dp))
    BasicText(if (mine) "Shop" else "Yours · $have", style = Type.Label.copy(fontSize = 13.sp), maxLines = 1)
}

/** The tiles: a few big ones, or three in a row with the next row looking in from below. */
@Composable
private fun Shelf(things: List<ShopItem>, mine: Boolean, kind: String, still: Boolean, tile: @Composable (ShopItem, Modifier) -> Unit) {
    val come = rememberArrival(still, mine, kind, things.isEmpty())
    val scroll = remember(mine, kind) { androidx.compose.foundation.ScrollState(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val n = if (things.size <= 4 && !mine) minOf(things.size, 2) else 3
        val rows = (things.size + n - 1) / n; val gap = 10.dp
        val high = when { rows == 1 && !mine && n < 3 -> maxHeight; rows <= 2 -> (maxHeight - gap) / 2; else -> (maxHeight - gap * 2) / 2.25f }.coerceAtLeast(106.dp)
        Column(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp * Xc.corners.times)).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(gap)) {
            things.chunked(n).forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth().height(high), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEachIndexed { c, t -> androidx.compose.runtime.key(t.id) { tile(t, Modifier.weight(1f).fillMaxHeight().then(come.card(r * n + c))) } }
                    repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** One thing on the dark ground, in front of a light in its own colour. */
@Composable
private fun Tile(
    id: String, name: String, about: String, on: Boolean, modifier: Modifier, said: String, state: String, role: Role, onClick: () -> Unit, still: Boolean,
    own: androidx.compose.ui.graphics.ImageBitmap? = null, empty: Boolean = false, onEdit: (() -> Unit)? = null, corner: @Composable () -> Unit,
) {
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "lit")
    val tint = tintOf(id); val round = 17.dp * Xc.corners.times; val edge = Xc.aTop
    Box(
        modifier.pressable(role = role, onClick = onClick).clip(RoundedCornerShape(round)).drawWithContent {
            drawRect(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(Color(0xFF0C111F), tint, 0.10f), Color(0xFF070A13))))
            drawRect(Brush.radialGradient(listOf(tint.copy(alpha = 0.42f + 0.22f * lit), tint.copy(alpha = 0.14f), Color.Transparent), Offset(size.width / 2, size.height * 0.38f), size.minDimension * 0.82f))
            drawContent()
            val w = (1f + 1.1f * lit).dp.toPx()
            drawRoundRect(androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.13f), edge, lit), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(round.toPx() - w / 2), Stroke(w))
        }.semantics { contentDescription = said; stateDescription = state },
    ) {
        Box(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 43.dp), contentAlignment = Alignment.Center) {
            when {
                empty -> PhosIcon(Phos.PLUS, OnInk, Modifier.size(24.dp))
                own != null -> CapePicture { Image(own, null, it, contentScale = ContentScale.Crop) }
                else -> ItemPicture(id, on, still)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.52f to Color.Transparent, 1f to Color(0xD9070A13))))
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 12.dp, end = 9.dp, bottom = 9.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            BasicText(name, style = Type.Label.copy(fontSize = 13.5.sp, lineHeight = 16.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth().heightIn(min = 25.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(about, Modifier.weight(1f), style = Type.Small.copy(fontSize = 11.5.sp, lineHeight = 14.sp, color = OnInk.copy(alpha = 0.66f)), maxLines = 1)
                corner()
            }
        }
        if (onEdit != null) Box(Modifier.align(Alignment.TopEnd).size(40.dp).pressable(onClick = onEdit).semantics { contentDescription = "Choose another picture" }, contentAlignment = Alignment.Center) { PhosIcon(Phos.PENCIL_SIMPLE, OnInk, Modifier.size(15.dp)) }
    }
}

/** What it costs, in the corner of its tile. */
@Composable
private fun Price(item: ShopItem) {
    val price = item.price ?: return
    val shape = soft(9.dp); val coins = price > 0 && !item.owned
    Row(
        Modifier.height(25.dp).clip(shape).background(if (coins) Xc.aBase.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.10f)).border(1.dp, if (coins) Xc.aTop.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f), shape).padding(horizontal = 9.dp)
            .semantics(mergeDescendants = true) { contentDescription = if (item.owned) "Yours" else if (coins) "Price: $price Fenix Coins" else "Free" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (item.owned) PhosIcon(Phos.CHECK, Xc.aTop, Modifier.size(11.dp)) else if (coins) GlyphIcon(Glyph.COIN, Xc.aTop, Modifier.size(13.dp))
        BasicText(if (item.owned) "Yours" else if (coins) "$price" else "Free", style = Type.Small.copy(fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White), maxLines = 1)
    }
}

/** You are wearing it. */
@Composable
private fun On() = Box(Modifier.size(24.dp).clip(CircleShape).background(Xc.aBase), contentAlignment = Alignment.Center) { PhosIcon(Phos.CHECK, Color.White, Modifier.size(12.dp)) }

/** A thing on its own; the picked one comes a little closer and floats. */
@Composable
private fun ItemPicture(id: String, on: Boolean, still: Boolean) {
    val near by animateFloatAsState(if (on) 1f else 0f, spring(0.55f, 240f), label = "near")
    val float = if (!on || still) null else androidx.compose.animation.core.rememberInfiniteTransition(label = "float").animateFloat(
        0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(3600, easing = androidx.compose.animation.core.LinearEasing)), label = "f",
    )
    val m = Modifier.fillMaxSize().graphicsLayer {
        val s = 0.92f + 0.08f * near; scaleX = s; scaleY = s
        translationY = (-3f + 2.2f * kotlin.math.sin((float?.value ?: 0f) * 2f * Math.PI.toFloat())) * near * density
    }
    val cape = CapeArt.of(id); val art = itemArt(id)
    when {
        cape != null -> Box(m) { CapePicture { ArtImage(cape.art, it) } }
        art != null -> ArtImage(art, m, ContentScale.Fit)
        else -> GlyphIcon(Glyph.STORE, Color.White.copy(alpha = 0.7f), Modifier.size(36.dp))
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
private fun Earned(vm: LauncherViewModel, haze: GlassBackdrop) {
    if (vm.shopState == LauncherViewModel.ShopState.OFFLINE) {
        Row(Modifier.fillMaxWidth().foot(haze).padding(start = 13.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Say("You're offline."); Spacer(Modifier.weight(1f))
            XenionButton("Try again", Modifier.semantics { contentDescription = "Try loading your coins again" }, variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { vm.openShop() }
        }
        return
    }
    val today = vm.wallet?.takeIf { !it.endless }?.earnedToday ?: return // nothing to earn when they never run out
    val part = (today / AquaCoins.DAILY_CAP.toFloat()).coerceIn(0f, 1f)
    Row(
        Modifier.fillMaxWidth().foot(haze, 30.dp).semantics(mergeDescendants = true) { contentDescription = "Play to earn coins, one a minute. $today of ${AquaCoins.DAILY_CAP} today." }.padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BasicText("Play to earn", style = Type.Small.copy(fontSize = 12.5.sp, color = Xc.Text.copy(alpha = 0.82f)))
        Box(Modifier.weight(1f).height(5.dp).clip(soft(3.dp)).background(Xc.faint(0.10f))) { Box(Modifier.fillMaxWidth(part).fillMaxHeight().clip(soft(3.dp)).background(Xc.aBase)) }
        GlyphIcon(Glyph.COIN, Xc.aTop, Modifier.size(13.dp))
        BasicText("$today / ${AquaCoins.DAILY_CAP}", style = Type.Label.copy(fontSize = 12.5.sp))
    }
}

/** The glass the last line of the page stands on. */
@Composable
private fun Modifier.foot(haze: GlassBackdrop, height: androidx.compose.ui.unit.Dp = 42.dp): Modifier = height(height).glass(haze, 4.dp)

@Composable
private fun Say(text: String, modifier: Modifier = Modifier) =
    BasicText(text, style = Type.Small.copy(fontSize = 13.sp, color = Xc.Text.copy(alpha = 0.82f)), modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })

/** Signed in, what is yours comes along to any phone. */
@Composable
private fun SignInNote(vm: LauncherViewModel, haze: GlassBackdrop) {
    if (!vm.cloudOn || vm.account != null) return
    Row(Modifier.fillMaxWidth().foot(haze).padding(start = 13.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Say("Keep these on any phone."); Spacer(Modifier.weight(1f))
        XenionButton("Sign in", Modifier.semantics { contentDescription = "Sign in or create a Fenix ID" }, size = ButtonSize.SM, enableParticles = false) { vm.signInOpen = true }
    }
}

/** A cape hanging a little turned, so it reads as cloth and not as a card. */
@Composable
private fun CapePicture(modifier: Modifier = Modifier, art: @Composable (Modifier) -> Unit) = Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    art(Modifier.fillMaxHeight(0.8f).aspectRatio(0.625f).graphicsLayer { rotationY = -24f; rotationZ = 3f; cameraDistance = 9f * density }.clip(soft(3.dp)))
}
