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

/** What the player wears on their hands: gloves on, and their mist and bats on. Same keys the game reads. */
internal data class GlovesLook(val on: Boolean, val aura: Boolean) {
    companion object {
        fun of(values: Map<String, String>) = GlovesLook(values["gloves"] == "1", values["gloves_aura"] != "off")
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
 * Cosmetics: everything your player wears or does, in one place, next to a 3D preview.
 * All free; nothing to buy or unlock.
 */
@Composable
fun CosmeticsPage(vm: LauncherViewModel) {
    val acc = vm.accounts.activeAccount
    val gloves = rememberGloves(vm)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        SkinView(
            Modifier.width(190.dp).fillMaxHeight(), skinHash = com.xenoorigin.xenion.account.Account.skinHash(acc?.skinUrl),
            still = vm.settings.bool(Setting.ReduceMotion), cape = rememberCape(vm), gameDir = vm.gameDir, uuid = acc?.uuid,
            refresh = vm.skinRev, stand = standPin(vm), gloves = gloves.on, glovesAura = gloves.aura,
        )
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BasicText("Everything here is free. Pick something and your player wears it right away.", style = Type.Small)
            StandPicker(vm)
            GlovesPicker(vm, gloves)
            CapePicker(vm)
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun StandPicker(vm: LauncherViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicText("Stand", style = Type.Body.copy(fontSize = 15.sp))
        BasicText("How your player stands on Home. Random switches between them every so often. In game you stand the normal way.", style = Type.Small)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (o in Setting.HomeStand.options) {
                val picked = vm.settings.choice(Setting.HomeStand) == o
                BasicText(
                    o, style = Type.Body.copy(fontSize = 14.sp, color = if (picked) Xc.Text else Xc.Muted),
                    modifier = Modifier.glassChip(10.dp, picked).pressable { vm.settings.set(Setting.HomeStand, o) }
                        .semantics { contentDescription = "Stand: $o" + if (picked) ", chosen" else "" }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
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
        BasicText("Gloves", style = Type.Body.copy(fontSize = 15.sp))
        BasicText("Vampire gloves: dark leather, red trim, a blood gem and small claws. Red mist curls round your hands and bats fly round you. You see them on Home and in game.", style = Type.Small)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Off", !look.on, "Gloves: off") { save("gloves", "0") }
            Chip("Vampire", look.on, "Gloves: vampire") { save("gloves", "1") }
            if (look.on) Chip(if (look.aura) "Mist and bats: on" else "Mist and bats: off", look.aura, "Mist and bats") {
                save("gloves_aura", if (look.aura) "off" else "on")
            }
        }
    }
}

@Composable
private fun Chip(label: String, picked: Boolean, said: String, onClick: () -> Unit) {
    BasicText(
        label, style = Type.Body.copy(fontSize = 14.sp, color = if (picked) Xc.Text else Xc.Muted),
        modifier = Modifier.glassChip(10.dp, picked).pressable(onClick = onClick)
            .semantics { contentDescription = said + if (picked) ", chosen" else "" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
