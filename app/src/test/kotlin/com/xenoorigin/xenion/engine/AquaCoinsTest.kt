package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AquaCoinsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun walletParsesAndIgnoresJunk() {
        val w = AquaCoins.parseWallet("""[{"balance":300,"earned_today":0,"owned":["aqua_crown","Bad Item","angel_halo"]}]""")!!
        assertEquals(300, w.balance); assertEquals(0, w.earnedToday)
        assertEquals(listOf("aqua_crown", "angel_halo"), w.owned)
        assertEquals(emptyList<String>(), AquaCoins.parseWallet("""[{"balance":5,"earned_today":999,"owned":[]}]""")!!.owned)
        assertEquals(AquaCoins.DAILY_CAP, AquaCoins.parseWallet("""[{"balance":5,"earned_today":999,"owned":[]}]""")!!.earnedToday)
        assertNull(AquaCoins.parseWallet("[]"))
        assertNull(AquaCoins.parseWallet("""[{"balance":-1}]"""))
        assertNull(AquaCoins.parseWallet("""{"message":"error"}"""))
    }

    @Test fun beatAndLineupParse() {
        assertEquals(305 to 5, AquaCoins.parseBeat("""[{"balance":305,"earned_today":5}]"""))
        assertNull(AquaCoins.parseBeat("[]"))
        val l = AquaCoins.parseLineup("""[{"item":"angel_halo","kind":"hat","title":"Angel Halo","price":450,"next_in":3600},
            {"item":"DROP TABLE","kind":"hat","title":"x","price":1,"next_in":1},
            {"item":"dragon_wings","kind":"back","title":"Dragon Wings","price":900,"next_in":3600}]""")
        assertEquals(listOf("angel_halo", "dragon_wings"), l.map { it.item })
        assertEquals(900, l[1].price); assertEquals(3600, l[0].nextInSeconds)
    }

    @Test fun buyResults() {
        assertEquals(AquaCoins.Buy.OK to 0, AquaCoins.parseBuy("""[{"result":"ok","balance":0}]"""))
        assertEquals(AquaCoins.Buy.TOO_POOR to 10, AquaCoins.parseBuy("""[{"result":"too_poor","balance":10}]"""))
        assertEquals(AquaCoins.Buy.REFUSED to null, AquaCoins.parseBuy("""[{"result":"refused","balance":null}]"""))
        assertEquals(AquaCoins.Buy.OFFLINE to null, AquaCoins.parseBuy(null))
        assertEquals(AquaCoins.Buy.REFUSED to null, AquaCoins.parseBuy("[]"))
    }

    @Test fun secretIsMadeOnceAndBadFilesAreReplaced() {
        val dir = tmp.root
        assertFalse(AquaCoins.hasWallet(dir))
        val s = AquaCoins.secret(dir)
        assertTrue(Regex("[0-9a-f]{64}").matches(s))
        assertEquals(s, AquaCoins.secret(dir))
        AquaCoins.keyFile(dir).writeText("not a secret")
        assertFalse(AquaCoins.hasWallet(dir))
        assertTrue(AquaCoins.secret(dir) != s)
    }

    @Test fun deleteMyDataKeepsTheKeyWhenOffline() {
        val dir = tmp.root
        assertEquals(AqualisList.Deleted.NOTHING, AquaCoins.deleteMyData(dir) { error("no call without a wallet") })
        val s = AquaCoins.secret(dir)
        assertEquals(AqualisList.Deleted.OFFLINE, AquaCoins.deleteMyData(dir) { null })
        assertEquals(s, AquaCoins.existingSecret(dir))
        var sent: String? = null
        assertEquals(AqualisList.Deleted.DONE, AquaCoins.deleteMyData(dir) { sent = it; true })
        assertEquals(s, sent)
        assertFalse(AquaCoins.hasWallet(dir))
    }
}
