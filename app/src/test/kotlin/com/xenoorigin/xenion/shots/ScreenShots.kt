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
import com.xenoorigin.xenion.ui.StatsPage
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

    private fun save(name: String) {
        rule.runOnUiThread {
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(android.graphics.Canvas(bmp))
            File(out).mkdirs()
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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

    /** Quick join at 1600x720 and 2400x1080: the "Where" line, the picker sheet, then Home with a world picked. */
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun quickJoin() = quickJoinShots("")

    @Test @Config(qualifiers = "w1200dp-h540dp-land-xhdpi") fun quickJoinWide() = quickJoinShots("_wide")

    private fun quickJoinShots(suffix: String) {
        assumeTrue(out != null)
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = LauncherViewModel(app)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
        vm.addOffline("Xeno_F1")
        vm.dataDir.deleteRecursively()
        val now = System.currentTimeMillis()
        listOf(Triple("Survival", now - 2 * 3_600_000L, "1.21.11"), Triple("Creative build", now - 3 * 86_400_000L, "1.21.11"), Triple("Old Island", now - 40 * 86_400_000L, "1.21.4"))
            .forEach { (name, played, ver) ->
                val data = com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf("Data" to com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf(
                    "LevelName" to com.xenoorigin.xenion.quick.Tag.Str(name), "LastPlayed" to com.xenoorigin.xenion.quick.Tag.TLong(played),
                    "Version" to com.xenoorigin.xenion.quick.Tag.Compound(linkedMapOf("Name" to com.xenoorigin.xenion.quick.Tag.Str(ver))),
                ))))
                java.io.File(vm.dataDir, "saves/$name").mkdirs()
                java.io.File(vm.dataDir, "saves/$name/level.dat").writeBytes(com.xenoorigin.xenion.quick.Nbt.write(data))
            }
        com.xenoorigin.xenion.quick.ServerList.add(vm.dataDir, "Home server", "192.168.1.20")
        com.xenoorigin.xenion.quick.ServerList.add(vm.dataDir, "Friends", "play.example.net:25570")
        vm.refreshPlaces()
        rule.mainClock.autoAdvance = false
        rule.setContent { com.xenoorigin.xenion.ui.XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.onNodeWithContentDescription("Where to play: Main menu. Tap to change.").performClick()
        rule.mainClock.advanceTimeBy(2_000)
        save("quick_join_sheet$suffix")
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
        // with some play time and the violet accent, to see the charts filled in
        rule.runOnUiThread {
            val today = java.time.LocalDate.now()
            val days = (0 until 120).filter { it % 3 != 1 }.associate { today.minusDays(it.toLong()).toString() to ((it * 37) % 140 + 5) * 60L }
            File(RuntimeEnvironment.getApplication().filesDir, "playstats.txt").writeText(
                com.xenoorigin.xenion.ui.PlayStats(totalSeconds = days.values.sum(), lastPlayedMs = System.currentTimeMillis(), lastVersion = "1.21.11",
                    perVersion = mapOf("1.21.11" to com.xenoorigin.xenion.ui.VersionPlay(System.currentTimeMillis(), 50_000), "fabric-loader-0.16.14-1.21.11" to com.xenoorigin.xenion.ui.VersionPlay(1, 90_000)),
                    days = days, sessions = 41).serialize(),
            )
            vm.settings.set(com.xenoorigin.xenion.ui.Setting.PlayRecap, true)
            vm.settings.set(com.xenoorigin.xenion.ui.Setting.AccentColor, "Violet")
            vm.tab = Tab.STATS
        }
        rule.mainClock.advanceTimeBy(2_000)
        save("stats_filled")
        rule.runOnUiThread { vm.tab = Tab.HOME }
        rule.mainClock.advanceTimeBy(3_000)
        save("home_violet")
        Tab.entries.filter { it != Tab.HOME }.forEach { t ->
            rule.runOnUiThread { vm.tab = t }
            rule.mainClock.advanceTimeBy(2_000)
            save(t.name.lowercase())
        }
        rule.runOnUiThread { vm.tab = Tab.SETTINGS }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Graphics").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        save("settings_graphics")
        // the update card, as it opens on launch and while it downloads
        rule.runOnUiThread {
            vm.update = com.xenoorigin.xenion.update.UpdateInfo(68, "Aqualis 2.4.0", "## What's new\n- Updates pop up with what's new and a download bar\n- Settings only lists what works\n- Renderer: Auto, MobileGlues or Zink (Vulkan)", "https://github.com/x.apk", 54_000_000)
            vm.updatePrompt = true
        }
        rule.mainClock.advanceTimeBy(2_000)
        save("update_card")
        rule.runOnUiThread { vm.updateProgress = 0.42f }
        rule.mainClock.advanceTimeBy(1_000)
        save("update_downloading")
    }
}
