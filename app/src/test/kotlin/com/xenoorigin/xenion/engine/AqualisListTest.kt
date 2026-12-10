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

    @Test fun claimBodyCarriesOnlyNameUuidSecretAndCape() {
        val body = AqualisList.claimBody("Steve", "00000000-0000-0000-0000-000000000001", "a".repeat(64), null)
        assertEquals("""{"p_name":"Steve","p_uuid":"00000000-0000-0000-0000-000000000001","p_secret":"${"a".repeat(64)}","p_cape":null}""", body)
    }

    @Test fun lookupBodyDropsBadNamesAndDuplicatesAndCapsAt100() {
        assertEquals("""{"p_names":["Steve","Alex"]}""", AqualisList.lookupBody(listOf("Steve", "steve", "bad name", "Alex", "\"x\"")))
        val many = (1..150).map { "p$it" }
        assertEquals(100, Regex("\"p\\d+\"").findAll(AqualisList.lookupBody(many)).count())
    }

    @Test fun parsesLookupAnswerAndIgnoresOddValues() {
        val m = AqualisList.parseLookup("""[{"name":"Steve","cape":"tide"},{"name":"Alex","cape":null},{"name":"Bad","cape":"evil"},{"name":"no way","cape":"tide"}]""")
        assertEquals(mapOf("Steve" to "tide", "Alex" to null, "Bad" to null), m)
        assertTrue(AqualisList.parseLookup("garbage").isEmpty())
    }

    @Test fun peersMessageForTheMod() {
        assertEquals("$token peers Steve=tide Alex", AqualisList.peersMessage(token, linkedMapOf("Steve" to "tide", "Alex" to null)))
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
}
