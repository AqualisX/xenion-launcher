package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class AqualisListTest {
    private val token = "0123456789abcdef0123"

    @Test fun ownPictureIsNeverShared() {
        assertEquals("mark", AqualisList.sharedCape("tide"))
        assertEquals("mark", AqualisList.sharedCape("mark"))
        assertNull(AqualisList.sharedCape("custom"))
        assertNull(AqualisList.sharedCape(null))
    }

    @Test fun claimBodyCarriesOnlyNameUuidSecretCapeAndGloves() {
        val body = AqualisList.claimBody("Steve", "00000000-0000-0000-0000-000000000001", "a".repeat(64), null, null)
        assertEquals("""{"p_name":"Steve","p_uuid":"00000000-0000-0000-0000-000000000001","p_secret":"${"a".repeat(64)}","p_cape":null,"p_gloves":null}""", body)
        assertTrue(AqualisList.claimBody("Steve", "00000000-0000-0000-0000-000000000001", "a".repeat(64), "mark", "vampire").endsWith(""""p_cape":"mark","p_gloves":"vampire"}"""))
    }

    @Test fun sharedGlovesFollowTheGlovesAndAuraChoice() {
        assertEquals("vampire", AqualisList.sharedGloves(true, true))
        assertEquals("vampire_plain", AqualisList.sharedGloves(true, false))
        assertNull(AqualisList.sharedGloves(false, true))
    }

    @Test fun lookupBodyDropsBadNamesAndDuplicatesAndCapsAt100() {
        assertEquals("""{"p_names":["Steve","Alex"]}""", AqualisList.lookupBody(listOf("Steve", "steve", "bad name", "Alex", "\"x\"")))
        val many = (1..150).map { "p$it" }
        assertEquals(100, Regex("\"p\\d+\"").findAll(AqualisList.lookupBody(many)).count())
    }

    @Test fun parsesLookupAnswerAndIgnoresOddValues() {
        val m = AqualisList.parseLookup("""[{"name":"Steve","cape":"tide","gloves":"vampire"},{"name":"Alex","cape":null,"gloves":"vampire_plain"},{"name":"Bad","cape":"evil","gloves":"evil"},{"name":"no way","cape":"tide"}]""")
        assertEquals(mapOf(
            "Steve" to AqualisList.Look("tide", "vampire"),
            "Alex" to AqualisList.Look(null, "vampire_plain"),
            "Bad" to AqualisList.Look(null, null),
        ), m)
        assertTrue(AqualisList.parseLookup("garbage").isEmpty())
    }

    @Test fun peersMessageForTheMod() {
        assertEquals("$token peers Steve=tide Alex", AqualisList.peersMessage(token, linkedMapOf("Steve" to AqualisList.Look("tide"), "Alex" to AqualisList.Look(null))))
        assertEquals("$token peers Steve=mark/vampire Alex=/vampire_plain",
            AqualisList.peersMessage(token, linkedMapOf("Steve" to AqualisList.Look("mark", "vampire"), "Alex" to AqualisList.Look(null, "vampire_plain"))))
        assertNull(AqualisList.peersMessage(token, emptyMap()))
    }

    @Test fun nearNeedsTheLaunchTokenAndAServerKey() {
        assertEquals(AqualisList.Near("0123456789abcdef", listOf("Steve", "Alex")), AqualisList.parseNear("near $token 0123456789abcdef Steve Alex bad!name", token))
        assertEquals(AqualisList.Near("-", emptyList()), AqualisList.parseNear("near $token -", token))
        assertNull(AqualisList.parseNear("near $token Steve", token))
        assertNull(AqualisList.parseNear("near wrongtoken0000000000 - Steve", token))
        assertNull(AqualisList.parseNear("near $token - Steve", "short"))
    }

    @Test fun secretIsMadeOnceAndKept() {
        val dir = Files.createTempDirectory("aq").toFile()
        val a = AqualisList.secret(dir)
        assertTrue(Regex("[0-9a-f]{64}").matches(a))
        assertEquals(a, AqualisList.secret(dir))
    }

    @Test fun wearIsSharedOnlyAsKnownItemsWithTheWallet() {
        val w = "b".repeat(64)
        val body = AqualisList.claimWearBody("Steve", "00000000-0000-0000-0000-000000000001", "a".repeat(64), "mark", null, w, "angel_halo,evil,dragon_wings,angel_halo")
        assertTrue(body, body.endsWith(""""p_gloves":null,"p_wallet":"$w","p_wear":"angel_halo,dragon_wings"}"""))
        assertTrue(AqualisList.claimWearBody("S", "00000000-0000-0000-0000-000000000001", "a".repeat(64), null, null, w, "").endsWith(""""p_wear":null}"""))
        val m = AqualisList.parseLookup("""[{"name":"Kim","cape":null,"gloves":null,"wear":"angel_halo,hacked_item"},{"name":"Bo","cape":"mark","gloves":"vampire","wear":null}]""")
        assertEquals(AqualisList.Look(null, null, "angel_halo"), m["Kim"])
        assertEquals(AqualisList.Look("mark", "vampire", null), m["Bo"])
        assertEquals("$token peers Kim=//angel_halo Bo=mark/vampire", AqualisList.peersMessage(token, m))
    }
}
