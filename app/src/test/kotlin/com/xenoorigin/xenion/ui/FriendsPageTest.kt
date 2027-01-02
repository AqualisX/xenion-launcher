package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import com.xenoorigin.xenion.cloud.Cloud
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class FriendsPageTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val calls = java.util.concurrent.CopyOnWriteArrayList<String>()

    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }

    /** The server knows profiles and lobbies (or is still the one from before). */
    @Volatile private var cards = false
    @Volatile private var alone = false
    private val list = """[
        {"id":"11111111-1111-1111-1111-111111111111","name":"Kim","banner":"aurora","state":"friend","online":true,"version":"1.21.11","server":"play.example.net"},
        {"id":"44444444-4444-4444-4444-444444444444","name":"Ray","banner":"storm","state":"friend","online":false,"version":null,"server":null},
        {"id":"22222222-2222-2222-2222-222222222222","name":"Lee","banner":"tide","state":"incoming","online":false,"version":null,"server":null}
    ]"""

    @Before fun setUp() {
        Cloud.store = MemStore()
        Cloud.resetForTest()
        Cloud.transport = { _, url, _, body ->
            calls += url.substringAfterLast('/') + " " + body
            when {
                url.contains("grant_type=password") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"55555555-5555-5555-5555-555555555555"}}"""
                url.endsWith("/rpc/friends_cards") && alone -> 200 to "[]"
                url.endsWith("/rpc/friends_cards") && !cards -> 404 to "{}"
                url.endsWith("/rpc/friends_cards") -> 200 to """[{"id":"11111111-1111-1111-1111-111111111111","state":"friend","online":true,"version":"1.21.11","server":"play.example.net","lobby":null,
                    "card":{"id":"11111111-1111-1111-1111-111111111111","name":"Kim","banner":"storm","avatar":"ember","about":"Castle builder","mc_name":"Kim_MC","badges":4,"since":"2026-12-01"}}]"""
                url.endsWith("/rpc/lobby_beat") -> 200 to """{"host":null,"members":[],"invites":[]}"""
                url.endsWith("/rpc/lobby_invite") -> 200 to "\"sent\""
                url.endsWith("/rpc/friends_list") -> 200 to list
                url.endsWith("/rpc/profile_me") -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                url.endsWith("/rpc/friend_respond") -> 200 to "true"
                else -> 200 to "[]"
            }
        }
    }

    @After fun tearDown() = Cloud.resetForTest()

    private fun settle(until: () -> Boolean) {
        // Real time, not a count: under a busy full-suite run the IO work behind the page can take a while.
        val end = System.currentTimeMillis() + 30_000
        while (!until() && System.currentTimeMillis() < end) {
            Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100)
        }
    }

    private fun open(): LauncherViewModel {
        val vm = apps.start()
        rule.mainClock.autoAdvance = false
        rule.setContent { FriendsPage(vm) }
        rule.mainClock.advanceTimeBy(500)
        return vm
    }

    @Test fun signedOutShowsTheSignInCard() {
        open()
        settle { rule.onAllNodesWithText("Play together").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Sign in or create a Fenix ID").assertExists()
    }

    /** With nobody there yet the page says so, shows your code, and all of it is in view without scrolling. */
    @Test fun noFriendsYetShowsYourCodeAndHowToAdd() {
        alone = true
        Cloud.signInEmail(RuntimeEnvironment.getApplication().filesDir, "a@b.co", "secret123")
        open()
        settle { rule.onAllNodesWithText("No friends yet").fetchSemanticsNodes().isNotEmpty() && rule.onAllNodesWithText("ABCD2345").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("No friends yet").assertIsDisplayed()
        rule.onNodeWithContentDescription("Friend code ABCD2345. Tap to copy.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Friend's code or name").assertIsDisplayed().performTextInput("KIMC-ODE 1")
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithContentDescription("Send a friend request").assertIsDisplayed().performClick()
        settle { calls.any { "KIMCODE1" in it } }
        assertTrue(calls.toString(), calls.any { "KIMCODE1" in it })
    }

    /** An open profile can be put away again from the profile itself. */
    @Test fun aFriendsProfileCloses() {
        cards = true
        Cloud.signInEmail(RuntimeEnvironment.getApplication().filesDir, "a@b.co", "secret123")
        val vm = open()
        settle { rule.onAllNodesWithText("Kim").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Kim's profile").performClick()
        settle { rule.onAllNodesWithText("Kim_MC").fetchSemanticsNodes().isNotEmpty() }; rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithContentDescription("Close Kim's profile").performClick(); rule.mainClock.advanceTimeBy(1_000)
        org.junit.Assert.assertNull(vm.friendShown)
        rule.onNodeWithContentDescription("Friend's code or name").assertIsDisplayed()
    }

    @Test fun showsOnlineOfflineAndRequests() {
        Cloud.signInEmail(RuntimeEnvironment.getApplication().filesDir, "a@b.co", "secret123")
        val vm = open()
        settle { rule.onAllNodesWithText("Online · 1").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("account=${vm.account} friends=${vm.friends?.size} offline=${vm.friendsOffline} cloudOn=${vm.cloudOn} calls=$calls tree=${rule.onRoot().printToString(maxDepth = 6)}",
            rule.onAllNodesWithText("Online · 1").fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithText("Offline · 1").assertExists()
        rule.onNodeWithText("Requests · 1").assertExists()
        rule.onNodeWithText("Playing 1.21.11 on play.example.net").assertExists()
        rule.onNodeWithContentDescription("Accept Lee").performClick()
        settle { calls.any { it.startsWith("friend_respond") } }
        assertTrue(calls.toString(), calls.any { it.startsWith("friend_respond") && it.contains("\"p_accept\":true") && it.contains("22222222") })
    }

    @Test fun aFriendsProfileOpensAndTheyCanBeInvited() {
        cards = true
        Cloud.signInEmail(RuntimeEnvironment.getApplication().filesDir, "a@b.co", "secret123")
        val vm = open()
        settle { rule.onAllNodesWithText("Kim").fetchSemanticsNodes().isNotEmpty() }
        vm.party.soon(); settle { vm.party.canInvite && !vm.party.busy }
        rule.onNodeWithContentDescription("Kim's profile").performClick()
        settle { rule.onAllNodesWithText("Kim_MC").fetchSemanticsNodes().isNotEmpty() }; rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("Castle builder").assertExists(); rule.onNodeWithContentDescription("Play on play.example.net with Kim").assertExists()
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Invite Kim to your lobby"))[0].performClick()
        settle { calls.any { it.startsWith("lobby_invite") } }
        assertTrue(calls.toString(), calls.any { it.startsWith("lobby_invite") && "11111111" in it })
        // removing asks first
        rule.onNodeWithContentDescription("Remove Kim from your friends").performClick(); rule.mainClock.advanceTimeBy(300)
        assertTrue(calls.none { it.startsWith("friend_remove") })
        rule.onNodeWithText("Yes, remove").performClick(); settle { calls.any { it.startsWith("friend_remove") } }
        assertTrue(calls.any { it.startsWith("friend_remove") })
    }
}
