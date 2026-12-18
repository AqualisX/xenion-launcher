package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlovesGateTest {
    private val day = 24L * 3600 * 1000
    private val now = 1_000_000_000_000L

    @Test fun serverAnswerWins() {
        assertTrue(GlovesGate.allowed(true, 0L, now))
        assertFalse(GlovesGate.allowed(false, now + day, now))
    }

    @Test fun offlineUsesTheLastYesForAWeek() {
        val until = GlovesGate.nextOkUntil(true, 0L, now)
        assertEquals(now + GlovesGate.GRACE_MS, until)
        assertTrue(GlovesGate.allowed(null, until, now + 6 * day))
        assertFalse(GlovesGate.allowed(null, until, now + 8 * day))
        assertFalse(GlovesGate.allowed(null, 0L, now))
        assertEquals(until, GlovesGate.nextOkUntil(null, until, now + day))
    }

    @Test fun aNoFromTheServerClearsTheWeek() {
        assertEquals(0L, GlovesGate.nextOkUntil(false, now + day, now))
    }

    @Test fun aClockSetBackDoesNotStretchIt() {
        val until = GlovesGate.nextOkUntil(true, 0L, now)
        assertFalse(GlovesGate.allowed(null, until, now - 30 * day))
    }

    @Test fun gameGetsGlovesOnlyWhenPickedAndAllowed() {
        assertEquals("1", GlovesGate.gameValue(true, true))
        assertEquals("0", GlovesGate.gameValue(true, false))
        assertEquals("0", GlovesGate.gameValue(false, true))
    }

    @Test fun redeemAnswers() {
        assertEquals(AquaCoins.Redeem.OK, AquaCoins.parseRedeem("\"ok\""))
        assertEquals(AquaCoins.Redeem.OWNED, AquaCoins.parseRedeem("\"owned\"\n"))
        assertEquals(AquaCoins.Redeem.REFUSED, AquaCoins.parseRedeem("\"refused\""))
        assertEquals(AquaCoins.Redeem.REFUSED, AquaCoins.parseRedeem("{}"))
        assertEquals(AquaCoins.Redeem.OFFLINE, AquaCoins.parseRedeem(null))
    }

    @Test fun claimWithWalletSendsIt() {
        val w = "a".repeat(64)
        val b = AqualisList.claimWearBody("Steve", "00000000-0000-0000-0000-000000000001", "c".repeat(64), null, "vampire", w)
        assertTrue(b, b.endsWith(""","p_gloves":"vampire","p_wallet":"$w","p_wear":null}"""))
    }
}
