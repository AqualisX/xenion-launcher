package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performTextInput
import com.xenoorigin.xenion.quick.Nbt
import com.xenoorigin.xenion.quick.QuickTarget
import com.xenoorigin.xenion.quick.ServerEntry
import com.xenoorigin.xenion.quick.ServerList
import com.xenoorigin.xenion.quick.ServerRead
import com.xenoorigin.xenion.quick.ServerStatus
import com.xenoorigin.xenion.quick.Run
import com.xenoorigin.xenion.quick.Tag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream

/** Home: the "Where" line in the Play box and the sheet that picks a world or a server. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1600dp-h1100dp-land-mdpi")
class QuickJoinHomeTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun open(): LauncherViewModel {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = LauncherViewModel(app)
        vm.pinger = { null }   // no real network in tests
        vm.settings.set(Setting.AcceptedTerms, 99)
        File(vm.dataDir, "saves").deleteRecursively()
        val data = Tag.Compound(linkedMapOf("Data" to Tag.Compound(linkedMapOf(
            "LevelName" to Tag.Str("My World"), "LastPlayed" to Tag.TLong(System.currentTimeMillis() - 3_600_000),
            "Version" to Tag.Compound(linkedMapOf("Name" to Tag.Str(vm.version.id))),
        ))))
        File(vm.dataDir, "saves/My World").mkdirs()
        File(vm.dataDir, "saves/My World/level.dat").writeBytes(
            ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(Nbt.write(data)) } }.toByteArray())
        vm.refreshPlaces()
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        return vm
    }

    /**
     * Lazy lists scroll with an animation and this test's clock only moves by hand, so the screen is tall enough
     * for the whole sheet to show without scrolling.
     */
    private fun sheetItem(m: SemanticsMatcher) = rule.onNode(m)

    @org.junit.Before fun cleanGameFolder() {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        LauncherViewModel(app).dataDir.deleteRecursively()
    }

    private fun openSheet() {
        rule.onNodeWithContentDescription("All worlds and servers").performClick()
        rule.mainClock.advanceTimeBy(1_000)
    }

    @Test fun allLinkOpensTheSheet() {
        open()
        openSheet()
        rule.onNodeWithText("Main menu").assertExists()
        rule.onNodeWithText("My World").assertExists()
        sheetItem(hasText("Add server")).assertExists()
    }

    @Test fun pickingAWorldNamesItOnHome() {
        val vm = open()
        openSheet()
        rule.onNodeWithText("My World").performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(QuickTarget.World("My World"), vm.quickTarget)
        // back on Home, the play panel shows the world, picked
        rule.onAllNodesWithContentDescription("My World, ", substring = true).assertCountEquals(1)
        rule.onNodeWithContentDescription("My World, ", substring = true).assertExists()
        rule.onAllNodesWithContentDescription(", picked", substring = true).assertCountEquals(1)
    }

    @Test fun addServerWritesTheGamesList() {
        val vm = open()
        openSheet()
        sheetItem(hasContentDescription("Server name")).performTextInput("Home")
        sheetItem(hasContentDescription("Server address")).performTextInput("10.0.0.5")
        sheetItem(hasText("Add") and hasClickAction()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(ServerRead.Ok(listOf(ServerEntry("Home", "10.0.0.5"))), ServerList.read(vm.dataDir))
        sheetItem(hasText("10.0.0.5", substring = true)).assertExists()
    }

    @Test fun badAddressWritesNothing() {
        val vm = open()
        openSheet()
        sheetItem(hasContentDescription("Server name")).performTextInput("Home")
        sheetItem(hasContentDescription("Server address")).performTextInput("a b")
        sheetItem(hasText("Add") and hasClickAction()).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        sheetItem(hasText("That address doesn't look right.")).assertExists()
        assertFalse(File(vm.dataDir, "servers.dat").exists())
    }

    @Test fun twoSameServersDoNotCrashTheSheet() {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val dir = LauncherViewModel(app).dataDir
        repeat(2) { ServerList.add(dir, "Home", "10.0.0.5") }
        open()
        openSheet()
        rule.onAllNodesWithContentDescription("Home, 10.0.0.5", substring = true).assertCountEquals(2)
    }

    @Test fun playerStepsOutWhileTheSheetIsOpen() {
        open()
        rule.onNodeWithContentDescription("Player model", substring = true).assertExists()
        openSheet()
        rule.onAllNodesWithContentDescription("Player model", substring = true).assertCountEquals(0)
    }

    /** Pings run on other threads; the clock only moves by hand, so step it until [done] or give up. */
    private fun settle(done: () -> Boolean) {
        repeat(100) { if (done()) return; Thread.sleep(20); rule.mainClock.advanceTimeBy(100) }
    }

    private fun withServer() {
        val app = RuntimeEnvironment.getApplication() as Application
        ServerList.add(LauncherViewModel(app).dataDir, "Lobby", "play.example.net")
    }

    @Test fun anUnreachableServerSaysSoAndCanStillBePicked() {
        withServer()
        val vm = open()
        vm.pinger = { null }
        openSheet()
        settle { vm.serverInfo["play.example.net"] == com.xenoorigin.xenion.quick.PingState.Unreachable }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Can't reach right now", substring = true).assertExists()
        rule.onNodeWithContentDescription("Lobby, play.example.net", substring = true).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(QuickTarget.Server("play.example.net"), vm.quickTarget)
    }

    @Test fun aReachedServerShowsItsMessageAndPlayers() {
        withServer()
        val vm = open()
        vm.pinger = { ServerStatus(listOf(Run("Welcome to the Lobby", 0xFFAA00, bold = true)), 12, 100, "Paper 1.21.11", null, 42) }
        openSheet()
        settle { vm.serverInfo["play.example.net"] is com.xenoorigin.xenion.quick.PingState.Done }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Welcome to the Lobby", substring = true).assertExists()
        rule.onNodeWithText("12/100").assertExists()
        rule.onNodeWithText("42 ms").assertExists()
    }

    @Test fun aWorldWithAPictureSaysSo() {
        val vm = open()
        File(vm.dataDir, "saves/My World/icon.png").writeBytes(byteArrayOf(1, 2, 3))
        openSheet()
        rule.mainClock.advanceTimeBy(500)
        rule.onAllNodesWithContentDescription("My World picture", substring = true).assertCountEquals(1)
    }
}
