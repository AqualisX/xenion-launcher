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

/** What the player wears from the Shop: gloves (and their mist and bats), the wings (and their mist), and an aura (its item). Same keys the game reads. */
internal data class GlovesLook(val on: Boolean, val aura: Boolean, val wings: Boolean = false, val wingsMist: Boolean = true, val shopAura: String? = null) {
    /** The same with [item] from the Shop on as well, to see how it looks. */
    fun with(item: String?) = when (item) {
        com.xenoorigin.xenion.engine.GlovesGate.ITEM -> copy(on = true); com.xenoorigin.xenion.engine.WingsGate.ITEM -> copy(wings = true); in com.xenoorigin.xenion.engine.Wear.AURA.items -> copy(shopAura = item); else -> this
    }

    companion object {
        fun of(values: Map<String, String>) =
            GlovesLook(values["gloves"] == "1", values["gloves_aura"] != "off", values["wings"] == "1", values["wings_mist"] != "off", com.xenoorigin.xenion.engine.Wear.AURA.worn(values))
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

@Composable
internal fun Chip(label: String, picked: Boolean, said: String, onClick: () -> Unit) {
    BasicText(
        label, style = Type.Body.copy(fontSize = 14.sp, color = if (picked) Xc.Text else Xc.Muted),
        modifier = Modifier.glassChip(10.dp, picked).pressable(onClick = onClick)
            .semantics { contentDescription = said + if (picked) ", chosen" else "" }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
