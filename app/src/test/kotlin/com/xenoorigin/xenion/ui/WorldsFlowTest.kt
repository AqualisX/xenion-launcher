package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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

/** Play on Home, a game in space, Launch, then the world or server (or the main menu). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w900dp-h430dp-land-mdpi")
class WorldsFlowTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app get() = RuntimeEnvironment.getApplication() as Application
    private val v = GameVersions.ALL.first { it.id == "1.21.11" }

    @org.junit.Before fun phone() {
        app.getSharedPreferences("xenion", 0).edit().clear().commit()
        val vm = LauncherViewModel(app)
        vm.gameDir.deleteRecursively(); vm.dataDir.deleteRecursively()
        FakeGame.install(vm.gameDir, v)
    }

    private fun world(name: String, hoursAgo: Int, version: String = v.id) {
        val dir = LauncherViewModel(app).dataDir
        val data = Tag.Compound(linkedMapOf("Data" to Tag.Compound(linkedMapOf(
            "LevelName" to Tag.Str(name), "LastPlayed" to Tag.TLong(System.currentTimeMillis() - hoursAgo * 3_600_000L), "GameType" to Tag.TInt(0),
            "Version" to Tag.Compound(linkedMapOf("Name" to Tag.Str(version))),
        ))))
        File(dir, "saves/$name").mkdirs()
        File(dir, "saves/$name/level.dat").writeBytes(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(Nbt.write(data)) } }.toByteArray())
    }

    private fun open(): LauncherViewModel {
        val vm = LauncherViewModel(app)
        vm.pinger = { null }   // no real network in tests
        vm.settings.set(Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        return vm
    }

    /** Files are read and planets made on other threads; the clock only moves by hand, so step it until [done]. */
    private fun settle(what: String, done: () -> Boolean) {
        repeat(300) { if (done()) return; Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) }
        throw AssertionError("never: $what")
    }
    private fun shows(m: SemanticsMatcher) = rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    private fun tap(m: SemanticsMatcher) { rule.onNode(m).performClick(); rule.mainClock.advanceTimeBy(2_500) }
    private fun desc(s: String) = hasContentDescription(s, substring = true)
    private val button = hasClickAction()

    /** Home, then space, then Launch. */
    private fun choose(vm: LauncherViewModel, waitFor: String?) {
        tap(hasText("Play") and button)
        assertEquals("Play goes to the game first", Tab.GAMES, vm.tab); assertFalse(vm.choosing)
        tap(hasText("Launch") and button)
        org.junit.Assert.assertTrue(vm.choosing)
        if (waitFor != null) settle(waitFor) { shows(desc(waitFor)) }
        rule.mainClock.advanceTimeBy(3_000)
    }

    @Test fun playThenLaunchThenAWorld() {
        world("Old one", 90); world("My World", 1)
        val vm = open()
        choose(vm, "My World")
        // the last played world is picked already, with how it is played
        rule.onNode(desc("My World, Survival") and desc("picked")).assertExists()
        tap(desc("Old one"))
        rule.onNode(desc("Old one") and desc("picked")).assertExists()
        assertFalse(vm.launching)
        tap(hasText("Play") and button)
        assertEquals(QuickTarget.World("Old one"), vm.quickTarget)
        settle("the game starts") { vm.launching || vm.checkingMods }
    }

    @Test fun theMainMenuIsOneTapAway() {
        world("My World", 1)
        val vm = open()
        vm.selectQuickTarget(QuickTarget.World("My World"))
        choose(vm, "My World")
        tap(hasText("Main menu") and button)
        assertEquals(QuickTarget.MainMenu, vm.quickTarget)
        settle("the game starts") { vm.launching || vm.checkingMods }
    }

    @Test fun aWorldFromAnotherVersionAsksFirst() {
        world("Museum", 5, version = "1.21.4")
        val vm = open()
        choose(vm, "Museum")
        tap(hasText("Play") and button)
        rule.onNodeWithText("Open Museum?").assertExists()
        assertFalse(vm.launching || vm.checkingMods)
        tap(hasText("Play anyway") and button)
        settle("the game starts") { vm.launching || vm.checkingMods }
    }

    @Test fun withoutWorldsTheGameOpensItsMenu() {
        val vm = open()
        choose(vm, null)
        rule.onNodeWithText("No worlds yet").assertExists()
        rule.onAllNodes(hasText("Play") and button).assertCountEquals(0)
        tap(hasText("Main menu") and button)
        assertEquals(QuickTarget.MainMenu, vm.quickTarget)
    }

    @Test fun manyWorldsHavePagesAndCanBeFound() {
        for (i in 1..8) world("World $i", i)
        val vm = open()
        choose(vm, "World 6")
        rule.onAllNodes(desc("World 7")).assertCountEquals(0)
        tap(desc("Next page"))
        settle("page two") { shows(desc("World 7")) }
        rule.onAllNodes(desc("World 6")).assertCountEquals(0)
        rule.onNode(hasContentDescription("Find a world")).performTextInput("d 3")
        settle("found") { shows(desc("World 3")) }
        rule.onAllNodes(desc("World 7")).assertCountEquals(0)
    }

    @Test fun backGoesToTheGameAndLeavingForgets() {
        world("My World", 1)
        val vm = open()
        choose(vm, "My World")
        tap(hasContentDescription("Back"))
        assertFalse(vm.choosing); assertEquals(Tab.GAMES, vm.tab)
        rule.onNode(hasText("Launch") and button).assertExists()
        rule.runOnUiThread { vm.choosing = true; vm.tab = Tab.HOME }
        rule.mainClock.advanceTimeBy(1_000)
        assertFalse(vm.choosing)
    }

    // ------------------------------------------------------------------------------------------ servers

    private fun servers(vm: LauncherViewModel) { choose(vm, null); tap(hasContentDescription("Servers")) }

    @Test fun addServerWritesTheGamesListAndPicksIt() {
        val vm = open()
        servers(vm)
        tap(hasText("Add server") and button)
        rule.onNode(hasContentDescription("Server name")).performTextInput("Home")
        rule.onNode(hasContentDescription("Server address")).performTextInput("a b")
        tap(hasText("Add") and button)
        rule.onNodeWithText("That address doesn't look right.").assertExists()
        assertFalse(File(vm.dataDir, "servers.dat").exists())
        rule.onNode(hasContentDescription("Server address")).performTextReplacement("10.0.0.5")
        tap(hasText("Add") and button)
        assertEquals(ServerRead.Ok(listOf(ServerEntry("Home", "10.0.0.5"))), ServerList.read(vm.dataDir))
        settle("it is there, picked") { shows(desc("Home") and desc("picked")) }
        tap(hasText("Play") and button)
        assertEquals(QuickTarget.Server("10.0.0.5"), vm.quickTarget)
    }

    @Test fun aServerSaysWhoIsOnAndOneThatIsAwaySaysSo() {
        val dir = LauncherViewModel(app).dataDir
        ServerList.add(dir, "Lobby", "play.example.net"); ServerList.add(dir, "Old box", "old.example.net")
        val vm = open()
        vm.pinger = { a -> if (a.startsWith("play")) ServerStatus(listOf(Run("Welcome to the Lobby", 0xFFAA00, bold = true)), 12, 100, "Paper 1.21.11", null, 42) else null }
        servers(vm)
        settle("answers") { shows(desc("Lobby, 12 of 100 players, 42 ms")) && shows(desc("Old box, Can't reach right now")) }
        rule.onNode(desc("Lobby") and desc("Welcome to the Lobby")).assertExists()
        tap(desc("Old box"))
        tap(hasText("Play") and button)
        assertEquals("it can still be tried", QuickTarget.Server("old.example.net"), vm.quickTarget)
    }

    @Test fun theSameServerTwiceIsOnePlanet() {
        val dir = LauncherViewModel(app).dataDir
        repeat(2) { ServerList.add(dir, "Home", "10.0.0.5") }
        val vm = open()
        servers(vm)
        settle("the server") { shows(desc("Home, ")) }
        rule.onAllNodes(desc("Home, ")).assertCountEquals(1)
    }
}
