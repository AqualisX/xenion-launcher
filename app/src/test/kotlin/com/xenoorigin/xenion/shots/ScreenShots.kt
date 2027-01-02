package com.xenoorigin.xenion.shots

import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.onRoot
import com.xenoorigin.xenion.ui.HomeScreen
import com.xenoorigin.xenion.ui.LauncherViewModel
import com.xenoorigin.xenion.ui.Tab
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Pictures of screens for checking the look by eye. Skipped unless AQUALIS_SHOTS names a folder:
 *   AQUALIS_SHOTS=/tmp/shots ./gradlew :app:testDebugUnitTest --tests '*ScreenShots*'
 * The engine loads native libraries (exithook, pojavexec, pojavexec_awt) when the app starts; on a PC
 * put empty host builds of them in app/src/test/jniLibs first (kept out of git), e.g.
 *   gcc -shared -fPIC -o app/src/test/jniLibs/libexithook.so empty.c
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi", shadows = [com.xenoorigin.xenion.gl.PcGles20::class, com.xenoorigin.xenion.gl.PcGlUtils::class])
class ScreenShots {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = System.getenv("AQUALIS_SHOTS")

    // the graphics library these tests run on can blur but not run the bending program
    @org.junit.Before fun noBending() {
        com.xenoorigin.xenion.ui.glassBends = false
        // no picture may still be on its way when a screen is kept
        kotlinx.coroutines.runBlocking { com.xenoorigin.xenion.ui.Art.readAhead(org.robolectric.RuntimeEnvironment.getApplication()) }
    }

    /** Changes something and makes sure the page hears about it before the clock moves on. */
    private fun act(change: () -> Unit) {
        rule.runOnUiThread { change(); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
    }

    private fun save(name: String) {
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            // the 3D player is a GL TextureView, which Robolectric can't draw: leave it out of the picture
            fun hideGl(x: android.view.View) {
                if (x is android.view.TextureView) x.visibility = android.view.View.INVISIBLE
                if (x is android.view.ViewGroup) for (i in 0 until x.childCount) hideGl(x.getChildAt(i))
            }
            hideGl(v)
            // AQUALIS_WORLD: the 3D world is drawn by the app's own renderer (needs OpenGL ES on this PC) and shown where its view is
            if (System.getenv("AQUALIS_WORLD") != null) {
                fun put(x: android.view.View): Boolean {
                    if (x is android.view.ViewGroup) for (i in 0 until x.childCount) {
                        val c = x.getChildAt(i)
                        if (c is com.xenoorigin.xenion.ui.skin.GLTextureView && c.width == v.width) { drawn(c)?.let { x.foreground = android.graphics.drawable.BitmapDrawable(rule.activity.resources, it) }; c.onFrame?.invoke(); return true }
                        if (put(c)) return true
                    }
                    return false
                }
                put(v)
            }
            val bmp = if (System.getenv("AQUALIS_WORLD") != null) onGpu(v) else Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(android.graphics.Canvas(it)) }
            File(out).mkdirs()
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private var started: Any? = null

    /** The world as [view] would show it now, once the camera has arrived. */
    private fun drawn(view: com.xenoorigin.xenion.ui.skin.GLTextureView): Bitmap? {
        val r = view.javaClass.getDeclaredField("renderer").apply { isAccessible = true }.get(view) as android.opengl.GLSurfaceView.Renderer
        if (started !== r) {
            if (!com.xenoorigin.xenion.gl.PcGl.start(view.width, view.height)) return null
            r.onSurfaceCreated(null, null); r.onSurfaceChanged(null, view.width, view.height); started = r
        }
        repeat(5) { r.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 2_500) }
        r.onDrawFrame(null)
        val img = com.xenoorigin.xenion.gl.PcGl.picture()
        val px = img.getRGB(0, 0, img.width, img.height, null, 0, img.width)
        return Bitmap.createBitmap(px, img.width, img.height, Bitmap.Config.ARGB_8888)
    }

    /** The world and the planets are made off the main thread: gives them the time. */
    private fun made(ready: () -> Boolean) {
        for (i in 0 until 400) { if (ready()) return; Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }
        error("never made")
    }

    /** Draws [v] the way the phone does, through render nodes, so the glass (blur and bending) shows. */
    private fun onGpu(v: android.view.View): Bitmap {
        val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 1)
        val node = android.graphics.RenderNode("shot").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(node.beginRecording()); node.endRecording()
        val r = android.graphics.HardwareRenderer().apply { setSurface(reader.surface); setContentRoot(node) }
        r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        val img = reader.acquireNextImage(); val p = img.planes[0]
        val bmp = Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(p.buffer)
        img.close(); r.destroy(); reader.close()
        return bmp
    }

    /** Dark/light glass over the blurred world and over the accent gradient, on Settings. */
    @Test fun looks() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        for (mode in listOf("Dark", "Light")) for (bg in com.xenoorigin.xenion.ui.GlassKind.entries.map { it.label }) {
            rule.runOnUiThread {
                vm.settings.set(com.xenoorigin.xenion.ui.Setting.UiMode, mode)
                vm.settings.set(com.xenoorigin.xenion.ui.Setting.GlassStyle, bg)
                vm.tab = Tab.SETTINGS
            }
            rule.mainClock.advanceTimeBy(2_000)
            save("look_${mode.lowercase()}_${bg.lowercase()}")
        }
    }

    /** Our own skin on the player, for pictures that go into the app. */
    private fun ourSkin(vm: LauncherViewModel) =
        File("src/main/res/drawable-nodpi/skin_fenix.png").copyTo(File(vm.getApplication<Application>().filesDir, "skins/${com.xenoorigin.xenion.ui.skin.SkinRepository.STEVE_HASH}.png"), overwrite = true)

    /** The small pictures of the ready-made looks (art/look_pictures.py): the world up close with the app's own glass, button and type in it. */
    @Config(sdk = [34], qualifiers = "w320dp-h152dp-land-xxhdpi", shadows = [com.xenoorigin.xenion.gl.PcGles20::class, com.xenoorigin.xenion.gl.PcGlUtils::class])
    @Test fun lookPictures() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        ourSkin(vm)
        val lobby = com.xenoorigin.xenion.ui.world.LobbyStage()
        rule.mainClock.autoAdvance = false
        rule.setContent { LookPoster(vm, lobby) }
        for (l in com.xenoorigin.xenion.ui.LookCode.READY) {
            act { com.xenoorigin.xenion.ui.LookCode.use(l.values, vm.settings) }
            rule.mainClock.advanceTimeBy(1_000)
            val at = com.xenoorigin.xenion.ui.world.Island.of(vm.settings.choice(com.xenoorigin.xenion.ui.Setting.WorldPlace)); val light = vm.settings.choice(com.xenoorigin.xenion.ui.Setting.UiMode) == "Light"
            val sky = com.xenoorigin.xenion.ui.world.Sky.of(vm.settings.choice(com.xenoorigin.xenion.ui.Setting.WorldTime)).resolve(dark = !light)
            made { lobby.world.scene?.let { it.island == at && it.sky == sky } == true }
            rule.mainClock.advanceTimeBy(1_000)
            save("lookpic_${l.name.lowercase()}")
        }
    }

    /** Every ready-made look on Home and on Appearance, and Appearance scrolled down to its end. */
    @Test fun appearance() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        ourSkin(vm)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(6_000)
        for (l in com.xenoorigin.xenion.ui.LookCode.READY) for (t in listOf(Tab.HOME, Tab.SETTINGS)) {
            act { com.xenoorigin.xenion.ui.LookCode.use(l.values, vm.settings); vm.tab = t }
            rule.mainClock.advanceTimeBy(1_000); repeat(12) { Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper() } // the island is built off the main thread
            rule.mainClock.advanceTimeBy(1_000)
            save("ap_${l.name.lowercase()}_${t.name.lowercase()}")
        }
        // a look someone sent
        val code = com.xenoorigin.xenion.ui.LookCode.write(vm.settings)
        act { com.xenoorigin.xenion.ui.LookCode.use(emptyMap(), vm.settings); (rule.activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("c", code)) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Load").performClick(); rule.mainClock.advanceTimeBy(1_500)
        save("ap_z_load")
        rule.onNodeWithText("No").performClick(); rule.mainClock.advanceTimeBy(1_000)
        for (i in 1..4) {
            rule.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(androidx.compose.ui.geometry.Offset(1300f, 640f)); for (k in 1..12) { advanceEventTime(30); moveBy(androidx.compose.ui.geometry.Offset(0f, -32f)) }; advanceEventTime(400); up() }
            rule.mainClock.advanceTimeBy(1_500)
            save("apz_scroll_$i")
        }
    }

    /** Home and Versions in dark and light, over the world backdrop. */
    @Test fun pagesLook() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        for (mode in listOf("Dark", "Light")) for (tab in listOf(Tab.HOME, Tab.GAMES)) {
            rule.runOnUiThread {
                vm.settings.set(com.xenoorigin.xenion.ui.Setting.UiMode, mode)
                vm.tab = tab
            }
            rule.mainClock.advanceTimeBy(2_000)
            save("page_${tab.name.lowercase()}_${mode.lowercase()}")
        }
    }

    /** An offline account on the Accounts page, and its skin window (must fit this short landscape screen). */
    @Test fun ownSkin() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.addOffline("Xeno_F1")
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.runOnUiThread { vm.tab = Tab.SKINS }
        rule.mainClock.advanceTimeBy(2_000)
        save("accounts_offline")
        rule.onNodeWithContentDescription("Skin for Xeno_F1").performClick()
        rule.mainClock.advanceTimeBy(1_500)
        // the dialog is its own window: take its picture on its own
        val img = Bitmap.createBitmap(rule.activity.window.decorView.width, rule.activity.window.decorView.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread {
            val d = org.robolectric.shadows.ShadowDialog.getLatestDialog()
            d.window!!.decorView.draw(android.graphics.Canvas(img))
        }
        File(out!!).mkdirs()
        File(out, "skin_dialog.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The reworked Home at 1600x720 and 2400x1080: the player standing on the stage, then the Demo mode (red). */
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun homeRework() = homeShots("")

    @Test @Config(qualifiers = "w1200dp-h540dp-land-xhdpi") fun homeReworkWide() = homeShots("_wide")

    private fun homeShots(suffix: String) {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.switchTestVersions(true)
        vm.addOffline("Xeno_F1")
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        save("home_rework$suffix")
        rule.onNodeWithContentDescription("Mode Demo").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        save("home_mode_demo$suffix")
    }

    /** Two themes (Ocean, Forest) on Home and Settings, and halfway through the fade between them. */
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun themeWalls() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.addOffline("Xeno_F1")
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AppTheme, "Ocean")
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        save("theme_ocean_home")
        rule.runOnUiThread { vm.settings.set(com.xenoorigin.xenion.ui.Setting.AppTheme, "Forest") }
        rule.mainClock.advanceTimeBy(300)
        save("theme_fade")
        rule.mainClock.advanceTimeBy(2_000)
        save("theme_forest_home")
        rule.runOnUiThread { vm.tab = Tab.SETTINGS }
        rule.mainClock.advanceTimeBy(2_000)
        save("theme_forest_settings")
    }

    /** Choosing where to play: worlds as small planets, then the servers, then Home. */
    @Test fun worlds() {
        assumeTrue(out != null)
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = LauncherViewModel(app)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.addOffline("Xeno_F1")
        vm.dataDir.deleteRecursively()
        com.xenoorigin.xenion.ui.FakeGame.install(vm.gameDir, com.xenoorigin.xenion.ui.GameVersions.ALL.first { it.id == "1.21.11" })
        val now = System.currentTimeMillis()
        listOf(Triple("Cherry valley", now - 9 * 3_600_000L, "1.21.11"), Triple("Sky base", now - 20 * 3_600_000L, "1.21.11"), Triple("Redstone lab", now - 5 * 86_400_000L, "1.21.11"), Triple("Deep mines", now - 9 * 86_400_000L, "1.21.11"), Triple("Test world", now - 90 * 86_400_000L, "1.21.11"), Triple("Survival", now - 2 * 3_600_000L, "1.21.11"), Triple("Creative build", now - 3 * 86_400_000L, "1.21.11"), Triple("Old Island", now - 40 * 86_400_000L, "1.21.4"))
            .forEach { (name, played, ver) ->
                val data = com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf("Data" to com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf(
                    "LevelName" to com.xenoorigin.xenion.quick.Tag.Str(name), "LastPlayed" to com.xenoorigin.xenion.quick.Tag.TLong(played), "GameType" to com.xenoorigin.xenion.quick.Tag.TInt(if ("Creative" in name) 1 else 0),
                    "Version" to com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf("Name" to com.xenoorigin.xenion.quick.Tag.Str(ver))),
                ))))
                java.io.File(vm.dataDir, "saves/$name").mkdirs()
                java.io.File(vm.dataDir, "saves/$name/level.dat").writeBytes(com.xenoorigin.xenion.quick.Nbt.write(data))
            }
        // simple made-up pictures: a sky-and-grass square per world and a plain badge for one server
        fun png(top: Int, bottom: Int, mark: Int?): ByteArray {
            val b = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
            for (y in 0 until 64) for (x in 0 until 64) b.setPixel(x, y, if (y < 40) top else bottom)
            if (mark != null) for (y in 14 until 30) for (x in 24 until 40) b.setPixel(x, y, mark)
            return java.io.ByteArrayOutputStream().also { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        }
        java.io.File(vm.dataDir, "saves/Survival/icon.png").writeBytes(png(0xFF6FA8DC.toInt(), 0xFF5B8C3A.toInt(), 0xFFFFE08A.toInt()))
        java.io.File(vm.dataDir, "saves/Creative build/icon.png").writeBytes(png(0xFFF2B880.toInt(), 0xFF8A6E4B.toInt(), null))
        com.xenoorigin.xenion.quick.ServerList.add(vm.dataDir, "Home server", "192.168.1.20")
        com.xenoorigin.xenion.quick.ServerList.add(vm.dataDir, "Friends", "play.example.net:25570")
        com.xenoorigin.xenion.quick.ServerList.add(vm.dataDir, "Old box", "old.example.net")
        val badge = "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(png(0xFF22324A.toInt(), 0xFF22324A.toInt(), 0xFF7FB2FF.toInt()))
        val gradient = org.json.JSONObject().put("text", "").put("extra", org.json.JSONArray().apply {
            val word = "Friends SMP"; val from = intArrayOf(0x55, 0xCC, 0xFF); val to = intArrayOf(0xFF, 0x66, 0xCC)
            word.forEachIndexed { i, c ->
                val k = i / (word.length - 1f)
                val rgb = (0..2).map { (from[it] + (to[it] - from[it]) * k).toInt() }
                put(org.json.JSONObject().put("text", c.toString()).put("color", "#%02X%02X%02X".format(rgb[0], rgb[1], rgb[2])).put("bold", true))
            }
            put(org.json.JSONObject().put("text", "\n§7Season 3 is open · §e§lnew map §r§d§kxx"))
        })
        vm.pinger = { a ->
            when {
                a.startsWith("192.168") -> com.xenoorigin.xenion.quick.ServerStatus(com.xenoorigin.xenion.quick.Motd.legacy("§aA Minecraft Server"), 1, 20, "1.21.11", null, 18)
                a.startsWith("play.") -> com.xenoorigin.xenion.quick.ServerStatus(com.xenoorigin.xenion.quick.Motd.fromDescription(gradient), 37, 100, "Paper 1.21.11", badge, 64)
                else -> null
            }
        }
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        fun shot(name: String) { rule.mainClock.advanceTimeBy(3_000); repeat(60) { Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }; save("worlds_$name") }
        shot("0_home")
        act { vm.showGame(vm.game); vm.tab = Tab.GAMES; vm.choosing = true }; shot("1_worlds")
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Sky base", substring = true)).performClick(); shot("2_next")
        rule.onNodeWithContentDescription("Find a world").performClick(); shot("2_find")
        rule.onNodeWithContentDescription("Close the search").performClick(); rule.onNodeWithContentDescription("Copy Sky base").performClick(); shot("2_copy")
        rule.onNodeWithText("Cancel").performClick(); rule.mainClock.advanceTimeBy(600); rule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(8); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithContentDescription("Add world").performClick(); shot("2_add"); rule.onNodeWithText("Cancel").performClick(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithContentDescription("Servers").performClick(); shot("3_servers")
        rule.onNodeWithContentDescription("Add server").performClick(); shot("4_add")
        act { vm.choosing = false; vm.settings.set(com.xenoorigin.xenion.ui.Setting.PanelSide, "Left") }; shot("5_game_left")
        act { vm.choosing = true }; shot("6_worlds_left")
    }

    /** Loading: the meteor in the game's own screen at the start and near the end, and in the app when the game can't start. */
    @Test fun launch() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        var stage by mutableStateOf(0); var app by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent { if (app) com.xenoorigin.xenion.ui.XenionApp(vm) else com.xenoorigin.xenion.engine.BootCurtain(stage, still = false, title = "Cherry valley") }
        fun shot(name: String) { rule.mainClock.advanceTimeBy(2_000); repeat(60) { Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }; save("launch_$name") }
        shot("1_java"); shot("1_java") // the scene fades in once its first picture is there
        act { stage = com.xenoorigin.xenion.engine.BootStages.WORLD }; shot("2_world")
        act { app = true }; rule.mainClock.advanceTimeBy(12_000)
        act { vm.launching = true }; shot("3_error")
    }

    /** Home, the games and one being changed, with every version here: dark, and light with outlined buttons. */
    @Test @Config(qualifiers = "w873dp-h393dp-land-xhdpi") fun homeAndGames() {
        assumeTrue(out != null)
        val app = RuntimeEnvironment.getApplication() as Application
        val first = LauncherViewModel(app)
        System.getenv("AQUALIS_STORE")?.let { File(it, "mod-icons").copyRecursively(File(app.cacheDir, "mod-icons"), overwrite = true) }
        for (v in com.xenoorigin.xenion.ui.GameVersions.ALL) com.xenoorigin.xenion.ui.FakeGame.install(first.gameDir, v)
        val vm = LauncherViewModel(app)
        vm.addOffline("Xeno_F1")
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        fun shot(name: String) { rule.mainClock.advanceTimeBy(3_000); repeat(60) { Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }; save("hg_$name") }
        for ((mode, look) in listOf("Light" to "Outline", "Dark" to "Filled")) {
            act { vm.settings.set(com.xenoorigin.xenion.ui.Setting.UiMode, mode); vm.settings.set(com.xenoorigin.xenion.ui.Setting.ButtonLook, look); vm.tab = Tab.HOME }; shot("${mode}_1_home")
            act { vm.showGame(vm.games.first { it.version.id == "26.2" }); vm.tab = Tab.GAMES }; shot("${mode}_2_games")
            act { vm.editing = true }; shot("${mode}_3_edit")
            act { vm.editing = false; vm.addGame() }; shot("${mode}_4_new")
            act { vm.leaveNewGame(); vm.showGame(vm.games.first()) }; shot("${mode}_5_first")
            act { vm.choosing = true }; shot("${mode}_6_worlds")
            act { vm.choosing = false }
        }
        for ((mode, look) in listOf("Light" to "Outline", "Dark" to "Filled")) for (t in listOf(Tab.COSMETICS, Tab.MODS, Tab.FRIENDS, Tab.NEWS, Tab.SETTINGS, Tab.PROFILE, Tab.SKINS)) {
            act { vm.settings.set(com.xenoorigin.xenion.ui.Setting.UiMode, mode); vm.settings.set(com.xenoorigin.xenion.ui.Setting.ButtonLook, look); vm.tab = t }; shot("${mode}_7_${t.name.lowercase()}")
        }
    }

    /** A new version to get, and how News shows it. */
    @Test @Config(qualifiers = "w873dp-h393dp-land-xhdpi") fun update() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        fun shot(name: String) { rule.mainClock.advanceTimeBy(3_000); repeat(40) { Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }; save("up_$name") }
        act { vm.tab = Tab.NEWS }; shot("news")
        act {
            vm.tab = Tab.HOME
            vm.update = com.xenoorigin.xenion.update.UpdateInfo(131, "3.1.5: Your games, easier to see", com.xenoorigin.xenion.ui.News.BUILT_IN.first().summary, "https://github.com/x.apk", 126_000_000); vm.updatePrompt = true
        }; shot("card")
        act { vm.updateProgress = 0.4f }; shot("loading")
    }

    /** Space: a game's planet, the whole shelf, the steps to a new game, and the edit form. */
    @Test @Config(qualifiers = "w873dp-h393dp-land-xhdpi") fun games() {
        assumeTrue(out != null)
        val app = RuntimeEnvironment.getApplication() as Application
        val first = LauncherViewModel(app)
        System.getenv("AQUALIS_STORE")?.let { File(it, "mod-icons").copyRecursively(File(app.cacheDir, "mod-icons"), overwrite = true) } // the versions' pictures
        com.xenoorigin.xenion.ui.FakeGame.install(first.gameDir, com.xenoorigin.xenion.ui.GameVersions.ALL.first { it.id == "1.21.11" })
        val vm = LauncherViewModel(app)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.editGame(vm.game, "Mounts of Mayhem", "Everyday world with friends. Shaders on, music on.", listOf("Survival", "SMP"), com.xenoorigin.xenion.ui.world.PlanetKind.GREEN)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        fun shot(name: String) { rule.mainClock.advanceTimeBy(3_000); repeat(60) { Thread.sleep(25); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }; save("games_$name") }
        act { vm.tab = Tab.GAMES }; shot("1_one")
        vm.games.filter { !it.ready }.forEachIndexed { i, g -> act { vm.showGame(g) }; shot("2_not_downloaded" + if (i == 0) "" else "_$i") }
        act { vm.addGame() }; shot("3_new")
        act { vm.addGame(vm.version) }; shot("4_kind")
        act { vm.newGame = vm.newGame!!.copy(step = com.xenoorigin.xenion.ui.NewGame.Step.BRING, kind = com.xenoorigin.xenion.ui.GameKind.IMPORTED) }; shot("5_bring")
        act { vm.newGame = vm.newGame!!.copy(step = com.xenoorigin.xenion.ui.NewGame.Step.DETAILS, kind = com.xenoorigin.xenion.ui.GameKind.FENIX) }; shot("6_details")
        act { vm.leaveNewGame(); vm.showGame(vm.games.first()); vm.editing = true }; shot("7_edit")
        act { vm.editing = false; vm.tab = Tab.NEWS }; shot("8_news")
    }

    /**
     * The Mods page's four parts, what is already installed, one mod's versions and "Install to". AQUALIS_STORE names a folder with
     * Modrinth's answers (mods.json, textures.json, shaders.json, packs.json, versions.json) and its pictures (mod-icons/).
     */
    @Test @Config(qualifiers = "w873dp-h393dp-land-xhdpi") fun mods() {
        val store = System.getenv("AQUALIS_STORE"); assumeTrue(out != null && store != null)
        val app = RuntimeEnvironment.getApplication() as Application
        File(store!!, "mod-icons").copyRecursively(File(app.cacheDir, "mod-icons"), overwrite = true)
        val first = LauncherViewModel(app)
        for (v in listOf("1.21.11", "26.3")) com.xenoorigin.xenion.ui.FakeGame.install(first.gameDir, com.xenoorigin.xenion.ui.GameVersions.ALL.first { it.id == v })
        val vm = LauncherViewModel(app)
        var offline = false
        vm.store = object : com.xenoorigin.xenion.ui.Store {
            override fun get(url: String): String {
                if (offline) throw java.io.IOException("no internet")
                val u = java.net.URLDecoder.decode(url, "UTF-8")
                if ("/projects?" in u) return "[]"
                return File(store, when { "/version" in u && "/search" !in u -> "versions"; "resourcepack" in u -> "textures"; "shader" in u -> "shaders"; "modpack" in u -> "packs"; else -> "mods" } + ".json").readText()
            }
            override fun download(d: com.xenoorigin.xenion.ui.ModDownload, dir: File, ext: String): File = error("nothing is downloaded here")
        }
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        val dir = com.xenoorigin.xenion.ui.Mods.dir(vm.dataDir, vm.version.id).apply { mkdirs() }
        val ix = com.xenoorigin.xenion.ui.ModIndex(dir)
        File(dir, com.xenoorigin.xenion.engine.ClientMod.FILE).writeText("x"); File(dir, "lithium.jar").writeText("x"); File(dir, "some-map.jar.disabled").writeText("x")
        ix.put("gvQqBUqZ", "lithium.jar"); ix.putMeta("gvQqBUqZ", "Lithium", null)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        fun shot(name: String) { rule.mainClock.advanceTimeBy(3_000); repeat(90) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(50) }; save("mods_$name") }
        val room = vm.room
        act { vm.tab = Tab.MODS }; shot("1_first")
        act { room.pick(room.pieces[4]) }; shot("2_next")
        act { room.open(com.xenoorigin.xenion.ui.Hall.TEXTURES) }; shot("3_textures")
        act { room.open(com.xenoorigin.xenion.ui.Hall.SHADERS) }; shot("4_shaders")
        act { room.open(com.xenoorigin.xenion.ui.Hall.PACKS) }; shot("5_packs")
        act { room.open(com.xenoorigin.xenion.ui.Hall.MODS); room.yours = true }; shot("6_yours")
        act { room.yours = false; vm.openVersions(room.pieces[2]) }; shot("7_versions")
        act { vm.install(room.pieces[3]) }; shot("8_which")
        act { room.open(com.xenoorigin.xenion.ui.Hall.TEXTURES); room.yours = true }; shot("9_none_yet")
        offline = true
        act { room.yours = false; room.open(com.xenoorigin.xenion.ui.Hall.MODS); room.shelf.query = "map"; room.shelf.look() }; shot("a_offline"); offline = false
        act { room.shelf.query = "sodium"; room.shelf.look(); vm.settings.set(com.xenoorigin.xenion.ui.Setting.PanelSide, "Left"); vm.settings.set(com.xenoorigin.xenion.ui.Setting.UiMode, "Light") }; shot("b_left_light")
    }

    /** Your profile: on this phone only, being changed, and signed in with a pretend server. */
    @Test fun profile() {
        assumeTrue(out != null)
        val dir = (RuntimeEnvironment.getApplication() as Application).filesDir
        val log = com.xenoorigin.xenion.ui.QuestLog(java.io.File(dir, "quests.json"))
        log.note("first_flight"); log.note("mod_smith"); log.note("new_skin"); log.reach("collector", 12); log.note("new_world", "a"); log.note("new_world", "b"); log.note("regular", "x"); log.note("explorer", "y")
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.previewShop(com.xenoorigin.xenion.engine.AquaCoins.Wallet(640, 35, listOf("vampire_gloves", "cape_ember", "aura_petals")), emptyList())
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        fun wait(n: Int = 40) = repeat(n) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) }
        rule.runOnUiThread { vm.tab = Tab.PROFILE }; wait(); save("profile_plain")
        rule.runOnUiThread { vm.me.save(com.xenoorigin.xenion.cloud.Look("ember", "petals", "gold", "Building a castle in the snow", listOf("first_flight", "collector"), "storm")) {} }
        wait(); save("profile_dressed")
        fun down(by: Float) { rule.onAllNodes(androidx.compose.ui.test.hasScrollAction()).fetchSemanticsNodes().forEach { n -> rule.runOnUiThread { n.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.ScrollBy)?.action?.invoke(0f, by) } } }
        down(420f); wait(14); save("profile_achievements"); down(1200f); wait(14); save("profile_bottom"); down(-3000f); wait(14)
        rule.onNodeWithContentDescription("Edit profile").performClick(); wait(); save("profile_edit")
        down(330f); wait(14); rule.onNodeWithContentDescription("Frame: Frost").performClick(); wait(14); save("profile_edit2"); down(900f); wait(14); save("profile_edit3")
        rule.onNodeWithContentDescription("Cancel").performClick(); wait(10)
        rule.runOnUiThread { vm.tab = Tab.HOME; vm.me.did("steady_hand") }; wait(12); save("profile_earned")
        rule.runOnUiThread { vm.tab = Tab.FRIENDS }; wait(); save("profile_friends")
    }

    /** Friends: the page, a friend's profile, an invite to you, and friends beside you on Home. */
    @Test @Config(qualifiers = "w873dp-h393dp-land-xhdpi") fun party() {
        assumeTrue(out != null)
        val me = "55555555-5555-5555-5555-555555555555"
        fun id(n: Int) = "$n$n$n$n$n$n$n$n-1111-1111-1111-111111111111"
        fun card(n: Int, name: String, look: String) = """{"id":"${id(n)}","name":"$name","mc_name":"${name}_MC","badges":${n + 3},"since":"2026-11-02",$look}"""
        val kim = card(1, "Kim", """"avatar":"ember","frame":"petals","accent":"pink","banner":"storm","about":"Castle builder","shown":["first_flight","collector"],"wear":["cape_ember","aura_petals"]""")
        val ray = card(2, "RayTheBuilder", """"avatar":"skin","frame":"gold","accent":"gold","banner":"aurora","about":"","wear":["vampire_wings"]""")
        val lee = card(3, "Lee", """"avatar":"frost","frame":"frost","accent":"blue","banner":"tide","about":"" """)
        var lobby = """{"host":null,"members":[],"invites":[$lee]}"""; var alone = false; var talk = """{"last":0,"mail":[]}"""
        val store = object : com.xenoorigin.xenion.cloud.Cloud.Store { override fun save(filesDir: java.io.File, refresh: String) {}; override fun load(filesDir: java.io.File) = "r"; override fun clear(filesDir: java.io.File) {} }
        com.xenoorigin.xenion.cloud.Cloud.store = store; com.xenoorigin.xenion.cloud.Cloud.resetForTest()
        com.xenoorigin.xenion.cloud.Cloud.transport = { _, url, _, _ ->
            when (url.substringAfterLast('/').substringBefore('?')) {
                "token" -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"$me"}}"""
                "profile_me" -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                "profile_card" -> 200 to """{"id":"$me","name":"Me_1","avatar":"fenix"}"""
                "friends_cards" -> 200 to if (alone) "[]" else """[{"id":"${id(1)}","state":"friend","online":true,"version":"1.21.11","server":"play.example.net","lobby":null,"card":$kim},
                    {"id":"${id(2)}","state":"friend","online":true,"version":"26.3","server":"Singleplayer","lobby":"asked","card":$ray},{"id":"${id(3)}","state":"friend","online":false,"version":null,"server":null,"lobby":null,"card":$lee},
                    {"id":"${id(4)}","state":"incoming","online":false,"version":null,"server":null,"lobby":null,"card":{"id":"${id(4)}","name":"Mia","avatar":"forest"}}]"""
                "lobby_beat" -> 200 to lobby
                "lobby_mail" -> 200 to talk.also { talk = """{"last":3,"mail":[]}""" }
                "fenix_online" -> 200 to "1284"
                else -> 200 to "null"
            }
        }
        try {
            com.xenoorigin.xenion.voice.LobbyVoice.makeCalls = { object : com.xenoorigin.xenion.voice.Calls {
                override fun start(offer: String?, ready: (String) -> Unit, state: (Boolean) -> Unit) = object : com.xenoorigin.xenion.voice.Calls.Link {
                    override val loud = true; override fun answered(sdp: String) {}; override fun mic(on: Boolean) {}; override fun heard(on: Boolean) {}; override fun close() {}
                }.also { state(true) }
                override fun end() {}
            } }
            val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
            vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99); vm.addOffline("Me_1")
            rule.mainClock.autoAdvance = false
            rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
            rule.mainClock.advanceTimeBy(12_000)
            fun wait(n: Int = 40) = repeat(n) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) }
            vm.previewOpen(1284); wait(60); save("party_invite")
            rule.runOnUiThread { lobby = """{"host":null,"members":[],"invites":[]}"""; vm.party.soon(); vm.tab = Tab.FRIENDS }; wait(); save("party_friends")
            rule.runOnUiThread { vm.friendShown = id(1) }; wait(); save("party_card")
            rule.runOnUiThread { vm.friendShown = null; alone = true; vm.loadFriends() }; wait(); save("party_nobody")
            rule.runOnUiThread { with(com.xenoorigin.xenion.ui.Setting) { vm.settings.set(AppTheme, "Ocean"); vm.settings.set(GlassStyle, "Clear"); vm.settings.set(BlurStrength, 8); vm.settings.set(Corners, "Round"); vm.settings.set(ButtonLook, "Glass"); vm.settings.set(WorldPlace, "Oasis"); vm.settings.set(WorldTime, "Day") } }; wait(90); save("party_nobody_clear")
            rule.runOnUiThread { alone = false; vm.loadFriends() }; wait(); save("party_friends_clear")
            rule.runOnUiThread { vm.friendShown = id(1) }; wait(); save("party_card_clear")
            rule.runOnUiThread { lobby = """{"host":"$me","members":[{"id":"$me","name":"Me_1"},$kim,$ray],"invites":[]}"""; vm.party.soon(); vm.tab = Tab.HOME }; wait(60); save("party_home")
            rule.runOnUiThread { talk = """{"last":3,"mail":[{"id":1,"from":"${id(1)}","kind":"chat","body":"Ready when you are!"},{"id":2,"from":"${id(2)}","kind":"chat","body":"Two minutes, getting my pickaxe"},{"id":3,"from":"$me","kind":"chat","body":"Meet at the castle"}]}""" }; wait(40); save("lobby_said")
            rule.onNodeWithContentDescription("Chat, 2 new").performClick(); wait(20); save("lobby_chat")
            rule.onNodeWithContentDescription("Kim, in your lobby", substring = true).performClick(); wait(20); save("lobby_profile")
            // voice: before you join, then with Kim talking and Ray muted, the mic open
            org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
            val noted = java.util.concurrent.ConcurrentHashMap<String, String>(); val plain = com.xenoorigin.xenion.cloud.Cloud.transport
            com.xenoorigin.xenion.cloud.Cloud.transport = { m, url, h, body ->
                if (url.endsWith("/lobby_signal")) org.json.JSONObject(body).let { o -> val n = org.json.JSONObject(o.getString("p_body")); if (n.getString("k") == "hi") noted[o.getString("p_to")] = n.getString("s") }
                plain(m, url, h, body)
            }
            rule.onNodeWithContentDescription("Voice").performClick(); wait(20); save("lobby_voice")
            rule.runOnUiThread { vm.voice.join() }; wait(10)
            rule.runOnUiThread { noted.forEach { (who, s) -> vm.voice.voice.receive(who, com.xenoorigin.xenion.voice.CallNote("offer", "x", s, "d").text()) }; vm.voice.mute(id(2), true); vm.voice.voice.mic(true) }; wait(20); save("lobby_voice_on")
            // the same in the game: the button beside the Fenix one, who talks, and the panel
            val game = com.xenoorigin.xenion.engine.PanelState(statsOn = false, reduceMotion = true).apply { voice = vm.voice }
            rule.runOnUiThread { rule.activity.setContentView(androidx.compose.ui.platform.ComposeView(rule.activity).apply { setContent {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF5B8A4A))) {
                    com.xenoorigin.xenion.engine.TalkingNow(vm.voice, androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.TopCenter))
                    com.xenoorigin.xenion.engine.VoiceSheet(game, vm.voice)
                    androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(8.dp)) { com.xenoorigin.xenion.engine.DockButton(game, "voice"); com.xenoorigin.xenion.engine.DockButton(game, "menu") }
                }
            } }) }; wait(20); save("lobby_voice_game")
        } finally { com.xenoorigin.xenion.cloud.Cloud.resetForTest() }
    }

    /** The Shop (wings on sale, free gloves) and My stuff (the cape). */
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi") fun shop() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)

        vm.previewShop(
            com.xenoorigin.xenion.engine.AquaCoins.Wallet(640, 35, emptyList()),
            listOf(com.xenoorigin.xenion.engine.AquaCoins.Offer("vampire_wings", "back", "Vampire Wings", 600, 3600)),
        )
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.runOnUiThread { vm.tab = Tab.COSMETICS }
        repeat(60) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) } // what you try on is read from files
        save("shop")
        rule.onNodeWithContentDescription("Buy Vampire wings for 600 Fenix Coins").assertExists()
        rule.onNodeWithContentDescription("Vampire gloves. Try it on").performClick()
        rule.mainClock.advanceTimeBy(5_000)
        save("shop_gloves")
        // everything there is, as in the test app
        val all = com.xenoorigin.xenion.engine.AquaCoins.SANDBOX_OFFERS
        rule.runOnUiThread { vm.previewShop(com.xenoorigin.xenion.engine.AquaCoins.Wallet(640, 35, listOf("vampire_gloves")), all.drop(1)) }
        rule.mainClock.advanceTimeBy(500)
        for (n in listOf("Phoenix embers", "Ember cape")) {
            if (rule.onAllNodesWithContentDescription("$n. Try it on").fetchSemanticsNodes().isNotEmpty()) rule.onNodeWithContentDescription("$n. Try it on").performClick()
            repeat(40) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) }
            save("shop_" + n.substringBefore(' ').lowercase() + n.substringAfter(' '))
        }
        rule.onNodeWithContentDescription("Auras").performClick(); rule.mainClock.advanceTimeBy(5_000); save("shop_auras")
        rule.runOnUiThread { vm.settings.set(com.xenoorigin.xenion.ui.Setting.UiMode, "Dark"); vm.settings.set(com.xenoorigin.xenion.ui.Setting.WorldTime, "Night") }
        rule.onNodeWithContentDescription("All").performClick()
        repeat(60) { Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) }
        save("shop_dark")
        rule.runOnUiThread { vm.previewShop(com.xenoorigin.xenion.engine.AquaCoins.Wallet(640, 35, all.map { it.item } + "vampire_gloves")) }
        rule.onNodeWithContentDescription("Show my stuff").performClick()
        rule.mainClock.advanceTimeBy(5_000)
        save("shop_mine")
    }

    @Test @Config(qualifiers = "w873dp-h393dp-land-xhdpi") fun app() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        // a made-up skin so the face has something to show (no network in tests)
        run {
            val px = IntArray(64 * 64) { 0xFF3B2A1E.toInt() }
            for (y in 8 until 16) for (x in 8 until 16) px[y * 64 + x] = if (y < 10) 0xFF3B2A1E.toInt() else 0xFFC9946B.toInt()
            px[12 * 64 + 9] = 0xFFFFFFFF.toInt(); px[12 * 64 + 10] = 0xFF3A55C8.toInt(); px[12 * 64 + 13] = 0xFF3A55C8.toInt(); px[12 * 64 + 14] = 0xFFFFFFFF.toInt()
            for (x in 11 until 13) px[14 * 64 + x] = 0xFF8A5A3C.toInt()
            for (x in 10 until 14) px[15 * 64 + x] = 0xFF5A3A26.toInt()
            for (y in 8 until 16) for (x in 40 until 48) px[y * 64 + x] = 0
            val f = File(RuntimeEnvironment.getApplication().filesDir, "skins/${com.xenoorigin.xenion.ui.skin.SkinRepository.STEVE_HASH}.png")
            f.parentFile!!.mkdirs()
            f.outputStream().use { android.graphics.Bitmap.createBitmap(px, 64, 64, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        // AQUALIS_MC_JAR = a Minecraft client jar on this PC: lets the offline player's real default skin show
        System.getenv("AQUALIS_MC_JAR")?.let { jar ->
            val v = File(vm.gameDir, "versions/1.21.11").apply { mkdirs() }
            java.nio.file.Files.createSymbolicLink(File(v, "1.21.11.jar").toPath(), File(jar).toPath())
            vm.addOffline(System.getenv("AQUALIS_SHOT_NAME") ?: "Kan")
        }
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        save("home")
        rule.runOnUiThread { vm.settings.set(com.xenoorigin.xenion.ui.Setting.AccentColor, "Violet") }
        rule.runOnUiThread { vm.tab = Tab.HOME }
        rule.mainClock.advanceTimeBy(3_000)
        save("home_violet")
        Tab.entries.filter { it != Tab.HOME }.forEach { t ->
            act { vm.tab = t }
            rule.mainClock.advanceTimeBy(2_000)
            save(t.name.lowercase())
        }
        act { vm.tab = Tab.SETTINGS }
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithContentDescription("Graphics").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        save("settings_graphics")
        // the update card, as it opens on launch and while it downloads
        act {
            vm.update = com.xenoorigin.xenion.update.UpdateInfo(130, "3.1.0: Friends in your lobby", "## What's new\n- Updates pop up with what's new and a download bar\n- Settings only lists what works\n- Renderer: Auto, MobileGlues or Zink (Vulkan)", "https://github.com/x.apk", 54_000_000)
            vm.updatePrompt = true
        }
        rule.mainClock.advanceTimeBy(2_000)
        save("update_card")
        act { vm.updateProgress = 0.42f }
        rule.mainClock.advanceTimeBy(1_000)
        save("update_downloading")
    }
}
