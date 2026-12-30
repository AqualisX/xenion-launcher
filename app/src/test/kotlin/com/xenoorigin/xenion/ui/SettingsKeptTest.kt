package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.cloud.Cloud
import com.xenoorigin.xenion.cloud.SettingsSync
import com.xenoorigin.xenion.engine.ClientTools
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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

/** "Sign in with the same ID and my settings come back", through the real view model and a pretend server. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsKeptTest {
    @get:Rule val apps = TestApps()
    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }
    private val SNOW = com.xenoorigin.xenion.ui.world.Island.entries[1].label
    private val DESERT = com.xenoorigin.xenion.ui.world.Island.entries[2].label
    /** What the pretend server keeps. */
    @Volatile private var rev = 0
    @Volatile private var data: JSONObject? = null
    @Volatile private var offline = false

    @Before fun setUp() {
        Cloud.store = MemStore(); Cloud.resetForTest()
        Cloud.transport = { _, url, _, body ->
            when {
                offline -> null
                url.contains("grant_type=") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"55555555-5555-5555-5555-555555555555"}}"""
                url.endsWith("/rpc/settings_get") -> 200 to (data?.let { JSONObject().put("rev", rev).put("data", it).toString() } ?: "null")
                url.endsWith("/rpc/settings_put") -> { data = JSONObject(body).getJSONObject("p_data"); rev++; 200 to "$rev" }
                url.endsWith("/rpc/profile_me") -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                else -> 200 to "null"
            }
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) { check(System.currentTimeMillis() < end) { "never happened: $what" }; Thread.sleep(15); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    }
    private fun signedIn(): LauncherViewModel {
        val vm = apps.start()
        Cloud.signInEmail(File("/tmp"), "a@b.c", "password1")
        vm.afterSignIn()
        until("settings kept") { vm.keeping == LauncherViewModel.Keeping.KEPT }
        return vm
    }

    @Test fun aNewAccountTakesThisPhonesSettings() {
        val vm = apps.start(); vm.settings.set(Setting.WorldPlace, SNOW)
        signedInOn(vm)
        assertEquals(SNOW, JSONObject(data!!.getString(SettingsSync.LAUNCHER)).getString(Setting.WorldPlace.key))
        assertFalse("nothing about the Minecraft account goes along", data.toString().contains("uuid"))
    }
    private fun signedInOn(vm: LauncherViewModel) {
        Cloud.signInEmail(File("/tmp"), "a@b.c", "password1"); vm.afterSignIn()
        until("settings kept") { vm.keeping == LauncherViewModel.Keeping.KEPT }
    }

    @Test fun signingInAgainBringsThemBack() {
        rev = 4
        data = JSONObject().put(SettingsSync.LAUNCHER, JSONObject().put(Setting.WorldPlace.key, DESERT).toString())
            .put("client/1.21.11", "fps=0\nwings=1").put(SettingsSync.WEAR, "{\"shop_cape\":\"cape_ember\"}")
        val vm = apps.start(); vm.settings.set(Setting.WorldPlace, SNOW)
        signedInOn(vm)
        assertEquals(DESERT, vm.settings.choice(Setting.WorldPlace))
        val client = ClientTools.read(vm.dataDir)
        assertEquals("0", client["fps"]); assertEquals("owning things is the server's word, never the file's", "0", client["wings"])
        assertEquals("nothing was sent up", 4, rev)
        until("the notice") { vm.notice == "Signed in. Your settings are back." }
    }

    @Test fun aChangeIsKeptAndSigningOutWaitsForIt() {
        val vm = signedIn(); val before = rev
        vm.settings.set(Setting.WorldPlace, DESERT); vm.signOut()
        until("signed out") { vm.account == null }
        assertTrue(rev > before)
        assertEquals(DESERT, JSONObject(data!!.getString(SettingsSync.LAUNCHER)).getString(Setting.WorldPlace.key))
    }

    @Test fun offlineChangesNothingHere() {
        val vm = signedIn(); offline = true
        vm.settings.set(Setting.WorldPlace, DESERT)
        runBlocking { assertFalse(vm.syncSettings()) }
        assertEquals(DESERT, vm.settings.choice(Setting.WorldPlace)); assertEquals(LauncherViewModel.Keeping.OFFLINE, vm.keeping)
    }
}
