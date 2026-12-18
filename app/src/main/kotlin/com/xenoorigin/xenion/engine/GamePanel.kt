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

/** Xenion's in-game panel, laid over the engine's game screen. Replaces the engine's MORE drawer. */
object GamePanel {
    private const val TAG_KEY = "xenion-panel"
    private const val DOCK_TAG = "xenion-dock"
    private const val STATS_PREF = "xenion_stats_overlay"
    internal const val DOCK_X = "game_dock_x"
    internal const val DOCK_Y = "game_dock_y"

    fun attach(activity: EngineActivity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (content.findViewWithTag<View>(TAG_KEY) != null) return
        val host = GameHost(activity)
        FpsListener.start()
        EngineLog.line("game version: ${activity.intent?.getStringExtra(EngineActivity.INTENT_MINECRAFT_VERSION)}")
        PlayTimer.start(activity, activity.intent?.getStringExtra(EngineActivity.INTENT_MINECRAFT_VERSION))
        CoinBeat.start(activity)
        val prefs = activity.getSharedPreferences("xenion", 0)
        val state = PanelState(
            statsOn = LauncherPreferences.DEFAULT_PREF?.getBoolean(STATS_PREF, false) ?: false,
            reduceMotion = prefs.getString("reduce_motion", null) == "true",
        )
        state.dock.putAll(DockLayout.decode(prefs.getString(DockLayout.PREF, null)))
        watchBoot(activity, state)
        state.favorites = ModFavorites.decode(prefs.getString(ModFavorites.PREF, null))
        state.saveFavorites = { prefs.edit().putString(ModFavorites.PREF, ModFavorites.encode(it)).apply() }
        state.glovesAllowed = GlovesGate.okNow(prefs)
        state.pickGloves = { on -> prefs.edit().putString(GlovesGate.CHOICE, if (on) "1" else "0").apply() }
        state.refuse = { msg -> activity.runOnUiThread { android.widget.Toast.makeText(activity, msg, android.widget.Toast.LENGTH_LONG).show() } }
        state.look = DockLook(host.buttonStyle, host.buttonColor, host.buttonOpacity, host.buttonRound)
        // Aqualis Client (the Fabric mod) and the tools the player picked for it
        runCatching {
            // this game's own folder, worked out from the version the engine was started with
            val running = com.xenoorigin.xenion.ui.GameVersions.byId(activity.intent?.getStringExtra(EngineActivity.INTENT_MINECRAFT_VERSION))
            val dir = running?.let { com.xenoorigin.xenion.ui.GameVersions.dataDir(File(net.kdt.pojavlaunch.Tools.DIR_GAME_HOME), it) }
                ?.takeIf { it.isDirectory } ?: File(net.kdt.pojavlaunch.Tools.DIR_GAME_NEW)
            state.gameDir = dir
            state.gameVersion = com.xenoorigin.xenion.ui.VersionLabel.gameVersion(activity.intent?.getStringExtra(EngineActivity.INTENT_MINECRAFT_VERSION) ?: "")
            state.clientOn = File(dir, "mods/${ClientMod.FILE}").isFile
            state.token = ClientTools.token(dir)
            FriendBeat.start(activity, state.gameVersion.ifBlank { null }, state.token)
            state.values.putAll(ClientTools.read(dir))
            // the player's own skin, off the main thread (a Microsoft skin may need fetching once)
            Thread {
                val skin = runCatching {
                    com.xenoorigin.xenion.ui.skin.PlayerSkin.load(activity, File(net.kdt.pojavlaunch.Tools.DIR_GAME_NEW), prefs.getString("skin_hash", null), prefs.getString("player_uuid", null))
                }.getOrNull()
                if (skin != null) activity.runOnUiThread { state.skin = skin }
            }.apply { isDaemon = true }.start()
        }
        val view = ComposeView(activity).apply {
            tag = TAG_KEY
            // The engine's game screen doesn't hand its lifecycle to the views it holds,
            // which Compose needs; give it ours directly.
            setViewTreeLifecycleOwner(activity)
            setViewTreeViewModelStoreOwner(activity)
            setViewTreeSavedStateRegistryOwner(activity)
            setContent { Overlay(state, host) }
        }
        content.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // Each round button lives in its own small view. A full-screen view would also take every
        // other finger while one holds Zoom or Freelook, and the game would never see the finger that turns the camera.
        val placers = DockLayout.KEYS.map { key ->
            val v = ComposeView(activity).apply {
                setViewTreeLifecycleOwner(activity)
                setViewTreeViewModelStoreOwner(activity)
                setViewTreeSavedStateRegistryOwner(activity)
                setContent { if (dockShown(state, key)) DockButton(state, key) }
            }
            content.addView(v, android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            val place = {
                val slot = state.dock[key] ?: DockLayout.default(key)
                val (x, y) = DockLayout.toPx(slot, content.width, content.height, v.width)
                v.translationX = x; v.translationY = y
            }
            v.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> place() }
            place
        }
        content.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> placers.forEach { it() } }
        state.saveDock = { layout ->
            state.dock.putAll(layout)
            prefs.edit().putString(DockLayout.PREF, DockLayout.encode(state.dock)).apply()
            content.post { placers.forEach { it() } }
        }
        (content as? android.widget.FrameLayout)?.let { StatsBar(host, it) { state.statsOn && !state.open && !state.menuOpen && !state.hudEdit && !state.waypointsOpen }.start() }

        // The Aqualis pause menu's launcher buttons (see ClientTools.parseUi)
        var lastLink = 0L
        FpsListener.onUi = { packet ->
            ClientTools.parseUi(packet, state.token)?.let { action ->
                activity.runOnUiThread {
                    when (action) {
                        "menu" -> { state.open = false; state.waypointsOpen = false; state.menuOpen = true }
                        "waypoints" -> { state.open = false; state.menuOpen = false; state.waypointsOpen = true }
                        "discord" -> {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (now - lastLink > 2000) { lastLink = now; com.xenoorigin.xenion.ui.Links.open(activity, com.xenoorigin.xenion.ui.Links.DISCORD) }
                        }
                    }
                }
            }
        }

        // The Aqualis player list: register (or remove) this player once per game, then look up the
        // players the mod sees around you and tell the mod which of them use Aqualis.
        val list = java.util.concurrent.Executors.newSingleThreadExecutor()
        val filesDir = activity.filesDir
        val me = runCatching { net.kdt.pojavlaunch.PojavProfile.getCurrentProfileContent(activity, null) }.getOrNull()
        var emotesOff: (() -> Unit)? = null
        state.syncList = {
            val share = state.values["badge_share"] == "on"
            val style = state.values["cape_style"] ?: "mark"
            val capeOn = state.isOn("cape")
            val gloves = AqualisList.sharedGloves(state.isOn("gloves"), state.values["gloves_aura"] != "off")
            val wear = if (state.isOn("wings")) WingsGate.ITEM else null
            list.execute { EngineLog.line(AqualisList.sync(filesDir, share, me?.username, me?.profileId, if (capeOn) style else null, gloves, wear)) }
            if (!share) list.execute { emotesOff?.invoke() }
        }
        if (state.clientOn) state.syncList()
        val looked = HashMap<String, Long>()
        val aqualisPlayers = java.util.Collections.synchronizedSet(HashSet<String>())
        val lastEmoteFrom = java.util.concurrent.ConcurrentHashMap<String, Long>()
        // Other Aqualis players' emotes on this server: only from players the list knows, at most one per 1.5 s each
        val emotes = EmoteLink { name, emote ->
            val now = android.os.SystemClock.elapsedRealtime()
            val key = name.lowercase()
            if (state.values["badge_share"] == "on" && key in aqualisPlayers && key != me?.username?.lowercase() &&
                now - (lastEmoteFrom[key] ?: 0L) > 1500
            ) {
                lastEmoteFrom[key] = now
                if (lastEmoteFrom.size > 500) lastEmoteFrom.clear()
                list.execute { ClientTools.send("${state.token} pemote $name $emote") }
            }
        }
        var lastNear = 0L
        FpsListener.onNear = { packet ->
            val near = AqualisList.parseNear(packet, state.token)
            if (near != null && state.values["badge_share"] == "on" && AqualisList.configured) list.execute {
                val now = android.os.SystemClock.elapsedRealtime()
                lastNear = now
                emotes.follow(near.server.takeIf { it != "-" })
                val fresh = near.names.filter { n -> (looked[n.lowercase()] ?: Long.MIN_VALUE / 2) < now - 60_000 }
                if (fresh.isNotEmpty()) {
                    val found = AqualisList.lookup(fresh)
                    if (found != null) {
                        fresh.forEach { looked[it.lowercase()] = now }
                        if (looked.size > 2000) looked.clear()
                        found.keys.forEach { aqualisPlayers.add(it.lowercase()) }
                        AqualisList.peersMessage(state.token, found)?.let { ClientTools.send(it) }
                    }
                }
            }
        }
        // Left the server (or stopped sharing): leave the emote channel
        java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "aqualis-near").apply { isDaemon = true } }
            .scheduleWithFixedDelay({
                list.execute { if (android.os.SystemClock.elapsedRealtime() - lastNear > 20_000) emotes.follow(null) }
            }, 15, 15, java.util.concurrent.TimeUnit.SECONDS)
        emotesOff = { emotes.follow(null) }
        // Lyrics HUD: the song playing on the phone, line by line (see LyricsFeed)
        // Music from a folder on the phone, played here in the game so Android doesn't stop it (see GameMusic)
        GameMusic.folder(prefs)?.let { tree ->
            val music = GameMusic(activity.applicationContext, tree)
            state.music = music
            music.load()
            activity.lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_DESTROY) music.release()
            })
        }
        if (state.clientOn) LyricsFeed(activity.applicationContext, enabled = { state.isOn("lyrics") }, local = { state.music?.nowPlaying() }) { msg ->
            if (state.token.isNotEmpty()) ClientTools.send("${state.token} $msg")
        }.start()
        // Music Reactive HUD: beat levels from the sound the phone plays (see MusicBeat)
        if (state.clientOn) {
            val beat = MusicBeat(activity.applicationContext, enabled = { state.isOn("music_hud") }) { msg ->
                val t = state.token
                if (t.isNotEmpty()) ClientTools.send("$t $msg")
            }
            beat.start()
            activity.lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, e ->
                if (e == androidx.lifecycle.Lifecycle.Event.ON_DESTROY) beat.stop()
            })
        }
        state.askMic = {
            if (!MusicBeat.granted(activity)) activity.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 4711)
        }
        // Fight Replay Clip: the game saved a fight; make it a video in the Gallery (see ReplayEncoder)
        FpsListener.onReplay = { name ->
            val dir = state.gameDir
            if (ReplayEncoder.validName(name) && dir != null) ReplayEncoder.encodeWaiting(activity.applicationContext, dir)
        }
        state.playEmote = { id ->
            val t = state.token
            list.execute {
                if (t.isNotEmpty()) ClientTools.send("$t emote $id")
                val name = me?.username
                if (state.values["badge_share"] == "on" && name != null) emotes.send(name, id)
            }
        }

        // The engine's menu button and the MENU button in the control layout now open our panel,
        // except inside the controls editor, which keeps the engine's own editor menu.
        val open = { if (inEditor(activity)) activity.onClickedMenu() else state.open = true }
        activity.findViewById<View>(EngineR.id.drawer_button)?.setOnClickListener { open() }
        activity.findViewById<ControlLayout>(EngineR.id.main_control_layout)?.setMenuListener { open() }
    }

    private fun inEditor(a: Activity): Boolean = runCatching {
        EngineActivity::class.java.getDeclaredField("isInEditor").apply { isAccessible = true }.getBoolean(a)
    }.getOrDefault(false)

    internal fun saveStats(on: Boolean) {
        LauncherPreferences.DEFAULT_PREF?.edit()?.putBoolean(STATS_PREF, on)?.apply()
    }
}

class PanelState(statsOn: Boolean, val reduceMotion: Boolean) {
    var open by mutableStateOf(false)
    var tab by mutableStateOf("Play")
    var statsOn by mutableStateOf(statsOn)
    /** Button size changed while open: rebuild the buttons when the panel closes. */
    var buttonsDirty = false
    var gameDir: File? = null
    /** Aqualis Client is in mods/ and on. */
    var clientOn = false
    /** The game version running (1.21.11, 26.3…), from the engine's intent. */
    var gameVersion = ""
    var token = ""
    /** Aqualis Client values: tools "1"/"0", settings, HUD places (see [ClientTools]). */
    val values = mutableStateMapOf<String, String>()
    /** The Client menu (card grid) is open. */
    var menuOpen by mutableStateOf(false)
    /** The HUD editor is open over the game. */
    var hudEdit by mutableStateOf(false)
    /** The waypoint list is open. */
    var waypointsOpen by mutableStateOf(false)
    /** Tool whose settings sheet is open. */
    var settingsFor by mutableStateOf<String?>(null)
    /** Where each round button sits and its size (see [DockLayout]). */
    val dock = mutableStateMapOf<String, DockLayout.Slot>()
    /** The look of the game's own buttons, which the round buttons follow. */
    var look by mutableStateOf(DockLook("glass", 0xFF2E8BFF.toInt(), 60, 100))
    /** The round-button editor is open. */
    var buttonsEdit by mutableStateOf(false)
    /** How far the game's start-up is (see [BootStages]); the boot screen shows until [BootStages.DONE]. */
    var bootStage by mutableStateOf(0)
    val booting: Boolean get() = bootStage < BootStages.DONE
    /** Mods with a heart in the Client menu (see [ModFavorites]). */
    var favorites by mutableStateOf<Set<String>>(emptySet())
    /** Keeps the favourites on the phone (set by GamePanel). */
    var saveFavorites: (Set<String>) -> Unit = {}
    /** Saves a new button layout and moves the buttons (set by GamePanel). */
    var saveDock: (Map<String, DockLayout.Slot>) -> Unit = {}
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor()

    /** Updates the Aqualis player list after the player changes what they share (set by GamePanel). */
    var syncList: () -> Unit = {}
    /** Plays one of your emotes (and shares it when you share in Aqualis mark); set by GamePanel. */
    var playEmote: (String) -> Unit = {}
    /** The emote bar is open. */
    var emotesOpen by mutableStateOf(false)
    /** The skin the player wears in the game, for the 3D players in the emote bar (null until loaded). */
    var skin by mutableStateOf<com.xenoorigin.xenion.ui.skin.PlayerSkin.Skin?>(null)
    /** Aqualis' own music player, when the player picked a music folder in the launcher. */
    var music: GameMusic? = null
    var musicOpen by mutableStateOf(false)

    fun isOn(key: String) = values[key] == "1"

    /** Sets a tool or setting: shown right away, saved for next time, and sent to the running game. */
    fun setValue(key: String, value: String) {
        if (!ClientTools.valid(key, value)) return
        if (key == "wings") return // only the launcher's ownership check sets this (WingsGate)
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

private val Sheet = androidx.compose.ui.graphics.Color(0xFF10264A)
private val Tile = com.xenoorigin.xenion.ui.pixel.Surf.Card
private val Warn = Color(0xFFFFB26B)
private val Danger = Color(0xFFFF9A8F)
internal val TABS = listOf("Play", "Mods", "Graphics", "Controls", "Performance")

@Composable
private fun Overlay(state: PanelState, host: GameHost) {
    val dur = if (state.reduceMotion) 0 else 220
    // the engine's on-screen buttons (MENU, SHIFT, LEFT CLICK…) fade away while a menu covers the game
    val covered = state.booting || state.open || state.menuOpen || state.waypointsOpen || state.musicOpen || state.emotesOpen || state.settingsFor != null
    LaunchedEffect(covered) { host.fadeControls(covered, if (state.reduceMotion) 0L else 240L) }
    CompositionLocalProvider(LocalCineStill provides state.reduceMotion) {
    Box(Modifier.fillMaxSize()) {
        CinemaStage(state.open, onDismiss = { close(state, host) }) { cine ->
            GameMenu(state, cine, onClose = { close(state, host) }) { tab ->
                when (tab) {
                    "Play" -> PlayTab(state, host)
                    "Mods" -> ModsTab(state)
                    "Graphics" -> GraphicsTab(state, host)
                    "Controls" -> ControlsTab(state, host)
                    else -> PerformanceTab(host)
                }
            }
        }
        CinemaStage(state.menuOpen, onDismiss = { state.menuOpen = false }) { cine -> ClientMenu(state, cine) }
        val fade = fadeIn(tween(dur)) to fadeOut(tween(dur * 3 / 4))
        if (state.hudEdit) HudEditor(state)
        if (state.buttonsEdit) DockEditor(state)
        if (state.waypointsOpen) WaypointSheet(state)
        AnimatedVisibility(state.musicOpen, enter = fade.first, exit = fade.second) { state.music?.let { MusicSheet(it) { state.musicOpen = false } } }
        AnimatedVisibility(state.emotesOpen, enter = fade.first, exit = fade.second) {
            EmoteBar(close = { state.emotesOpen = false }, play = { state.playEmote(it) }, still = state.reduceMotion, skin = state.skin?.bitmap, slim = state.skin?.slim ?: false)
        }
        AnimatedVisibility(state.settingsFor != null, enter = fade.first, exit = fade.second) {
            state.settingsFor?.let { ToolSettings(state, it) }
        }
        // over everything while Minecraft starts; gone once the Mojang loading screen is up
        BootCurtain(state.bootStage, state.reduceMotion, onHide = { state.bootStage = BootStages.DONE })
    }
    }
}

/** Longest the boot screen stays, in case the game never logs that it is loading. */
private const val BOOT_TIMEOUT_MS = 120_000L

/** Follows the game's log to move the boot screen along, and lets it go when the game is loading or after a while. */
private fun watchBoot(activity: EngineActivity, state: PanelState) {
    val reader = BootStages.Reader()
    val listener = object : net.kdt.pojavlaunch.Logger.eventLogListener {
        override fun onEventLogged(text: String) {
            val s = reader.feed(text) ?: return
            if (s >= BootStages.DONE) net.kdt.pojavlaunch.Logger.removeLogListener(this)
            activity.runOnUiThread { if (s > state.bootStage) state.bootStage = s }
        }
    }
    runCatching { net.kdt.pojavlaunch.Logger.addLogListener(listener) }.onFailure { state.bootStage = BootStages.DONE; return }
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
        if (state.booting) { state.bootStage = BootStages.DONE; runCatching { net.kdt.pojavlaunch.Logger.removeLogListener(listener) } }
    }, BOOT_TIMEOUT_MS)
}

/** The Game menu: sections on the left, the picked section on the right, sliding in the way you moved. */
@Composable
internal fun BoxScope.GameMenu(state: PanelState, cine: CinemaScope, onClose: () -> Unit, section: @Composable (String) -> Unit) {
    val still = LocalCineStill.current
    Row(
        Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 18.dp).widthIn(max = 820.dp).fillMaxSize()
            .then(cine.enter).glassPanel(16.dp, 0.97f).then(cine.sweep)
            // keep taps inside the panel from reaching the dark area behind it
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        Column(Modifier.width(168.dp).fillMaxHeight().padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 12.dp).cineIn(0, from = CineFrom.LEFT),
            ) {
                XenionMark(22.dp)
                Column {
                    BasicText("Aqualis", style = Type.Label.copy(fontSize = 12.sp, color = Xc.Accent))
                    BasicText("Game menu", style = Type.Body.copy(fontSize = 14.sp, color = Xc.Text))
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                CineRail(TABS, TABS.indexOf(state.tab), { state.tab = TABS[it] }, icon = { i, c -> TabIcon(TABS[i], c) })
            }
            com.xenoorigin.xenion.ui.pixel.XenionButton(
                "Back to game", Modifier.fillMaxWidth().cineIn(TABS.size + 1, from = CineFrom.LEFT),
                variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
            ) { onClose() }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(com.xenoorigin.xenion.ui.pixel.Surf.Border))
        androidx.compose.animation.AnimatedContent(
            targetState = state.tab,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            transitionSpec = {
                val dir = if (TABS.indexOf(targetState) >= TABS.indexOf(initialState)) 1 else -1
                if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else (slideInVertically(spring(dampingRatio = 0.86f, stiffness = 300f, visibilityThreshold = IntOffset.VisibilityThreshold)) { dir * it / 9 } +
                    fadeIn(tween(240, delayMillis = 50)) + scaleIn(tween(340), initialScale = 0.975f)) togetherWith
                    (slideOutVertically(tween(170)) { -dir * it / 16 } + fadeOut(tween(140)))
            },
            label = "game-menu",
        ) { tab ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CineTitle(tab)
                Box(Modifier.height(10.dp))
                section(tab)
            }
        }
    }
}

@Composable
private fun TabIcon(tab: String, c: Color) {
    val m = Modifier.size(17.dp)
    when (tab) {
        "Play" -> GlyphIcon(Glyph.PLAY, c, m)
        "Mods" -> GlyphIcon(Glyph.MODS, c, m)
        "Graphics" -> GlyphIcon(Glyph.IMAGE, c, m)
        "Controls" -> ToolIcon("keystrokes", c, m)
        else -> ToolIcon("fps", c, m)
    }
}

/** One row of a section, coming in after the rows above it. */
@Composable
private fun Cue(i: Int, content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().cineIn(i + 1)) { content() }

private fun close(state: PanelState, host: GameHost) {
    state.open = false
    if (state.buttonsDirty) { state.buttonsDirty = false; host.reloadButtons() }
}

// ------------------------------------------------------------------ tabs

@Composable
private fun PlayTab(state: PanelState, host: GameHost) {
    fun act(f: () -> Unit): () -> Unit = { close(state, host); f() }
    val tiles = listOf(
        Triple("Screenshot", "F2", act(host::screenshot)),
        Triple("Hide HUD", "F1", act(host::toggleHud)),
        Triple("Debug / FPS", "F3", act(host::toggleDebug)),
        Triple("Chat", "T", act(host::openChat)),
        Triple("Keyboard", "IME", act(host::toggleKeyboard)),
        Triple("Virtual mouse", "PTR", act(host::toggleMouse)),
        Triple("Send a key", "KEY", act(host::sendCustomKey)),
        Triple("Edit buttons", "EDIT", act(host::editControls)),
        Triple("Game log", "LOG", act(host::openLog)),
    )
    var n = 0
    tiles.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { (title, hint, onClick) -> ActionTile(title, hint, Modifier.weight(1f).cineIn(++n), onClick = onClick) }
        }
    }
    ActionTile("Quit game", "EXIT", Modifier.fillMaxWidth().cineIn(++n), danger = true, onClick = act(host::quit))
}

@Composable
private fun ActionTile(title: String, hint: String, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.height(72.dp).glassTile(14.dp).pressable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicText(hint, style = Type.Mono.copy(fontSize = 12.sp, color = if (danger) Danger else Xc.Accent))
        BasicText(title, style = Type.Body.copy(fontSize = 14.sp, color = if (danger) Danger else Xc.Text))
    }
}

@Composable
private fun ModsTab(state: PanelState) {
    val on = ClientTools.TOOLS.filter { state.isOn(it.key) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 8.dp).cineIn(1)) {
        XenionMark(36.dp)
        Column(Modifier.weight(1f)) {
            BasicText("Aqualis Client", style = Type.Body.copy(fontSize = 16.sp))
            BasicText(
                if (state.clientOn) "${on.size} of ${ClientTools.TOOLS.size} mods on" + if (on.isNotEmpty()) ": " + on.take(4).joinToString { it.title } + if (on.size > 4) "…" else "" else ""
                else "Aqualis Client is off. Turn it on in the launcher's Mods tab, then restart the game.",
                style = Type.Small.copy(color = if (state.clientOn) Xc.Muted else Warn),
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionTile("Open Client menu", "MODS", Modifier.weight(1f).cineIn(2)) { state.open = false; state.menuOpen = true }
        ActionTile("Edit HUD", "HUD", Modifier.weight(1f).cineIn(3)) { if (state.clientOn) { state.open = false; state.hudEdit = true } }
    }
}

/** The game's button look (style, colour, opacity, corners), shared by the round buttons. */
data class DockLook(val style: String, val color: Int, val opacity: Int, val round: Int)

internal fun dockShape(look: DockLook) = when {
    look.style == "blocky" || look.round == 0 -> RoundedCornerShape(4.dp)
    look.round < 0 || look.round >= 100 -> CircleShape
    else -> RoundedCornerShape(percent = (look.round / 2).coerceIn(0, 50))
}

/** A round button's face in the game's own button look; [active] = held or flashing. */
internal fun Modifier.dockFace(look: DockLook, size: androidx.compose.ui.unit.Dp, active: Boolean): Modifier {
    val shape = dockShape(look)
    val a = look.opacity.coerceIn(10, 100) / 100f
    val fill = when {
        active -> Xc.Accent
        look.style == "outline" -> Color.Black.copy(alpha = 0.18f * a)
        look.style == "solid" -> Color(look.color).copy(alpha = a)
        else -> Color(0xFF0B1A33).copy(alpha = 0.55f + 0.4f * a)
    }
    val line = if (look.style == "outline") Color.White.copy(alpha = 0.85f * a) else Color.White.copy(alpha = 0.16f)
    return this.size(size).clip(shape).background(fill).border(if (look.style == "outline") 2.dp else 1.dp, line, shape)
}

/** Which round buttons show right now. */
private fun dockShown(state: PanelState, key: String): Boolean {
    if (state.booting || state.open || state.menuOpen || state.hudEdit || state.waypointsOpen || state.emotesOpen || state.buttonsEdit || state.musicOpen) return false
    return dockWanted(state, key)
}

/** Which round buttons the player has (their mod is on). */
internal fun dockWanted(state: PanelState, key: String): Boolean = when (key) {
    "menu" -> true
    "zoom" -> state.clientOn && state.isOn("zoom")
    "freelook" -> state.clientOn && state.isOn("freelook")
    "waypoint" -> state.clientOn && state.isOn("waypoints") && state.values["wp_quick"] != "off"
    "emote" -> state.clientOn && state.isOn("emotes")
    "music" -> state.music != null
    else -> false
}

@Composable
private fun DockButton(state: PanelState, key: String) {
    val btn = (state.dock[key] ?: DockLayout.default(key)).size.dp
    when (key) {
        "menu" -> Box(
            Modifier.dockFace(state.look, btn, false).semantics { contentDescription = "Aqualis Client menu" }.pressable { state.menuOpen = true },
            contentAlignment = Alignment.Center,
        ) { XenionMark(btn * 0.55f) }
        "zoom" -> HoldButton(btn, state.look, "zoom", "Hold to zoom", state::zoom)
        "freelook" -> HoldButton(btn, state.look, "freelook", "Hold to look around", state::freelook)
        "waypoint" -> QuickWaypointButton(btn, state)
        "emote" -> EmoteButton(btn, state)
        "music" -> MusicButton(btn, state)
    }
}

/** The face of a round button for the editor (no actions). */
@Composable
internal fun DockFaceIcon(key: String, size: androidx.compose.ui.unit.Dp) {
    when (key) {
        "menu" -> XenionMark(size * 0.55f)
        "emote" -> EmoteGlyph("wave", Modifier.size(size * 0.5f))
        "waypoint" -> ToolIcon("waypoints", Xc.Text, Modifier.size(size * 0.46f))
        else -> ToolIcon(key, Xc.Text, Modifier.size(size * 0.46f))
    }
}

/** Tap: a waypoint where you stand. Hold: at the block you're looking at. The mod confirms on screen. */
@Composable
private fun EmoteButton(btn: androidx.compose.ui.unit.Dp, state: PanelState) {
    Box(
        Modifier.dockFace(state.look, btn, false)
            .semantics { contentDescription = "Emotes" }
            .pressable { state.emotesOpen = true },
        contentAlignment = Alignment.Center,
    ) { EmoteGlyph("wave", Modifier.size(btn * 0.5f)) }
}

@Composable
private fun QuickWaypointButton(btn: androidx.compose.ui.unit.Dp, state: PanelState) {
    var flash by remember { mutableStateOf(false) }
    LaunchedEffect(flash) { if (flash) { kotlinx.coroutines.delay(350); flash = false } }
    Box(
        Modifier.dockFace(state.look, btn, flash)
            .semantics { contentDescription = "Set a waypoint here. Hold to set it at the block you look at." }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { flash = true; state.quickWaypoint(look = false) },
                    onLongPress = { flash = true; state.quickWaypoint(look = true) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        ToolIcon("waypoints", if (flash) Xc.Ground else Xc.Text, Modifier.size(btn * 0.46f))
        Box(Modifier.align(Alignment.BottomEnd).padding(btn * 0.1f).size(btn * 0.29f).clip(CircleShape).background(Xc.Accent), contentAlignment = Alignment.Center) {
            GlyphIcon(Glyph.PLUS, Xc.Ground, Modifier.size(9.dp))
        }
    }
}

@Composable
private fun GraphicsTab(state: PanelState, host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    Cue(1) {
        SliderRow("Resolution", "Lower renders faster and runs cooler. Applies right away.", res, 25, 100, 5, "%") { res = it; host.setResolution(it) }
    }
    Divider()
    Cue(2) {
        SwitchRow("Device stats", "FPS (Fabric versions), RAM, battery temperature and charge at the top of the screen.", state.statsOn) {
            state.statsOn = it; GamePanel.saveStats(it)
        }
    }
    Divider()
    Cue(3) {
        InfoRow("Renderer", "${host.renderer} · change it in the launcher's Settings before you play.")
    }
    Divider()
    Cue(4) {
        InfoRow("FPS", "Tap Debug / FPS on the Play tab to see the game's own counter.")
    }
}

@Composable
private fun ControlsTab(state: PanelState, host: GameHost) {
    var look by remember { mutableIntStateOf(host.lookSpeed) }
    var size by remember { mutableIntStateOf(host.buttonSize) }
    var press by remember { mutableIntStateOf(host.longPressMs) }
    var gestures by remember { mutableStateOf(host.gestures) }
    var gyro by remember { mutableStateOf(host.gyro) }
    var gyroSpeed by remember { mutableIntStateOf(host.gyroSpeed) }
    Cue(1) {
        SliderRow("Look speed", "How fast the camera turns when you drag.", look, 25, 300, 5, "%") { look = it; host.setLookSpeed(it) }
    }
    Divider()
    Cue(2) {
        SliderRow("Button size", "Buttons are rebuilt at the new size when you close this menu.", size, 50, 200, 5, "%") {
            size = it; host.setButtonSize(it); state.buttonsDirty = true
        }
    }
    Divider()
    Cue(3) {
        ButtonLook(host) { state.look = it }
    }
    Divider()
    Cue(4) {
        SliderRow("Hold to break", "How long to hold before a tap becomes a hold.", press, 100, 1000, 50, "ms") { press = it; host.setLongPressMs(it) }
    }
    Divider()
    Cue(5) {
        SwitchRow("Touch gestures", "Tap to place, hold to break, anywhere on the screen.", gestures) { gestures = it; host.setGestures(it) }
    }
    Divider()
    Cue(6) {
        SwitchRow("Gyro aiming", "Tilt the phone to aim.", gyro) { gyro = it; host.setGyro(it) }
    }
    Cue(7) {
        if (gyro) SliderRow("Gyro speed", "How far the camera moves per tilt.", gyroSpeed, 25, 300, 5, "%") { gyroSpeed = it; host.setGyroSpeed(it) }
    }
}

private val LOOKS = listOf("Glass" to "glass", "Solid" to "solid", "Outline" to "outline", "Blocky" to "blocky", "Layout" to "layout")
private val SWATCHES = listOf(0xFF2E8BFF, 0xFF22B0FF, 0xFF2DD4BF, 0xFF84CC16, 0xFFF59E0B, 0xFFF43F5E, 0xFF8B5CF6, 0xFFE5E7EB).map { it.toInt() }
private val SHAPES = listOf("Own shape" to -1, "Square" to 0, "Rounded" to 40, "Round" to 100)

/** The player's button look: style, colour, opacity and corner shape. The buttons behind the menu change as you pick. */
@Composable
private fun ButtonLook(host: GameHost, onLook: (DockLook) -> Unit = {}) {
    var style by remember { mutableStateOf(host.buttonStyle) }
    var color by remember { mutableIntStateOf(host.buttonColor) }
    var opacity by remember { mutableIntStateOf(host.buttonOpacity) }
    var round by remember { mutableIntStateOf(host.buttonRound) }
    fun apply() { host.setButtonLook(style, color, opacity, round); onLook(DockLook(style, color, opacity, round)) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText("Button look", style = Type.Body.copy(fontSize = 15.sp))
        BasicText(
            if (style == "layout") "Each button keeps the colours you gave it in Edit buttons."
            else "Changes show on your buttons right away. Pick Layout to use the colours you set in Edit buttons.",
            style = Type.Small,
        )
        Chips(LOOKS.map { it.first }, LOOKS.first { it.second == style }.first, { label ->
            style = LOOKS.first { it.first == label }.second; apply()
        })
        if (style == "glass" || style == "solid") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SWATCHES.forEach { c ->
                    val on = c == color
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                            .border(if (on) 3.dp else 1.dp, if (on) Xc.Text else Color.White.copy(alpha = 0.25f), CircleShape)
                            .semantics { contentDescription = if (on) "Colour, selected" else "Colour" }
                            .pressable { color = c; apply() },
                    )
                }
            }
        }
        if (style != "layout") {
            BasicText("Opacity", style = Type.Small.copy(color = Xc.Text))
            XSlider(opacity, 10, 100, 5, "%") { opacity = it; apply() }
        }
        if (style != "layout" && style != "blocky") {
            BasicText("Corners", style = Type.Small.copy(color = Xc.Text))
            Chips(SHAPES.map { it.first }, SHAPES.firstOrNull { it.second == round }?.first ?: "Own shape", { label ->
                round = SHAPES.first { it.first == label }.second; apply()
            })
        }
    }
}

@Composable
private fun PerformanceTab(host: GameHost) {
    var res by remember { mutableIntStateOf(host.resolution) }
    var sustained by remember { mutableStateOf(host.sustained) }
    val current = Preset.matching(res, sustained)
    Cue(1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            Preset.entries.forEach { p ->
                val on = p == current
                Column(
                    Modifier.weight(1f).height(108.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (on) Xc.Text else Tile)
                        .pressable { host.applyPreset(p); res = p.resolution; sustained = p.sustained }.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BasicText(p.label, style = Type.Body.copy(fontSize = 15.sp, color = if (on) Xc.Ground else Xc.Text))
                    BasicText(p.help, style = Type.Small.copy(color = if (on) Xc.Ground.copy(alpha = 0.8f) else Xc.Muted))
                }
            }
        }
    }
    Cue(2) {
        if (current == null) BasicText("Custom: resolution $res%, steady clocks ${if (sustained) "on" else "off"}.", style = Type.Small)
    }
    Divider()
    Cue(3) {
        SwitchRow("Steady clocks", "Android's sustained performance mode: fewer FPS spikes, less heat.", sustained) { sustained = it; host.setSustained(it) }
    }
    Divider()
    var thermal by remember { mutableIntStateOf(host.thermalStatus()) }
    var stats by remember { mutableStateOf(host.statsLine()) }
    LaunchedEffect(Unit) { while (true) { delay(2000); thermal = host.thermalStatus(); stats = host.statsLine() } }
    val warn = Thermal.warn(thermal)
    Cue(4) {
        InfoRow("Phone heat", Thermal.label(thermal) + if (warn) " · switch to Battery to cool down" else "", if (warn) Warn else null)
    }
    Cue(5) {
        InfoRow("Now", stats)
    }
}

// ------------------------------------------------------------------ rows

@Composable
private fun SliderRow(title: String, help: String, value: Int, min: Int, max: Int, step: Int, unit: String, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
        BasicText(help, style = Type.Small)
        XSlider(value, min, max, step, unit, onChange)
    }
}

@Composable
private fun SwitchRow(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
            BasicText(help, style = Type.Small)
        }
        XSwitch(checked, onChange)
    }
}

@Composable
private fun InfoRow(title: String, value: String, color: Color? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        BasicText(title, style = Type.Body.copy(fontSize = 15.sp))
        BasicText(value, style = Type.Small.copy(color = color ?: Xc.Muted))
    }
}

/** นับเวลาเล่น (เมื่อผู้เล่นเปิด Play recap): ทุก 20 วิที่หน้าเกมอยู่บนจอ บวกเข้า playstats.txt (Launcher อ่านไปโชว์ที่หน้า Home) */
private object PlayTimer {
    private const val EVERY_MS = 20_000L

    fun start(activity: Activity, version: String?) {
        val file = com.xenoorigin.xenion.ui.PlayStats.file(activity.filesDir)
        // ผู้เล่นไม่ได้ยอมให้นับเวลาเล่น: จดแค่ว่าเล่นเวอร์ชันไหนล่าสุด (ใช้เรียง Last Played) ไม่นับเวลา
        val countTime = activity.getSharedPreferences("xenion", 0).getString("play_recap", null) == "true"
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        io.execute { runCatching { com.xenoorigin.xenion.ui.PlayStats.addTick(file, 0, System.currentTimeMillis(), version, newSession = countTime) } }
        var last = android.os.SystemClock.elapsedRealtime()
        main.postDelayed(object : Runnable {
            override fun run() {
                if (activity.isDestroyed) { io.shutdown(); return }
                val now = android.os.SystemClock.elapsedRealtime()
                val dt = (now - last) / 1000; last = now
                val onScreen = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (onScreen && dt in 1..120 && countTime) io.execute {
                    runCatching { com.xenoorigin.xenion.ui.PlayStats.addTick(file, dt, System.currentTimeMillis(), version) }
                }
                main.postDelayed(this, EVERY_MS)
            }
        }, EVERY_MS)
    }
}

/**
 * Aqua Coins: while the game is on screen, tells the server about every 5 minutes (it pays by its own
 * clock, see AquaCoins). Only once the player has a wallet (opened the Shop); sends just the wallet secret.
 */
private object CoinBeat {
    fun start(activity: Activity) {
        val dir = activity.filesDir
        if (!AquaCoins.configured || !AquaCoins.hasWallet(dir)) return
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        io.execute { AquaCoins.beat(dir)?.let { (b, e) -> EngineLog.line("Aqua Coins: $b (today +$e)") } }
        main.postDelayed(object : Runnable {
            override fun run() {
                if (activity.isDestroyed) { io.shutdown(); return }
                val onScreen = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (onScreen) io.execute { AquaCoins.beat(dir)?.let { (b, e) -> EngineLog.line("Aqua Coins: $b (today +$e)") } }
                main.postDelayed(this, AquaCoins.BEAT_MS)
            }
        }, AquaCoins.BEAT_MS)
    }
}

/**
 * Friends (signed in to an Aqualis account only): while the game is on screen, tells the server every
 * minute that you're playing, which version, and where ("Singleplayer", a server's host name, or "A
 * private server": the address the game reports is turned into that on the phone, so no IP is sent),
 * unless you turned that off in your profile. Also checks your friends and has the game show a small
 * "Kim is online" note when one comes online (once per friend every 10 minutes).
 */
private object FriendBeat {
    private const val EVERY_MS = 60_000L

    fun start(activity: Activity, version: String?, token: String) {
        if (!com.xenoorigin.xenion.cloud.Cloud.enabled) return
        val dir = activity.filesDir
        val io = java.util.concurrent.Executors.newSingleThreadExecutor()
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val gate = com.xenoorigin.xenion.cloud.Friends.ToastGate()
        var where: String? = null
        var known: Set<String>? = null
        FpsListener.onWhere = { packet -> com.xenoorigin.xenion.cloud.Friends.parseWhere(packet, token)?.let { where = it } }
        fun tick() = io.execute {
            runCatching {
                if (com.xenoorigin.xenion.cloud.Cloud.current(dir) == null) return@runCatching
                com.xenoorigin.xenion.cloud.Friends.beat(dir, version, com.xenoorigin.xenion.cloud.ActivityText.server(where))
                val list = com.xenoorigin.xenion.cloud.Friends.list(dir) ?: return@runCatching
                val before = known
                known = list.filter { it.state == "friend" && it.online }.map { it.id }.toSet()
                // the first look only learns who is on already; after that, newcomers get a note in the game
                if (before != null && token.isNotEmpty()) com.xenoorigin.xenion.cloud.Friends.newlyOnline(before, list)
                    .filter { com.xenoorigin.xenion.cloud.Profiles.validName(it) && gate.allow(it, System.currentTimeMillis()) }
                    .take(3).forEach { ClientTools.send("$token friend $it") }
            }
        }
        main.postDelayed(object : Runnable {
            override fun run() {
                if (activity.isDestroyed) {
                    io.execute { runCatching { com.xenoorigin.xenion.cloud.Friends.leave(dir) } }
                    io.shutdown(); FpsListener.onWhere = null
                    return
                }
                val onScreen = (activity as? androidx.lifecycle.LifecycleOwner)?.lifecycle?.currentState
                    ?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ?: true
                if (onScreen) tick()
                main.postDelayed(this, EVERY_MS)
            }
        }, 8_000) // after the game has said where it is
    }
}

/** Round button that is "on" only while a finger holds it (zoom, freelook). */
@Composable
private fun HoldButton(btn: androidx.compose.ui.unit.Dp, look: DockLook, icon: String, label: String, onHold: (Boolean) -> Unit) {
    var held by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (held) onHold(false) } }
    Box(
        Modifier.dockFace(look, btn, held)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    held = true; onHold(true)
                    do {
                        val e = awaitPointerEvent()
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                    held = false; onHold(false)
                }
            },
        contentAlignment = Alignment.Center,
    ) { ToolIcon(icon, if (held) Xc.Ground else Xc.Text, Modifier.size(btn * 0.46f)) }
}
