package com.xenoorigin.xenion.ui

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
import com.xenoorigin.xenion.quick.Worlds

enum class Tab { HOME, PROFILES, MODS, COSMETICS, FRIENDS, SKINS, STATS, SETTINGS, PROFILE }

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
        override fun put(key: String, value: String) { prefs.edit().putString(key, value).apply(); settingsRev++ }
    }))
    var settingsRev by mutableStateOf(0)
        private set

    // ---- which Minecraft: 1.21.11, or 26.3 while "Test versions" is on (see GameVersions) ----
    var testVersions by mutableStateOf(prefs.getString("test_versions", null) == "true")
        private set
    var version by mutableStateOf(GameVersions.pick(prefs.getString("selected_version", null), testVersions))
        private set
    /** The chosen version's game folder: worlds, options, mods, Aqualis settings. 1.21.11 keeps .minecraft. */
    val dataDir: File get() = GameVersions.dataDir(gameDir.parentFile ?: gameDir, version)

    fun switchTestVersions(on: Boolean) {
        testVersions = on
        prefs.edit().putString("test_versions", on.toString()).apply()
        if (!on && version.test) selectGame(GameVersions.DEFAULT)
        serverMode = ServerModes.pick(serverMode.id, on)
    }

    /** The Home mode: colours, hero and where Play goes (see [ServerModes]). */
    var serverMode by mutableStateOf(ServerModes.pick(prefs.getString(ServerModes.PREF, null), testVersions))
        private set

    fun selectMode(m: ServerMode) {
        serverMode = ServerModes.pick(m.id, testVersions)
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
    var bannerRev by mutableStateOf(0)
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

    fun installVersion(id: String) {
        if (installingId != null) return
        installingId = id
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
            val result = withContext(Dispatchers.IO) {
                fun free() = StatFs(files.path).availableBytes / 1_000_000
                val g = XenionCore.downloadGame(id, gameDir.absolutePath, free(), statusFile.absolutePath)
                if (!g.startsWith("OK:")) return@withContext g
                val major = g.substringAfterLast(':').toIntOrNull() ?: 21
                installJavaFor(major)?.let { return@withContext it }
                InstalledVersions.markInstalled(gameDir, id, major)
                "OK:$id"
            }
            poll.cancel()
            progress = null
            installingId = null
            installedRev++
            profiles = scanProfiles()
            notice = if (result.startsWith("OK:")) "$id is installed." else result.removePrefix("ERR:")
            if (result.startsWith("OK:")) selectVersion(id)
        }
    }

    /** ติดตั้ง Fabric ให้ vanilla `id` ที่ติดตั้งแล้ว (แถวของ id นั้นแสดงความคืบหน้า) แล้วเลือกเวอร์ชัน Fabric ให้เลย */
    fun installFabric(id: String) {
        if (installingId != null || !isInstalled(id)) return
        installingId = fabricKey(id)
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
            val result = withContext(Dispatchers.IO) {
                val free = StatFs(files.path).availableBytes / 1_000_000
                val r = XenionCore.installFabric(id, gameDir.absolutePath, free, statusFile.absolutePath)
                if (!r.startsWith("OK:")) return@withContext r
                val fid = r.removePrefix("OK:")
                if (!InstalledVersions.ensureClientJar(gameDir, fid)) return@withContext "ERR:Couldn't copy the game for Fabric. Check free space and try again."
                InstalledVersions.markInstalled(gameDir, fid, InstalledVersions.javaFor(gameDir, id) ?: 21)
                r
            }
            poll.cancel()
            progress = null
            installingId = null
            installedRev++
            profiles = scanProfiles()
            if (result.startsWith("OK:")) {
                val fid = result.removePrefix("OK:")
                selectVersion(fid)
                notice = "Fabric is installed for $id. Put mods in the Mods tab."
            } else notice = result.removePrefix("ERR:")
        }
    }

    // ---- เวอร์ชันหลัก: Fabric 1.21.11 (ตอนนี้ Aqualis รองรับเวอร์ชันเดียว) ----
    /** id ของ Fabric 1.21.11 ที่ติดตั้งแล้ว; null = ยังไม่ได้ติดตั้ง */
    fun mainFabric(v: GameVersion = version): String? = fabricFor(v.id)

    /** ติดตั้งในครั้งเดียว: เกม 1.21.11 (+ Java) ถ้ายังไม่มี แล้วต่อด้วย Fabric และเลือกให้เลย */
    fun installMain(v: GameVersion = version) {
        if (installingId != null) return
        installingId = mainKey(v)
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
            val result = withContext(Dispatchers.IO) {
                fun free() = StatFs(files.path).availableBytes / 1_000_000
                if (!isInstalled(v.id)) {
                    val g = XenionCore.downloadGame(v.id, gameDir.absolutePath, free(), statusFile.absolutePath)
                    if (!g.startsWith("OK:")) return@withContext g
                    val major = g.substringAfterLast(':').toIntOrNull() ?: v.java
                    installJavaFor(major)?.let { return@withContext it }
                    InstalledVersions.markInstalled(gameDir, v.id, major)
                }
                InstalledVersions.fabricFor(gameDir, v.id, javaOk)?.let { return@withContext "OK:$it" }
                statusFile.delete()
                val r = XenionCore.installFabric(v.id, gameDir.absolutePath, free(), statusFile.absolutePath)
                if (!r.startsWith("OK:")) return@withContext r
                val fid = r.removePrefix("OK:")
                if (!InstalledVersions.ensureClientJar(gameDir, fid)) return@withContext "ERR:Couldn't copy the game for Fabric. Check free space and try again."
                InstalledVersions.markInstalled(gameDir, fid, InstalledVersions.javaFor(gameDir, v.id) ?: v.java)
                r
            }
            poll.cancel()
            progress = null
            installingId = null
            installedRev++
            profiles = scanProfiles()
            if (result.startsWith("OK:")) {
                selectVersion(result.removePrefix("OK:"))
                notice = "Fabric ${v.id} is ready. Tap Play."
            } else notice = result.removePrefix("ERR:")
        }
    }

    // ---- โหลดม็อดจาก Modrinth ----
    /** เกมเวอร์ชันที่จะหาม็อดให้: Fabric ที่เลือกอยู่ ไม่งั้น Fabric ตัวใหม่สุดที่ลงไว้; null = ยังไม่มี Fabric */
    fun modGameVersion(): String? = if (mainFabric() != null) version.id else null

    var modQuery by mutableStateOf("")
    var modHits by mutableStateOf<List<ModHit>>(emptyList())
        private set
    var modSearching by mutableStateOf(false)
        private set
    var modError by mutableStateOf<String?>(null)
        private set
    /** ม็อดที่กำลังลง (project id หรือ "pack"); null = ว่าง */
    var modBusy by mutableStateOf<String?>(null)
        private set
    var modStatus by mutableStateOf("")
    var modsRev by mutableStateOf(0)
        private set
    /** bumped when the Client mods file changes from the app (Home's "On now" switches) */
    var clientRev by mutableStateOf(0)
    private var searchJob: kotlinx.coroutines.Job? = null

    /** The page of search results shown (0 = first) and how many pages the search has. */
    var modPage by mutableStateOf(0)
        private set
    var modPages by mutableStateOf(1)
        private set

    /** Searches again from page 1 (a new word, a new game), or shows another [page] of the same search. */
    fun searchMods(debounce: Boolean = false, page: Int = 0) {
        val gv = modGameVersion() ?: return
        val q = modQuery
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(400)
            modSearching = true; modError = null
            val r = withContext(Dispatchers.IO) {
                runCatching { Modrinth.get(Modrinth.searchUrl(q, gv, page = page)).let { Modrinth.parseSearch(it) to Modrinth.totalHits(it) } }
            }
            modSearching = false
            r.onSuccess { (hits, total) -> modHits = hits; modPage = page; modPages = Modrinth.pageCount(total) }
                .onFailure { modError = "Couldn't reach Modrinth. Check your internet and try again." }
        }
    }

    /** Texture packs, shaders and modpacks */
    val packs = PacksModel(viewModelScope, { dataDir }, app.cacheDir, { modGameVersion() }, { modsRev++ })

    /** Title of the modpack the game plays with now; null = the player's own mods. */
    fun activeModpackTitle(): String? {
        modsRev.let { }
        val gv = modGameVersion() ?: return null
        val key = ModSets.activeKey(dataDir, gv)
        if (key == gv) return null
        return Packs.modpacks(dataDir).firstOrNull { it.key == key }?.title ?: "a modpack"
    }

    // ---- which game and mod set the Mods page works on (Play uses the same) ----
    private val gameHome: File get() = gameDir.parentFile ?: gameDir

    /** Every Fabric game the player has, each with "My mods" and its modpacks. */
    fun modTargets(): List<ModTarget> {
        modsRev.let { }
        val games = GameVersions.offered(testVersions).filter { mainFabric(it) != null }.map { it.id to GameVersions.dataDir(gameHome, it) }
        return ModTargets.list(games)
    }

    fun currentModTarget(): ModTarget? {
        modsRev.let { }
        val gv = modGameVersion() ?: return null
        return ModTargets.current(modTargets(), gv, ModSets.activeKey(dataDir, gv))
    }

    /** Switches the Mods page, and the game Play opens, to [t]. Not while the game is starting or installing. */
    fun pickModTarget(t: ModTarget) {
        if (launching || installingId != null) { notice = "Wait until the game has started or finished installing."; return }
        val game = GameVersions.offered(testVersions).firstOrNull { it.id == t.gameVersion } ?: return
        val switchingGame = game != version
        if (switchingGame) selectGame(game)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { ModSets.setActive(dataDir, t.gameVersion, t.key) }
            modsRev++
            packs.rev++
            if (switchingGame) searchMods()
        }
    }

    // ---- import a game from another launcher (folder, .zip or .mrpack) ----
    /** "Importing 12 of 340…" while an import runs; Play waits. null = not importing. */
    // ---- Aqua Coins. The server is the authority: the balance is never kept on the phone.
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

    /** Buy an item from today's lineup. The wings also go on right away. */
    fun buyItem(id: String) {
        if (id == com.xenoorigin.xenion.engine.WingsGate.ITEM) { buyWings(); return }
        if (buying || id in ownedItems) return
        buying = true
        viewModelScope.launch {
            val (r, balance) = withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.buy(files, id) }
            buying = false
            when (r) {
                com.xenoorigin.xenion.engine.AquaCoins.Buy.OK, com.xenoorigin.xenion.engine.AquaCoins.Buy.OWNED -> {
                    withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }?.let { wallet = it; rememberOwned(it) }
                        ?: wallet?.let { wallet = it.copy(balance = balance ?: it.balance, owned = it.owned + id) }
                    notice = "It's yours."
                }
                com.xenoorigin.xenion.engine.AquaCoins.Buy.TOO_POOR -> { balance?.let { b -> wallet?.let { wallet = it.copy(balance = b) } }; notice = "Not enough Aqua Coins yet. Play a little more and come back." }
                com.xenoorigin.xenion.engine.AquaCoins.Buy.NOT_TODAY -> notice = "That isn't on sale right now."
                com.xenoorigin.xenion.engine.AquaCoins.Buy.OFFLINE -> notice = "Couldn't reach Aqualis. Check your connection and try again."
                com.xenoorigin.xenion.engine.AquaCoins.Buy.REFUSED -> notice = "Aqualis said no. Try again in a minute."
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
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.lineup() }?.let { offers = it }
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
                com.xenoorigin.xenion.engine.AquaCoins.Redeem.OFFLINE -> notice = "Couldn't reach Aqualis. Check your connection and try again."
                com.xenoorigin.xenion.engine.AquaCoins.Redeem.REFUSED -> notice = "Aqualis said no. Try again in a minute."
            }
        }
    }

    /** Gloves on or off: the pick is kept here; the game gets them only while you own them. */
    fun setGloves(on: Boolean) {
        prefs.edit().putString(com.xenoorigin.xenion.engine.GlovesGate.CHOICE, if (on) "1" else "0").apply()
        viewModelScope.launch { syncGloves() }
    }

    // ---- the vampire wings: bought once with Aqua Coins, owned on the server ----
    val wingsOwned: Boolean get() = wallet?.owned?.contains(com.xenoorigin.xenion.engine.WingsGate.ITEM) == true
    /** Today's price, or null when the Shop isn't selling them (or hasn't loaded). */
    val wingsOffer: com.xenoorigin.xenion.engine.AquaCoins.Offer? get() = offers.firstOrNull { it.item == com.xenoorigin.xenion.engine.WingsGate.ITEM }
    var buying by mutableStateOf(false)
        private set

    fun buyWings() {
        if (buying || wingsOwned) return
        buying = true
        viewModelScope.launch {
            val (r, balance) = withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.buy(files, com.xenoorigin.xenion.engine.WingsGate.ITEM) }
            buying = false
            when (r) {
                com.xenoorigin.xenion.engine.AquaCoins.Buy.OK, com.xenoorigin.xenion.engine.AquaCoins.Buy.OWNED -> {
                    withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }?.let { wallet = it; rememberOwned(it) }
                        ?: wallet?.let { wallet = it.copy(balance = balance ?: it.balance, owned = it.owned + com.xenoorigin.xenion.engine.WingsGate.ITEM) }
                    prefs.edit().putString(com.xenoorigin.xenion.engine.WingsGate.CHOICE, "1").apply()
                    syncGloves()
                    notice = "The vampire wings are yours. You're wearing them now."
                }
                com.xenoorigin.xenion.engine.AquaCoins.Buy.TOO_POOR -> { balance?.let { b -> wallet?.let { wallet = it.copy(balance = b) } }; notice = "Not enough Aqua Coins yet. Play a little more and come back." }
                com.xenoorigin.xenion.engine.AquaCoins.Buy.NOT_TODAY -> notice = "The vampire wings aren't on sale right now."
                com.xenoorigin.xenion.engine.AquaCoins.Buy.OFFLINE -> notice = "Couldn't reach Aqualis. Check your connection and try again."
                com.xenoorigin.xenion.engine.AquaCoins.Buy.REFUSED -> notice = "Aqualis said no. Try again in a minute."
            }
        }
    }

    /** Wings on or off: the pick is kept here; the game gets them only while you own them. */
    fun setWings(on: Boolean) {
        prefs.edit().putString(com.xenoorigin.xenion.engine.WingsGate.CHOICE, if (on) "1" else "0").apply()
        viewModelScope.launch { syncGloves() }
    }

    /** Writes the game's gloves and wings from the picks and what the server said ([wallet]; unknown = the last yes). */
    private suspend fun syncGloves() {
        val owned = wallet?.owned
        withContext(Dispatchers.IO) {
            com.xenoorigin.xenion.engine.GlovesGate.sync(prefs, dataDir, owned?.contains(com.xenoorigin.xenion.engine.GlovesGate.ITEM))
            com.xenoorigin.xenion.engine.WingsGate.sync(prefs, dataDir, owned?.contains(com.xenoorigin.xenion.engine.WingsGate.ITEM))
        }
        capeRev++
    }

    /** After "Delete my data": forget the wallet shown here. */
    fun forgetWallet() {
        wallet = null; shopState = ShopState.IDLE
        prefs.edit().remove(OWNED_CACHE).apply()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                com.xenoorigin.xenion.engine.GlovesGate.sync(prefs, dataDir, false)
                com.xenoorigin.xenion.engine.WingsGate.sync(prefs, dataDir, false)
            }
            capeRev++
        }
    }

    /** Fresh balance (after a game, or at start) for players who already have a wallet. */
    fun refreshWallet() {
        if (shopPreview) return
        if (!com.xenoorigin.xenion.engine.AquaCoins.configured || !com.xenoorigin.xenion.engine.AquaCoins.hasWallet(files)) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.open(files) }?.let { wallet = it; syncGloves() }
        }
    }

    // ---- Aqualis account (optional): the coins, items, profile and friends follow it ----
    /** The signed-in Aqualis account, or null (never in the test app). */
    var account by mutableStateOf<com.xenoorigin.xenion.cloud.Session?>(null)
        private set
    var profile by mutableStateOf<com.xenoorigin.xenion.cloud.MyProfile?>(null)
        private set
    /** The sign-in sheet is open. */
    var signInOpen by mutableStateOf(false)
    /** Bumped when your profile banner picture changes, so it is fetched again. */
    var profileBannerRev by mutableStateOf(0)
    val cloudOn: Boolean get() = com.xenoorigin.xenion.cloud.Cloud.enabled

    init { refreshCloud() }

    /** Reads the account (brought back from this phone's saved session) and its profile. */
    fun refreshCloud() {
        if (!cloudOn) return
        viewModelScope.launch {
            val s = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cloud.current(files) }
            account = s
            profile = if (s != null) withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.me(files) } else null
        }
    }

    /**
     * Just signed in: moves this phone's coins and items into the account, loads the account's wallet
     * and profile, and gives the profile your Minecraft name if it has none yet (when that name is free).
     */
    fun afterSignIn() {
        signInOpen = false
        viewModelScope.launch {
            val linked = withContext(Dispatchers.IO) { com.xenoorigin.xenion.engine.AquaCoins.linkAfterSignIn(files) }
            account = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cloud.current(files) }
            wallet = null; shopState = ShopState.IDLE
            refreshWallet()
            var p = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.me(files) }
            val mc = accounts.activeAccount?.name
            if (p != null && p.name == null && mc != null && com.xenoorigin.xenion.cloud.Profiles.validName(mc)) {
                val r = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.update(files, mc, p.banner, p.showActivity) }
                if (r == "ok") p = p.copy(name = mc)
            }
            profile = p
            notice = when (linked) {
                "merged" -> "Signed in. This phone's coins and items were added to your account."
                "linked" -> "Signed in. Your coins and items are saved to your account now."
                else -> "Signed in."
            }
        }
    }

    fun saveProfile(name: String, banner: String, show: Boolean, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Profiles.update(files, name, banner, show) }
            if (r == "ok") profile = profile?.copy(name = name, banner = banner, showActivity = show)
            onDone(com.xenoorigin.xenion.cloud.Profiles.message(r))
        }
    }

    /** Uploads a picked picture as your banner and switches the banner to it. */
    fun uploadBanner(uri: android.net.Uri, onDone: (String?) -> Unit) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    app.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
                    val sample = BannerArt.sampleSize(opts.outWidth, opts.outHeight, 2400)
                    val bmp = app.contentResolver.openInputStream(uri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                    } ?: return@runCatching false
                    com.xenoorigin.xenion.cloud.Profiles.uploadBanner(files, bmp)
                }.getOrDefault(false)
            }
            if (!ok) { onDone("Couldn't upload that picture. Check your connection and try again."); return@launch }
            account?.let { com.xenoorigin.xenion.cloud.Profiles.forgetCachedBanner(app.cacheDir, it.userId) }
            profileBannerRev++
            val p = profile
            if (p?.name != null) saveProfile(p.name, com.xenoorigin.xenion.cloud.Profiles.CUSTOM, p.showActivity, onDone) else onDone(null)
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
            if (ok == null) notice = "Couldn't reach Aqualis. Check your connection."
            loadFriends()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { com.xenoorigin.xenion.cloud.Cloud.signOut(files) }
            account = null; profile = null; friends = null
            wallet = null; shopState = ShopState.IDLE
            prefs.edit().remove(OWNED_CACHE).apply()
            refreshWallet()
            notice = "Signed out. Your coins and items stay in your account."
        }
    }

    var importStatus by mutableStateOf<String?>(null)
        private set

    /** Imports a picked folder ([tree] = true) or a .zip / .mrpack file as its own mod set. */
    fun importGame(uri: android.net.Uri, tree: Boolean) {
        if (importStatus != null || launching || installingId != null) return
        importStatus = "Reading…"
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { doImport(uri, tree) } }
            importStatus = null
            r.onSuccess { (game, msg) -> if (game != version) selectGame(game); notice = msg }
                .onFailure { e -> notice = (e as? GameImport.ImportError)?.message ?: "Couldn't import that: ${e.message ?: "unknown error"}" }
            modsRev++; packs.rev++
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

    private fun launcherValues(): Map<String, String> = Setting.all.filter { settings.has(it) }.associate { s ->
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
                if (launcher) p.files[SettingsBundle.LAUNCHER]?.let { b ->
                    for ((k, v) in SettingsBundle.parseLauncher(String(b))) when (val s = Setting.all.first { it.key == k }) {
                        is Setting.Toggle -> settings.set(s, v.toBoolean())
                        is Setting.Slider -> settings.set(s, v.toInt())
                        is Setting.Choice -> settings.set(s, v)
                    }
                }
                notice = "Imported settings are in. Your old ones are saved in a backup."
            }.onFailure { notice = "Couldn't use the imported settings: ${it.message ?: "unknown error"}" }
        }
    }

    private fun post(s: String) { viewModelScope.launch { importStatus = s } }

    private fun doImport(uri: android.net.Uri, tree: Boolean): Pair<GameVersion, String> {
        val cr = getApplication<Application>().contentResolver
        val stage = File(getApplication<Application>().cacheDir, "import").apply { deleteRecursively(); mkdirs() }
        try {
            val supported = GameVersions.offered(testVersions).map { it.id }
            val src: ImportSource
            val name: String
            if (tree) {
                src = SafSource.root(cr, uri); name = src.name
            } else {
                val display = cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "game.zip"
                name = display.substringBeforeLast('.')
                val file = File(stage, "picked.zip")
                post("Copying ${display}…")
                (cr.openInputStream(uri) ?: throw GameImport.ImportError("Couldn't open $display")).use { i -> file.outputStream().use { o -> i.copyTo(o) } }
                val kind = runCatching { GameImport.zipKind(file) }.getOrElse { throw GameImport.ImportError("$display isn't a .zip or .mrpack Aqualis can read.") }
                when (kind) {
                    GameImport.ZipKind.CURSEFORGE -> throw GameImport.ImportError("That's a CurseForge pack, which Aqualis can't install. Pick the game folder, or a Modrinth .mrpack.")
                    GameImport.ZipKind.MRPACK -> return importMrpack(file, supported)
                    GameImport.ZipKind.GAME -> {}
                }
                post("Unpacking ${display}…")
                GameImport.unzip(file, File(stage, "unzipped"))
                file.delete()
                src = FileSource(File(stage, "unzipped"))
            }
            val root = GameImport.findGameRoot(src) ?: throw GameImport.ImportError("Couldn't find a Minecraft game in there. Pick the folder that has mods or saves inside.")
            post("Reading mods…")
            val staged = File(stage, "mods")
            val modCount = GameImport.stageMods(root, staged)
            val gv = GameImport.versionFromInstalls(root, supported)
                ?: GameImport.versionFromMods(staged.listFiles()?.toList().orEmpty(), supported)
                ?: throw GameImport.ImportError("That game isn't Minecraft ${supported.joinToString(" or ")} with Fabric, so Aqualis can't play it.")
            val game = GameVersions.offered(testVersions).first { it.id == gv }
            if (mainFabric(game) == null) throw GameImport.ImportError("Install Fabric $gv first (Versions page), then import again.")
            val dir = GameVersions.dataDir(gameHome, game)
            val key = freeKey(dir, gv, "import-$name")
            val modsDir = ModSets.dirFor(dir, key)
            try {
                modsDir.mkdirs()
                staged.listFiles()?.forEach { j -> if (!j.renameTo(File(modsDir, j.name))) { j.copyTo(File(modsDir, j.name), true); j.delete() } }
                val total = GameImport.countFiles(root)
                val copied = GameImport.copyGame(root, dir) { n -> if (n % 20 == 0 || n == total) post("Importing $n of $total") }
                val title = name.take(40).ifBlank { "Imported game" }
                Packs.putModpack(dir, Packs.Modpack(key, title, null, "import"))
                ModSets.setActive(dir, gv, key)
                // settings from an Aqualis export wait for the player to choose which to use
                val bundle = SettingsBundle.read(root)
                if (bundle.isNotEmpty()) viewModelScope.launch { pendingSettings = PendingSettings(game, bundle) }
                val w = copied.worlds.size
                return game to "$title is in as its own mod set for $gv: $modCount mod${if (modCount == 1) "" else "s"}" +
                    (if (w > 0) ", $w world${if (w == 1) "" else "s"}" else "") + ". Change it any time from the Mods page."
            } catch (e: Exception) {
                ModSets.parked(dir, key).deleteRecursively()
                throw e
            }
        } finally { stage.deleteRecursively() }
    }

    /** A local .mrpack: every file is downloaded from Modrinth and must match its SHA-512, or nothing is switched on. */
    private fun importMrpack(file: File, supported: List<String>): Pair<GameVersion, String> {
        val idx = java.util.zip.ZipFile(file).use { z ->
            val e = z.getEntry("modrinth.index.json")
            if (e.size > 8_000_000) throw GameImport.ImportError("The modpack index is too big")
            Packs.parseIndex(z.getInputStream(e).bufferedReader().use { it.readText() })
        }
        val gv = idx.minecraft?.takeIf { it in supported } ?: throw GameImport.ImportError("This modpack is for Minecraft ${idx.minecraft ?: "an unknown version"}; Aqualis plays ${supported.joinToString(" or ")}.")
        val game = GameVersions.offered(testVersions).first { it.id == gv }
        if (mainFabric(game) == null) throw GameImport.ImportError("Install Fabric $gv first (Versions page), then import again.")
        val dir = GameVersions.dataDir(gameHome, game)
        val title = idx.name.take(40).ifBlank { "Modpack" }
        val key = freeKey(dir, gv, title)
        try {
            Packs.installMrpack(file, dir, ModSets.dirFor(dir, key), gv, download = { urls, sha, dest ->
                var last: Exception? = null
                for (u in urls) { try { Modrinth.downloadTo(u, sha, dest); return@installMrpack } catch (e: Exception) { last = e } }
                throw last ?: IllegalStateException("Couldn't download ${dest.name}")
            }, onStep = { post(it) })
        } catch (e: Exception) {
            ModSets.parked(dir, key).deleteRecursively()
            throw GameImport.ImportError("The modpack didn't install, so nothing changed: ${e.message}")
        }
        Packs.putModpack(dir, Packs.Modpack(key, title, null, "import"))
        ModSets.setActive(dir, gv, key)
        return game to "$title is installed as its own mod set for $gv. Change it any time from the Mods page."
    }

    /** A mod set key for [name] that no set in [dir] uses yet. */
    private fun freeKey(dir: File, gv: String, name: String): String {
        val used = Packs.modpacks(dir).map { it.key }.toSet()
        val n = name.take(40) // room for "-2", "-3"… within the key's length limit
        val base = Packs.setKey(gv, n)
        var k = base; var i = 2
        while (k in used || ModSets.parked(dir, k).exists()) k = Packs.setKey(gv, "$n-${i++}")
        return k
    }

    /** โฟลเดอร์ม็อดของเวอร์ชันที่หน้า Mods กำลังจัดการ; null = ยังไม่มี Fabric */
    fun modsDir(): File? = modGameVersion()?.let { Mods.dir(dataDir, it) }

    fun isModInstalled(projectId: String): Boolean { modsRev.let { }; return modsDir()?.let { ModIndex(it).isInstalled(projectId) } ?: false }

    /** แยกโฟลเดอร์ mods แบบเก่า (ทุกเวอร์ชันใช้ร่วมกัน) ให้เป็นชุดของแต่ละเวอร์ชัน — ทำครั้งเดียว */
    private fun splitSharedMods() {
        val fabric = InstalledVersions.list(gameDir, javaOk).filter { VersionLabel.isFabric(it) }.map { VersionLabel.gameVersion(it) }
        val preferred = if (VersionLabel.isFabric(selectedVersion)) VersionLabel.gameVersion(selectedVersion) else null
        runCatching { ModSets.migrate(dataDir, fabric, preferred) }
    }

    init {
        runCatching { tuneForPhone() } // fills memory and resolution on the very first run only
        viewModelScope.launch {
            withContext(Dispatchers.IO) { splitSharedMods() }
            modsRev++
            mainFabric()?.let { if (it != selectedVersion) selectVersion(it) }
        }
    }

    // ---- แผง Info ของม็อด: ข้อมูล + เลือกเวอร์ชันที่จะลง ----
    var modSheet by mutableStateOf<ModHit?>(null)
        private set
    var sheetVersions by mutableStateOf<List<ModVersion>?>(null)
        private set
    var sheetError by mutableStateOf<String?>(null)
        private set
    private var sheetJob: kotlinx.coroutines.Job? = null

    fun openMod(hit: ModHit) {
        val gv = modGameVersion() ?: version.id
        modSheet = hit; sheetVersions = null; sheetError = null
        sheetJob?.cancel()
        sheetJob = viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Modrinth.parseVersions(Modrinth.get(Modrinth.versionsUrl(hit.id, gv))) } }
            r.onSuccess { sheetVersions = it }.onFailure { sheetError = "Couldn't load versions from Modrinth. Check your internet." }
        }
    }

    /** Info ของม็อดที่ลงไว้แล้ว (รู้แค่ project id): ดึงข้อมูลจาก Modrinth ก่อน */
    fun openInstalledMod(projectId: String, title: String, iconUrl: String?) {
        openMod(ModHit(projectId, "", title, "", "", 0, iconUrl))
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Modrinth.parseProject(Modrinth.get(Modrinth.projectUrl(projectId))) } }
            r.onSuccess { if (modSheet?.id == projectId) modSheet = it }
        }
    }

    fun closeMod() { sheetJob?.cancel(); modSheet = null; sheetVersions = null; sheetError = null }

    /** ชื่อไฟล์ของม็อดนี้ที่ลงไว้ (ใช้บอกว่าเวอร์ชันไหนคือตัวที่ลงอยู่) */
    fun installedFile(projectId: String): String? { modsRev.let { }; return modsDir()?.let { ModIndex(it).filenameOf(projectId) } }

    /** ลงม็อด (และตัวที่ต้องใช้) ให้เกมเวอร์ชันของ Fabric */
    fun installMods(projects: List<String>, key: String, label: String, pinned: ModVersion? = null, meta: ModHit? = null) {
        val gv = modGameVersion() ?: return
        if (modBusy != null) return
        modBusy = key; modStatus = "Getting $label…"
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = Mods.dir(dataDir, gv)
                    ModInstaller.install(projects, gv, dir, onStep = { step -> viewModelScope.launch { modStatus = step } }, pinned = pinned)
                        .also { meta?.let { m -> ModIndex(dir).putMeta(m.id, m.title, m.iconUrl) } }
                }
            }
            modBusy = null; modsRev++
            // ม็อดทำงานเฉพาะตอนเล่นเวอร์ชัน Fabric: ถ้าเลือก vanilla อยู่ ให้สลับไป Fabric ของเกมเวอร์ชันเดียวกัน
            if (r.isSuccess && !VersionLabel.isFabric(selectedVersion)) fabricFor(gv)?.let { selectVersion(it) }
            modStatus = r.fold(
                onSuccess = { res ->
                    when {
                        res.added.isEmpty() -> "$label is already installed."
                        res.added.size == 1 -> "Installed ${res.added[0]}."
                        else -> "Installed ${res.added.size} mods: ${res.added.joinToString(", ")}."
                    }
                },
                onFailure = { "Couldn't install $label: ${it.message ?: "network error"}" },
            )
        }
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
        if (acc == null) { launchError = "Add an account first (Accounts → Offline)."; return }
        launchError = null
        launchStatus = "Getting ready…"
        val low = settings.bool(Setting.LowMemory)
        val mem = settings.int(Setting.JavaMemory).coerceIn(Setting.javaMemoryRange(totalRamMb)).let { if (low) LowMemory.memory(it) else it }
        val engine = EngineSettings(mem, settings.int(Setting.ResolutionScale), settings.choice(Setting.Renderer), steadyClocks = DeviceProfile.steadyClocks(tier), fullScreen = settings.bool(Setting.FullScreen))
        viewModelScope.launch {
            val err = withContext(Dispatchers.IO) {
                val player = playerFor(acc) ?: return@withContext "Couldn't sign in to Microsoft again. Sign in once more in Accounts."
                splitSharedMods()
                // a version's own folder (26.3…) gets the player's settings and this phone's tuning on its first start
                if (dataDir != gameDir) runCatching { VersionSetup.seed(dataDir, gameDir, DeviceProfile.options(tier)) }
                if (settings.int(Setting.PerfTuned) < DeviceProfile.VERSION) {
                    // first start on this phone: view distance and the like come down to what it can draw (numbers only go lower)
                    runCatching { LowMemory.apply(dataDir, DeviceProfile.options(tier)) }
                    settings.set(Setting.PerfTuned, DeviceProfile.VERSION)
                }
                if (low) runCatching { LowMemory.apply(dataDir) }
                // lighter phones get the FPS pack (from Modrinth) before their first Fabric start
                val gv = modGameVersion()
                if (gv != null && Modrinth.autoAddFpsPack(tier, settings.int(Setting.FpsPackAdded), VersionLabel.isFabric(p.versionId))) {
                    withContext(Dispatchers.Main) { launchStatus = "Adding the FPS pack…" }
                    val ok = runCatching { ModInstaller.install(Modrinth.FPS_PACK, gv, Mods.dir(dataDir, gv), onStep = { }) }.isSuccess
                    if (ok) { settings.set(Setting.FpsPackAdded, Modrinth.FPS_PACK_VERSION); withContext(Dispatchers.Main) { modsRev++ } }
                }
                // where to go: the pick, checked against the folder as it is right now (a deleted world = main menu)
                val picked = if (quickTarget == QuickTarget.MainMenu) QuickTarget.MainMenu else runCatching {
                    QuickTargets.resolve(quickTarget, Worlds.list(dataDir), (ServerList.read(dataDir) as? ServerRead.Ok)?.servers.orEmpty()).target
                }.getOrDefault(QuickTarget.MainMenu)
                val (joinServer, joinWorld) = QuickTargets.extras(serverMode, picked)
                if (ServerModes.joinAddress(serverMode) == null && picked != QuickTarget.MainMenu) withContext(Dispatchers.Main) { recordRecent(picked) }
                GameBridge.launch(activity, p.versionId, p.javaMajor, player, engine, joinAddress = joinServer, joinWorld = joinWorld, onModsChecked = { r ->
                    if (r.turnedOff.isNotEmpty()) viewModelScope.launch {
                        notice = "Turned off ${r.turnedOff.size} mod${if (r.turnedOff.size > 1) "s" else ""} made for another game version: ${r.turnedOff.joinToString(", ")}"
                        modsRev++
                    }
                }) { launchStatus = it }
            }
            if (err == null) {
                launchStatus = "Minecraft is starting…"
                if (!settings.bool(Setting.KeepOpen)) activity.finish()
            } else {
                launchError = err
            }
            launchStatus = null
        }
    }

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
            notice = "Microsoft sign-in is waiting for Aqualis's Azure client ID and Mojang's approval."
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
    var selectedId by mutableStateOf(profiles.first().id)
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
            updateStatus = "Allow Aqualis to install apps, then tap Update again."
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

    /** The version to play: Fabric for the chosen game version (not installed yet = Play becomes Install). */
    val selected: Profile get() = profileFor(version)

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

    private fun setState(id: String, s: InstallState) {
        profiles = profiles.map { if (it.id == id) it.copy(state = s) else it }
    }

    fun play(p: Profile = selected) {
        if (importStatus != null) { notice = "Importing a game — Play is back when it's done."; return }
        notice = when (p.state) {
            InstallState.INSTALLED -> { checkModsThenLaunch(); return }
            InstallState.INSTALLING -> "Still installing — hang on."
            InstallState.UNAVAILABLE -> "${p.loader} profiles are coming with the mods update."
            InstallState.NOT_INSTALLED -> { installMain(); return }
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

    fun install(p: Profile) {
        if (installing || p.state != InstallState.NOT_INSTALLED) return
        setState(p.id, InstallState.INSTALLING)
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
            val result = withContext(Dispatchers.IO) {
                fun free() = StatFs(files.path).availableBytes / 1_000_000
                val g = XenionCore.downloadGame(p.versionId, gameDir.absolutePath, free(), statusFile.absolutePath)
                if (!g.startsWith("OK:")) return@withContext g
                val major = g.substringAfterLast(':').toIntOrNull() ?: p.javaMajor
                installJavaFor(major)?.let { return@withContext it }
                InstalledVersions.markInstalled(gameDir, p.versionId, major)
                "OK:${p.versionId}"
            }
            poll.cancel()
            progress = null
            profiles = scanProfiles()
            notice = if (result.startsWith("OK:")) "${p.title} is installed." else result.removePrefix("ERR:")
        }
    }

    companion object {
        /** The owned item ids the server gave last, comma-separated (shown while offline). */
        private const val OWNED_CACHE = "shop_owned_cache"
        /** เวอร์ชันที่ผู้ใช้ยืนยันว่าเล่นได้บนเครื่อง (ผ่าน launcher อื่น): Java 21, LWJGL 3.3.3 */
        /** The default version (1.21.11); see GameVersions for the others. */
        val M1_VERSION = GameVersions.DEFAULT.id
        fun mainKey(v: GameVersion) = "main:${v.id}"
        /** Servers asked at the same time when the Quick join sheet opens. */
        const val MAX_PINGS = 8
    }
}
