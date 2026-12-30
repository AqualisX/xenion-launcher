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
    @get:Rule(order = -1) val apps = TestApps()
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
        val vm = apps.start()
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

    @Test fun theAppCarriesItsGoogleId() {
        org.junit.Assert.assertTrue(com.xenoorigin.xenion.BuildConfig.GOOGLE_WEB_CLIENT_ID.endsWith(".apps.googleusercontent.com"))
    }

    private fun tapGoogle(answer: com.xenoorigin.xenion.cloud.GoogleSignIn.Answer, says: String) {
        val vm = apps.start()
        rule.mainClock.autoAdvance = false
        rule.setContent { SignInSheet(vm, googleClientId = "123-abc.apps.googleusercontent.com", google = { _, _ -> answer }) {} }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Continue with Google").performClick()
        repeat(50) {
            if (rule.onAllNodesWithText(says).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100)
        }
        rule.onNodeWithText(says).assertExists()
    }

    @Test fun googleThatFailsSaysWhy() = tapGoogle(
        com.xenoorigin.xenion.cloud.GoogleSignIn.Answer.Failed("Google sign-in didn't work on this phone. (no account)"),
        "Google sign-in didn't work on this phone. (no account)",
    )

    @Test fun aGoogleTokenTheServerRefusesDoesNotBlameAPassword() {
        Cloud.transport = { _, _, _, _ -> 400 to """{"error_code":"validation_failed"}""" }
        tapGoogle(com.xenoorigin.xenion.cloud.GoogleSignIn.Answer.Token("t", "n"), "Google sign-in was refused by Fenix. Try again in a few minutes.")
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

    @Test fun createAccountSendsSignUp() {
        val calls = java.util.concurrent.CopyOnWriteArrayList<String>()
        Cloud.transport = { _, url, _, _ ->
            calls += url
            if (url.endsWith("/auth/v1/signup")) 200 to """{"id":"x","email":"a@b.co"}""" else 404 to ""
        }
        open("")
        rule.onNodeWithContentDescription("Email").performTextInput("a@b.co")
        rule.onNodeWithContentDescription("Password").performTextInput("goodpass12")
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Create account").performClick()
        repeat(50) {
            if (calls.any { it.endsWith("/auth/v1/signup") }) return
            Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100)
        }
        throw AssertionError("Create account never called sign-up; calls=$calls")
    }

    @Test fun createAccountWithEmptyBoxesSaysWhatsMissing() {
        open("")
        rule.onNodeWithText("Create account").performClick()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Type your email and a password first.").assertExists()
    }

    @Test fun createAccountWithoutAtSaysEmailLooksWrong() {
        open("")
        rule.onNodeWithContentDescription("Email").performTextInput("myname")
        rule.onNodeWithContentDescription("Password").performTextInput("goodpass12")
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("Create account").performClick()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithText("That doesn't look like an email address. It needs an @, like name@gmail.com.").assertExists()
    }
}
