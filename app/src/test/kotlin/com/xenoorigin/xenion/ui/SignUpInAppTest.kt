package com.xenoorigin.xenion.ui

import android.app.Application
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

/** Making an account from inside the whole app (not the sheet on its own): the tap must reach the server. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class SignUpInAppTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val calls = java.util.concurrent.CopyOnWriteArrayList<String>()

    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }

    @Before fun setUp() {
        Cloud.store = MemStore(); Cloud.resetForTest()
        Cloud.transport = { _, url, _, _ ->
            synchronized(calls) { calls += url }
            if (url.endsWith("/auth/v1/signup")) 200 to """{"id":"x","email":"a@b.co"}""" else 200 to "[]"
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun signUpFrom(tab: Tab, entry: String) {
        val vm = apps.start()
        vm.settings.set(Setting.AcceptedTerms, 99)
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        rule.runOnUiThread { vm.tab = tab }
        rule.mainClock.advanceTimeBy(3_000)
        if (tab == Tab.COSMETICS) { rule.onNodeWithContentDescription("Show my stuff").performClick(); rule.mainClock.advanceTimeBy(500) }
        rule.onNodeWithContentDescription(entry).performClick()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithContentDescription("Email").performTextInput("a@b.co")
        rule.onNodeWithContentDescription("Password").performTextInput("goodpass12")
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Create account").performClick()
        repeat(60) {
            if (synchronized(calls) { calls.any { it.endsWith("/auth/v1/signup") } }) return
            Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100)
        }
        throw AssertionError("Create account never reached the server; calls=$calls")
    }

    @Test fun fromShop() = signUpFrom(Tab.COSMETICS, "Sign in or create a Fenix account")
    @Test fun fromProfile() = signUpFrom(Tab.PROFILE, "Sign in or create account")
}
