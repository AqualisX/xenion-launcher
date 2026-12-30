package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Home: the player model and Play, and nothing in the top corners but who is online. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class HomeScreenTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun open(testVersions: Boolean, saved: Map<String, String> = emptyMap()): LauncherViewModel {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().apply { saved.forEach { (k, v) -> putString(k, v) } }.commit()
        val vm = apps.start()
        vm.settings.set(Setting.AcceptedTerms, 99)
        vm.switchTestVersions(testVersions)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        return vm
    }

    @Test fun theTopCornersAreClear() {
        open(testVersions = true)
        rule.onAllNodesWithContentDescription("Mode ", substring = true).assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Client mods").assertCountEquals(0)
    }

    // Demo is gone and so is the way out of it: whoever had it picked gets Fenix and their own colour back
    @Test fun whoeverHadDemoPickedIsBackOnFenix() {
        val vm = open(testVersions = true, saved = mapOf("server_mode" to "demo", "test_versions" to "true"))
        assertEquals("aqualis", vm.serverMode.id)
        assertEquals(null, ServerModes.accent(vm.serverMode, null))
    }

    @Test fun homeShowsThePlayerAndPlay() {
        open(testVersions = false)
        rule.onNodeWithContentDescription("Player model", substring = true).assertExists()
        // a fresh app has nothing installed yet, so the same button reads Install
        rule.onNode(hasText("Play") or hasText("Install"), useUnmergedTree = true).assertExists()
    }

    // the 3D player draws above every other layer, so it must step out under the launch panel
    @Test fun playerStepsOutWhileTheGameStarts() {
        val vm = open(testVersions = false)
        rule.runOnUiThread { vm.launching = true }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onAllNodesWithContentDescription("Player model", substring = true).assertCountEquals(0)
    }

    // ...and under the update card that opens by itself at start
    @Test fun playerStepsOutUnderTheUpdateCard() {
        val vm = open(testVersions = false)
        rule.runOnUiThread {
            vm.update = com.xenoorigin.xenion.update.UpdateInfo(999, "Fenix 9.9.9", "notes", "https://example.com/a.apk", 1_000)
            vm.updatePrompt = true
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onAllNodesWithContentDescription("Player model", substring = true).assertCountEquals(0)
    }
}
