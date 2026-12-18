package com.xenoorigin.xenion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.skin.SkinView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The stand picked for Home: an index into Pose.STANDS, or null to switch between them at random. */
internal fun standPin(vm: LauncherViewModel): Int? =
    vm.settings.choice(Setting.HomeStand).removePrefix("Stand ").toIntOrNull()?.minus(1)

/** What the player wears from the Shop: gloves (and their mist and bats), and the wings (and their mist). Same keys the game reads. */
internal data class GlovesLook(val on: Boolean, val aura: Boolean, val wings: Boolean = false, val wingsMist: Boolean = true) {
    companion object {
        fun of(values: Map<String, String>) =
            GlovesLook(values["gloves"] == "1", values["gloves_aura"] != "off", values["wings"] == "1", values["wings_mist"] != "off")
    }
}

/** The gloves as saved for the game; read again whenever a cosmetic changes. */
@Composable
internal fun rememberGloves(vm: LauncherViewModel): GlovesLook {
    val look by androidx.compose.runtime.produceState(GlovesLook(false, true), vm.capeRev, vm.dataDir) {
        value = withContext(Dispatchers.IO) { GlovesLook.of(com.xenoorigin.xenion.engine.ClientTools.read(vm.dataDir)) }
    }
    return look
}

/**
 * The Shop tab: the free gloves and capes next to a 3D preview of you wearing them, and your Aqua Coins.
 */
@Composable
fun CosmeticsPage(vm: LauncherViewModel) {
    val acc = vm.accounts.activeAccount
    val gloves = rememberGloves(vm)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        SkinView(
            Modifier.width(if (gloves.wings) 290.dp else 190.dp).fillMaxHeight(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
            still = vm.settings.bool(Setting.ReduceMotion), cape = rememberCape(vm), gameDir = vm.gameDir, uuid = acc?.uuid,
            refresh = vm.skinRev, stand = standPin(vm), gloves = gloves.on, glovesAura = gloves.aura, wings = gloves.wings, wingsAura = gloves.wingsMist,
        )
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BasicText("Free", style = Type.Body.copy(fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
            BasicText("These cost nothing. Pick something and your player wears it right away.", style = Type.Small)
            GlovesPicker(vm, gloves)
            CapePicker(vm)
            ShopSection(vm, gloves)
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun GlovesPicker(vm: LauncherViewModel, look: GlovesLook) {
    val scope = rememberCoroutineScope()
    fun save(key: String, value: String) {
        scope.launch {
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.ClientTools.save(vm.dataDir, key, value) }
            vm.capeRev++
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText("Vampire gloves", style = Type.Body.copy(fontSize = 15.sp))
        BasicText("Dark leather, red trim, a blood gem and small claws. Red mist curls round your hands and bats fly round you. You see them on Home and in game.", style = Type.Small)
        when {
            vm.glovesOwned -> androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Off", !look.on, "Gloves: off") { vm.setGloves(false) }
                Chip("Vampire", look.on, "Gloves: vampire") { vm.setGloves(true) }
                if (look.on) Chip(if (look.aura) "Mist and bats: on" else "Mist and bats: off", look.aura, "Mist and bats") {
                    save("gloves_aura", if (look.aura) "off" else "on")
                }
            }
            vm.shopState == LauncherViewModel.ShopState.LOADING && vm.wallet == null ->
                BasicText("Checking what you own…", style = Type.Small.copy(color = Xc.Muted))
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    if (vm.redeeming) "Redeeming…" else "Redeem free",
                    style = Type.Body.copy(fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        color = androidx.compose.ui.graphics.Color(0xFF06121F)),
                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).background(Xc.Accent)
                        .pressable(enabled = !vm.redeeming && vm.shopState != LauncherViewModel.ShopState.OFF) { vm.redeemGloves() }
                        .semantics { contentDescription = "Redeem the vampire gloves for free" }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
                BasicText("Free, once. They're kept on the Aqualis server as yours, so you need a connection to redeem.", style = Type.Small.copy(color = Xc.Muted))
            }
        }
    }
}

@Composable
internal fun Chip(label: String, picked: Boolean, said: String, onClick: () -> Unit) {
    BasicText(
        label, style = Type.Body.copy(fontSize = 14.sp, color = if (picked) Xc.Text else Xc.Muted),
        modifier = Modifier.glassChip(10.dp, picked).pressable(onClick = onClick)
            .semantics { contentDescription = said + if (picked) ", chosen" else "" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
