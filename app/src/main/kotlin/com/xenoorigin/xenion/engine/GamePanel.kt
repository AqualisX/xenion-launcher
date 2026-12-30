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
        CoinBeat.start(activity)
        val prefs = activity.getSharedPreferences("xenion", 0)
        val state = PanelState(
            statsOn = LauncherPreferences.DEFAULT_PREF?.getBoolean(STATS_PREF, false) ?: false,
            reduceMotion = prefs.getString("reduce_motion", null) == "true",
        )
        state.dock.putAll(DockLayout.decode(prefs.getString(DockLayout.PREF, null)))
        activity.intent?.getStringExtra(GameBridge.EXTRA_TITLE)?.takeIf { it.isNotBlank() }?.let { state.bootTitle = it }
        watchBoot(activity, state)
        state.favorites = ModFavorites.decode(prefs.getString(ModFavorites.PREF, null))
        state.saveFavorites = { prefs.edit().putString(ModFavorites.PREF, ModFavorites.encode(it)).apply() }
        state.glovesAllowed = GlovesGate.okNow(prefs)
        state.pickGloves = { on -> prefs.edit().putString(GlovesGate.CHOICE, if (on) "1" else "0").apply() }
        state.dropCape = { Wear.CAPE.choose(prefs, null) }
        state.refuse = { msg -> activity.runOnUiThread { android.widget.Toast.makeText(activity, msg, android.widget.Toast.LENGTH_LONG).show() } }
        state.look = DockLook(host.buttonStyle, host.buttonColor, host.buttonOpacity, host.buttonRound)
        // Fenix Client (the Fabric mod) and the tools the player picked for it
        runCatching {
            // this game's own folder, worked out from the version the engine was started with
            val running = com.xenoorigin.xenion.ui.GameVersions.byId(activity.intent?.getStringExtra(EngineActivity.INTENT_MINECRAFT_VERSION))
            val dir = running?.let { com.xenoorigin.xenion.ui.GameVersions.dataDir(File(net.kdt.pojavlaunch.Tools.DIR_GAME_HOME), it) }
                ?.takeIf { it.isDirectory } ?: File(net.kdt.pojavlaunch.Tools.DIR_GAME_NEW)
            state.gameDir = dir
            state.gameVersion = com.xenoorigin.xenion.ui.VersionLabel.gameVersion(activity.intent?.getStringExtra(EngineActivity.INTENT_MINECRAFT_VERSION) ?: "")
            state.clientOn = File(dir, "mods/${ClientMod.FILE}").isFile
            state.token = ClientTools.token(dir)
            val talk = GameTalk(activity, dir).also { state.voice = it.voice; it.start() }
            FriendBeat.start(activity, state.gameVersion.ifBlank { null }, state.token, dir, talk::heard)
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

        // The Fenix pause menu's launcher buttons (see ClientTools.parseUi)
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

        // The Fenix player list: register (or remove) this player once per game, then look up the
        // players the mod sees around you and tell the mod which of them use Fenix.
        val list = java.util.concurrent.Executors.newSingleThreadExecutor()
        val filesDir = activity.filesDir
        val me = runCatching { net.kdt.pojavlaunch.PojavProfile.getCurrentProfileContent(activity, null) }.getOrNull()
        var emotesOff: (() -> Unit)? = null
        state.syncList = {
            val share = state.values["badge_share"] == "on"
            val style = state.values["cape_style"] ?: "mark"
            val capeOn = state.isOn("cape")
            val gloves = AqualisList.sharedGloves(state.isOn("gloves"), state.values["gloves_aura"] != "off")
            val wear = Wear.shared(state.values).joinToString(",").ifEmpty { null }
            val shopCape = Wear.CAPE.worn(state.values) != null
            list.execute { EngineLog.line(AqualisList.sync(filesDir, share, me?.username, me?.profileId, if (capeOn && !shopCape) style else null, gloves, wear)) }
            if (!share) list.execute { emotesOff?.invoke() }
        }
        if (state.clientOn) state.syncList()
        val looked = HashMap<String, Long>()
        val aqualisPlayers = java.util.Collections.synchronizedSet(HashSet<String>())
        val lastEmoteFrom = java.util.concurrent.ConcurrentHashMap<String, Long>()
        // Other Fenix players' emotes on this server: only from players the list knows, at most one per 1.5 s each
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

internal val PanelSheet = androidx.compose.ui.graphics.Color(0xFF10264A)
internal val PanelTile = com.xenoorigin.xenion.ui.pixel.Surf.Card
internal val PanelWarn = Color(0xFFFFB26B)
internal val PanelDanger = Color(0xFFFF9A8F)
internal val TABS = listOf("Play", "Mods", "Graphics", "Controls", "Performance")

@Composable
private fun Overlay(state: PanelState, host: GameHost) {
    val dur = if (state.reduceMotion) 0 else 220
    // the engine's on-screen buttons (MENU, SHIFT, LEFT CLICK…) fade away while a menu covers the game
    val covered = state.booting || state.open || state.menuOpen || state.waypointsOpen || state.musicOpen || state.voiceOpen || state.emotesOpen || state.settingsFor != null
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
        state.voice?.let { v ->
            if (!state.booting) TalkingNow(v, Modifier.align(Alignment.TopCenter))
            if (state.voiceOpen && !v.here) state.voiceOpen = false // everyone left
            AnimatedVisibility(state.voiceOpen, enter = fade.first, exit = fade.second) { VoiceSheet(state, v) }
        }
        AnimatedVisibility(state.emotesOpen, enter = fade.first, exit = fade.second) {
            EmoteBar(close = { state.emotesOpen = false }, play = { state.playEmote(it) }, still = state.reduceMotion, skin = state.skin?.bitmap, slim = state.skin?.slim ?: false)
        }
        AnimatedVisibility(state.settingsFor != null, enter = fade.first, exit = fade.second) {
            state.settingsFor?.let { ToolSettings(state, it) }
        }
        // over everything while Minecraft starts, until you can play
        BootCurtain(state.bootStage, state.reduceMotion, state.bootPart, state.bootTitle, onHide = { state.bootStage = BootStages.DONE })
    }
    }
}

/** Longest the loading scene stays without hearing anything new from the game. */
private const val BOOT_TIMEOUT_MS = 120_000L

/** Follows the game's log to move the loading scene along, and lets it go when the game is ready or silent for long. */
private fun watchBoot(activity: EngineActivity, state: PanelState) {
    val reader = BootStages.Reader()
    val main = android.os.Handler(android.os.Looper.getMainLooper())
    var stop: Runnable? = null
    val listener = object : net.kdt.pojavlaunch.Logger.eventLogListener {
        override fun onEventLogged(text: String) {
            val s = reader.feed(text) ?: return
            if (s.stage >= BootStages.DONE) net.kdt.pojavlaunch.Logger.removeLogListener(this)
            main.post {
                if (s.stage < state.bootStage) return@post
                state.bootPart = if (s.stage > state.bootStage) s.part else maxOf(state.bootPart, s.part)
                state.bootStage = s.stage
                stop?.let { main.removeCallbacks(it); if (state.booting) main.postDelayed(it, BOOT_TIMEOUT_MS) }
            }
        }
    }
    runCatching { net.kdt.pojavlaunch.Logger.addLogListener(listener) }.onFailure { state.bootStage = BootStages.DONE; return }
    stop = Runnable {
        if (state.booting) { state.bootStage = BootStages.DONE; runCatching { net.kdt.pojavlaunch.Logger.removeLogListener(listener) } }
    }.also { main.postDelayed(it, BOOT_TIMEOUT_MS) }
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
                    BasicText("Fenix Client", style = Type.Label.copy(fontSize = 12.sp, color = Xc.Accent))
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
internal fun Cue(i: Int, content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().cineIn(i + 1)) { content() }

internal fun close(state: PanelState, host: GameHost) {
    state.open = false
    if (state.buttonsDirty) { state.buttonsDirty = false; host.reloadButtons() }
}
