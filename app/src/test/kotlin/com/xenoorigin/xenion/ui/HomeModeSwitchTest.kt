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

/** Home: the mode switch (Fenix, and Demo only with Test versions on), the player model and Play. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class HomeModeSwitchTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun open(testVersions: Boolean): LauncherViewModel {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = apps.start()
        vm.settings.set(Setting.AcceptedTerms, 99)
        vm.switchTestVersions(testVersions)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        return vm
    }

    @Test fun demoChipRecoloursTheLauncher() {
        val vm = open(testVersions = true)
        rule.onNodeWithContentDescription("Mode Fenix, selected").assertExists()
        rule.onNodeWithContentDescription("Mode Demo").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals("demo", vm.serverMode.id)
        assertEquals(Accent.RED, Xc.accent)
        rule.onNodeWithContentDescription("Mode Demo, selected").assertExists()
    }

    @Test fun noDemoChipWithoutTestVersions() {
        open(testVersions = false)
        rule.onAllNodesWithContentDescription("Mode Demo", substring = true).assertCountEquals(0)
    }

    @Test fun homeShowsThePlayerAndPlay() {
        open(testVersions = false)
        rule.onNodeWithContentDescription("Player model", substring = true).assertExists()
        // a fresh app has nothing installed yet, so the same button reads Install
        rule.onNode(hasText("Play") or hasText("Install"), useUnmergedTree = true).assertExists()
    }

    @Test fun pickingAModeShowsItsTagline() {
        open(testVersions = true)
        rule.onNodeWithText("Your own Fenix").assertExists()
        rule.onNodeWithContentDescription("Mode Demo").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("A test mode to try the switch").assertExists()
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

    // Client mods opens its own sheet on Home with switches, not another tab
    @Test fun clientModsChipOpensTheSwitchesSheet() {
        val vm = open(testVersions = false)
        rule.onNodeWithContentDescription("Client mods").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(Tab.HOME, vm.tab)
        rule.onNodeWithText("of ${com.xenoorigin.xenion.engine.ClientTools.TOOLS.size} on", substring = true).assertExists()
        rule.onAllNodesWithContentDescription("Player model", substring = true).assertCountEquals(0)
    }
}
