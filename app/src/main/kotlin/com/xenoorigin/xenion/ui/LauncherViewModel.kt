package com.xenoorigin.xenion.ui

import androidx.compose.ui.graphics.toArgb
import android.app.Application
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xenoorigin.xenion.core.XenionCore
import com.xenoorigin.xenion.engine.EngineSettings
import com.xenoorigin.xenion.engine.GameBridge
import com.xenoorigin.xenion.engine.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.File
import com.xenoorigin.xenion.quick.AddResult
import com.xenoorigin.xenion.quick.PingState
import com.xenoorigin.xenion.quick.ServerPing
import com.xenoorigin.xenion.quick.ServerStatus
import com.xenoorigin.xenion.quick.QuickTarget
import com.xenoorigin.xenion.quick.QuickTargets
import com.xenoorigin.xenion.quick.Resolved
import com.xenoorigin.xenion.quick.ServerList
import com.xenoorigin.xenion.quick.ServerRead
import com.xenoorigin.xenion.quick.WorldEntry
import com.xenoorigin.xenion.quick.WorldFiles
import com.xenoorigin.xenion.quick.Worlds

/** GAMES is out in space: every game is a planet (see [GamesPage]). */
enum class Tab { HOME, GAMES, MODS, COSMETICS, FRIENDS, NEWS, SKINS, SETTINGS, PROFILE }

data class Profile(
    val id: String,
    val title: String,
    val loader: String,
    val versionId: String,
    val javaMajor: Int,
    val state: InstallState,
)

/** สถานะของหน้าแอปอยู่ใน ViewModel จึงรอดเมื่อหน้าจอถูกสร้างใหม่ */
class LauncherViewModel(app: Application) : AndroidViewModel(app) {
    private val files = app.filesDir
    private val statusFile = File(files, "status.txt")
    /** .minecraft ของเครื่องยนต์: ไฟล์เกมที่ Xenion โหลดมาจะอยู่ที่นี่ */
    val gameDir: File = GameBridge.gameDir(app)
    val javaOk: (Int) -> Boolean = { GameBridge.javaInstalled(app, it) }

    var tab by mutableStateOf(Tab.HOME)

    // ---- ตั้งค่า (SharedPreferences) ----
    private val prefs = app.getSharedPreferences("xenion", 0)
    val settings = Settings(ObservableKeyValue(object : KeyValue {
        override fun get(key: String) = prefs.getString(key, null)
        override fun put(key: String, value: String) { prefs.edit().putString(key, value).apply(); settingsRev++; keepSettings(); changedByYou(key, value) }
    }))
    var settingsRev by mutableStateOf(0)
        private set

    /** Home is on the screen again after a game (or for the first time): what may have changed meanwhile. */
    fun backFromGame() {
        refreshWallet(); keepSettings(0)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { GameBridge.exportControls(getApplication())[com.xenoorigin.xenion.cloud.SettingsSync.LAYOUT] }.getOrNull() }
                ?.let { me.layoutIs(com.xenoorigin.xenion.cloud.SettingsSync.hash(mapOf("layout" to String(it)))) }
        }
    }

    private var quiet = false
    /** Settings changed here are not the player's own doing (they came from the account, an import, a first start). */
    internal fun quietly(change: () -> Unit) { val was = quiet; quiet = true; try { change() } finally { quiet = was } }
    private fun changedByYou(key: String, value: String) {
        if (key == Setting.WorldPlace.key) me.did("explorer", value)
        if (!quiet && Setting.all.any { it.key == key && it.tab == Tab2.APPEARANCE }) me.did("decorator", key)
    }

    // ---- which Minecraft (see GameVersions; the new ones are marked Testing) ----
    var testVersions by mutableStateOf(prefs.getString("test_versions", null) == "true")
        private set
    var version by mutableStateOf(GameVersions.pick(prefs.getString("selected_version", null)))
        private set
    /** The chosen version's game folder: worlds, options, mods, Fenix settings. 1.21.11 keeps .minecraft. */
    val dataDir: File get() = GameVersions.dataDir(gameDir.parentFile ?: gameDir, version)

    fun switchTestVersions(on: Boolean) {
        testVersions = on
        prefs.edit().putString("test_versions", on.toString()).apply()
    }

    /** The Home mode: colours, hero and where Play goes (see [ServerModes]). */
    var serverMode by mutableStateOf(ServerModes.pick(prefs.getString(ServerModes.PREF, null)))
        private set

    fun selectMode(m: ServerMode) {
        serverMode = ServerModes.pick(m.id)
        prefs.edit().putString(ServerModes.PREF, serverMode.id).apply()
    }

    // ---- Quick join: where Play goes, kept per game version (each version has its own worlds and servers) ----
    var quickTarget by mutableStateOf(QuickTarget.decode(prefs.getString("quick_target.${version.id}", null)))
        private set
    var quickRecent by mutableStateOf(QuickTargets.decodeRecent(prefs.getString("quick_recent.${version.id}", null)))
        private set
    /** The selected version's worlds and server list, as last read by [refreshPlaces]. */
    var quickWorlds by mutableStateOf(emptyList<WorldEntry>())
        private set
    var quickServers by mutableStateOf<ServerRead>(ServerRead.Ok(emptyList()))
        private set

    /** The pick checked against the lists: a world or server that is gone reads as the main menu. */
    val quickResolved: Resolved
        get() = QuickTargets.resolve(quickTarget, quickWorlds, (quickServers as? ServerRead.Ok)?.servers.orEmpty())

    fun selectQuickTarget(t: QuickTarget) {
        quickTarget = t
        val key = "quick_target.${version.id}"
        prefs.edit().apply { t.encode()?.let { putString(key, it) } ?: remove(key) }.apply()
    }

    /** Reads the worlds and the server list again (they live on disk and the game changes them). */
    fun refreshPlaces() {
        val dir = dataDir
        quickWorlds = Worlds.list(dir)
        quickServers = ServerList.read(dir)
    }

    /** What is being done to a world right now ("Copying 40%"); null = nothing. Nothing is played meanwhile. */
    var worldStatus by mutableStateOf<String?>(null)
        private set

    /** Does [work] on the chosen game's worlds off the main thread, shows how far it is, then says [done] and hands on what came of it. */
    private fun <T> onWorlds(doing: String, done: String, work: (File, (Float) -> Unit) -> T, then: (T) -> Unit = {}) {
        if (worldStatus != null) return
        if (launching || launchStatus != null) { notice = "Close the game first: it uses the same files."; return }
        worldStatus = doing
        val dir = dataDir
        viewModelScope.launch {
            var pct = -1
            val r = withContext(Dispatchers.IO) {
                runCatching { work(dir) { f -> val now = (f * 100).toInt(); if (now != pct) { pct = now; viewModelScope.launch { if (worldStatus != null) worldStatus = "$doing $now%" } } } }
                    .also { if (it.isSuccess) runCatching { refreshPlaces() } }
            }
            worldStatus = null
            r.onSuccess { then(it); notice = done; modsRev++ }
                .onFailure { e -> notice = (e as? WorldFiles.Problem)?.message ?: "That didn't work: ${e.message ?: "unknown error"}" }
        }
    }

    /** Makes a second one of world [w]; [then] gets its folder. */
    fun copyWorld(w: WorldEntry, then: (String) -> Unit = {}) = onWorlds("Copying", "Made a copy of ${w.name}.", { dir, on -> WorldFiles.copy(dir, w.folder, on) }, then)

    /** Writes world [w] as a .zip to the place picked ([uri]). */
    fun saveWorld(uri: android.net.Uri, w: WorldEntry) = onWorlds("Saving", "Saved ${w.name} as a .zip.", { dir, on ->
        val cr = getApplication<Application>().contentResolver
        try { WorldFiles.zip(dir, w.folder, cr.openOutputStream(uri, "wt") ?: throw WorldFiles.Problem("Can't write there."), on) }
        catch (e: Exception) { runCatching { android.provider.DocumentsContract.deleteDocument(cr, uri) }; throw e }
    })

    /** Puts the world in the .zip at [uri] into the chosen game; [then] gets its folder. */
    fun bringWorld(uri: android.net.Uri, then: (String) -> Unit = {}) = onWorlds("Bringing it in", "The world is in.", { dir, on ->
        val app = getApplication<Application>(); val cr = app.contentResolver
        val name = runCatching {
            cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: "World.zip"
        val zip = File(app.cacheDir, "world-in.zip")
        try {
            (cr.openInputStream(uri) ?: throw WorldFiles.Problem("Couldn't open $name.")).use { i -> zip.outputStream().use { o -> i.copyTo(o) } }
            WorldFiles.bring(zip, dir, name.substringBeforeLast('.'), on)
        } finally { zip.delete() }
    }, then)

    /** How much room world [w] takes, in bytes. */
    suspend fun worldSize(w: WorldEntry): Long = withContext(Dispatchers.IO) { WorldFiles.size(File(dataDir, "saves/${w.folder}")) }

    /** Adds a server to the game's own list; refused while the game runs (it writes the same file). */
    fun addServer(name: String, address: String): AddResult? {
        if (launching || launchStatus != null) return null
        val r = ServerList.add(dataDir, name, address)
        refreshPlaces()
        return r
    }

    /** Live info for each server address while the Quick join sheet is open (nothing is saved). */
    var serverInfo by mutableStateOf(emptyMap<String, PingState>())
        private set
    /** Asks one server for its status; null = can't reach it. Tests swap it for a fake. */
    var pinger: (String) -> ServerStatus? = { ServerPing.ping(it) }
    private val pingLock = Any()

    /** Bumped by each new round and when the sheet closes; answers from an older round are dropped. */
    private var pingRound = 0
    /** Shared by every round, so a cut-short round's pings still count toward the limit of [MAX_PINGS]. */
    private val pingGate = kotlinx.coroutines.sync.Semaphore(MAX_PINGS)

    /**
     * Pings every server in the list that has no answer yet, at most [MAX_PINGS] at a time, each bounded by
     * [ServerPing.ping]'s own 3 s deadline. Results land in [serverInfo] as they come. A server still marked
     * Loading by a round that was cancelled (the list changed) is asked again here.
     */
    suspend fun refreshPings() {
        val all = (quickServers as? ServerRead.Ok)?.servers.orEmpty().map { it.address.trim() }.distinct()
        val (round, addresses) = synchronized(pingLock) {
            val todo = all.filter { serverInfo[it] == null || serverInfo[it] == PingState.Loading }
            if (todo.isNotEmpty()) serverInfo = serverInfo + todo.associateWith { PingState.Loading }
            ++pingRound to todo
        }
        if (addresses.isEmpty()) return
        kotlinx.coroutines.coroutineScope {
            addresses.forEach { a ->
                launch(Dispatchers.IO) {
                    val state = pingGate.withPermit { runCatching { pinger(a) }.getOrNull() }
                        ?.let { PingState.Done(it) } ?: PingState.Unreachable
                    // a newer round or a closed sheet owns the map now; this answer is not kept
                    synchronized(pingLock) { if (pingRound == round) serverInfo = serverInfo + (a to state) }
                }
            }
        }
    }

    /** The sheet closed: forget what the servers said so the next open asks again. */
    fun forgetPings() = synchronized(pingLock) { pingRound++; serverInfo = emptyMap() }

    private fun reloadQuick() {
        quickTarget = QuickTarget.decode(prefs.getString("quick_target.${version.id}", null))
        quickRecent = QuickTargets.decodeRecent(prefs.getString("quick_recent.${version.id}", null))
        quickWorlds = emptyList(); quickServers = ServerRead.Ok(emptyList())
    }

    private fun recordRecent(t: QuickTarget) {
        quickRecent = QuickTargets.pushRecent(quickRecent, t)
        prefs.edit().putString("quick_recent.${version.id}", QuickTargets.encodeRecent(quickRecent)).apply()
        when (t) { // the count is of different ones, kept on this phone only
            is QuickTarget.World -> me.did("new_world", t.toString())
            is QuickTarget.Server -> me.did("server_hopper", t.toString())
            else -> {}
        }
    }

    /** Whether the player has changed their Home stand by tapping yet (the hint shows until they have). */
    var standHintSeen by mutableStateOf(prefs.getBoolean("stand_hint_seen", false))
        private set

    /** Home: a tap on the player moves to the next stand (Stand 1 … Stand 4, then Random). Returns its name. */
    fun nextStand(): String {
        val opts = Setting.HomeStand.options
        val next = opts[(opts.indexOf(settings.choice(Setting.HomeStand)) + 1).mod(opts.size)]
        settings.set(Setting.HomeStand, next)
        if (!standHintSeen) { standHintSeen = true; prefs.edit().putBoolean("stand_hint_seen", true).apply() }
        return next
    }

    fun selectGame(v: GameVersion) {
        version = v
        reloadQuick()
        val f = mainFabric(v)
        selectVersion(f ?: v.id)
        profiles = scanProfiles()
    }

    // ---- รายชื่อเวอร์ชันจาก Mojang ----
    var versions by mutableStateOf<VersionList?>(null)
        private set
    var versionsLoading by mutableStateOf(false)
        private set
    var installingId by mutableStateOf<String?>(null)
        private set
    var installedRev by mutableStateOf(0)
        private set

    /** เพิ่มทุกครั้งที่ภาพแบนเนอร์หน้า Home เปลี่ยน (ให้หน้า Home โหลดภาพใหม่) */
    /** Goes up when the cape choice changes, so the 3D players load it again. */
    var capeRev by mutableStateOf(0)
    /** bumps when the skin of an offline account changes, so every picture of the player reloads */
    var skinRev by mutableStateOf(0)

    fun loadVersions() {
        if (versionsLoading) return
        versionsLoading = true
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { XenionCore.listVersions() }
            versions = VersionList.parse(text)
            versionsLoading = false
        }
    }

    fun isInstalled(id: String): Boolean {
        installedRev.let { } // อ่านค่าเพื่อให้หน้าจออัปเดตเมื่อสถานะเปลี่ยน
        return InstalledVersions.isInstalled(gameDir, id, javaOk) ||
            (GameVersions.byId(id)?.id == id && ProfileScanner.vanillaState(gameDir, id, GameVersions.byId(id)!!.java, javaOk) == InstallState.INSTALLED)
    }

    fun selectVersion(id: String) { selectedVersion = id; prefs.edit().putString("selected_version", id).apply() }
    var selectedVersion by mutableStateOf(prefs.getString("selected_version", null) ?: GameVersions.DEFAULT.id)
        private set

    // ---- เวอร์ชันหลัก: Fabric 1.21.11 (ตอนนี้ Fenix รองรับเวอร์ชันเดียว) ----
    /** id ของ Fabric 1.21.11 ที่ติดตั้งแล้ว; null = ยังไม่ได้ติดตั้ง */
    fun mainFabric(v: GameVersion = version): String? = fabricFor(v.id)

    /** ติดตั้งในครั้งเดียว: เกม 1.21.11 (+ Java) ถ้ายังไม่มี แล้วต่อด้วย Fabric และเลือกให้เลย */
    fun installMain(v: GameVersion = version, then: () -> Unit = {}) = installing(mainKey(v), { fabricNow(v) }) { fid ->
        selectVersion(fid)
        notice = "${v.name} is ready."
        then()
    }

    /** Downloads [v] and its Java, and nothing else: what it becomes is picked after (see [makeGame]). */
    private fun installBase(v: GameVersion, failed: () -> Unit = {}, then: () -> Unit = {}) = installing(mainKey(v), { baseNow(v) }, failed) { then() }

    /** Runs [work] (a download that writes its progress to [statusFile]) and shows it as [key] being installed. */
    private fun installing(key: String, work: () -> String, failed: () -> Unit = {}, done: (String) -> Unit) {
        if (installingId != null) return
        installingId = key
        statusFile.delete()
        progress = InstallProgress("Starting…", null)
        val poll = viewModelScope.launch {
            while (isActive) {
                val text = withContext(Dispatchers.IO) { runCatching { statusFile.readText() }.getOrDefault("") }
                ProgressParser.parse(text)?.let { progress = it }
                delay(300)
            }
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { work() }.getOrElse { "ERR:${it.message ?: "The download stopped."}" } }
            poll.cancel()
            progress = null
            installingId = null
            installedRev++
            profiles = scanProfiles()
            if (result.startsWith("OK:")) done(result.removePrefix("OK:")) else { notice = result.removePrefix("ERR:"); failed() }
        }
    }

    private fun freeMb() = StatFs(files.path).availableBytes / 1_000_000

    /** The game and its Java, on this thread. "OK:<id>" or "ERR:<why>". */
    private fun baseNow(v: GameVersion): String {
        if (isInstalled(v.id)) return "OK:${v.id}"
        val g = XenionCore.downloadGame(v.id, gameDir.absolutePath, freeMb(), statusFile.absolutePath)
        if (!g.startsWith("OK:")) return g
        val major = g.substringAfterLast(':').toIntOrNull() ?: v.java
        installJavaFor(major)?.let { return it }
        InstalledVersions.markInstalled(gameDir, v.id, major)
        return "OK:${v.id}"
    }

    /** [baseNow] and Fabric on top. "OK:<fabric id>" or "ERR:<why>". */
    private fun fabricNow(v: GameVersion): String {
        baseNow(v).let { if (!it.startsWith("OK:")) return it }
        InstalledVersions.fabricFor(gameDir, v.id, javaOk)?.let { return "OK:$it" }
        statusFile.delete()
        val r = XenionCore.installFabric(v.id, gameDir.absolutePath, freeMb(), statusFile.absolutePath)
        if (!r.startsWith("OK:")) return r
        val fid = r.removePrefix("OK:")
        if (!InstalledVersions.ensureClientJar(gameDir, fid)) return "ERR:Couldn't copy the game for Fabric. Check free space and try again."
        InstalledVersions.markInstalled(gameDir, fid, InstalledVersions.javaFor(gameDir, v.id) ?: v.java)
        return r
    }

    // ---- your games: every version and mod set there is to play, each a planet in space ----
    private val shelf = GameShelf(File(files, "games.json"))
    private var gamesRev by mutableStateOf(0)
    private var gamesKept: Pair<List<Int>, List<Game>>? = null

    val games: List<Game> get() {
        val now = listOf(installedRev, modsRev, gamesRev)
        gamesKept?.let { (at, l) -> if (at == now) return l }
        return shelf.list(GameVersions.offered(), { mainFabric(it) != null }, { isInstalled(it.id) }, { Packs.modpacks(GameVersions.dataDir(gameHome, it)) })
            .also { gamesKept = now to it }
    }

    /** The game Play opens. */
    val game: Game get() = shelf.picked(games, version)

    /** The game on the Games page. Looking at one that is ready also picks it for Play. */
    private var shownId by mutableStateOf<String?>(null)
    val shownGame: Game get() = games.firstOrNull { it.id == shownId } ?: game
    fun showGame(g: Game) { shownId = g.id; editing = false; planetDraft = null; choosing = false; if (g.ready) pickGame(g) }

    /** After Launch: choosing which world or server to go to (or the main menu). */
    var choosing by mutableStateOf(false)

    /** Changing the shown game's name, text, tags and planet. */
    var editing by mutableStateOf(false)
    /** The planet being tried on in that form (or for a new game), so space shows it at once. */
    var planetDraft by mutableStateOf<com.xenoorigin.xenion.ui.world.PlanetKind?>(null)
    /** The new game being made; null = none. */
    var newGame by mutableStateOf<NewGame?>(null)

    fun openPacks(k: PackKind) { room.open(k.hall); room.yours = false; tab = Tab.MODS }

    /** Starts a new game: of [v], or first asking which version. */
    fun addGame(v: GameVersion? = null) {
        editing = false; planetDraft = null; choosing = false
        if (v == null) { newGame = NewGame(NewGame.Step.VERSION); return }
        if (isInstalled(v.id)) { newGame = NewGame(NewGame.Step.KIND, v); return }
        if (installingId != null) { notice = "One download at a time. This one can start after."; return }
        newGame = NewGame(NewGame.Step.LOADING, v)
        installBase(v, failed = { if (newGame?.version == v) newGame = null }) {
            if (newGame == NewGame(NewGame.Step.LOADING, v)) newGame = NewGame(NewGame.Step.KIND, v)
            if (tab != Tab.GAMES) notice = "Minecraft ${v.id} is downloaded. Pick what to make of it in Games."
        }
    }
    fun leaveNewGame() { newGame = null; planetDraft = null }
    fun isDownloaded(v: GameVersion): Boolean { installedRev.let { }; return isInstalled(v.id) }

    fun pickGame(g: Game) {
        if (launching || installingId != null && g.version != version) return
        shelf.pick(g); gamesRev++
        val switching = g.version != version
        if (switching) selectGame(g.version)
        val id = if (g.kind == GameKind.VANILLA) g.version.id else mainFabric(g.version) ?: g.version.id
        if (selectedVersion != id) selectVersion(id)
        if (g.kind != GameKind.VANILLA && ModSets.activeKey(dataDir, g.version.id) != g.set) {
            runCatching { ModSets.setActive(dataDir, g.version.id, g.set) }
            modsRev++
        }
    }

    fun editGame(g: Game, name: String, about: String, tags: List<String>, planet: com.xenoorigin.xenion.ui.world.PlanetKind) {
        shelf.edit(g, if (name.trim() == defaultName(g)) "" else name, about, tags, planet); gamesRev++
    }

    private fun defaultName(g: Game) = when { g.kind == GameKind.VANILLA -> "Vanilla ${g.version.id}"; g.set == g.version.id -> g.version.name; else -> null }

    /** A new game from a downloaded version: Fenix Client (with Fabric, and a mod set of its own when there is one already) or plain. */
    fun makeGame(v: GameVersion, kind: GameKind, name: String, about: String, tags: List<String>, planet: com.xenoorigin.xenion.ui.world.PlanetKind?, then: (Game) -> Unit = {}) {
        fun finish(id: String) {
            modsRev++; gamesRev++
            val g = games.firstOrNull { it.id == id } ?: return
            editGame(g, name, about, tags, planet ?: g.planet)
            val made = games.first { it.id == id }
            leaveNewGame(); showGame(made); then(made)
            me.did("mod_smith")
        }
        if (kind == GameKind.VANILLA) { shelf.addVanilla(v); finish("vanilla:${v.id}"); return }
        val second = mainFabric(v) != null
        installing(mainKey(v), { fabricNow(v) }) {
            if (!second) { finish("fenix:${v.id}"); return@installing }
            val dir = GameVersions.dataDir(gameHome, v)
            val set = GameShelf.freeSet(v.id, name) { k -> Packs.modpacks(dir).any { it.key == k } || ModSets.parked(dir, k).exists() }
            runCatching { ModSets.dirFor(dir, set).mkdirs(); Packs.putModpack(dir, Packs.Modpack(set, name.trim().ifEmpty { v.name }, null, GameShelf.OWN)) }
                .onSuccess { finish("pack:$set") }.onFailure { notice = "Couldn't make that game: ${it.message ?: "file error"}" }
        }
    }

    /** Takes a game away. A modpack's mods go with it; worlds, packs and the downloaded version stay. */
    fun removeGame(g: Game) {
        if (launching) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { if (g.kind != GameKind.VANILLA) Packs.removeModpack(GameVersions.dataDir(gameHome, g.version), g.version.id, g.set) }
            }
            if (g.kind == GameKind.VANILLA) shelf.removeVanilla(g.version) else shelf.forget(g.id)
            modsRev++; gamesRev++
            showGame(game)
            notice = "${g.name} is gone. Your worlds are still there."
        }
    }
    /** The main game of a version can't be taken away, only the ones made from it. */
    fun canRemove(g: Game) = g.kind == GameKind.VANILLA || g.set != g.version.id

    /** What a game's page shows about it. */
    data class GameFacts(val mods: Int, val worlds: Int, val lastPlayed: Long, val boost: Boolean = false, val size: Long = 0)
    suspend fun gameFacts(g: Game): GameFacts = withContext(Dispatchers.IO) {
        val dir = GameVersions.dataDir(gameHome, g.version)
        val mods = if (g.kind == GameKind.VANILLA) 0 else ModSets.dirFor(dir, g.set).list()?.count { it.endsWith(".jar") } ?: 0
        val worlds = runCatching { Worlds.list(dir) }.getOrDefault(emptyList())
        val boost = runCatching { com.xenoorigin.xenion.engine.ClientTools.let { c -> c.isOn(c.read(dir), "boost") } }.getOrDefault(false)
        val size = runCatching { dir.walkTopDown().onEnter { !java.nio.file.Files.isSymbolicLink(it.toPath()) }.filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
        GameFacts(mods, worlds.size, worlds.maxOfOrNull { it.lastPlayed } ?: 0L, boost, size)
    }

    /** After something else changed the mods a version runs (an install, an import), the picked game follows. */
    private fun followSet() {
        val key = ModSets.activeKey(dataDir, version.id)
        games.firstOrNull { it.version == version && it.set == key && it.kind != GameKind.VANILLA }?.let { if (it.id != game.id) { shelf.pick(it); gamesRev++; mainFabric()?.let(::selectVersion) }; shownId = it.id }
    }

    // ---- the Mods page: what there is to get, what the player has, and which game it goes to ----
    /** The version mods go to: the picked one, when it has Fabric. */
    fun modGameVersion(): String? = if (mainFabric() != null) version.id else null

    var store: Store = Modrinth
    /** Goes up when mods or packs change on the phone. */
    var modsRev by mutableStateOf(0)
        private set
    /** bumped when the Client mods file changes from the app (Home's "On now" switches) */
    var clientRev by mutableStateOf(0)

    val room = Showroom(viewModelScope, { hallVersion() }, { store.get(it) })

    /** Games [h]'s things can go to: every one with Fabric; for modpacks, which become games themselves, one of each version. */
    fun targets(h: Hall): List<Game> = games.filter { it.ready && it.kind != GameKind.VANILLA }.let { l -> if (h == Hall.PACKS) l.distinctBy { it.version } else l }

    /** The game the Mods page works on: the one Play opens or, when that is plain Minecraft, the Fenix game of its version. Null when there is none. */
    val hallGame: Game? get() = game.takeIf { it.ready && it.kind != GameKind.VANILLA } ?: targets(Hall.MODS).let { l -> l.firstOrNull { it.version == version } ?: l.firstOrNull() }
    fun hallVersion(): String = (hallGame?.version ?: version).id

    /** The mods folder and game folder of [hallGame]. */
    private fun hallMods(): File? = hallGame?.let { ModSets.dirFor(GameVersions.dataDir(gameHome, it.version), it.set) }
    private fun hallDir(): File? = hallGame?.let { GameVersions.dataDir(gameHome, it.version) }

    /** The piece being installed (its id), or null. One at a time. */
    var working by mutableStateOf<String?>(null)
        private set
    /** The last piece [workStatus] is about. */
    var workedOn by mutableStateOf<String?>(null)
        private set
    /** How that is going, or how it went. */
    var workStatus by mutableStateOf("")

    /** Points the Mods page, and Play, at [g]. False when that can't be done right now. */
    fun useForHalls(g: Game): Boolean {
        if (g.id != game.id) pickGame(g)
        return (g.id == game.id).also { if (!it) notice = "Wait until the game has started or finished downloading." }
    }

    /** Installs [p] into [to]. Without one: into the only game there is, or asks which one. */
    fun install(p: Piece, to: Game? = null, version: ModVersion? = null) {
        if (working != null) return
        val h = room.hall; val all = targets(h)
        val g = to ?: all.singleOrNull()
        if (g == null) {
            if (all.isEmpty()) { notice = "Get a Fenix Client game first, then add to it."; tab = Tab.GAMES } else { room.asking = p; room.step = Showroom.Step.GAMES }
            return
        }
        if (!useForHalls(g)) return
        room.step = Showroom.Step.LIST
        working = p.id; workedOn = p.id; workStatus = "Getting ${p.title}…"
        val dir = dataDir; val gv = g.version.id; val s = store
        fun say(t: String) { viewModelScope.launch { if (working == p.id) workStatus = t } }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val kind = h.kind; val hit = p.hit
                    if (kind != null && hit != null) PackInstaller(s, dir, getApplication<Application>().cacheDir, gv, ::say).install(kind, hit, version)
                    else installMods(s, p, Mods.dir(dir, gv), gv, version, ::say)
                }
            }
            working = null; modsRev++
            if (h == Hall.PACKS && r.isSuccess) followSet()
            workStatus = r.getOrElse { "Couldn't install ${p.title}: ${it.message ?: "network error"}" }
        }
    }

    private fun installMods(s: Store, p: Piece, dir: File, gv: String, version: ModVersion?, say: (String) -> Unit): String {
        val b = p.bundle
        val r = ModInstaller.install(b?.mods?.map { it.slug } ?: listOf(p.hit?.id ?: p.own?.projectId ?: p.id), gv, dir, s::get, { d, to -> s.download(d, to) }, say, version, skipMissing = b != null)
        p.hit?.let { ModIndex(dir).putMeta(it.id, it.title, it.iconUrl) }
        val more = r.added.size - 1
        return when {
            b != null -> (if (r.added.isEmpty()) "${p.title} is all there." else "${p.title} is in: ${r.added.size} mods.") +
                if (r.skipped.isEmpty()) "" else " Not out for $gv yet: ${r.skipped.joinToString { k -> k.replace('-', ' ').replaceFirstChar { it.uppercase() } }}."
            r.added.isEmpty() -> "${p.title} is there already."
            more == 0 -> "${p.title} is in."
            else -> "${p.title} is in, with $more ${if (more == 1) "mod" else "mods"} it needs."
        }
    }

    // what Modrinth says about the things on this phone, and what the mod check found, kept while the app runs
    private val facts = HashMap<String, ModHit>()
    private var verdicts: Map<String, com.xenoorigin.xenion.mods.ModGuard.Verdict> = emptyMap()

    /** Reads what the player has in [h]. [check]: also looks the mods over (known malware is moved away) and fetches what Modrinth says about them. */
    suspend fun readOwn(h: Hall, check: Boolean = true) {
        val dir = hallDir(); val mods = hallMods()
        suspend fun read() = withContext(Dispatchers.IO) {
            when {
                dir == null || mods == null -> emptyList()
                h == Hall.MODS -> Showroom.mods(mods, verdicts)
                h == Hall.PACKS -> games.filter { it.kind == GameKind.PACK }.map { g -> Piece.of(g, Packs.modpacks(GameVersions.dataDir(gameHome, g.version)).firstOrNull { it.key == g.set }?.projectId) }
                else -> Packs.list(dir, h.kind!!).map { Piece.of(it) }
            }.map { p -> facts[p.own?.projectId]?.let(p::with) ?: p }
        }
        room.setOwn(h, read())
        if (h == Hall.MODS) me.reached("collector", room.own(h).orEmpty().size)
        if (!check || dir == null || mods == null) return
        val news = room.own(h).orEmpty().mapNotNull { it.own?.projectId }.filter { it !in facts }
        if (news.isNotEmpty()) withContext(Dispatchers.IO) { runCatching { Modrinth.parseProjects(store.get(Modrinth.projectsUrl(news.take(100)))) }.getOrNull() }?.let { l ->
            l.forEach { facts[it.id] = it }
            // mods that came along with others have no name written down yet
            if (h == Hall.MODS) withContext(Dispatchers.IO) { ModIndex(mods).run { for (id in nameless()) facts[id]?.let { putMeta(id, it.title, it.iconUrl) } } }
            room.setOwn(h, read())
        }
        if (h != Hall.MODS) return
        val moved = withContext(Dispatchers.IO) {
            runCatching {
                val all = com.xenoorigin.xenion.mods.ModGuard.check(dir, mods)
                verdicts = all.associate { it.file.name to com.xenoorigin.xenion.mods.ModGuard.verdictOf(dir, it) }
                com.xenoorigin.xenion.mods.ModGuard.quarantineDangerous(dir, all)
            }.getOrDefault(emptyList())
        }
        room.setOwn(h, read())
        if (moved.isNotEmpty()) { workedOn = null; workStatus = "Moved ${moved.joinToString { it.file.name }} to quarantine: it matched known malware."; modsRev++ }
    }

    private fun change(what: String, block: () -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching(block) }.onFailure { workStatus = "Couldn't $what: ${it.message ?: "file error"}" }
            modsRev++
        }
    }

    /** Switches something the player has on or off. Only one shader is on at a time. */
    fun switchOwn(h: Hall, p: Piece, on: Boolean) {
        val o = p.own ?: return; val dir = hallDir() ?: return; val mods = hallMods() ?: return
        workedOn = p.id
        change("switch ${p.title}") {
            when (h) {
                Hall.MODS -> checkNotNull(Mods.setEnabled(ModFile(File(mods, o.file)), on)) { "a file with that name is there already" }
                Hall.TEXTURES -> Packs.setResourcePack(dir, o.file, on)
                Hall.SHADERS -> Packs.setShader(dir, o.file.takeIf { on })
                Hall.PACKS -> {}
            }
        }
    }

    fun removeOwn(h: Hall, p: Piece) {
        val o = p.own?.takeIf { !it.builtIn } ?: return
        if (h == Hall.PACKS) { o.game?.let(::removeGame); return }
        val dir = hallDir() ?: return; val mods = hallMods() ?: return
        workedOn = null
        change("remove ${p.title}") {
            check((if (h == Hall.MODS) File(mods, o.file) else File(File(dir, h.kind!!.folder), o.file)).deleteRecursively()) { "it couldn't be deleted" }
            if (h == Hall.TEXTURES) Packs.setResourcePack(dir, o.file, false)
            if (h == Hall.SHADERS && Packs.activeShader(dir) == o.file) Packs.setShader(dir, null)
        }
        workStatus = "Removed ${p.title}."
    }

    /** Copies files the player picked into [h]'s folder: .jar for mods, .zip for the others. */
    fun addFiles(h: Hall, uris: List<android.net.Uri>) {
        workedOn = null
        val dir = (if (h == Hall.MODS) hallMods() else h.kind?.let { k -> hallDir()?.let { File(it, k.folder) } }) ?: return
        val from = getApplication<Application>().contentResolver
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                dir.mkdirs()
                uris.count { u ->
                    val name = from.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    val safe = (if (h == Hall.MODS) Mods.safeName(name) else Packs.safeName(name, ".zip")) ?: return@count false
                    val tmp = File(dir, "$safe.part")
                    runCatching { from.openInputStream(u)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }; check(tmp.renameTo(File(dir, safe))) }.onFailure { tmp.delete() }.isSuccess
                }
            }
            val bad = uris.size - ok; val ext = if (h == Hall.MODS) ".jar" else ".zip"
            workStatus = listOfNotNull("Added $ok ${h.noun}${if (ok == 1) "" else "s"}.".takeIf { ok > 0 }, "Skipped $bad that ${if (bad == 1) "isn't a" else "aren't"} $ext file${if (bad == 1) "" else "s"}.".takeIf { bad > 0 }).joinToString(" ")
            modsRev++
        }
    }

    // ---- one thing's versions ----
    /** The versions of [Showroom.asking] for this game, newest first; null while they load. */
    var pieceVersions by mutableStateOf<List<ModVersion>?>(null)
        private set
    var versionsError by mutableStateOf<String?>(null)
        private set
    /** The file of it that is installed, if any. */
    var versionNow by mutableStateOf<String?>(null)
        private set
    private var versionsJob: kotlinx.coroutines.Job? = null

    fun openVersions(p: Piece) {
        val id = p.hit?.id ?: p.own?.projectId ?: return
        val h = room.hall; val gv = hallVersion(); val mods = hallMods()
        pieceVersions = null; versionsError = null; versionNow = null; room.asking = p; room.step = Showroom.Step.VERSIONS
        versionsJob?.cancel()
        versionsJob = viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                if (h == Hall.MODS) versionNow = mods?.let { ModIndex(it).filenameOf(id) } else room.own(h)?.firstOrNull { it.own?.projectId == id }?.let { versionNow = it.own?.file }
                runCatching { Modrinth.parseVersions(store.get(h.kind.let { k -> if (k == null) Modrinth.versionsUrl(id, gv) else Packs.versionsUrl(k, id, gv) })) }
            }
            r.onSuccess { pieceVersions = it }.onFailure { versionsError = "Couldn't reach Modrinth. Check your internet." }
        }
    }

    private val gameHome: File get() = gameDir.parentFile ?: gameDir

    // ---- import a game from another launcher (folder, .zip or .mrpack) ----
    /** "Importing 12 of 340…" while an import runs; Play waits. null = not importing. */
    // ---- Fenix Coins. The server is the authority: the balance is never kept on the phone.
    // (Items to spend them on come later; the Shop has the free gloves and capes for now.)
    enum class ShopState { IDLE, LOADING, READY, OFFLINE, OFF }
    var wallet by mutableStateOf<com.xenoorigin.xenion.engine.AquaCoins.Wallet?>(null)
        private set
    var shopState by mutableStateOf(ShopState.IDLE)
        private set

    private var shopPreview = false

    /** Screenshots and tests only: show this wallet without asking the server. */
    @androidx.annotation.VisibleForTesting
    internal fun previewShop(w: com.xenoorigin.xenion.engine.AquaCoins.Wallet, offers: List<com.xenoorigin.xenion.engine.AquaCoins.Offer> = emptyList(), state: ShopState = ShopState.READY) {
        shopPreview = true; wallet = w; shopState = state; this.offers = offers
    }

    /** What you own: from the server when it answered, else the last list it gave (so the Shop still shows it offline). */
    val ownedItems: List<String>
        get() = wallet?.owned ?: prefs.getString(OWNED_CACHE, null)?.split(',')?.filter { Regex("[a-z0-9_]{1,32}").matches(it) }.orEmpty()

    private fun rememberOwned(w: com.xenoorigin.xenion.engine.AquaCoins.Wallet) {
        prefs.edit().putString(OWNED_CACHE, w.owned.joinToString(",")).apply()
    }

    /** Buy an item from today's lineup. It goes on right away. */
    fun buyItem(id: String) {
        if (buying || id in ownedItems) return
        buying = true
        viewModelScope.launch {
            val (r, balance) = withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.buy(files, id) }
            buying = false
            when (r) {
                com.xenoorigin.xenion.engine.AquaCoins.Buy.OK, com.xenoorigin.xenion.engine.AquaCoins.Buy.OWNED -> {
                    withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }?.let { wallet = it; rememberOwned(it) }
                        ?: wallet?.let { wallet = it.copy(balance = balance ?: it.balance, owned = it.owned + id) }
                    putOn(id, true)
                    notice = "It's yours. You're wearing it now."
                }
                com.xenoorigin.xenion.engine.AquaCoins.Buy.TOO_POOR -> { balance?.let { b -> wallet?.let { wallet = it.copy(balance = b) } }; notice = "Not enough Fenix Coins yet. Play a little more and come back." }
                com.xenoorigin.xenion.engine.AquaCoins.Buy.NOT_TODAY -> notice = "That isn't on sale right now."
                com.xenoorigin.xenion.engine.AquaCoins.Buy.OFFLINE -> notice = "Couldn't reach Fenix. Check your connection and try again."
                com.xenoorigin.xenion.engine.AquaCoins.Buy.REFUSED -> notice = "Fenix said no. Try again in a minute."
            }
        }
    }

    /** What the Shop sells today (from the server); empty until loaded or when offline. */
    var offers by mutableStateOf<List<com.xenoorigin.xenion.engine.AquaCoins.Offer>>(emptyList())
        private set

    /** Opens the coins part of the Shop: makes the wallet the first time, then loads it. */
    fun openShop() {
        if (shopState == ShopState.LOADING || shopPreview) return
        if (!com.xenoorigin.xenion.engine.AquaCoins.configured) { shopState = ShopState.OFF; return }
        shopState = ShopState.LOADING
        viewModelScope.launch {
            val w = withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }
            if (w != null) { wallet = w; rememberOwned(w); syncGloves() }
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.lineup(files, w?.endless == true) }?.let { offers = it }
            shopState = if (w != null) ShopState.READY else ShopState.OFFLINE
        }
    }

    // ---- the vampire gloves: redeemed once (free), owned on the server ----
    val glovesOwned: Boolean get() = wallet?.owned?.contains(com.xenoorigin.xenion.engine.GlovesGate.ITEM) == true
    var redeeming by mutableStateOf(false)
        private set

    fun redeemGloves() {
        if (redeeming) return
        redeeming = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                if (com.xenoorigin.xenion.engine.AquaCoins.open(files) == null) com.xenoorigin.xenion.engine.AquaCoins.Redeem.OFFLINE
                else com.xenoorigin.xenion.engine.AquaCoins.redeem(files, com.xenoorigin.xenion.engine.GlovesGate.ITEM)
            }
            redeeming = false
            when (r) {
                com.xenoorigin.xenion.engine.AquaCoins.Redeem.OK, com.xenoorigin.xenion.engine.AquaCoins.Redeem.OWNED -> {
                    wallet?.let { if (!glovesOwned) wallet = it.copy(owned = it.owned + com.xenoorigin.xenion.engine.GlovesGate.ITEM) }
                    if (wallet == null) withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }?.let { wallet = it }
                    prefs.edit().putString(com.xenoorigin.xenion.engine.GlovesGate.CHOICE, "1").apply()
                    syncGloves()
                    notice = "The vampire gloves are yours. You're wearing them now."
                }
                com.xenoorigin.xenion.engine.AquaCoins.Redeem.OFFLINE -> notice = "Couldn't reach Fenix. Check your connection and try again."
                com.xenoorigin.xenion.engine.AquaCoins.Redeem.REFUSED -> notice = "Fenix said no. Try again in a minute."
            }
        }
    }

    /** Something from the Shop on or off: the pick is kept here; the game gets it only while you own it. */
    fun wear(item: String, on: Boolean) { viewModelScope.launch { putOn(item, on) } }

    private suspend fun putOn(item: String, on: Boolean) {
        val gate = listOf(com.xenoorigin.xenion.engine.GlovesGate, com.xenoorigin.xenion.engine.WingsGate).firstOrNull { it.item == item }
        val slot = com.xenoorigin.xenion.engine.Wear.slot(item)
        if (gate != null) prefs.edit().putString(gate.choiceKey, if (on) "1" else "0").apply()
        slot?.choose(prefs, item.takeIf { on })
        if (slot == com.xenoorigin.xenion.engine.Wear.CAPE) withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.engine.ClientTools.save(dataDir, "cape", on) } }
        syncGloves()
    }

    /** One of the free capes (or none) goes on instead of the one from the Shop. */
    suspend fun dropShopCape() { com.xenoorigin.xenion.engine.Wear.CAPE.choose(prefs, null); syncGloves() }

    var buying by mutableStateOf(false)
        private set
    /** What you have on in the Shop just to see it: nothing is saved, and it comes off when you leave. */
    var trying by mutableStateOf<String?>(null)

    /** Writes everything worn from the Shop for the game, from the picks and what the server said ([wallet]; unknown = the last yes). */
    private suspend fun syncGloves() {
        val owned = wallet?.owned
        withContext(Dispatchers.IO) {
            com.xenoorigin.xenion.engine.Wear.sync(prefs, dataDir, owned)
        }
        capeRev++
    }

    /** After "Delete my data": forget the wallet shown here. */
    fun forgetWallet() {
        wallet = null; shopState = ShopState.IDLE
        prefs.edit().remove(OWNED_CACHE).apply()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                com.xenoorigin.xenion.engine.Wear.sync(prefs, dataDir, emptyList())
            }
            capeRev++
        }
    }

    /** Fresh balance (after a game, or at start) for players who already have a wallet. */
    fun refreshWallet() {
        if (shopPreview) return
        if (!com.xenoorigin.xenion.engine.AquaCoins.configured || !com.xenoorigin.xenion.engine.AquaCoins.hasWallet(files)) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }?.let { wallet = it; rememberOwned(it); syncGloves() }
        }
    }

    // ---- Fenix account (optional): the coins, items, profile and friends follow it ----
    /** The signed-in Fenix account, or null. Nothing to do with the Minecraft account you play with ([accounts]). */
    var account by mutableStateOf<com.xenoorigin.xenion.cloud.Session?>(null)
        private set
    var profile by mutableStateOf<com.xenoorigin.xenion.cloud.MyProfile?>(null)
        private set
    /** The sign-in sheet is open. */
    var signInOpen by mutableStateOf(false)
    /** The Fenix ID has no name yet: the profile page asks for one. */
    var nameFenixId by mutableStateOf(false)
    val cloudOn: Boolean get() = com.xenoorigin.xenion.cloud.Cloud.enabled

    /** Your profile's look and your achievements. */
    val me: Me by lazy {
        Me(viewModelScope, files, prefs, { account?.userId }) { banner ->
            val p = profile
            if (p?.name == null || p.banner == banner) "ok"
            else withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.update(files, p.name, banner, p.showActivity) }.also { if (it == "ok") profile = p.copy(banner = banner) }
        }
    }

    /** The friends in your lobby. */
    val party: Party by lazy {
        Party(viewModelScope, files, { account?.userId }, { com.xenoorigin.xenion.cloud.Worn.of(com.xenoorigin.xenion.engine.ClientTools.read(dataDir)) }, { notice = it }) { loadFriends(); me.badges() }
    }

    /** Voice with them. */
    val voice: com.xenoorigin.xenion.voice.LobbyVoice by lazy {
        com.xenoorigin.xenion.voice.LobbyVoice(getApplication<android.app.Application>(), { account?.userId }).also { v -> party.onCall = v.voice::receive }
    }

    /** Tells the Fenix ID who you are in the game, when that changed, so friends see the same player. */
    fun sharePlayer() {
        val u = account?.userId ?: return
        val a = accounts.activeAccount ?: return
        val skin = com.xenoorigin.xenion.account.Account.skinHash(a.skinUrl)
        val now = "$u ${a.name} $skin"
        if (playerSent == now || prefs.getString(PLAYER_SENT, null) == now) return
        playerSent = now
        viewModelScope.launch {
            if (withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cards.game(files, a.name, skin, false) }) prefs.edit().putString(PLAYER_SENT, now).apply()
            else playerSent = null
        }
    }
    private var playerSent: String? = null

    /** How many have Fenix open right now, or null when that isn't known. */
    var openNow by mutableStateOf<Int?>(null)
        private set
    private val openKey by lazy { com.xenoorigin.xenion.cloud.Lobbies.openKey(getApplication<Application>().cacheDir) }
    suspend fun countOpen() { withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Lobbies.count(getApplication<Application>().cacheDir, openKey) }?.let { openNow = it } }
    internal fun previewOpen(n: Int) { openNow = n }

    /** Goes to the server a friend is on, with the game you have picked. */
    fun joinFriend(f: com.xenoorigin.xenion.cloud.Friend) {
        val address = com.xenoorigin.xenion.cloud.ActivityText.joinable(f) ?: return
        refreshPlaces()
        val known = (quickServers as? ServerRead.Ok)?.servers.orEmpty().any { it.address == address }
        if (!known && addServer(address, address) != AddResult.ADDED) { notice = "Couldn't add $address to your servers."; return }
        if (ServerModes.joinAddress(serverMode) != null) ServerModes.ALL.firstOrNull { ServerModes.joinAddress(it) == null }?.let(::selectMode)
        selectQuickTarget(QuickTarget.Server(address)); play()
    }
    /** Something is open in Home's corner (the chat, someone's profile), so everyone moves aside for it. */
    var lobbyOpen by mutableStateOf(false)
    /** The friend whose card is open on the Friends page. */
    var friendShown by mutableStateOf<String?>(null)

    /** Reads the account (brought back from this phone's saved session) and its profile. */
    fun refreshCloud() {
        if (!cloudOn) return
        viewModelScope.launch {
            // asked again after coming back: someone may have signed in while the first answer was on its way
            val s = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cloud.current(files) } ?: com.xenoorigin.xenion.cloud.Cloud.state.value
            account = s
            profile = if (s != null) withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.me(files) } else null
            if (s != null) { syncSettings(); me.sync() }
        }
    }

    /**
     * Just signed in: moves this phone's coins and items into the account, loads the account's wallet
     * and profile, and asks for a name if the Fenix ID has none yet (it is not taken from Minecraft).
     */
    fun afterSignIn() {
        signInOpen = false
        viewModelScope.launch {
            val linked = withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.linkAfterSignIn(files) }
            account = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cloud.current(files) }
            wallet = null; shopState = ShopState.IDLE
            refreshWallet()
            val p = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.me(files) }
            profile = p
            if (p != null && p.name == null) { nameFenixId = true; tab = Tab.PROFILE }
            syncSettings()
            val back = cameBack; cameBack = false
            me.sync()
            notice = when (linked) {
                "merged" -> "Signed in. This phone's coins and items were added to your account."
                "linked" -> "Signed in. Your coins and items are saved to your account now."
                else -> if (back) "Signed in. Your settings are back." else "Signed in."
            }
        }
    }

    // ---- your settings, kept with the Fenix ID (see SettingsSync) ----
    enum class Keeping { OFF, BUSY, KEPT, OFFLINE }
    /** Whether this phone's settings are safe with your Fenix ID right now. */
    var keeping by mutableStateOf(Keeping.OFF)
        private set
    /** Settings came down to this phone since the sign-in (whoever asked first: the start of the app or the sign-in). */
    private var cameBack = false
    private var keepJob: kotlinx.coroutines.Job? = null
    /** Two of these at once could each send half a change. */
    private val keepLock = kotlinx.coroutines.sync.Mutex()

    /** After something changed (or a game ended): once it has been quiet for a few seconds, both sides are made the same. */
    fun keepSettings(quietMs: Long = 6_000) {
        if (account == null) return
        keepJob?.cancel()
        keepJob = viewModelScope.launch { delay(quietMs); syncSettings() }
    }

    /** Makes this phone and the account hold the same settings. True when settings came down to this phone. */
    internal suspend fun syncSettings(): Boolean {
        val user = account?.userId ?: return false
        val sync = com.xenoorigin.xenion.cloud.SettingsSync
        return keepLock.withLock {
            keeping = Keeping.BUSY
            val a = withContext(Dispatchers.IO) { sync.get(files) }
            if (!a.ok) { keeping = Keeping.OFFLINE; return@withLock false }
            val here = withContext(Dispatchers.IO) { keptHere() }
            var came = false
            val ok = when (sync.decide(sync.readMark(files), user, a.kept?.rev, sync.hash(here))) {
                com.xenoorigin.xenion.cloud.SettingsSync.Do.NOTHING -> true
                com.xenoorigin.xenion.cloud.SettingsSync.Do.PUSH -> withContext(Dispatchers.IO) { sync.put(files, here) }
                    ?.also { sync.writeMark(files, com.xenoorigin.xenion.cloud.SettingsSync.Mark(user, it, sync.hash(here))) } != null
                com.xenoorigin.xenion.cloud.SettingsSync.Do.PULL -> {
                    useKept(a.kept!!.files); came = true; cameBack = true
                    val now = withContext(Dispatchers.IO) { keptHere() }
                    sync.writeMark(files, com.xenoorigin.xenion.cloud.SettingsSync.Mark(user, a.kept.rev, sync.hash(now))); true
                }
            }
            keeping = if (ok) Keeping.KEPT else Keeping.OFFLINE
            came
        }
    }

    private val model = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"

    /** Everything that is kept, as it is on this phone. Background thread. */
    private fun keptHere(): Map<String, String> = buildMap {
        val sync = com.xenoorigin.xenion.cloud.SettingsSync
        val (phone, all) = launcherValues().entries.partition { e -> SettingsBundle.PHONE_ONLY.any { it.key == e.key } }
        put(sync.LAUNCHER, org.json.JSONObject(all.associate { it.key to it.value }.toSortedMap() as Map<*, *>).toString())
        put(sync.PHONE, sync.phoneText(model, phone.associate { it.key to it.value }))
        put(sync.WEAR, org.json.JSONObject(com.xenoorigin.xenion.engine.Wear.PICKS.associateWith { prefs.getString(it, null).orEmpty() }.toSortedMap() as Map<*, *>).toString())
        runCatching { GameBridge.exportControls(getApplication()) }.getOrNull()?.forEach { (k, v) -> put(k, String(v)) }
        for (v in GameVersions.offered()) GameVersions.dataDir(gameHome, v).let { d ->
            if (com.xenoorigin.xenion.engine.ClientTools.file(d).isFile) put(sync.CLIENT + v.id, sync.clientText(com.xenoorigin.xenion.engine.ClientTools.read(d)))
        }
    }

    /** Puts settings from the account in place. What they replace is backed up on the phone first. */
    private suspend fun useKept(kept: Map<String, String>) {
        val sync = com.xenoorigin.xenion.cloud.SettingsSync
        val launcher = SettingsBundle.parseLauncher(kept[sync.LAUNCHER].orEmpty()).filterKeys { k -> SettingsBundle.PHONE_ONLY.none { it.key == k } }
        val phone = SettingsBundle.parseLauncher(org.json.JSONObject(sync.phoneValues(kept[sync.PHONE], model)).toString())
        val wear = runCatching { sync.texts(org.json.JSONObject(kept[sync.WEAR].orEmpty())) }.getOrDefault(emptyMap())
        withContext(Dispatchers.IO) {
            runCatching {
                val backup = File(files, "settings-backup/before-sign-in").apply { deleteRecursively(); mkdirs() }
                keptHere().forEach { (n, t) -> File(backup, n).apply { parentFile?.mkdirs() }.writeText(t) }
            }
            runCatching {
                val now = GameBridge.exportControls(getApplication())
                fun news(n: String) = kept[n]?.takeIf { it != now[n]?.let { b -> String(b) } }?.toByteArray()
                val layout = news(sync.LAYOUT); val style = news(sync.STYLE)
                if (layout != null || style != null) GameBridge.applyControls(getApplication(), layout, style)
            }
            for (v in GameVersions.offered()) kept[sync.CLIENT + v.id]?.let { t ->
                runCatching { com.xenoorigin.xenion.engine.ClientTools.saveAll(GameVersions.dataDir(gameHome, v), sync.clientValues(t)) }
            }
            prefs.edit().apply { for (k in com.xenoorigin.xenion.engine.Wear.PICKS) wear[k]?.takeIf { it.isNotEmpty() }?.let { putString(k, it) } }.apply()
        }
        useLauncherValues(launcher + phone)
        clientRev++
        syncGloves()
    }

    /** Your name and whether friends see what you play; [onDone] gets what went wrong, or null. */
    fun saveProfile(name: String, show: Boolean, onDone: (String?) -> Unit) {
        val p = profile ?: return onDone(null)
        if (p.name == name && p.showActivity == show) return onDone(null)
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.update(files, name, p.banner, show) }
            if (r == "ok") profile = profile?.copy(name = name, showActivity = show)
            onDone(com.xenoorigin.xenion.cloud.Profiles.message(r))
        }
    }

    // ---- friends (signed in only) ----
    /** The friends list with requests; null until loaded. */
    var friends by mutableStateOf<List<com.xenoorigin.xenion.cloud.Friend>?>(null)
        private set
    /** The last load failed (no network). */
    var friendsOffline by mutableStateOf(false)
        private set

    fun loadFriends() {
        if (account == null) return
        viewModelScope.launch {
            val l = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Friends.list(files) }
            if (l != null) friends = l
            friendsOffline = l == null
        }
    }

    fun addFriend(who: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Friends.request(files, who) }
            onDone(com.xenoorigin.xenion.cloud.Friends.requestMessage(r))
            loadFriends()
        }
    }

    /** accept / decline a request, remove a friend (or cancel your request), or block. */
    fun friendAction(f: com.xenoorigin.xenion.cloud.Friend, action: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                when (action) {
                    "accept" -> com.xenoorigin.xenion.cloud.Friends.respond(files, f.id, true)
                    "decline" -> com.xenoorigin.xenion.cloud.Friends.respond(files, f.id, false)
                    "block" -> com.xenoorigin.xenion.cloud.Friends.block(files, f.id)
                    else -> com.xenoorigin.xenion.cloud.Friends.remove(files, f.id)
                }
            }
            if (ok == null) notice = "Couldn't reach Fenix. Check your connection."
            loadFriends()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            keepJob?.cancel(); syncSettings() // the last changes go along
            if (party.ready) withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Lobbies.leave(files) }
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cloud.signOut(files) }
            keeping = Keeping.OFF; cameBack = false
            account = null; profile = null; nameFenixId = false; friends = null; me.signedOut(); party.clear(); friendShown = null
            wallet = null; shopState = ShopState.IDLE
            prefs.edit().remove(OWNED_CACHE).apply()
            refreshWallet()
            notice = "Signed out. Your coins, items and settings stay with your Fenix ID."
        }
    }

    var importStatus by mutableStateOf<String?>(null)
        private set

    /** Imports a picked folder ([tree] = true) or a .zip / .mrpack file as its own mod set. */
    fun importGame(uri: android.net.Uri, tree: Boolean) {
        if (importStatus != null || launching || installingId != null) return
        importStatus = "Reading…"
        viewModelScope.launch {
            val importer = GameImporter(getApplication(), gameHome, GameVersions.offered(), { v ->
                InstalledVersions.fabricFor(gameDir, v.id, javaOk) ?: fabricNow(v).let { if (it.startsWith("OK:")) it.removePrefix("OK:") else throw GameImport.ImportError(it.removePrefix("ERR:")) }
            }, ::post) { g, files ->
                viewModelScope.launch { pendingSettings = PendingSettings(g, files) }
            }
            val r = withContext(Dispatchers.IO) { runCatching { importer.run(uri, tree) } }
            importStatus = null
            installedRev++; modsRev++
            r.onSuccess { (v, msg) -> if (v != version) selectGame(v); followSet(); leaveNewGame(); editing = tab == Tab.GAMES; notice = msg }
                .onFailure { e -> notice = (e as? GameImport.ImportError)?.message ?: "Couldn't import that: ${e.message ?: "unknown error"}" }
        }
    }

    var exportStatus by mutableStateOf<String?>(null)
        private set

    /** Worlds in game [v]'s saves folder, for the Export picker. */
    suspend fun exportWorlds(v: GameVersion): List<GameExport.World> =
        withContext(Dispatchers.IO) { GameExport.worlds(GameVersions.dataDir(gameHome, v)) }

    /** Writes game [v] (its active mods, settings, packs, the [worlds] picked and the settings [parts]) to the .zip at [uri]. */
    fun exportGame(uri: android.net.Uri, v: GameVersion, worlds: Set<String>, parts: Set<SettingsBundle.Part> = emptySet()) {
        if (exportStatus != null || launching) return
        exportStatus = "Packing…"
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = GameVersions.dataDir(gameHome, v)
                    val mods = ModSets.dirFor(dir, ModSets.activeKey(dir, v.id))
                    val total = GameExport.size(dir, mods, worlds).coerceAtLeast(1)
                    var shown = -1L
                    val out = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?: throw java.io.IOException("can't write there")
                    val bundle = settingsBundle(dir, parts)
                    GameExport.export(dir, mods, v.id, worlds, out, bundle) { done ->
                        val pct = done * 100 / total
                        if (pct != shown) { shown = pct; viewModelScope.launch { exportStatus = "Packing… $pct%" } }
                    }
                }
            }
            exportStatus = null
            if (r.isFailure) withContext(Dispatchers.IO) {
                runCatching { android.provider.DocumentsContract.deleteDocument(getApplication<Application>().contentResolver, uri) }
            }
            notice = r.fold(
                { "Exported Minecraft ${v.id}" + if (worlds.isEmpty()) " (no worlds)." else " with ${worlds.size} world" + (if (worlds.size == 1) "." else "s.") },
                { "Couldn't export: ${it.message ?: "unknown error"}" },
            )
        }
    }

    /** The settings files for an export of the game in [dir]. Background thread. */
    private fun settingsBundle(dir: File, parts: Set<SettingsBundle.Part>): Map<String, ByteArray> {
        val out = linkedMapOf<String, ByteArray>()
        if (SettingsBundle.Part.CONTROLS in parts) runCatching { out += com.xenoorigin.xenion.engine.GameBridge.exportControls(getApplication()) }
        if (SettingsBundle.Part.CLIENT in parts) for (n in SettingsBundle.CLIENT_FILES) {
            File(dir, "config/$n").takeIf { it.isFile && it.length() < (2 shl 20) }?.let { out["client/$n"] = it.readBytes() }
        }
        if (SettingsBundle.Part.LAUNCHER in parts) out[SettingsBundle.LAUNCHER] = SettingsBundle.launcherJson(launcherValues()).toByteArray()
        return out
    }

    private fun useLauncherValues(values: Map<String, String>) = quietly {
        for ((k, v) in values) when (val s = SettingsBundle.portable.first { it.key == k }) {
            is Setting.Toggle -> settings.set(s, v.toBoolean())
            is Setting.Slider -> settings.set(s, v.toInt())
            is Setting.Choice -> settings.set(s, v)
        }
    }

    private fun launcherValues(): Map<String, String> = SettingsBundle.portable.filter { settings.has(it) }.associate { s ->
        s.key to when (s) {
            is Setting.Toggle -> settings.bool(s).toString()
            is Setting.Slider -> settings.int(s).toString()
            is Setting.Choice -> settings.choice(s)
        }
    }

    /** Settings found in a game just imported, waiting for the player to pick which to use. */
    class PendingSettings(val game: GameVersion, val files: Map<String, ByteArray>) {
        val parts: Set<SettingsBundle.Part> = SettingsBundle.parts(files)
    }

    var pendingSettings by mutableStateOf<PendingSettings?>(null)
        private set

    fun dismissImportedSettings() { pendingSettings = null }

    /** Uses the [chosen] settings from the imported game; what they replace is backed up first. */
    fun applyImportedSettings(chosen: Set<SettingsBundle.Part>) {
        val p = pendingSettings ?: return
        pendingSettings = null
        if (chosen.isEmpty()) return
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val dir = GameVersions.dataDir(gameHome, p.game)
                    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
                    val backup = File(app.filesDir, "settings-backup/$stamp").apply { mkdirs() }
                    settingsBundle(dir, chosen).forEach { (path, bytes) -> File(backup, path).apply { parentFile?.mkdirs() }.writeBytes(bytes) }
                    if (SettingsBundle.Part.CONTROLS in chosen)
                        com.xenoorigin.xenion.engine.GameBridge.applyControls(app, p.files[SettingsBundle.LAYOUT], p.files[SettingsBundle.STYLE])
                    if (SettingsBundle.Part.CLIENT in chosen) for (n in SettingsBundle.CLIENT_FILES) {
                        val bytes = p.files["client/$n"] ?: continue
                        val f = File(dir, "config/$n").apply { parentFile?.mkdirs() }
                        val tmp = File(f.parentFile, "$n.part")
                        tmp.writeBytes(bytes)
                        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
                    }
                    SettingsBundle.Part.LAUNCHER in chosen
                }
            }
            r.onSuccess { launcher ->
                if (launcher) p.files[SettingsBundle.LAUNCHER]?.let { b -> useLauncherValues(SettingsBundle.parseLauncher(String(b))) }
                notice = "Imported settings are in. Your old ones are saved in a backup."
            }.onFailure { notice = "Couldn't use the imported settings: ${it.message ?: "unknown error"}" }
        }
    }

    private fun post(s: String) { viewModelScope.launch { importStatus = s } }

    /** แยกโฟลเดอร์ mods แบบเก่า (ทุกเวอร์ชันใช้ร่วมกัน) ให้เป็นชุดของแต่ละเวอร์ชัน — ทำครั้งเดียว */
    private fun splitSharedMods() {
        val fabric = InstalledVersions.list(gameDir, javaOk).filter { VersionLabel.isFabric(it) }.map { VersionLabel.gameVersion(it) }
        val preferred = if (VersionLabel.isFabric(selectedVersion)) VersionLabel.gameVersion(selectedVersion) else null
        runCatching { ModSets.migrate(dataDir, fabric, preferred) }
    }

    init {
        runCatching { tuneForPhone() } // fills memory and resolution on the very first run only
    }

    fun fabricKey(id: String) = "fabric:$id"
    fun fabricFor(id: String): String? { installedRev.let { }; return InstalledVersions.fabricFor(gameDir, id, javaOk) }

    /** ติดตั้ง Java ในรูปแบบที่เครื่องยนต์ใช้ (เธรดเบื้องหลัง); null = สำเร็จ, ไม่งั้นคือ "ERR:ข้อความ" */
    private fun installJavaFor(major: Int): String? = runCatching {
        if (!javaOk(major)) GameBridge.installJava(major) { statusFile.writeText(it) }
        null
    }.getOrElse { "ERR:Java $major couldn't be installed: ${it.message}" }

    var launching by mutableStateOf(false)
    /** ข้อความสถานะระหว่างเปิดเกม; null = ยังไม่เริ่ม */
    var launchStatus by mutableStateOf<String?>(null)
        private set
    var launchError by mutableStateOf<String?>(null)
        private set

    /** เรียกจากหน้าจอ (ต้องมี Activity เพื่อเปิดหน้าเกม) */
    fun startGame(activity: android.app.Activity, totalRamMb: Long) {
        if (launchStatus != null) return
        val p = selected
        val acc = accounts.activeAccount
        if (acc == null) { launchError = "Add an account first: tap your picture, then Minecraft."; return }
        launchError = null
        launchStatus = "Getting ready"
        // the camera flies to the meteor first
        val notBefore = if (settings.bool(Setting.ReduceMotion)) 0L else android.os.SystemClock.uptimeMillis() + com.xenoorigin.xenion.ui.world.Meteor.ARRIVE_MS + com.xenoorigin.xenion.ui.world.Flyer.DASH_MS
        val opening = launchTitle
        val low = settings.bool(Setting.LowMemory)
        val mem = settings.int(Setting.JavaMemory).coerceIn(Setting.javaMemoryRange(totalRamMb)).let { if (low) LowMemory.memory(it) else it }
        val engine = EngineSettings(mem, settings.int(Setting.ResolutionScale), settings.choice(Setting.Renderer), steadyClocks = DeviceProfile.steadyClocks(tier), fullScreen = settings.bool(Setting.FullScreen))
        viewModelScope.launch {
            val err = withContext(Dispatchers.IO) {
                val player = playerFor(acc) ?: return@withContext "Couldn't sign in to Microsoft again. Sign in once more: tap your picture, then Minecraft."
                splitSharedMods()
                // a version's own folder (26.3…) gets the player's settings and this phone's tuning on its first start
                if (dataDir != gameDir) runCatching { VersionSetup.seed(dataDir, gameDir, DeviceProfile.options(tier)) }
                if (settings.int(Setting.PerfTuned) < DeviceProfile.VERSION) {
                    // first start on this phone: view distance and the like come down to what it can draw (numbers only go lower)
                    runCatching { LowMemory.apply(dataDir, DeviceProfile.options(tier)) }
                    settings.set(Setting.PerfTuned, DeviceProfile.VERSION)
                }
                if (low) runCatching { LowMemory.apply(dataDir) }
                // the game's glass screens follow the app's mode and accent
                runCatching {
                    com.xenoorigin.xenion.engine.ClientTools.saveLook(dataDir, settings.choice(Setting.UiMode) == "Light",
                        Xc.pick.top.toArgb(), still = settings.bool(Setting.ReduceMotion))
                }
                // OpenGL, or Vulkan, which turns itself off if the game doesn't start with it (VulkanTrial)
                if (version.vulkan) runCatching { VulkanTrial.prepare(dataDir, version.id, settings.bool(Setting.Vulkan263)) }.getOrNull()?.let { plan ->
                    if (plan.turnOff) settings.set(Setting.Vulkan263, false)
                    plan.note?.let { n -> withContext(Dispatchers.Main) { notice = n } }
                }
                // lighter phones get the FPS pack (from Modrinth) before their first Fabric start
                val gv = modGameVersion()
                if (gv != null && VersionLabel.isFabric(p.versionId)) {
                    val key = ModSets.activeKey(dataDir, gv); val dir = Mods.dir(dataDir, gv)
                    runCatching { FpsPack.check(dataDir, dir, key) }.getOrNull()?.let { off ->
                        withContext(Dispatchers.Main) { modsRev++; if (off > 0) notice = "Minecraft $gv didn't start with the speed mods, so they are off. You can turn them on again in Mods." }
                    }
                    if (runCatching { FpsPack.wants(dataDir, dir, key, tier, settings.int(Setting.FpsPackAdded)) }.getOrDefault(false)) {
                        withContext(Dispatchers.Main) { launchStatus = "Adding the speed mods…" }
                        runCatching { ModInstaller.install(Modrinth.FPS_PACK, gv, dir, onStep = { }, skipMissing = true) }.getOrNull()?.let {
                            FpsPack.added(dataDir, key, it.added); withContext(Dispatchers.Main) { modsRev++ }
                        }
                    }
                    // FPS Boost is part of Fenix: on light phones it starts by itself, once
                    if (tier == Tier.LOW) runCatching { com.xenoorigin.xenion.engine.ClientTools.boostOnce(dataDir) }
                }
                // where to go: the pick, checked against the folder as it is right now (a deleted world = main menu)
                val picked = if (quickTarget == QuickTarget.MainMenu) QuickTarget.MainMenu else runCatching {
                    QuickTargets.resolve(quickTarget, Worlds.list(dataDir), (ServerList.read(dataDir) as? ServerRead.Ok)?.servers.orEmpty()).target
                }.getOrDefault(QuickTarget.MainMenu)
                val (joinServer, joinWorld) = QuickTargets.extras(serverMode, picked)
                if (ServerModes.joinAddress(serverMode) == null && picked != QuickTarget.MainMenu) withContext(Dispatchers.Main) { recordRecent(picked) }
                GameBridge.launch(activity, p.versionId, p.javaMajor, player, engine, joinAddress = joinServer, joinWorld = joinWorld, title = opening, notBefore = notBefore,
                    scene = com.xenoorigin.xenion.engine.MenuScene.Look(com.xenoorigin.xenion.ui.world.Island.of(settings.choice(Setting.WorldPlace)),
                        com.xenoorigin.xenion.ui.world.Sky.of(settings.choice(Setting.WorldTime)), dark = !Xc.day, still = settings.bool(Setting.ReduceMotion)), onModsChecked = { r ->
                    if (r.turnedOff.isNotEmpty()) viewModelScope.launch {
                        notice = "Turned off ${r.turnedOff.size} mod${if (r.turnedOff.size > 1) "s" else ""} that can't run in this game: ${r.turnedOff.joinToString(", ")}"
                        modsRev++
                    }
                }) { launchStatus = it }
            }
            if (err == null) {
                launchStatus = "Minecraft is starting…"
                me.did("first_flight")
                if (!settings.bool(Setting.KeepOpen)) activity.finish()
            } else {
                launchError = err
            }
            launchStatus = null
        }
    }

    /** What the loading scene says is being opened: the world or server picked, else the game. */
    val launchTitle: String get() = (if (ServerModes.joinAddress(serverMode) == null) quickResolved.name else null) ?: game.name

    fun closeLaunch() { if (launchStatus == null) { launching = false; launchError = null } }

    /** บัญชีออฟไลน์ใช้ได้ทันที; บัญชี Microsoft ต้องขอ token ใหม่ก่อนเล่นทุกครั้ง */
    private fun playerFor(acc: com.xenoorigin.xenion.account.Account): Player? {
        if (acc.type == com.xenoorigin.xenion.account.AccountType.OFFLINE) return Player(acc.name, acc.uuid, null, false, com.xenoorigin.xenion.account.Account.skinHash(acc.skinUrl))
        val refresh = acc.sealedRefresh?.let { com.xenoorigin.xenion.account.TokenVault.open(it) } ?: return null
        if (msClientId.isBlank()) return null
        val r = XenionCore.msRefresh(msClientId, refresh)
        if (!r.startsWith("OK:")) return null
        val (access, newRefresh) = r.removePrefix("OK:").split('\t').let { it[0] to it.getOrElse(1) { "" } }
        val mc = XenionCore.msLogin(access)
        if (!mc.startsWith("OK:")) return null
        val f = mc.removePrefix("OK:").split('\t')
        if (newRefresh.isNotBlank()) {
            val sealed = com.xenoorigin.xenion.account.TokenVault.seal(newRefresh)
            viewModelScope.launch { saveAccounts(accounts.add(acc.copy(sealedRefresh = sealed))) }
        }
        return Player(f[1], f[0], f[2], true, com.xenoorigin.xenion.account.Account.skinHash(acc.skinUrl))
    }

    // ---- บัญชีผู้เล่น ----
    private val accountsFile = File(files, "accounts.json")
    var accounts by mutableStateOf(
        com.xenoorigin.xenion.account.AccountList.fromJson(runCatching { accountsFile.readText() }.getOrDefault("")),
    )
        private set
    private fun saveAccounts(l: com.xenoorigin.xenion.account.AccountList) {
        accounts = l
        File(accountsFile.path + ".tmp").apply { writeText(l.toJson()); renameTo(accountsFile) }
    }
    fun addOffline(name: String): String? {
        com.xenoorigin.xenion.account.OfflineName.problem(name)?.let { return it }
        saveAccounts(accounts.add(com.xenoorigin.xenion.account.Account.offline(name)))
        notice = "Offline account $name added."
        return null
    }
    fun removeAccount(uuid: String) {
        runCatching { com.xenoorigin.xenion.ui.skin.OfflineSkin.remove(getApplication(), uuid) }
        saveAccounts(accounts.remove(uuid))
    }
    fun selectAccount(uuid: String) = saveAccounts(accounts.select(uuid))

    var deviceLogin by mutableStateOf<com.xenoorigin.xenion.account.DeviceLogin?>(null)
        private set
    var loginStatus by mutableStateOf("")
        private set
    private var loginJob: kotlinx.coroutines.Job? = null
    val msClientId: String get() = com.xenoorigin.xenion.BuildConfig.MS_CLIENT_ID

    fun startMicrosoftLogin() {
        if (msClientId.isBlank()) {
            notice = "Microsoft sign-in is waiting for Fenix's Azure client ID and Mojang's approval."
            return
        }
        loginJob?.cancel()
        loginStatus = "Asking Microsoft for a sign-in code…"
        loginJob = viewModelScope.launch {
            val start = withContext(Dispatchers.IO) { XenionCore.msStart(msClientId) }
            val d = com.xenoorigin.xenion.account.DeviceLogin.parse(start)
            if (d == null) { loginStatus = start.removePrefix("ERR:"); return@launch }
            deviceLogin = d
            loginStatus = "Waiting for you to sign in…"
            var interval = d.intervalSecs.toLong()
            val deadline = System.currentTimeMillis() + d.expiresSecs * 1000L
            while (isActive && System.currentTimeMillis() < deadline) {
                delay(interval * 1000)
                val r = withContext(Dispatchers.IO) { XenionCore.msPoll(msClientId, d.deviceCode) }
                when {
                    r == "PENDING" -> {}
                    r == "SLOW" -> interval += 5
                    r == "EXPIRED" -> { loginStatus = "The code expired. Try again."; deviceLogin = null; return@launch }
                    r == "DECLINED" -> { loginStatus = "Sign-in was cancelled."; deviceLogin = null; return@launch }
                    r.startsWith("OK:") -> {
                        val (access, refresh) = r.removePrefix("OK:").split('\t').let { it[0] to it.getOrElse(1) { "" } }
                        loginStatus = "Signing in to Minecraft…"
                        val mc = withContext(Dispatchers.IO) { XenionCore.msLogin(access) }
                        deviceLogin = null
                        if (!mc.startsWith("OK:")) { loginStatus = mc.removePrefix("ERR:"); return@launch }
                        val p = mc.removePrefix("OK:").split('\t')
                        val acc = com.xenoorigin.xenion.account.Account(
                            p[0], p[1], com.xenoorigin.xenion.account.AccountType.MICROSOFT, p.getOrNull(3)?.ifBlank { null },
                            com.xenoorigin.xenion.account.TokenVault.seal(refresh),
                        )
                        saveAccounts(accounts.add(acc))
                        loginStatus = ""
                        notice = "Signed in as ${acc.name}."
                        return@launch
                    }
                    else -> { loginStatus = r.removePrefix("ERR:"); deviceLogin = null; return@launch }
                }
            }
            if (deviceLogin != null) { loginStatus = "The code expired. Try again."; deviceLogin = null }
        }
    }
    fun cancelLogin() { loginJob?.cancel(); deviceLogin = null; loginStatus = "" }
    var profiles by mutableStateOf(scanProfiles())
        private set
    var progress by mutableStateOf<InstallProgress?>(null)
        private set
    var notice by mutableStateOf<String?>(null)

    // ---- ปรับค่าเกมให้เข้ากับเครื่อง ----
    val hardware: Hardware by lazy { DeviceProfile.detect(getApplication()) }
    val tier: Tier get() = DeviceProfile.tier(hardware)

    /** Memory and picture size by phone. Only fills what the player never set, unless [force]. */
    fun tuneForPhone(force: Boolean = false) {
        val hw = hardware
        val t = DeviceProfile.tier(hw)
        val mem = DeviceProfile.memoryMb(hw.totalRamMb).coerceIn(Setting.javaMemoryRange(hw.totalRamMb))
        if (force || !settings.has(Setting.JavaMemory)) settings.set(Setting.JavaMemory, mem)
        if (force || !settings.has(Setting.ResolutionScale)) settings.set(Setting.ResolutionScale, DeviceProfile.resolutionPercent(t))
        if (force) {
            settings.set(Setting.PerfTuned, 0) // view distance etc. come down again on the next start
            notice = "Tuned for this phone: ${DeviceProfile.summary(hw)}"
        }
    }

    // ---- อัปเดตในตัวแอป ----
    var update by mutableStateOf<com.xenoorigin.xenion.update.UpdateInfo?>(null)
        internal set // internal: screenshot tests show the card
    var updateStatus by mutableStateOf("")
        private set
    var updateBusy by mutableStateOf(false)
        private set

    /** 0..1 while the new build downloads; null otherwise */
    var updateProgress by mutableStateOf<Float?>(null)
        internal set
    /** The big "new version" card is open */
    var updatePrompt by mutableStateOf(false)

    fun checkForUpdate(silent: Boolean) {
        if (updateBusy) return
        if (silent && !settings.bool(Setting.AutoUpdate)) return
        updateBusy = true
        if (!silent) updateStatus = "Checking…"
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { com.xenoorigin.xenion.update.Updater.check(getApplication()) } }
            updateBusy = false
            r.onSuccess { u ->
                update = u
                updateStatus = if (u != null) "${u.title} is ready to install" else "You're on the latest version"
                // on launch: open the card, unless this build was put off with Later
                if (u != null && (!silent || settings.int(Setting.UpdateLater) != u.versionCode)) updatePrompt = true
            }.onFailure { e -> if (!silent) updateStatus = "Couldn't check: ${e.message}" }
        }
    }

    /** Later: don't open the card again for this build (Settings still shows it). */
    fun updateLater() {
        update?.let { settings.set(Setting.UpdateLater, it.versionCode) }
        updatePrompt = false
    }

    fun installUpdate(): Boolean {
        val u = update ?: return false
        val app = getApplication<Application>()
        if (!com.xenoorigin.xenion.update.Updater.canInstall(app)) {
            app.startActivity(com.xenoorigin.xenion.update.Updater.permissionIntent(app))
            updateStatus = "Allow Fenix to install apps, then tap Update again."
            return false
        }
        if (updateBusy) return false
        updateBusy = true
        updateProgress = 0f
        updateStatus = "Downloading…"
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val apk = com.xenoorigin.xenion.update.Updater.download(app, u) { f ->
                        viewModelScope.launch { updateProgress = f; updateStatus = "Downloading ${(f * 100).toInt()}%" }
                    }
                    withContext(Dispatchers.Main) { updateProgress = 1f; updateStatus = "Opening the installer…" }
                    com.xenoorigin.xenion.update.Updater.install(app, apk)
                }
            }
            updateBusy = false
            r.onSuccess { updateStatus = "Tap Install on the next screen to finish." }
            r.onFailure { e -> updateProgress = null; updateStatus = "Update failed: ${e.message}" }
        }
        return true
    }

    /** What Play opens: the picked game's version, with Fabric or (Vanilla) without. */
    val selected: Profile get() = profileFor(game)

    fun profileFor(g: Game): Profile {
        if (g.kind != GameKind.VANILLA) return profileFor(g.version)
        val v = g.version
        val state = when { installingId == mainKey(v) -> InstallState.INSTALLING; isInstalled(v.id) -> InstallState.INSTALLED; else -> InstallState.NOT_INSTALLED }
        return Profile(v.id, "${v.id} Vanilla", "Vanilla", v.id, InstalledVersions.javaFor(gameDir, v.id) ?: v.java, state)
    }

    /** Play/Install state of [v]'s Fabric install. */
    fun profileFor(v: GameVersion): Profile {
        installedRev.let { } // re-read when installs change
        val f = mainFabric(v)
        val id = f ?: v.id
        val state = when {
            installingId == mainKey(v) -> InstallState.INSTALLING
            f != null -> InstallState.INSTALLED
            else -> InstallState.NOT_INSTALLED
        }
        return Profile(id, "${v.id} Fabric", "Fabric", id, InstalledVersions.javaFor(gameDir, id) ?: v.java, state)
    }
    val installing: Boolean get() = profiles.any { it.state == InstallState.INSTALLING }

    private fun scanProfiles() = version.let { v ->
        listOf(
            Profile("vanilla-${v.id}", v.id, "Vanilla", v.id, v.java, ProfileScanner.vanillaState(gameDir, v.id, v.java, javaOk)),
            InstalledVersions.fabricFor(gameDir, v.id, javaOk).let { f ->
                Profile("fabric-${v.id}", "${v.id} Fabric", "Fabric", f ?: v.id, v.java, if (f != null) InstallState.INSTALLED else InstallState.NOT_INSTALLED)
            },
        )
    }

    fun play(p: Profile = selected) {
        if (importStatus != null) { notice = "Importing a game — Play is back when it's done."; return }
        notice = when (p.state) {
            InstallState.INSTALLED -> { checkModsThenLaunch(); return }
            InstallState.INSTALLING -> "Still installing — hang on."
            InstallState.UNAVAILABLE -> "${p.loader} profiles are coming with the mods update."
            InstallState.NOT_INSTALLED -> { tab = Tab.GAMES; shownId = game.id; addGame(version); return }
        }
    }

    /** What the mod check found before Play: [moved] went to quarantine, [ask] waits for the player. */
    data class ModCheck(val moved: List<com.xenoorigin.xenion.mods.ModGuard.Checked>, val ask: List<com.xenoorigin.xenion.mods.ModGuard.Checked>)
    var modCheck by mutableStateOf<ModCheck?>(null)
        private set
    var checkingMods by mutableStateOf(false)
        private set

    /** Looks at the mods (Modrinth + ModScan) before the game starts; files matching known malware are moved out. */
    private fun checkModsThenLaunch() {
        if (checkingMods || launching) return
        if (game.kind == GameKind.VANILLA) { launching = true; return }
        checkingMods = true
        val dir = dataDir
        val md = Mods.dir(dir, version.id)
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val all = com.xenoorigin.xenion.mods.ModGuard.check(dir, md)
                    val moved = com.xenoorigin.xenion.mods.ModGuard.quarantineDangerous(dir, all)
                    ModCheck(moved, com.xenoorigin.xenion.mods.ModGuard.attention(dir, all) - moved.toSet())
                }.getOrNull()
            }
            checkingMods = false
            when {
                r == null -> { notice = "Couldn't check the mods this time."; launching = true }
                r.moved.isEmpty() && r.ask.isEmpty() -> launching = true
                else -> { if (r.moved.isNotEmpty()) modsRev++; modCheck = r }
            }
        }
    }

    /** The player keeps the flagged mods and plays (they're remembered and not asked about again). */
    fun modCheckKeep() {
        val c = modCheck ?: return
        val dir = dataDir
        modCheck = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) { c.ask.forEach { com.xenoorigin.xenion.mods.ModGuard.allow(dir, it.sha256) } }
            launching = true
        }
    }

    /** The player moves the flagged mods out (to quarantine) and plays without them. */
    fun modCheckMoveOut(play: Boolean) {
        val c = modCheck ?: return
        val dir = dataDir
        modCheck = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) { c.ask.forEach { com.xenoorigin.xenion.mods.ModGuard.quarantine(dir, it) } }
            modsRev++
            if (play) launching = true
        }
    }

    fun modCheckCancel() { modCheck = null }

    // Work that goes on by itself starts last: it may come back at once, and by then everything above has to be there.
    init {
        refreshCloud()
        me.did("regular", java.time.LocalDate.now().toString())
        me.did("explorer", settings.choice(Setting.WorldPlace))
        viewModelScope.launch {
            withContext(Dispatchers.IO) { splitSharedMods() }
            modsRev++
            if (game.kind != GameKind.VANILLA) mainFabric()?.let { if (it != selectedVersion) selectVersion(it) }
        }
    }

    companion object {
        /** The owned item ids the server gave last, comma-separated (shown while offline). */
        private const val OWNED_CACHE = "shop_owned_cache"
        private const val PLAYER_SENT = "profile_game_sent"
        /** เวอร์ชันที่ผู้ใช้ยืนยันว่าเล่นได้บนเครื่อง (ผ่าน launcher อื่น): Java 21, LWJGL 3.3.3 */
        /** The default version (1.21.11); see GameVersions for the others. */
        val M1_VERSION = GameVersions.DEFAULT.id
        fun mainKey(v: GameVersion) = "main:${v.id}"
        /** Servers asked at the same time when the Quick join sheet opens. */
        const val MAX_PINGS = 8
    }
}
