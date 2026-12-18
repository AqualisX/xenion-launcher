package com.xenoorigin.xenion.engine

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AquaCoinsSandboxTest {
    private lateinit var dir: File

    @Before fun setUp() { dir = Files.createTempDirectory("sandbox").toFile(); AquaCoins.sandbox = true }
    @After fun tearDown() { AquaCoins.sandbox = false; dir.deleteRecursively() }

    @Test fun theRealAppIsNotTheTestApp() {
        assertFalse(com.xenoorigin.xenion.BuildConfig.SANDBOX)
    }

    @Test fun coinsNeverRunOutAndBuysStayOnThePhone() {
        assertEquals(AquaCoins.SANDBOX_BALANCE, AquaCoins.open(dir)!!.balance)
        assertEquals(AquaCoins.Buy.OK to AquaCoins.SANDBOX_BALANCE, AquaCoins.buy(dir, "vampire_wings"))
        assertEquals(AquaCoins.Buy.OWNED, AquaCoins.buy(dir, "vampire_wings").first)
        assertEquals(AquaCoins.Redeem.OK, AquaCoins.redeem(dir, "vampire_gloves"))
        val w = AquaCoins.open(dir)!!
        assertEquals(listOf("vampire_wings", "vampire_gloves"), w.owned)
        assertEquals(AquaCoins.SANDBOX_BALANCE, w.balance)
        assertEquals(AquaCoins.Buy.REFUSED, AquaCoins.buy(dir, "../x").first)
    }

    @Test fun neverMakesOrSendsARealWallet() {
        AquaCoins.buy(dir, "vampire_wings")
        assertTrue(AquaCoins.hasWallet(dir))
        assertNull("no secret for the player list to send", AquaCoins.existingSecret(dir))
        assertFalse(AquaCoins.keyFile(dir).exists())
    }

    @Test fun deleteMyDataClearsWhatWasBought() {
        AquaCoins.buy(dir, "vampire_wings")
        assertEquals(AqualisList.Deleted.DONE, AquaCoins.deleteMyData(dir))
        assertEquals(emptyList<String>(), AquaCoins.open(dir)!!.owned)
    }
}
