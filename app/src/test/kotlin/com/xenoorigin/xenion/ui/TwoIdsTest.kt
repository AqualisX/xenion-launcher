package com.xenoorigin.xenion.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import com.xenoorigin.xenion.cloud.Cloud
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The Fenix ID (this app) and the Minecraft account (the game) are two things: one never fills in for the other. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class TwoIdsTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val calls = java.util.concurrent.CopyOnWriteArrayList<String>()
    @Volatile private var name: String? = null

    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }

    @Before fun setUp() {
        Cloud.store = MemStore(); Cloud.resetForTest()
        Cloud.transport = { _, url, _, _ ->
            calls += url.substringAfterLast('/')
            when {
                url.contains("grant_type=") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"55555555-5555-5555-5555-555555555555"}}"""
                url.endsWith("/rpc/profile_me") -> 200 to """{"name":${name?.let { "\"$it\"" }},"friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                else -> 200 to "null"
            }
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) { check(System.currentTimeMillis() < end) { "never happened: $what" }; Thread.sleep(15); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    }
    private fun player(): LauncherViewModel = apps.start().also { it.addOffline("Steve_77"); until("the Minecraft player") { it.accounts.activeAccount?.name == "Steve_77" } }
    private fun signIn(vm: LauncherViewModel) { Cloud.signInEmail(File("/tmp"), "a@b.c", "password1"); vm.afterSignIn(); until("signed in") { vm.profile != null && vm.notice?.startsWith("Signed in") == true } }

    @Test fun signedOutTheProfileIsNotYourMinecraftName() {
        val vm = player()
        assertEquals("Guest", profileName(vm))
    }

    @Test fun aNewFenixIdAsksForItsOwnName() {
        val vm = player(); signIn(vm)
        assertFalse("the Minecraft name was taken without asking", "profile_update" in calls)
        assertTrue(vm.nameFenixId); assertEquals(Tab.PROFILE, vm.tab)
    }

    @Test fun oneWithANameGoesOnWhereYouWere() {
        name = "Phoenix_1"
        val vm = player(); vm.tab = Tab.FRIENDS; signIn(vm)
        assertFalse(vm.nameFenixId); assertEquals(Tab.FRIENDS, vm.tab); assertEquals("Phoenix_1", profileName(vm))
    }

    @Test fun thePagesSayWhichIdTheyAre() {
        val vm = player(); vm.settings.set(Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.runOnUiThread { vm.tab = Tab.PROFILE }; rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithContentDescription("Fenix ID, selected").assertExists()
        rule.onAllNodesWithText("Steve_77").assertCountEquals(0)
        rule.onNodeWithContentDescription("Minecraft account").assertExists()
    }
}
