package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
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

/** The Mods page: two cards at a time, one on each side of you. Modrinth is played by eight made-up mods. */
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
        rule.setContent { ModsPage(vm, GlassBackdrop(), still = true) }
        until("Modrinth answered") { vm.room.pages > 1 }
        rule.runOnIdle { vm.room.turn(1) }
        rule.waitForIdle()
    }

    private fun until(what: String, done: () -> Boolean) = rule.waitUntil(what, 8_000) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); done() }
    private fun sees(vararg t: String) { for (x in t) rule.onNodeWithText(x).assertExists() }

    @Test fun twoModsAtATime() {
        sees("Mod 0", "Mod 1", "Does 0"); rule.onNodeWithText("Mod 2").assertDoesNotExist()
        rule.onNodeWithContentDescription("Next two").performClick(); rule.waitForIdle()
        sees("Mod 2", "Mod 3"); rule.onNodeWithText("Mod 0").assertDoesNotExist()
        rule.onNodeWithContentDescription("Previous two").performClick(); rule.waitForIdle()
        sees("Mod 0", "Mod 1")
    }

    @Test fun aSwipeTurnsThePage() {
        rule.onNodeWithContentDescription("Swipe for the next two").performTouchInput { swipeLeft(durationMillis = 400) }
        rule.waitForIdle()
        assertTrue("went on: ${vm.room.page}", vm.room.page > 1)
        val p = vm.room.pair(vm.room.page); sees(p[0].title, p[1].title)
    }

    @Test fun installAsksWhichGameBesideTheCard() {
        rule.onAllNodesWithText("Install").assertCountEquals(2)[0].performClick(); rule.waitForIdle()
        // its own card and what the question is about
        sees("Install to"); rule.onAllNodesWithText("Mod 0").assertCountEquals(2); rule.onNodeWithText("Mod 1").assertDoesNotExist()
        rule.onNodeWithContentDescription("Back").performClick(); rule.waitForIdle()
        sees("Mod 0", "Mod 1")
        rule.onAllNodesWithText("Install")[1].performClick(); rule.waitForIdle()
        sees("Install to"); rule.onAllNodesWithText("Mod 1").assertCountEquals(2); rule.onNodeWithText("Mod 0").assertDoesNotExist()
    }

    @Test fun versionsAreListedBesideTheCard() {
        rule.onAllNodesWithText("Versions")[0].performClick()
        until("the versions came") { vm.pieceVersions != null }; rule.waitForIdle()
        sees("9.9"); assertEquals("m0", vm.room.asking?.id)
        rule.onAllNodesWithText("Mod 0").assertCountEquals(2)
    }

    @Test fun thePartsAndYoursChangeWhatIsShown() {
        rule.onNodeWithContentDescription("Shaders").performClick(); assertEquals(Hall.SHADERS, vm.room.hall)
        rule.onNodeWithContentDescription("Mods").performClick(); rule.onNodeWithContentDescription("Yours").performClick()
        until("yours were read") { vm.room.own(Hall.MODS) != null }; rule.waitForIdle()
        rule.onNode(hasText("No mods yet.") or hasContentDescription("Fenix Client")).assertExists()
    }

    @Test fun thePlanetChangesTheGame() {
        rule.onNode(hasContentDescription("Change game", substring = true)).performClick(); rule.waitForIdle()
        sees("Which game?", "Mod 0")
    }
}
