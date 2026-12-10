package com.xenoorigin.xenion.shots

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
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

    @Test fun app() {
        assumeTrue(out != null)
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        vm.settings.set(com.xenoorigin.xenion.ui.Setting.AcceptedTerms, 99)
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
    }
}
