package com.xenoorigin.xenion.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.xenoorigin.xenion.cloud.Cloud
import com.xenoorigin.xenion.cloud.DiscordLink
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Linking Discord from the profile: a code, then "linked" once the bot has had it, and undoing it. The server is pretend. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w900dp-h420dp-land-xhdpi")
class DiscordLinkTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @get:Rule val apps = TestApps()
    private val calls = java.util.concurrent.CopyOnWriteArrayList<String>()
    @Volatile private var linked = "false"
    @Volatile private var code = "\"WXYZ2345\""

    @Before fun setUp() {
        Cloud.store = object : Cloud.Store { var kept: String? = null; override fun save(filesDir: File, refresh: String) { kept = refresh }; override fun load(filesDir: File) = kept; override fun clear(filesDir: File) { kept = null } }
        Cloud.resetForTest()
        Cloud.transport = { _, url, _, _ ->
            val fn = url.substringAfterLast('/'); calls += fn
            when {
                url.contains("grant_type=") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"55555555-5555-5555-5555-555555555555"}}"""
                fn == "profile_me" -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                fn == "me_discord" -> 200 to linked
                fn == "me_discord_code" -> 200 to code
                fn == "me_discord_unlink" -> { linked = "false"; 200 to "true" }
                else -> 200 to "null"
            }
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) { check(System.currentTimeMillis() < end) { "never happened: $what" }; rule.mainClock.advanceTimeBy(300); Thread.sleep(15); org.robolectric.shadows.ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS) }
    }
    private fun there(said: String) = rule.onAllNodesWithContentDescription(said).fetchSemanticsNodes().isNotEmpty()
    private fun profile(signedIn: Boolean = true): LauncherViewModel {
        val vm = apps.start()
        if (signedIn) { Cloud.signInEmail(File("/tmp"), "a@b.c", "password1"); vm.afterSignIn(); until("signed in") { vm.profile != null } }
        rule.mainClock.autoAdvance = false
        rule.setContent { ProfilePage(vm) }
        return vm
    }

    @Test fun aCodeThenLinkedOnceTheBotHasHadIt() {
        val vm = profile(); until("the button") { there("Link Discord") }
        rule.onNodeWithContentDescription("Link Discord").performScrollTo().performClick()
        until("the code") { there("Discord code WXYZ2345. Tap to copy.") }
        assertTrue(there("Open Discord"))
        linked = "true"
        until("linked") { there("Unlink Discord") }
        assertEquals("Your Discord is linked", vm.notice)
        assertFalse("the code is gone", there("Discord code WXYZ2345. Tap to copy."))
    }

    @Test fun unlinkingTakesTwoTaps() {
        linked = "true"; profile(); until("the button") { there("Unlink Discord") }
        rule.onNodeWithContentDescription("Unlink Discord").performScrollTo().performClick(); rule.mainClock.advanceTimeBy(600)
        assertFalse("me_discord_unlink" in calls)
        rule.onNodeWithContentDescription("Unlink Discord").performClick()
        until("unlinked") { there("Link Discord") }
        assertTrue("me_discord_unlink" in calls)
    }

    @Test fun noCodeSaysSo() {
        code = "null"; profile(); until("the button") { there("Link Discord") }
        rule.onNodeWithContentDescription("Link Discord").performScrollTo().performClick()
        until("why not") { rule.mainClock.advanceTimeBy(100); runCatching { rule.onNodeWithText("Couldn't get a code. Check your connection and try again.").assertExists() }.isSuccess }
    }

    @Test fun nothingWithoutAFenixIdOrBeforeWeKnow() {
        profile(signedIn = false); rule.mainClock.advanceTimeBy(2_000)
        rule.onAllNodesWithContentDescription("Link Discord").assertCountEquals(0)
        assertFalse("me_discord" in calls)
    }

    @Test fun oddAnswersAreNotBelieved() {
        Cloud.signInEmail(File("/tmp"), "a@b.c", "password1")
        linked = "null"; assertNull(DiscordLink.linked(File("/tmp")))
        code = "\"<b>\""; assertNull(DiscordLink.code(File("/tmp")))
        code = "\"WXYZ2345\""; assertEquals("WXYZ2345", DiscordLink.code(File("/tmp")))
    }
}
