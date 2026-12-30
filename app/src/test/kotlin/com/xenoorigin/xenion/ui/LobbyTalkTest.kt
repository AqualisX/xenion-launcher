package com.xenoorigin.xenion.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.xenoorigin.xenion.cloud.Cloud
import com.xenoorigin.xenion.cloud.Talk
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.Islands
import com.xenoorigin.xenion.ui.world.LobbyCamera
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

/** Home with friends in it: where they stand, their profile, chat, and being seen as online. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w800dp-h380dp-land-xhdpi")
class LobbyTalkTest {
    @get:Rule(order = -1) val apps = TestApps()
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }
    private val me = "55555555-5555-5555-5555-555555555555"; private val kim = "11111111-1111-1111-1111-111111111111"; private val ray = "22222222-2222-2222-2222-222222222222"
    private val calls = CopyOnWriteArrayList<Pair<String, String>>()
    private val notes = CopyOnWriteArrayList<JSONObject>()
    @Volatile private var members = listOf(me, kim, ray)
    @Volatile private var saying = "ok"; @Volatile private var old = false
    private fun card(id: String) = JSONObject().put("id", id).put("name", mapOf(me to "Me_1", kim to "Kim", ray to "Ray")[id]).put("about", if (id == kim) "Castle builder" else "")
    private fun note(from: String, body: String, kind: String = "chat") { notes += JSONObject().put("id", notes.size + 1L).put("from", from).put("kind", kind).put("body", body) }

    @Before fun setUp() {
        Cloud.store = MemStore(); Cloud.resetForTest()
        Cloud.transport = { _, url, _, body ->
            val fn = url.substringAfterLast('/'); calls += fn to body
            when {
                url.contains("grant_type=") -> 200 to """{"access_token":"a","expires_in":3600,"refresh_token":"r","user":{"id":"$me"}}"""
                fn == "profile_me" -> 200 to """{"name":"Me_1","friend_code":"ABCD2345","banner":"tide","show_activity":true}"""
                fn == "profile_card" -> 200 to card(me).toString()
                fn == "friends_cards" -> 200 to JSONArray().put(JSONObject().put("id", kim).put("state", "friend").put("online", true).put("card", card(kim))).toString()
                fn == "lobby_beat" -> 200 to JSONObject().put("host", if (members.isEmpty()) JSONObject.NULL else kim).put("members", JSONArray(members.map(::card))).put("invites", JSONArray()).toString()
                fn == "lobby_mail" -> if (old) 404 to "{}" else JSONObject(body).getLong("p_after").let { after ->
                    val n = notes.filter { it.getLong("id") > after }
                    200 to JSONObject().put("last", n.lastOrNull()?.getLong("id") ?: after).put("mail", JSONArray(n)).toString()
                }
                fn == "lobby_say" -> { if (saying == "ok") note(me, JSONObject(body).getString("p_text")); 200 to "\"$saying\"" }
                fn == "friend_request" -> 200 to "\"sent\""
                fn == "presence_beat" -> 200 to "true"
                else -> 200 to "null"
            }
        }
    }
    @After fun tearDown() = Cloud.resetForTest()

    private fun settle(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 30_000
        while (!ok()) { check(System.currentTimeMillis() < end) { "never: $what; ${calls.map { it.first }.takeLast(12)}" }; Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper(); rule.mainClock.advanceTimeBy(100) }
    }
    private fun home(): LauncherViewModel {
        Cloud.signInEmail(RuntimeEnvironment.getApplication().filesDir, "a@b.co", "secret123")
        val vm = apps.start(); vm.settings.set(Setting.AcceptedTerms, 99); vm.addOffline("Me_1")
        rule.mainClock.autoAdvance = false
        rule.setContent { XenionApp(vm) }
        rule.mainClock.advanceTimeBy(12_000)
        return vm
    }
    private fun seen(said: String) = rule.onAllNodesWithContentDescription(said, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun friendsStandApartOnFlatGroundAndAllInView() {
        val at = LobbyCamera.SPOTS.map { it.x to it.z } + (Islands.FEET[0] to Islands.FEET[2])
        for (i in at.indices) for (j in 0 until i) assertTrue("$i and $j", hypot(at[i].first - at[j].first, at[i].second - at[j].second) >= 42f)
        for (i in Island.entries) for ((x, z) in at) { val bx = floor(x / 16f).toInt(); val bz = floor(z / 16f).toInt(); assertEquals("$i $x $z", 0, Islands.height(i, bx, bz)); assertTrue("dry: $i $bx $bz", !Islands.inWater(i, bx, bz)) }
        for (aspect in listOf(1.78f, 2.1f, 2.33f)) {
            val across = at.map { (x, z) -> LobbyCamera.onScreen(LobbyCamera.PARTY, aspect, x, Islands.FEET_Y + 36f, z)!! }
            across.forEach { (x, y) -> assertTrue("$aspect $x $y", x in 0.2f..0.8f && y in 0.14f..0.7f) }
            // names over their heads don't cover each other, on a screen 380 dp high (yours sits 2 dp higher)
            val tags = across.mapIndexed { i, (x, y) -> x * aspect * 380f to y * 380f - if (i == 3) 26f else 24f }
            for (i in tags.indices) for (j in 0 until i) assertTrue("names of $i and $j at $aspect: $tags", abs(tags[i].first - tags[j].first) > 100f || abs(tags[i].second - tags[j].second) > 23f)
        }
    }

    @Test fun mailIsReadCarefully() {
        val m = Talk.parse("""{"last":9,"mail":[{"id":7,"from":"$kim","kind":"chat","body":"hi"},{"id":8,"from":"not an id","kind":"chat","body":"x"},{"id":9,"from":"$ray","kind":"call","body":"{}"},{"id":9,"from":"$ray","kind":"odd","body":"y"}]}""")!!
        assertEquals(9L, m.last); assertEquals(listOf(7L to false, 9L to true), m.notes.map { it.id to it.call })
        assertNull(Talk.parse("null")); assertNull(Talk.parse("nonsense"))
        assertEquals("a line keeps to 200", 200, Talk.parse("""{"last":1,"mail":[{"id":1,"from":"$kim","kind":"chat","body":"${"a".repeat(500)}"}]}""")!!.notes[0].body.length)
    }

    @Test fun whatFriendsSayShowsAndYouCanAnswer() {
        val vm = home(); settle("together") { vm.party.together && vm.party.talks }
        note(kim, "want to build?"); settle("over Kim's head") { rule.onAllNodesWithText("want to build?").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, vm.party.unread); assertTrue(seen("Chat, 1 new"))
        rule.onNodeWithContentDescription("Chat, 1 new", substring = true).performClick(); rule.mainClock.advanceTimeBy(800)
        assertEquals(0, vm.party.unread)
        rule.onNodeWithContentDescription("Message").assertIsDisplayed().performTextInput("yes!"); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithContentDescription("Send").assertIsDisplayed().performClick()
        settle("mine") { vm.party.lines.any { it.mine && it.text == "yes!" } }
        assertEquals(listOf("Kim" to "want to build?", "You" to "yes!"), vm.party.lines.map { it.name to it.text })
        assertEquals("your own line is not news", 0, vm.party.unread)
    }

    @Test fun aLineThatCouldNotBeSentStaysInTheBox() {
        val vm = home(); settle("together") { vm.party.together && vm.party.talks }; saying = "slow_down"
        rule.onNodeWithContentDescription("Chat", substring = true).performClick(); rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithContentDescription("Message").performTextInput("again"); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithContentDescription("Send").performClick()
        settle("said why") { rule.onAllNodesWithText("a lot at once", substring = true).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(rule.onAllNodesWithText("again").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun leavingForgetsWhatWasSaid() {
        val vm = home(); settle("together") { vm.party.together && vm.party.talks }
        note(kim, "hello"); settle("read") { vm.party.lines.isNotEmpty() }
        members = emptyList(); rule.runOnUiThread { vm.party.leave() }; settle("gone") { !vm.party.together && !vm.party.busy }
        assertTrue(vm.party.lines.isEmpty()); assertEquals(0, vm.party.unread)
    }

    @Test fun callNotesAreHandedOnAndNotShown() {
        val vm = home(); val got = CopyOnWriteArrayList<Pair<String, String>>(); vm.party.onCall = { from, body -> got += from to body }
        settle("together") { vm.party.together && vm.party.talks }
        note(ray, "{\"offer\":1}", "call"); settle("handed on") { got.isNotEmpty() }
        assertEquals(ray to "{\"offer\":1}", got.single()); assertTrue(vm.party.lines.isEmpty())
    }

    @Test fun aServerWithoutChatShowsNoChat() {
        old = true; val vm = home(); settle("together") { vm.party.together && calls.any { it.first == "lobby_mail" } }
        rule.mainClock.advanceTimeBy(1_000); assertTrue(!vm.party.talks && !seen("Chat"))
    }

    @Test fun aFriendsProfileOpensRightThere() {
        val vm = home(); settle("together") { vm.party.together && seen("Kim, in your lobby") && vm.friends != null }
        rule.onNodeWithContentDescription("Kim, in your lobby", substring = true).performClick(); rule.mainClock.advanceTimeBy(800)
        assertEquals("still on Home", Tab.HOME, vm.tab)
        settle("card") { rule.onAllNodesWithText("Castle builder").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Close Kim's profile").performClick(); rule.mainClock.advanceTimeBy(800)
        assertTrue(rule.onAllNodesWithText("Castle builder").fetchSemanticsNodes().isEmpty())
    }

    /** Someone else's friend, whom you only know from this lobby: you can ask them, not remove them. */
    @Test fun aFriendOfAFriendCanBeAsked() {
        val vm = home(); settle("together") { vm.party.together && seen("Ray, in your lobby") && vm.friends != null }
        rule.onNodeWithContentDescription("Ray, in your lobby", substring = true).performClick(); rule.mainClock.advanceTimeBy(800)
        assertTrue(!seen("Remove Ray"))
        rule.onNodeWithContentDescription("Ask Ray to be friends").performClick()
        settle("asked") { calls.any { it.first == "friend_request" && "Ray" in it.second } }
    }

    @Test fun friendsSeeYouOnlineWhileTheAppIsOpen() {
        home(); settle("beat") { calls.any { it.first == "presence_beat" } }
        val b = JSONObject(calls.first { it.first == "presence_beat" }.second)
        assertTrue("open, not playing", b.isNull("p_version") && b.isNull("p_server"))
    }
}
