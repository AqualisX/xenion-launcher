package com.xenoorigin.xenion.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LobbyTest {
    private val a = "11111111-1111-1111-1111-111111111111"; private val b = "22222222-2222-2222-2222-222222222222"
    private fun card(id: String, name: String) = """{"id":"$id","name":"$name","avatar":"ember"}"""

    @Test fun readsWhoStandsWithYouAndWhoAsks() {
        val l = Lobbies.parse("""{"host":"$a","members":[${card(a, "Kim")},${card(b, "Ray")},{"id":"x"}],"invites":[${card(b, "Ray")}]}""")!!
        assertEquals(a, l.host); assertEquals(listOf("Kim", "Ray"), l.members.map { it.name }); assertEquals("Ray", l.invites.single().name)
        assertTrue(l.hostedBy(a)); assertFalse(l.hostedBy(b)); assertEquals(listOf("Ray"), l.others(a).map { it.name })
    }
    @Test fun aloneIsAnEmptyLobbyYouMayFill() {
        val l = Lobbies.parse("""{"host":null,"members":[],"invites":[]}""")!!
        assertNull(l.host); assertTrue(l.members.isEmpty()); assertTrue(l.canInvite(a))
    }
    @Test fun nothingFromAServerThatDoesNotKnowLobbies() { assertNull(Lobbies.parse("null")); assertNull(Lobbies.parse("junk")) }
    @Test fun guestsAndFullLobbiesDontInvite() {
        val c = "33333333-3333-3333-3333-333333333333"; val d = "44444444-4444-4444-4444-444444444444"
        val l = Lobbies.parse("""{"host":"$a","members":[${card(a, "Kim")},${card(b, "Ray")}],"invites":[]}""")!!
        assertTrue(l.canInvite(a)); assertFalse(l.canInvite(b))
        assertFalse(Lobbies.parse("""{"host":"$a","members":[${card(a, "Kim")},${card(b, "Ray")},${card(c, "Lee")},${card(d, "Mia")}],"invites":[]}""")!!.canInvite(a))
    }
    @Test fun whatYouWearIsSharedAsTheServerNamesIt() {
        assertEquals(Worn("mark", "vampire", listOf("vampire_wings", "aura_petals")), Worn.of(mapOf("cape" to "1", "cape_style" to "tide", "gloves" to "1", "wings" to "1", "shop_aura" to "petals")))
        assertEquals("a Shop cape goes with the rest", Worn(null, "vampire_plain", listOf("cape_ember")), Worn.of(mapOf("cape" to "1", "shop_cape" to "ember", "gloves" to "1", "gloves_aura" to "off")))
        assertEquals("a picture of your own stays on the phone", Worn(null, null, emptyList()), Worn.of(mapOf("cape" to "1", "cape_style" to "custom")))
        assertEquals(Worn(null, null, emptyList()), Worn.of(emptyMap()))
    }
    @Test fun comingBackFromTheGameIsStillOnePlayer() {
        val dir = java.nio.file.Files.createTempDirectory("open").toFile(); val now = System.currentTimeMillis()
        val first = Lobbies.openKey(dir, now)
        assertEquals("the app started again while the server still counts it", first, Lobbies.openKey(dir, now + 4 * 60_000L))
        java.io.File(dir, "open.key").setLastModified(now - 60 * 60_000L)
        val later = Lobbies.openKey(dir, now)
        assertTrue(later != first && later.matches(Regex("[0-9a-f]{32}")))
        assertEquals(later, Lobbies.key(dir))
        dir.deleteRecursively()
    }
    @Test fun friendsComeWithTheirProfile() {
        val f = Friends.parseCards("""[{"id":"$a","state":"friend","online":true,"version":"26.3","server":"play.example.net","lobby":"asked","card":{"id":"$a","name":"Kim","banner":"storm","avatar":"ember","about":"hi"}},
            {"id":"$b","state":"incoming","online":false,"version":null,"server":null,"lobby":null,"card":null}]""")!!
        assertEquals("Kim", f[0].name); assertEquals("storm", f[0].banner); assertEquals("asked", f[0].lobby); assertEquals("hi", f[0].card!!.look.about)
        assertEquals("New player", f[1].name); assertNull(f[1].card); assertNull(f[1].lobby)
    }
    @Test fun onlyAServerWithANameCanBeJoined() {
        fun f(server: String?, on: Boolean = true, state: String = "friend") = Friend(a, "Kim", "tide", state, on, "26.3", server)
        assertEquals("play.example.net", ActivityText.joinable(f("play.example.net")))
        for (x in listOf(f(ActivityText.SINGLE), f(ActivityText.PRIVATE), f(null), f("play.example.net", on = false), f("play.example.net", state = "incoming"), f("10.0.0.1"))) assertNull(ActivityText.joinable(x))
    }
}
