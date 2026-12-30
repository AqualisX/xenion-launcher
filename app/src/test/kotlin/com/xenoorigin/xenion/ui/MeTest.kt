package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.cloud.Cloud
import com.xenoorigin.xenion.cloud.Look
import org.json.JSONArray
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
import java.util.concurrent.CopyOnWriteArrayList

/** The profile and the achievements through the real view model: with no account, and with one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MeTest {
    @get:Rule val apps = TestApps()
    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }
    private val ID = "55555555-5555-5555-5555-555555555555"
    @Volatile private var card = JSONObject().put("id", ID).put("name", "Me_1").put("avatar", "skin").put("frame", "none").put("accent", "red").put("about", "").put("shown", JSONArray()).put("banner", "tide")
    private val badges = CopyOnWriteArrayList<String>(); @Volatile private var styles = 0; @Volatile private var offline = false

    @Before fun setUp() {
        Cloud.store = MemStore(); Cloud.resetForTest()
        Cloud.transport = { _, url, _, body ->
            when {
                offline -> null
                url.contains("grant_type=") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"$ID"}}"""
                url.endsWith("/rpc/profile_me") -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"${card.getString("banner")}","show_activity":true}"""
                url.endsWith("/rpc/profile_card") -> 200 to card.toString()
                url.endsWith("/rpc/profile_style") -> { val b = JSONObject(body); styles++
                    card = JSONObject(card.toString()).put("avatar", b.get("p_avatar")).put("frame", b.get("p_frame")).put("accent", b.get("p_accent")).put("about", b.get("p_about")).put("shown", b.get("p_shown")); 200 to "\"ok\"" }
                url.endsWith("/rpc/profile_update") -> { card = JSONObject(card.toString()).put("banner", JSONObject(body).get("p_banner")); 200 to "\"ok\"" }
                url.endsWith("/rpc/badges_sync") -> { val a = JSONObject(body).getJSONArray("p_ids"); badges.addAllAbsent((0 until a.length()).map { a.getString(it) })
                    200 to JSONArray(badges.map { JSONObject().put("id", it).put("at", "2026-01-01") }).toString() }
                url.endsWith("/rpc/settings_put") -> 200 to "1"
                else -> 200 to "null"
            }
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) { check(System.currentTimeMillis() < end) { "never happened: $what" }; Thread.sleep(15); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    }
    private fun signIn(vm: LauncherViewModel) { Cloud.signInEmail(File("/tmp"), "a@b.c", "password1"); vm.afterSignIn(); until("signed in") { vm.account != null && vm.me.synced } }

    @Test fun aProfileWithoutAnAccountStaysOnThePhone() {
        val vm = apps.start()
        vm.me.save(Look(avatar = "ember", frame = "gold", about = "hello")) {}
        assertEquals("ember", vm.me.look.avatar)
        assertEquals("hello", apps.start().me.look.about)
        assertEquals("nothing was sent", 0, styles)
    }
    @Test fun whatWasMadeBeforeSigningUpGoesIntoTheNewAccount() {
        val vm = apps.start(); vm.me.save(Look(avatar = "ember", banner = "storm")) {}
        signIn(vm)
        until("sent") { card.getString("avatar") == "ember" && card.getString("banner") == "storm" }
        assertEquals("ember", vm.me.look.avatar)
    }
    @Test fun signingInAgainBringsTheProfileBack() {
        card.put("avatar", "frost").put("about", "from before")
        val vm = apps.start(); vm.me.save(Look(avatar = "ember")) {}
        signIn(vm)
        assertEquals("frost", vm.me.look.avatar); assertEquals("from before", vm.me.look.about); assertEquals(0, styles)
    }
    @Test fun aChangeMadeOfflineIsSentLater() {
        val vm = apps.start(); signIn(vm); offline = true
        var said: String? = "nothing"
        vm.me.save(Look(avatar = "night")) { said = it }
        until("told") { said != "nothing" }
        assertTrue(said!!.contains("connection")); assertEquals("kept here all the same", "night", vm.me.look.avatar)
        offline = false; vm.refreshCloud()
        until("sent") { card.getString("avatar") == "night" }
    }
    @Test fun lookingAroundEarnsAchievements() {
        val vm = apps.start()
        until("today counted") { vm.me.count("regular") == 1 }
        for (i in com.xenoorigin.xenion.ui.world.Island.entries) vm.settings.set(Setting.WorldPlace, i.label)
        until("explorer") { vm.me.has("explorer") }
        until("the banner") { vm.me.fresh.any { it.id == "explorer" } }
        assertFalse(vm.me.has("first_flight"))
        signIn(vm)
        until("sent") { "explorer" in badges }
    }
    @Test fun settingsFromTheAccountAreNotYourDoing() {
        val vm = apps.start(); until("started") { vm.me.count("regular") == 1 }
        val was = vm.me.count("decorator")
        vm.quietly { vm.settings.set(Setting.UiMode, "Light"); vm.settings.set(Setting.Corners, Setting.Corners.options.last()) }
        Thread.sleep(150); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(was, vm.me.count("decorator"))
        vm.settings.set(Setting.UiMode, "Dark"); until("mine") { vm.me.count("decorator") == was + 1 }
    }
    @Test fun badgesFromBeforeComeQuietly() {
        badges += "first_friend"
        val vm = apps.start(); signIn(vm)
        until("there") { vm.me.has("first_friend") }
        assertTrue("an old one isn't announced again", vm.me.fresh.none { it.id == "first_friend" })
    }
}
