package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.glassPanel
import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import java.io.File
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Chips
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.XenionMark
import com.xenoorigin.xenion.ui.Divider
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import net.kdt.pojavlaunch.MainActivity as EngineActivity
import net.kdt.pojavlaunch.R as EngineR
import net.kdt.pojavlaunch.customcontrols.ControlLayout
import net.kdt.pojavlaunch.prefs.LauncherPreferences

class PanelState(statsOn: Boolean, val reduceMotion: Boolean) {
    var open by mutableStateOf(false)
    var page by mutableStateOf(MenuPage.QUICK)
    /** The mod whose settings show on the Mods page. */
    var tool by mutableStateOf<String?>(null)
    /** Icons on the game's own buttons, else their names (see [PadIcons]). */
    var padIcons by mutableStateOf(true)
    var statsOn by mutableStateOf(statsOn)
    /** Button size changed while open: rebuild the buttons when the panel closes. */
    var buttonsDirty = false
    var gameDir: File? = null
    /** Fenix Client is in mods/ and on. */
    var clientOn = false
    /** The game version running (1.21.11, 26.3…), from the engine's intent. */
    var gameVersion = ""
    var token = ""
    /** Fenix Client values: tools "1"/"0", settings, HUD places (see [ClientTools]). */
    val values = mutableStateMapOf<String, String>()
    /** The HUD editor is open over the game. */
    var hudEdit by mutableStateOf(false)
    /** Voice with the lobby you came from. */
    var voice by mutableStateOf<com.xenoorigin.xenion.voice.LobbyVoice?>(null)
    var voiceOpen by mutableStateOf(false)
    /** The waypoint list is open. */
    var waypointsOpen by mutableStateOf(false)
    /** Where each round button sits and its size (see [DockLayout]). */
    val dock = mutableStateMapOf<String, DockLayout.Slot>()
    /** The look of the game's own buttons, which the round buttons follow. */
    var look by mutableStateOf(DockLook("glass", 0xFF2E8BFF.toInt(), 60, 100))
    /** The button editor is open. */
    var buttonsEdit by mutableStateOf(false)
    /** …and starts with the list of what a new button can do. */
    var buttonsAdd by mutableStateOf(false)
    fun addButton() { buttonsAdd = true; buttonsEdit = true }
    /** How far the game's start-up is (see [BootStages]); the loading scene shows until [BootStages.DONE]. */
    var bootStage by mutableStateOf(0)
    /** How much of that stage is done (0..1), where the game says so. */
    var bootPart by mutableStateOf(0f)
    /** What is being opened: the world, the server or the game's name. */
    var bootTitle = "Minecraft"
    val booting: Boolean get() = bootStage < BootStages.DONE
    /** Mods with a heart in the menu (see [ModFavorites]). */
    var favorites by mutableStateOf<Set<String>>(emptySet())
    /** Keeps the favourites on the phone (set by GamePanel). */
    var saveFavorites: (Set<String>) -> Unit = {}
    /** Saves a new button layout and moves the buttons (set by GamePanel). */
    var saveDock: (Map<String, DockLayout.Slot>) -> Unit = {}
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Updates the Fenix player list after the player changes what they share (set by GamePanel). */
    var syncList: () -> Unit = {}
    /** Plays one of your emotes (and shares it when you share in Fenix mark); set by GamePanel. */
    var playEmote: (String) -> Unit = {}
    /** The emote bar is open. */
    var emotesOpen by mutableStateOf(false)
    /** The skin the player wears in the game, for the 3D players in the emote bar (null until loaded). */
    var skin by mutableStateOf<com.xenoorigin.xenion.ui.skin.PlayerSkin.Skin?>(null)
    /** Fenix' own music player, when the player picked a music folder in the launcher. */
    var music: GameMusic? = null
    var musicOpen by mutableStateOf(false)

    fun isOn(key: String) = values[key] == "1"

    /** Sets a tool or setting: shown right away, saved for next time, and sent to the running game. */
    fun setValue(key: String, value: String) {
        if (!ClientTools.valid(key, value)) return
        if (key == "wings" || key == Wear.AURA.configKey || key == Wear.CAPE.configKey) return // only the launcher's ownership check sets these (Wear)
        // picking a design here takes the cape from the Shop off
        if (key == "cape_style" && values[Wear.CAPE.configKey] != WearSlot.NONE) {
            values[Wear.CAPE.configKey] = WearSlot.NONE; dropCape()
            val d = gameDir; val tk = token
            io.execute {
                d?.let { runCatching { ClientTools.save(it, Wear.CAPE.configKey, WearSlot.NONE) } }
                if (clientOn && tk.isNotEmpty()) ClientTools.send(ClientTools.setMessage(tk, Wear.CAPE.configKey, WearSlot.NONE))
            }
        }
        if (key == "gloves" && value == "1" && !glovesAllowed) { refuse("Redeem the vampire gloves in the Shop first. They're free."); return }
        if (key == "gloves") pickGloves(value == "1")
        values[key] = value
        val dir = gameDir; val t = token
        io.execute {
            dir?.let { runCatching { ClientTools.save(it, key, value) } }
            if (clientOn && t.isNotEmpty()) ClientTools.send(ClientTools.setMessage(t, key, value))
        }
        if (key == "badge_share" || key == "cape_style" || key == "cape" || key == "gloves" || key == "gloves_aura") syncList()
        // picking a kill effect plays it once in front of you
        if (key == "kill_effect_style" && clientOn && t.isNotEmpty()) io.execute { ClientTools.send("$t killfx $value") }
        // the music HUD listens to the phone's sound: Android asks for the permission once
        if (key == "music_hud" && value == "1") askMic()
    }
    /** Asks Android for the sound-listening permission (see MusicBeat). */
    var askMic: () -> Unit = {}
    /** The vampire gloves may be worn this game (the server said so at launch, or within the last week). */
    var glovesAllowed = false
    /** Keeps the gloves pick in the app's settings; shows why something was refused. Set by GamePanel. */
    var pickGloves: (Boolean) -> Unit = {}
    /** Forgets the Shop cape picked in the app. Set by GamePanel. */
    var dropCape: () -> Unit = {}
    var refuse: (String) -> Unit = {}

    /** A HUD tool's place from the HUD editor: sent live while dragging, saved when [save]. */
    fun setPlace(key: String, place: String, save: Boolean) {
        val k = "hud.$key"
        if (!ClientTools.valid(k, place)) return
        values[k] = place
        val dir = gameDir; val t = token
        io.execute {
            if (clientOn && t.isNotEmpty()) ClientTools.send(ClientTools.setMessage(t, k, place))
            if (save) dir?.let { runCatching { ClientTools.save(it, k, place) } }
        }
    }

    /** Puts every HUD tool back in the top-left stack. */
    fun resetPlaces() {
        val keys = values.keys.filter { it.startsWith("hud.") }
        keys.forEach { values.remove(it) }
        val dir = gameDir; val t = token
        io.execute {
            dir?.let { runCatching { ClientTools.resetPlaces(it) } }
            // the mod treats a value it can't read as "no place": the tool goes back to the stack
            if (clientOn && t.isNotEmpty()) ClientTools.HUD_KEYS.forEach { ClientTools.send(ClientTools.setMessage(t, "hud.$it", "-")) }
        }
    }

    fun zoom(held: Boolean) = command { ClientTools.zoomMessage(it, held) }
    fun freelook(held: Boolean) = command { ClientTools.freelookMessage(it, held) }
    fun edit(on: Boolean) = command { ClientTools.editMessage(it, on) }
    /** Sends "wp ..." (see [WaypointLink]). */
    fun waypoint(message: String) = command { "$it $message" }
    private var quickColor = 0

    /** The dock's waypoint button: a new point (auto-named) in the next colour. */
    fun quickWaypoint(look: Boolean) {
        val c = WaypointLink.COLORS[quickColor++ % WaypointLink.COLORS.size]
        waypoint(if (look) WaypointLink.look(c, "") else WaypointLink.here(c, ""))
    }

    private fun command(message: (String) -> String) {
        val t = token
        if (clientOn && t.isNotEmpty()) io.execute { ClientTools.send(message(t)) }
    }
}
