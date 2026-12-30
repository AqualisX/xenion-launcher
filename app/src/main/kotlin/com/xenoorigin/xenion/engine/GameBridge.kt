package com.xenoorigin.xenion.engine

import android.app.Activity
import android.content.Context
import android.content.Intent
import net.kdt.pojavlaunch.MainActivity as EngineActivity
import net.kdt.pojavlaunch.PojavProfile
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.multirt.MultiRTUtils
import net.kdt.pojavlaunch.prefs.LauncherPreferences
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper
import net.kdt.pojavlaunch.tasks.AsyncAssetManager
import net.kdt.pojavlaunch.value.MinecraftAccount
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Who plays: what the engine needs to know about the signed-in player. */
data class Player(val name: String, val uuid: String, val accessToken: String?, val microsoft: Boolean, val skinHash: String? = null)

/** Xenion settings handed to the engine. renderer: Xenion's choice label ("Auto" lets the engine pick). */
data class EngineSettings(val memoryMb: Int, val resolutionPercent: Int, val renderer: String, val steadyClocks: Boolean? = null, val fullScreen: Boolean = true)

/**
 * Hands a downloaded version to the game engine (Amethyst, LGPLv3) and opens its game screen.
 * Xenion downloads the game files itself; this writes the account and profile the engine
 * reads, makes sure a Java runtime is installed, unpacks the engine's own components and
 * then starts the engine's game activity in its own process.
 */
object GameBridge {
    /** Fixed key of Xenion's profile inside the engine's launcher_profiles.json (must be a UUID). */
    private const val PROFILE_KEY = "6f3c1a9e-58d2-4b7a-9e41-0c5e7d1a2b3f"

    /** Where the engine looks for versions, libraries and assets (.minecraft). */
    fun gameDir(ctx: Context): File {
        ensureConstants(ctx)
        return File(Tools.DIR_GAME_NEW)
    }

    /** Button layout the game will use (file name), or null for Fenix's default. */
    fun currentControls(ctx: Context): String? {
        ensureConstants(ctx)
        val path = LauncherPreferences.DEFAULT_PREF?.getString("defaultCtrl", null) ?: return null
        return File(path).takeIf { it.isFile && it.absolutePath != File(Tools.CTRLDEF_FILE).absolutePath }?.name
    }

    /** Back to the Fenix default layout. */
    fun resetControls(ctx: Context) {
        ensureConstants(ctx)
        LauncherPreferences.DEFAULT_PREF?.edit()?.putString("defaultCtrl", Tools.CTRLDEF_FILE)?.apply()
        LauncherPreferences.PREF_DEFAULTCTRL_PATH = Tools.CTRLDEF_FILE
    }

    /**
     * Imports a button layout from another launcher (see [ControlImport]), saves it in the engine's
     * controlmap folder and makes it the one the game uses. Background thread only.
     */
    fun importControls(ctx: Context, text: String, fileName: String): ControlImport.Result {
        ensureConstants(ctx)
        val bounds = ctx.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds
        val density = ctx.resources.displayMetrics.density
        val screen = ControlImport.Screen(maxOf(bounds.width(), bounds.height()) / density, minOf(bounds.width(), bounds.height()) / density)
        val r = ControlImport.convert(text, fileName, screen)
        val dir = File(Tools.CTRLMAP_PATH).apply { mkdirs() }
        val base = ControlImport.fileName(r.name).removeSuffix(".json")
        var f = File(dir, "$base.json")
        var n = 2
        while (f.exists()) f = File(dir, "$base-${n++}.json")
        val tmp = File(dir, f.name + ".part")
        tmp.writeText(r.json)
        if (!tmp.renameTo(f)) { tmp.delete(); throw IllegalStateException("Couldn't save the layout") }
        LauncherPreferences.DEFAULT_PREF?.edit()?.putString("defaultCtrl", f.absolutePath)?.apply()
        LauncherPreferences.PREF_DEFAULTCTRL_PATH = f.absolutePath
        return r.copy(name = f.name)
    }

    /** The button layout the game uses and the button look, for an exported game. Background thread. */
    fun exportControls(ctx: Context): Map<String, ByteArray> {
        ensureConstants(ctx)
        val out = linkedMapOf<String, ByteArray>()
        val path = LauncherPreferences.DEFAULT_PREF?.getString("defaultCtrl", null) ?: Tools.CTRLDEF_FILE
        File(path).takeIf { it.isFile && it.length() < (2 shl 20) }?.let { out[com.xenoorigin.xenion.ui.SettingsBundle.LAYOUT] = it.readBytes() }
        val p = LauncherPreferences.DEFAULT_PREF
        if (p != null) {
            val style = org.json.JSONObject()
            p.getString(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_STYLE, null)?.let { style.put("style", it) }
            if (p.contains(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_COLOR)) style.put("color", p.getInt(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_COLOR, 0))
            if (p.contains(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_OPACITY)) style.put("opacity", p.getInt(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_OPACITY, 85))
            if (p.contains(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_ROUND)) style.put("round", p.getInt(net.kdt.pojavlaunch.customcontrols.AqualisStyle.KEY_ROUND, -1))
            if (style.length() > 0) out[com.xenoorigin.xenion.ui.SettingsBundle.STYLE] = style.toString().toByteArray()
        }
        return out
    }

    /**
     * Puts in a button layout and look from an imported game: the layout is checked like any
     * imported layout (see [importControls]) and becomes the one the game uses. Background thread.
     */
    fun applyControls(ctx: Context, layout: ByteArray?, style: ByteArray?) {
        ensureConstants(ctx)
        if (layout != null) importControls(ctx, String(layout), "Imported layout.json")
        if (style != null) {
            val o = runCatching { org.json.JSONObject(String(style)) }.getOrNull() ?: return
            val known = setOf(net.kdt.pojavlaunch.customcontrols.AqualisStyle.GLASS, net.kdt.pojavlaunch.customcontrols.AqualisStyle.SOLID,
                net.kdt.pojavlaunch.customcontrols.AqualisStyle.OUTLINE, net.kdt.pojavlaunch.customcontrols.AqualisStyle.BLOCKY,
                net.kdt.pojavlaunch.customcontrols.AqualisStyle.LAYOUT)
            net.kdt.pojavlaunch.customcontrols.AqualisStyle.load()
            val st = o.optString("style").takeIf { it in known } ?: net.kdt.pojavlaunch.customcontrols.AqualisStyle.style
            val color = if (o.has("color")) o.optInt("color") or (0xFF shl 24) else net.kdt.pojavlaunch.customcontrols.AqualisStyle.color
            net.kdt.pojavlaunch.customcontrols.AqualisStyle.save(st, color,
                o.optInt("opacity", net.kdt.pojavlaunch.customcontrols.AqualisStyle.opacity), o.optInt("round", net.kdt.pojavlaunch.customcontrols.AqualisStyle.round))
        }
    }

    /** What the loading scene in the game's screen says is being opened. */
    const val EXTRA_TITLE = "fenix_loading"

    private fun ensureConstants(ctx: Context) {
        if (Tools.DIR_GAME_NEW == null || LauncherPreferences.DEFAULT_PREF == null) LauncherPreferences.loadPreferences(ctx.applicationContext)
        Tools.switchDemo(false)
    }

    /**
     * Runs on a background thread. Returns null when the game screen was started,
     * or a short English message saying what went wrong. [title] is shown while it loads; the game screen
     * isn't opened before [notBefore] (uptime), so the camera has arrived at the meteor.
     */
    fun launch(
        activity: Activity, versionId: String, javaMajor: Int, player: Player, settings: EngineSettings,
        joinAddress: String? = null,
        joinWorld: String? = null,
        scene: MenuScene.Look? = null,
        title: String = "", notBefore: Long = 0L,
        onModsChecked: (com.xenoorigin.xenion.ui.ModCompat.Reconcile) -> Unit = {}, onStatus: (String) -> Unit,
    ): String? {
        val times = LaunchTimes(activity.filesDir)
        val status: (String) -> Unit = { times.step(it); onStatus(it) }
        return try {
            ensureConstants(activity)
            status("Preparing the engine…")
            unpackComponents(activity)
            val store = File(Tools.DIR_GAME_NEW) // versions, libraries, assets (shared)
            if (com.xenoorigin.xenion.ui.InstalledVersions.parentOf(File(store, "versions/$versionId/$versionId.json").readText()) != null &&
                !com.xenoorigin.xenion.ui.InstalledVersions.ensureClientJar(store, versionId)) error("The game files for $versionId are missing. Reinstall it in Versions.")
            // this version's own game folder: worlds, options, mods, Fenix settings (1.21.11 keeps .minecraft)
            val game = com.xenoorigin.xenion.ui.GameVersions.byId(versionId) ?: com.xenoorigin.xenion.ui.GameVersions.DEFAULT
            val dir = com.xenoorigin.xenion.ui.GameVersions.dataDir(File(Tools.DIR_GAME_HOME), game).apply { mkdirs() }
            if (com.xenoorigin.xenion.ui.VersionLabel.isFabric(versionId)) {
                // ม็อดของเวอร์ชันนี้เข้าไปอยู่ใน mods/ แล้วปิดตัวที่ทำมาสำหรับเกม/Java รุ่นอื่น (ไม่งั้น Fabric จะไม่เปิดเกม)
                val gv = com.xenoorigin.xenion.ui.VersionLabel.gameVersion(versionId)
                com.xenoorigin.xenion.ui.ModSets.activate(dir, com.xenoorigin.xenion.ui.ModSets.activeKey(dir, gv))
                ClientMod.sync(activity, dir, gv)
                runCatching { ClientTools.prepare(dir, appVersion = com.xenoorigin.xenion.BuildConfig.VERSION_NAME) }
                // Shop items (vampire gloves, vampire wings): on in game only if picked and the server says
                // you own them (editing files gives nothing); offline, the last yes counts for a week
                runCatching {
                    val prefs = activity.getSharedPreferences("xenion", 0)
                    val config = ClientTools.read(dir)
                    val gates = listOf(GlovesGate, WingsGate)
                    val wanted = gates.filter { it.choice(prefs, config) }
                    val owned: List<String>? = when {
                        wanted.isEmpty() -> null // nothing wanted: no need to ask
                        !AquaCoins.hasWallet(activity.filesDir) -> emptyList()
                        else -> AquaCoins.open(activity.filesDir)?.owned
                    }
                    for (g in gates) g.sync(prefs, dir, if (g in wanted) owned?.contains(g.item) else null)
                }
                // your island behind the game's own main menu
                if (scene != null && ClientTools.isOn(ClientTools.read(dir), "title_screen"))
                    runCatching { MenuScene.prepare(dir, scene.island, scene.sky, scene.dark, scene.still) { key, to -> MenuScene.unpack(activity, key, to) } }
                status("Checking mods…")
                runCatching { com.xenoorigin.xenion.ui.ModCompat.reconcile(File(dir, "mods"), gv, javaMajor) }.onSuccess(onModsChecked)
            }
            status("Checking Java $javaMajor…")
            val runtime = installJava(javaMajor, status)
            writeAccount(activity, player)
            runCatching { com.xenoorigin.xenion.ui.skin.OfflineSkin.prepareGame(activity, dir, player.uuid, !player.microsoft) }
            // the in-game emote bar draws the player in their own skin
            activity.getSharedPreferences("xenion", 0).edit().putString("skin_hash", player.skinHash).putString("player_uuid", player.uuid).apply()
            writeSettings(settings)
            writeProfile(versionId, runtime, safeRenderer(activity, settings.renderer), game)
            status("Starting Minecraft $versionId…")
            (notBefore - android.os.SystemClock.uptimeMillis()).coerceIn(0L, 4_000L).let { if (it > 0) Thread.sleep(it) }
            activity.startActivity(
                Intent(activity, EngineActivity::class.java)
                    .putExtra(EngineActivity.INTENT_MINECRAFT_VERSION, versionId)
                    .apply { if (net.kdt.pojavlaunch.QuickJoin.valid(joinAddress)) putExtra(EngineActivity.INTENT_QUICK_JOIN, joinAddress) }
                    .apply { if (net.kdt.pojavlaunch.QuickJoin.validWorld(joinWorld)) putExtra(EngineActivity.INTENT_QUICK_WORLD, joinWorld) }
                    .putExtra(EXTRA_TITLE, title)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                // the same scene goes on in the game's screen, so one fades into the other
                android.app.ActivityOptions.makeCustomAnimation(activity, android.R.anim.fade_in, android.R.anim.fade_out).toBundle(),
            )
            times.finish()
            null
        } catch (t: Throwable) {
            android.util.Log.e("XenionEngine", "launch failed", t)
            t.message ?: t.javaClass.simpleName
        }
    }

    /** The engine unpacks LWJGL and helper jars from its assets; wait until that is done. */
    private fun unpackComponents(ctx: Context) {
        AsyncAssetManager.unpackComponents(ctx)
        AsyncAssetManager.unpackSingleFiles(ctx)
        val done = CountDownLatch(1)
        ProgressKeeper.waitUntilDone { done.countDown() }
        if (!done.await(3, TimeUnit.MINUTES)) error("The engine took too long to unpack its files.")
    }

    /** True when the engine already has a Java runtime of exactly this major version. */
    fun javaInstalled(ctx: Context, major: Int): Boolean {
        ensureConstants(ctx)
        return MultiRTUtils.getExactJreName(major) != null
    }

    /** Returns the runtime name; downloads the Java build the engine is made for when missing. Background thread only. */
    fun installJava(major: Int, status: (String) -> Unit): String {
        MultiRTUtils.getExactJreName(major)?.let { return it }
        val name = "External-$major"
        val url = JavaRuntimes.url(major) ?: error("Fenix doesn't have Java $major for this phone.")
        val tmp = File(Tools.DIR_CACHE, "jre$major-android-arm64.tar.xz")
        val freeMb = android.os.StatFs(Tools.DIR_CACHE.apply { mkdirs() }.path).availableBytes / 1_000_000
        if (!JavaRuntimes.hasRoom(freeMb, major))
            error("Not enough free space for Java $major: it needs about ${JavaRuntimes.neededMb(major)} MB, the phone has $freeMb MB free.")
        try {
            download(url, tmp) { pct -> status("Downloading Java $major $pct%") }
            // only the exact file we checked gets installed
            if (!JavaRuntimes.verify(tmp, major)) error("Java $major didn't match its published file, so it wasn't installed.")
            status("Installing Java $major…")
            FileInputStream(tmp).use { MultiRTUtils.installRuntimeNamed(Tools.NATIVE_LIB_DIR, it, name) }
            MultiRTUtils.postPrepare(name)
        } finally {
            tmp.delete() // never leave a half-downloaded archive behind
        }
        if (MultiRTUtils.forceReread(name).javaVersion == 0) error("Java $major did not install correctly.")
        return name
    }

    private fun download(url: String, dest: File, progress: (Int) -> Unit) {
        dest.parentFile?.mkdirs()
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.instanceFollowRedirects = true
        try {
            if (conn.responseCode !in 200..299) error("Java download failed (HTTP ${conn.responseCode}).")
            val total = conn.contentLengthLong
            var got = 0L
            var last = -1
            conn.inputStream.use { input ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        got += n
                        if (total > 0) {
                            val pct = (got * 100 / total).toInt()
                            if (pct != last) { last = pct; progress(pct) }
                        }
                    }
                }
            }
            if (total > 0 && got != total) error("Java download was cut off. Try again.")
        } finally {
            conn.disconnect()
        }
    }

    private fun writeAccount(ctx: Context, player: Player) {
        File(Tools.DIR_ACCOUNT_NEW).mkdirs()
        val acc = MinecraftAccount().apply {
            username = player.name
            profileId = dashed(player.uuid)
            accessToken = player.accessToken ?: "0"
            isMicrosoft = player.microsoft
        }
        acc.save()
        PojavProfile.setCurrentProfile(ctx, acc.username)
    }

    /** Xenion's renderer labels to the engine's renderer ids; null = engine default. */
    fun rendererId(label: String): String? = when (label) {
        "MobileGlues" -> "opengles_mobileglues"
        "Zink (Vulkan)" -> "opengles3_desktopgl_zink_kopper" // the Zink build Fenix ships (libglxshim + libzink_dri)
        else -> null
    }

    /** The renderer id to use on this phone: falls back to the engine default when the phone can't run it. */
    private fun safeRenderer(ctx: Context, label: String): String? {
        val id = rendererId(label) ?: return null
        val vulkan = !id.contains("zink") || ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION)
        val ok = vulkan && runCatching { Tools.checkRendererCompatible(ctx, id) }.getOrDefault(false)
        if (!ok) android.util.Log.w("GameBridge", "renderer $id not usable here, using the default")
        return if (ok) id else null
    }

    private fun writeSettings(s: EngineSettings) {
        LauncherPreferences.DEFAULT_PREF.edit()
            .putInt("allocation", s.memoryMb)
            .putInt("resolutionRatio", s.resolutionPercent.coerceIn(25, 100))
            .putBoolean("ignoreNotch", s.fullScreen) // off left a black bar on the camera side and pushed the game over
            .apply { // steady clocks: the engine's own default is off on phones with 4 GB or less; the player's choice in the game panel stays
                val pref = LauncherPreferences.DEFAULT_PREF
                if (s.steadyClocks != null && !pref.contains("sustainedPerformance")) putBoolean("sustainedPerformance", s.steadyClocks)
            }
            .commit()
        LauncherPreferences.PREF_IGNORE_NOTCH = s.fullScreen
    }

    private fun writeProfile(versionId: String, runtime: String, renderer: String?, game: com.xenoorigin.xenion.ui.GameVersion) {
        LauncherProfiles.load()
        val profiles = LauncherProfiles.mainProfileJson.profiles
        val p = profiles[PROFILE_KEY] ?: MinecraftProfile().also { profiles[PROFILE_KEY] = it }
        p.name = "Xenion"
        p.lastVersionId = versionId
        p.javaDir = Tools.LAUNCHERPROFILES_RTPREFIX + runtime
        p.pojavRendererName = renderer
        // the engine opens the game in this folder (relative to its game home); 1.21.11 keeps the default .minecraft
        p.gameDir = game.folder.takeIf { it != ".minecraft" }
        LauncherProfiles.write()
        LauncherPreferences.DEFAULT_PREF.edit().putString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, PROFILE_KEY).commit()
    }

    private fun dashed(u: String): String = if (u.length == 32)
        "${u.substring(0, 8)}-${u.substring(8, 12)}-${u.substring(12, 16)}-${u.substring(16, 20)}-${u.substring(20)}" else u
}
