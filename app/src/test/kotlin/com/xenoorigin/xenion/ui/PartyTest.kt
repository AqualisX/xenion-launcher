package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.cloud.Cloud
import org.json.JSONArray
import org.json.JSONObject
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
import java.util.concurrent.CopyOnWriteArrayList

/** Inviting friends into your lobby, through the real view model and a pretend server. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PartyTest {
    @get:Rule val apps = TestApps()
    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }
    private val me = "55555555-5555-5555-5555-555555555555"; private val kim = "11111111-1111-1111-1111-111111111111"; private val ray = "22222222-2222-2222-2222-222222222222"
    private val calls = CopyOnWriteArrayList<Pair<String, String>>()
    @Volatile private var host: String? = null
    private val members = CopyOnWriteArrayList<String>(); private val invites = CopyOnWriteArrayList<String>()
    @Volatile private var answer = "sent"; @Volatile private var old = false
    private fun card(id: String) = JSONObject().put("id", id).put("name", mapOf(me to "Me_1", kim to "Kim", ray to "Ray")[id])

    @Before fun setUp() {
        Cloud.store = MemStore(); Cloud.resetForTest()
        Cloud.transport = { _, url, _, body ->
            val fn = url.substringAfterLast('/'); calls += fn to body
            when {
                url.contains("grant_type=") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"$me"}}"""
                fn == "profile_me" -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                fn == "profile_card" -> 200 to card(me).toString()
                fn == "lobby_beat" -> if (old) 404 to "{}" else 200 to JSONObject().put("host", host ?: JSONObject.NULL).put("members", JSONArray(members.map(::card))).put("invites", JSONArray(invites.map(::card))).toString()
                fn == "lobby_invite" -> { if (answer == "sent") { host = me; members.addIfAbsent(me) }; 200 to "\"$answer\"" }
                fn == "lobby_answer" -> { invites.clear(); if (JSONObject(body).getBoolean("p_accept")) { host = kim; members.addAll(listOf(kim, me)); 200 to "\"joined\"" } else 200 to "\"declined\"" }
                fn == "lobby_leave" -> { host = null; members.clear(); 200 to "true" }
                fn == "profile_game" -> 200 to "true"
                fn == "settings_put" -> 200 to "1"
                else -> 200 to "null"
            }
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) { check(System.currentTimeMillis() < end) { "never happened: $what; notice ${seen?.notice}; calls ${calls.map { it.first }}" }; Thread.sleep(15); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    }
    private var seen: LauncherViewModel? = null
    private fun signedIn(): LauncherViewModel = apps.start().also { vm -> seen = vm; Cloud.signInEmail(File("/tmp"), "a@b.c", "password1"); vm.afterSignIn(); until("signed in") { vm.account != null && vm.me.synced && vm.notice?.startsWith("Signed in") == true } }
    private fun beat(vm: LauncherViewModel) { val n = calls.count { it.first == "lobby_beat" }; vm.party.soon(); until("a beat") { calls.count { it.first == "lobby_beat" } > n }; until("quiet") { !vm.party.busy } }

    @Test fun anInviteIsSentAndTheFriendStandsBesideYou() {
        val vm = signedIn(); beat(vm)
        assertTrue(vm.party.canInvite); assertTrue(vm.party.seats.all { it == null })
        vm.party.invite(kim, "Kim")
        until("sent") { calls.any { it.first == "lobby_invite" && kim in it.second } }; until("quiet") { !vm.party.busy }
        members.add(kim); beat(vm)
        assertEquals("Kim", vm.party.seats[0]!!.name); assertTrue(vm.party.canInvite); assertTrue(vm.party.hosting)
    }
    @Test fun anInviteToYouIsAnswered() {
        val vm = signedIn(); invites.add(kim); beat(vm)
        assertEquals("Kim", vm.party.invites.single().name)
        vm.party.answer(vm.party.invites.single(), true)
        assertTrue("the card goes at once", vm.party.invites.isEmpty())
        until("joined") { vm.party.seats.any { it?.name == "Kim" } }
        assertFalse("a guest doesn't invite", vm.party.canInvite); assertFalse(vm.party.hosting)
        vm.party.leave(); assertTrue(vm.party.seats.all { it == null })
        until("left") { calls.any { it.first == "lobby_leave" } }
    }
    @Test fun whatWentWrongIsSaid() {
        val vm = signedIn(); beat(vm); answer = "full"
        vm.party.invite(kim, "Kim"); until("said") { vm.notice != null && "holds four" in vm.notice!! }
    }
    @Test fun aServerWithoutLobbiesShowsNothingOfThem() {
        old = true; val vm = signedIn(); beat(vm)
        assertFalse(vm.party.ready); assertFalse(vm.party.canInvite)
    }
    @Test fun friendsSeeTheSamePlayerAsInTheGame() {
        val vm = signedIn(); vm.addOffline("Me_MC"); vm.sharePlayer()
        until("sent") { calls.any { it.first == "profile_game" && "Me_MC" in it.second } }
        val n = calls.count { it.first == "profile_game" }; vm.sharePlayer(); repeat(20) { Thread.sleep(5); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        assertEquals("only when something changed", n, calls.count { it.first == "profile_game" })
    }
    @Test fun signedOutNothingIsSent() {
        val vm = apps.start(); vm.party.soon(); repeat(20) { Thread.sleep(5); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        assertTrue(calls.none { it.first.startsWith("lobby") }); assertFalse(vm.party.ready)
    }
    @Test fun everyoneKeepsTheirPlace() {
        assertEquals(listOf("a", "b", null), Party.seat(listOf(null, null, null), listOf("a", "b")))
        assertEquals("b stays when a goes", listOf(null, "b", null), Party.seat(listOf("a", "b", null), listOf("b")))
        assertEquals(listOf("c", "b", null), Party.seat(listOf(null, "b", null), listOf("b", "c")))
        assertEquals(listOf("a", "b", "c"), Party.seat(listOf(null, null, null), listOf("a", "b", "c", "d")))
    }
    @Test fun joiningAFriendGoesToTheirServer() {
        val vm = apps.start(); fun f(server: String?) = com.xenoorigin.xenion.cloud.Friend(kim, "Kim", "tide", "friend", true, "1.21.11", server)
        vm.joinFriend(f("Singleplayer")); assertEquals(com.xenoorigin.xenion.quick.QuickTarget.MainMenu, vm.quickTarget)
        vm.joinFriend(f("play.example.net"))
        assertEquals(com.xenoorigin.xenion.quick.QuickTarget.Server("play.example.net"), vm.quickTarget)
        assertTrue("it is in the game's own list", (vm.quickServers as com.xenoorigin.xenion.quick.ServerRead.Ok).servers.any { it.address == "play.example.net" })
    }
}
