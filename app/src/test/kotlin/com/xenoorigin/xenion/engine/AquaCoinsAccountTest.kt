package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.cloud.Cloud
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AquaCoinsAccountTest {
    private lateinit var dir: File
    private val urls = mutableListOf<String>()
    private val bodies = mutableListOf<String>()
    private var link: Pair<Int, String>? = 200 to """{"result":"merged"}"""

    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: File, refresh: String) { saved = refresh }
        override fun load(filesDir: File): String? = saved
        override fun clear(filesDir: File) { saved = null }
    }

    private val token = """{"access_token":"acc","expires_in":3600,"refresh_token":"ref","user":{"id":"u1","email":"a@b.co"}}"""

    private var endless = "false"

    @Before fun setUp() {
        dir = Files.createTempDirectory("acct").toFile()
        AquaCoins.sandbox = false
        Cloud.store = MemStore()
        Cloud.resetForTest()
        Cloud.transport = { _, url, _, body ->
            urls += url; bodies += body
            when {
                url.contains("grant_type=password") -> 200 to token
                url.endsWith("/rpc/me_coins_buy") -> 200 to """[{"result":"ok","balance":100}]"""
                url.endsWith("/rpc/me_coins_open") -> 200 to """[{"balance":300,"earned_today":5,"owned":["vampire_gloves"]}]"""
                url.endsWith("/rpc/me_coins_unlimited") -> 200 to endless
                url.endsWith("/rpc/me_coins_lineup") -> 200 to (1..5).joinToString(",", "[", "]") { """{"item":"thing_$it","kind":"cape","title":"Thing","price":900,"next_in":0}""" }
                url.endsWith("/rpc/me_coins_beat") -> 200 to """[{"balance":305,"earned_today":10}]"""
                url.endsWith("/rpc/me_coins_redeem") -> 200 to "\"ok\""
                url.endsWith("/rpc/account_link_wallet") -> link
                url.contains("/rpc/coins_") -> 200 to """[{"result":"ok","balance":1}]"""
                else -> 404 to ""
            }
        }
    }

    @After fun tearDown() { Cloud.resetForTest(); dir.deleteRecursively() }

    private fun signIn() = assertEquals(Cloud.Result.OK, Cloud.signInEmail(dir, "a@b.co", "secret123"))

    @Test fun signedInBuyUsesMeRpc() {
        signIn()
        assertEquals(AquaCoins.Buy.OK to 100, AquaCoins.buy(dir, "vampire_wings"))
        assertTrue(urls.last().endsWith("/rest/v1/rpc/me_coins_buy"))
        assertEquals("""{"p_item":"vampire_wings"}""", bodies.last())
        assertFalse(urls.any { it.contains("/rpc/coins_buy") })
    }

    @Test fun signedInWalletCallsAreTheAccountOnes() {
        signIn()
        assertEquals(AquaCoins.Wallet(300, 5, listOf("vampire_gloves")), AquaCoins.open(dir))
        assertTrue(urls.any { it.endsWith("/rpc/me_coins_open") })
        assertEquals(305 to 10, AquaCoins.beat(dir))
        assertTrue(urls.last().endsWith("/rpc/me_coins_beat"))
        assertEquals(AquaCoins.Redeem.OK, AquaCoins.redeem(dir, "vampire_gloves"))
        assertTrue(urls.last().endsWith("/rpc/me_coins_redeem"))
        assertTrue(AquaCoins.hasWallet(dir))
        assertFalse("no device key is made while signed in", AquaCoins.keyFile(dir).exists())
    }

    @Test fun aMakersAccountHasCoinsWithoutEndAndTheWholeShop() {
        endless = "true"
        signIn()
        val w = AquaCoins.open(dir)!!
        assertEquals("∞", w.shown); assertTrue(w.pays(1_000_000)); assertEquals(5, AquaCoins.lineup(dir, w.endless)!!.size)
        endless = "false"
        val plain = AquaCoins.open(dir)!!
        assertEquals("300", plain.shown); assertFalse(plain.pays(301)); assertTrue(plain.pays(300))
    }

    @Test fun theTestAppLeavesTheAccountsWalletAlone() {
        signIn(); urls.clear(); AquaCoins.sandbox = true
        try {
            assertEquals(AquaCoins.SANDBOX_BALANCE, AquaCoins.open(dir)!!.balance)
            assertEquals(AquaCoins.Buy.OK, AquaCoins.buy(dir, "vampire_wings").first)
            AquaCoins.redeem(dir, "vampire_gloves"); AquaCoins.beat(dir); AquaCoins.lineup(dir); AquaCoins.linkAfterSignIn(dir); AquaCoins.deleteMyData(dir)
            assertEquals(emptyList<String>(), urls.toList())
        } finally { AquaCoins.sandbox = false }
    }

    @Test fun signedOutKeepsTheDeviceWallet() {
        AquaCoins.secret(dir)
        AquaCoins.buy(dir, "vampire_wings")
        assertTrue(urls.last().endsWith("/rpc/coins_buy"))
    }

    @Test fun linkDeletesDeviceKeyOnMerge() {
        val s = AquaCoins.secret(dir)
        signIn()
        assertEquals("merged", AquaCoins.linkAfterSignIn(dir))
        assertTrue(urls.last().endsWith("/rpc/account_link_wallet"))
        assertEquals("""{"p_secret":"$s"}""", bodies.last())
        assertFalse(AquaCoins.keyFile(dir).exists())
    }

    @Test fun linkDeletesDeviceKeyWhenLinked() {
        AquaCoins.secret(dir)
        link = 200 to """{"result":"linked"}"""
        signIn()
        assertEquals("linked", AquaCoins.linkAfterSignIn(dir))
        assertFalse(AquaCoins.keyFile(dir).exists())
    }

    @Test fun linkKeepsKeyWhenOffline() {
        AquaCoins.secret(dir)
        link = null
        signIn()
        assertNull(AquaCoins.linkAfterSignIn(dir))
        assertTrue(AquaCoins.keyFile(dir).exists())
    }

    @Test fun linkKeepsKeyWhenNothingMoved() {
        AquaCoins.secret(dir)
        link = 200 to """{"result":"none"}"""
        signIn()
        assertNull(AquaCoins.linkAfterSignIn(dir))
        assertTrue(AquaCoins.keyFile(dir).exists())
    }

    @Test fun linkWithoutDeviceWalletDoesNothing() {
        signIn()
        val before = urls.size
        assertNull(AquaCoins.linkAfterSignIn(dir))
        assertEquals(before, urls.size)
    }
}
