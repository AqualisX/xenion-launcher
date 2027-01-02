package com.xenoorigin.xenion.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.cloud.Card
import com.xenoorigin.xenion.engine.Wear
import com.xenoorigin.xenion.engine.WingsGate
import com.xenoorigin.xenion.ui.skin.OfflineSkin
import com.xenoorigin.xenion.ui.skin.SkinMemo
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.SkinRepository
import com.xenoorigin.xenion.ui.world.LobbyStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** While the app is on the screen: the lobby stays fresh (often when friends are in it), and this app counts as open. */
@Composable
internal fun PartyBeat(vm: LauncherViewModel) {
    val life = LocalLifecycleOwner.current
    LaunchedEffect(life) { life.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { vm.countOpen(); delay(120_000) } } }
    val user = vm.account?.userId ?: return
    LaunchedEffect(user, life) {
        life.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { while (true) { vm.loadFriends(); delay(30_000) } }
            // friends see you online while Fenix is open, unless you hide what you play
            launch { while (true) { withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.cloud.Friends.beat(vm.getApplication<android.app.Application>().filesDir, null, null) } }; delay(60_000) } }
            launch {
                try {
                    while (true) {
                        val p = vm.party
                        if (p.together || vm.voice.voice.on) { vm.voice.beat(p.host, p.seats.filterNotNull().associate { it.id to it.name }, p.talks); p.read() }
                        delay(if (vm.voice.voice.connecting) 1_000 else 2_000)
                    }
                } finally { vm.voice.pause() } // off the screen, or the game takes over
            }
            while (true) { vm.party.beat(); delay(if (vm.party.together) 6_000 else 15_000) }
        }
    }
    val acc = vm.accounts.activeAccount
    LaunchedEffect(user, acc?.name, acc?.skinUrl) { vm.sharePlayer() }
    LaunchedEffect(vm.capeRev) { if (vm.party.together) vm.party.soon() }
}

/** What a friend's figure is made of. */
private data class Outfit(val skin: String?, val slim: Boolean, val cape: String?, val gloves: String?, val wings: Boolean, val aura: String?) {
    companion object {
        fun of(c: Card) = Outfit(c.skin, c.slim, Wear.CAPE.items.firstOrNull { it in c.wear } ?: c.cape, c.gloves, WingsGate.ITEM in c.wear, Wear.AURA.items.firstOrNull { it in c.wear })
    }
}

/** Has the friends in your lobby stand beside you, dressed as they are on their own phone. */
@Composable
internal fun FriendsInLobby(stage: LobbyStage, seats: List<Card?>) {
    val ctx = LocalContext.current
    val figures = remember(stage) { HashMap<String, Pair<Outfit, SkinRenderer>>() }
    val want = seats.map { c -> c?.let { it.id to Outfit.of(it) } }
    LaunchedEffect(stage, want) {
        withContext(Dispatchers.IO) {
            fun pic(id: Int): Bitmap = BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false; inPremultiplied = id != R.drawable.skin_fenix })
            for ((id, o) in want.filterNotNull()) {
                val old = figures[id]
                if (old?.first == o) continue
                val f = old?.second ?: SkinRenderer().apply { phase = 3.0 + (id.hashCode() and 0xFFFF) / 1000.0 }
                val was = old?.first
                if (was == null || was.skin != o.skin || was.slim != o.slim) {
                    // someone without a skin from Mojang wears the Fenix one
                    val b = o.skin?.let { runCatching { SkinRepository.load(ctx, it) }.getOrNull() } ?: pic(R.drawable.skin_fenix)
                    f.setSkin(b, o.slim || OfflineSkin.isSlim(IntArray(64 * 64).also { b.getPixels(it, 0, 64, 0, 0, 64, 64) }))
                }
                if (was?.cape != o.cape) f.setCape(CapeArt.of(o.cape)?.let { pic(it.texture) })
                if (was?.gloves != o.gloves) { f.setGloves(if (o.gloves == null) null else pic(R.drawable.gloves_vampire)); f.aura = o.gloves == "vampire" }
                if ((was?.wings ?: false) != o.wings) if (o.wings) SkinMemo.wings(ctx).let { (b, p, bats) -> f.setWings(b, p, bats) } else f.setWings(null, emptyList())
                if (was?.aura != o.aura) f.setShopAura(o.aura?.let(Wear.AURA::value), if (o.aura == null) null else SkinMemo.auras(ctx))
                figures[id] = o to f
            }
        }
        figures.keys.retainAll(want.mapNotNull { it?.first }.toSet())
        stage.player.friends = want.map { w -> w?.let { figures[it.first]?.second } }
    }
}

/**
 * Where Home and Friends look from. You stand a little off the middle, away from Play ([left]: it is on the left), and
 * further over while the [friends] list is open. With something [open] in the other corner everyone moves back there.
 */
internal fun homeShot(together: Boolean, left: Boolean, friends: Boolean = false, open: Boolean = false): com.xenoorigin.xenion.ui.world.LobbyCamera.Shot {
    val cam = com.xenoorigin.xenion.ui.world.LobbyCamera
    val (shot, shift) = when {
        friends -> (if (together) cam.PARTY else cam.HOME.copy(dist = 112f)) to -0.42f
        open -> cam.PARTY.copy(dist = 205f) to 0.10f
        together -> cam.PARTY to -0.20f
        else -> cam.HOME to -0.16f
    }
    return shot.copy(shift = if (left) -shift else shift)
}
internal fun homeShot(vm: LauncherViewModel) = homeShot(vm.party.together, Xc.panelLeft, vm.tab == Tab.FRIENDS, vm.lobbyOpen)

/** "Kim invites you", on top of every page until it is answered or runs out. */
@Composable
internal fun InviteCard(vm: LauncherViewModel, haze: GlassBackdrop) {
    val from = vm.party.invites.firstOrNull()
    var last by remember { mutableStateOf<Card?>(null) }
    if (from != null) last = from
    Box(Modifier.fillMaxSize().padding(navInsets(Xc.nav)), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(from != null, enter = slideInVertically(spring(0.8f, 320f)) { -it } + fadeIn(tween(160)), exit = slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(160))) {
            val c = last ?: return@AnimatedVisibility
            val now by rememberUpdatedState(c)
            Row(
                Modifier.padding(top = 2.dp).glass(haze, 14.dp).padding(10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(c.look, friendPictures(c.id, c.look, c.skin), 44.dp)
                Column(Modifier.widthIn(max = 200.dp)) {
                    BasicText(c.name, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText("invites you to their lobby", style = Type.Small.copy(color = Xc.Muted), maxLines = 1)
                }
                AqButton("Join", filled = true, said = "Join ${c.name}'s lobby", modifier = Modifier.width(84.dp)) { vm.party.answer(now, true); vm.tab = Tab.HOME }
                AqButton("Not now", filled = false, said = "Decline ${c.name}'s invite", modifier = Modifier.width(84.dp)) { vm.party.answer(now, false) }
            }
        }
    }
}
