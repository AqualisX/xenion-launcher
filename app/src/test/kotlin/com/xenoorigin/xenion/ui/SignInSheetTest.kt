package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertCountEquals
import com.xenoorigin.xenion.cloud.Cloud
import org.junit.After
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
class SignInSheetTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }

    @Before fun setUp() { Cloud.store = MemStore(); Cloud.resetForTest() }
    @After fun tearDown() = Cloud.resetForTest()

    private fun open(clientId: String): LauncherViewModel {
        val vm = LauncherViewModel(RuntimeEnvironment.getApplication() as Application)
        rule.mainClock.autoAdvance = false
        rule.setContent { SignInSheet(vm, googleClientId = clientId) {} }
        rule.mainClock.advanceTimeBy(1_000)
        return vm
    }

    @Test fun signInSheetHidesGoogleWithoutClientId() {
        open("")
        rule.onAllNodesWithText("Continue with Google").assertCountEquals(0)
        rule.onNodeWithText("Sign in").assertExists()
    }

    @Test fun googleShowsWithClientId() {
        open("123-abc.apps.googleusercontent.com")
        rule.onNodeWithText("Continue with Google").assertExists()
    }

    @Test fun wrongPasswordShowsMessage() {
        Cloud.transport = { _, url, _, _ ->
            if (url.contains("grant_type=password")) 400 to """{"error_code":"invalid_credentials"}""" else 404 to ""
        }
        open("")
        rule.onNodeWithContentDescription("Email").performTextInput("a@b.co")
        rule.onNodeWithContentDescription("Password").performTextInput("wrongpass1")
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Sign in").performClick()
        // the sign-in runs off the main thread: let it finish, then draw again
        repeat(50) {
            if (rule.onAllNodesWithText("Wrong email or password.").fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100)
        }
        rule.onNodeWithText("Wrong email or password.").assertExists()
    }
}
