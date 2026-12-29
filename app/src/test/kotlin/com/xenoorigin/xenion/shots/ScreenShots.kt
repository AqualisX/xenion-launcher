package com.xenoorigin.xenion.shots

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class ScreenShots {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = System.getenv("AQUALIS_SHOTS")

    // the graphics library these tests run on can blur but not run the bending program
    @org.junit.Before fun noBending() { com.xenoorigin.xenion.ui.glassBends = false }

    /** the world picture to use for the next pictures; null = by the picture's own name */
    private var world: String? = null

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
            // AQUALIS_WORLD = a folder with pictures of the world (<tab>.png), shown where the GL view is
            System.getenv("AQUALIS_WORLD")?.let { dir ->
                val f = listOf("${world ?: name.substringBefore('_')}.png", "home.png").map { File(dir, it) }.firstOrNull { it.isFile } ?: return@let
                val d = android.graphics.drawable.BitmapDrawable(rule.activity.resources, android.graphics.BitmapFactory.decodeFile(f.path))
                fun put(x: android.view.View): Boolean {
                    if (x is android.view.ViewGroup) for (i in 0 until x.childCount) {
                        val c = x.getChildAt(i)
                        if (c is android.view.TextureView && c.width == v.width) { x.foreground = d; return true }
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

    /** Every ready-made look on Home and on Appearance, and Appearance scrolled down to its end. */
    @Test fun appearance() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(6_000)
        for (l in com.xenoorigin.xenion.ui.LookCode.READY) for (t in listOf(Tab.HOME, Tab.SETTINGS)) {
            world = if (t == Tab.HOME) "home" else "settings"
            act { com.xenoorigin.xenion.ui.LookCode.use(l.values, vm.settings); vm.tab = t }
            rule.mainClock.advanceTimeBy(2_000)
            save("ap_${l.name.lowercase()}_${t.name.lowercase()}")
        }
        rule.runOnUiThread { com.xenoorigin.xenion.ui.LookCode.use(emptyMap(), vm.settings) }
        rule.mainClock.advanceTimeBy(1_000)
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
        for (mode in listOf("Dark", "Light")) for (tab in listOf(Tab.HOME, Tab.PROFILES)) {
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

    /** Quick join at 1600x720 and 2400x1080: the "Where" line, the picker sheet, then Home with a world picked. */
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun quickJoin() = quickJoinShots("")

    @Test @Config(qualifiers = "w1200dp-h540dp-land-xhdpi") fun quickJoinWide() = quickJoinShots("_wide")

    /** The servers part of the sheet: no worlds, so the servers fit without scrolling. */
    @Test @Config(qualifiers = "w1200dp-h540dp-land-xhdpi") fun quickJoinServersWide() = quickJoinShots("_servers_wide", worlds = false)

    private fun quickJoinShots(suffix: String, worlds: Boolean = true) {
        assumeTrue(out != null)
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = LauncherViewModel(app)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.addOffline("Xeno_F1")
        vm.dataDir.deleteRecursively()
        val now = System.currentTimeMillis()
        listOf(Triple("Survival", now - 2 * 3_600_000L, "1.21.11"), Triple("Creative build", now - 3 * 86_400_000L, "1.21.11"), Triple("Old Island", now - 40 * 86_400_000L, "1.21.4"))
            .filter { worlds }.forEach { (name, played, ver) ->
                val data = com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf("Data" to com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf(
                    "LevelName" to com.xenoorigin.xenion.quick.Tag.Str(name), "LastPlayed" to com.xenoorigin.xenion.quick.Tag.TLong(played),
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
        if (worlds) java.io.File(vm.dataDir, "saves/Survival/icon.png").writeBytes(png(0xFF6FA8DC.toInt(), 0xFF5B8C3A.toInt(), 0xFFFFE08A.toInt()))
        if (worlds) java.io.File(vm.dataDir, "saves/Creative build/icon.png").writeBytes(png(0xFFF2B880.toInt(), 0xFF8A6E4B.toInt(), null))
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
        vm.refreshPlaces()
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.onNodeWithContentDescription("Where to play: Main menu. Tap to change.").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        repeat(40) { if (vm.serverInfo.size == 3 && vm.serverInfo.values.none { it == com.xenoorigin.xenion.quick.PingState.Loading }) return@repeat; Thread.sleep(25); rule.mainClock.advanceTimeBy(100) }
        repeat(10) { Thread.sleep(25); rule.mainClock.advanceTimeBy(100) }   // pictures decode off the main thread
        save("quick_join_sheet$suffix")
        if (!worlds) return
        rule.runOnUiThread { vm.selectQuickTarget(com.xenoorigin.xenion.quick.QuickTarget.World("Survival")) }
        rule.onNodeWithText("Done").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        save("home_quick_world$suffix")
    }

    /** Versions page with Test versions on: 1.21.11 and 26.3 (Wilderness Bound, marked Test). */
    @Test fun testVersions() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.switchTestVersions(true)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.runOnUiThread { vm.tab = Tab.PROFILES }
        rule.mainClock.advanceTimeBy(2_000)
        save("versions_test_on")
        rule.onNodeWithContentDescription("Minecraft 26.3, Wilderness Bound, Fabric, test version").assertExists()
        // scroll the version list down to the 26.3 card
        rule.onNodeWithContentDescription("Minecraft 1.21.11, Mounts of Mayhem, Fabric, tested").performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f) }
        rule.mainClock.advanceTimeBy(2_000)
        save("versions_test_on_26_3")
    }

    /** The Shop (wings on sale, free gloves) and My stuff (the cape). */
    @Test fun shop() {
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
        rule.mainClock.advanceTimeBy(2_000)
        save("shop")
        rule.onNodeWithContentDescription("Get Vampire gloves for free").assertExists()
        rule.onNodeWithContentDescription("Price: 600 Fenix Coins").assertExists()
        rule.onNodeWithContentDescription("Show my stuff").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        save("shop_mine")
    }

    @Test fun app() {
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
        Tab.entries.filter { it != Tab.HOME && it != Tab.SPACE }.forEach { t ->
            act { vm.tab = t }
            rule.mainClock.advanceTimeBy(2_000)
            save(t.name.lowercase())
        }
        rule.runOnUiThread { vm.tab = Tab.SETTINGS }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithContentDescription("Graphics").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        save("settings_graphics")
        // the update card, as it opens on launch and while it downloads
        rule.runOnUiThread {
            vm.update = com.xenoorigin.xenion.update.UpdateInfo(68, "Fenix 2.4.0", "## What's new\n- Updates pop up with what's new and a download bar\n- Settings only lists what works\n- Renderer: Auto, MobileGlues or Zink (Vulkan)", "https://github.com/x.apk", 54_000_000)
            vm.updatePrompt = true
        }
        rule.mainClock.advanceTimeBy(2_000)
        save("update_card")
        rule.runOnUiThread { vm.updateProgress = 0.42f }
        rule.mainClock.advanceTimeBy(1_000)
        save("update_downloading")
    }
}
