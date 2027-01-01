package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** The Mods page: the list, and beside it the one you picked. Modrinth is played by eight made-up mods. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-hdpi")
class ModsPageTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createComposeRule()
    private lateinit var vm: LauncherViewModel

    @get:Rule val heard = SnapshotsHeard()

    @Before fun open() {
        val app = RuntimeEnvironment.getApplication() as Application
        app.getSharedPreferences("xenion", 0).edit().clear().commit(); File(app.filesDir, "games.json").delete()
        val dir = apps.start().gameDir
        for (v in GameVersions.ALL) GameVersions.dataDir(dir.parentFile!!, v).deleteRecursively()
        dir.deleteRecursively()
        for (id in listOf("1.21.11", "26.3")) FakeGame.install(dir, GameVersions.ALL.first { it.id == id })
        vm = apps.start()
        vm.store = object : Store {
            override fun get(url: String): String = when {
                "/projects?" in url -> "[]"
                "/version" in url && "/search" !in url -> """[{"id":"v","project_id":"m0","version_number":"9.9","version_type":"release","dependencies":[],"files":[{"url":"https://cdn.modrinth.com/data/m0/m.jar","filename":"m.jar","primary":true,"size":3,"hashes":{"sha512":"${"a".repeat(128)}"}}]}]"""
                else -> """{"total_hits":8,"hits":[${(0..7).joinToString { """{"project_id":"m$it","slug":"m$it","title":"Mod $it","description":"Does $it","author":"me","downloads":5}""" }}]}"""
            }
            override fun download(d: ModDownload, dir: File, ext: String): File = error("nothing is downloaded here")
        }
        rule.setContent { ModsPage(vm, GlassBackdrop()) }
        until("Modrinth answered") { vm.room.pieces.size > 2 }
        rule.runOnIdle { vm.room.pick(vm.room.pieces[2]) }
        rule.waitForIdle()
    }

    private fun until(what: String, done: () -> Boolean) = rule.waitUntil(what, 8_000) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); done() }
    private fun sees(vararg t: String) { for (x in t) rule.onNodeWithText(x).assertExists() }

    /** In the list and, when picked, beside it too. */
    private fun times(text: String, n: Int) = rule.onAllNodesWithText(text).assertCountEquals(n)

    @Test fun tappingOneShowsItBesideTheList() {
        times("Mod 0", 2); times("Mod 1", 1); sees("Does 0")
        rule.onNodeWithText("Mod 1").performClick(); rule.waitForIdle()
        times("Mod 0", 1); times("Mod 1", 2); sees("Does 1")
    }

    @Test fun installAsksWhichGameBesideTheList() {
        // the last Install is the big one beside the list
        rule.onAllNodesWithText("Install").onLast().performClick(); rule.waitForIdle()
        sees("Install to"); times("Mod 0", 2); assertEquals("m0", vm.room.asking?.id)
        rule.onNodeWithContentDescription("Back").performClick(); rule.waitForIdle()
        sees("Does 0")
    }

    @Test fun installOnARowPicksItToo() {
        rule.onNode(hasText("Mod 1") and hasClickAction()).onChildren().filterToOne(hasText("Install")).performClick(); rule.waitForIdle()
        sees("Install to"); assertEquals("m1", vm.room.asking?.id); assertEquals("m1", vm.room.chosen?.id)
    }

    @Test fun versionsAreListedBesideTheList() {
        rule.onNodeWithText("Versions").performClick()
        until("the versions came") { vm.pieceVersions != null }; rule.waitForIdle()
        sees("9.9"); assertEquals("m0", vm.room.asking?.id)
    }

    @Test fun thePartsAndInstalledChangeWhatIsShown() {
        rule.onNodeWithContentDescription("Shaders").performClick(); assertEquals(Hall.SHADERS, vm.room.hall)
        rule.onNodeWithContentDescription("Mods").performClick(); rule.onNodeWithContentDescription("Installed").performClick()
        until("yours were read") { vm.room.own(Hall.MODS) != null }; rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("No mods yet", substring = true) or hasText("Fenix Client")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun searchingAndClearing() {
        rule.onNodeWithContentDescription("Search mods").performTextInput("map"); assertEquals("map", vm.room.shelf.query)
        rule.onNodeWithContentDescription("Clear search").performClick(); assertEquals("", vm.room.shelf.query)
    }

    @Test fun theChipChangesTheGame() {
        rule.onNode(hasContentDescription("Change game", substring = true)).performClick(); rule.waitForIdle()
        sees("Which game?", "Mod 0")
    }
}
