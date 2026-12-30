package com.xenoorigin.xenion.cloud

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SessionTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Keeps the refresh token in memory: the Keystore is not there on the JVM. */
    private class MemStore : Cloud.Store {
        var saved: String? = null
        override fun save(filesDir: java.io.File, refresh: String) { saved = refresh }
        override fun load(filesDir: java.io.File): String? = saved
        override fun clear(filesDir: java.io.File) { saved = null }
    }

    private val store = MemStore()
    private val calls = mutableListOf<String>()

    @Before fun setUp() {
        Cloud.store = store
        Cloud.resetForTest()
    }

    @After fun tearDown() { Cloud.resetForTest() }

    private fun token(access: String, refresh: String, expiresIn: Int = 3600) =
        """{"access_token":"$access","token_type":"bearer","expires_in":$expiresIn,"refresh_token":"$refresh",
           "user":{"id":"11111111-2222-3333-4444-555555555555","email":"a@b.co"}}"""

    @Test fun parsesTokenResponse() {
        val s = Session.Parse.token(token("acc", "ref", 3600), nowMs = 1_000L)
        assertNotNull(s)
        s!!
        assertEquals("acc", s.access)
        assertEquals("ref", s.refresh)
        assertEquals(1_000L + 3_600_000L, s.expiresAt)
        assertEquals("11111111-2222-3333-4444-555555555555", s.userId)
        assertEquals("a@b.co", s.email)
        assertNull(Session.Parse.token("""{"error":"x"}""", 0))
        assertNull(Session.Parse.token("not json", 0))
    }

    @Test fun expiredTokenRefreshesOnce() {
        val dir = tmp.newFolder()
        var dataCalls = 0
        Cloud.transport = { _, url, headers, _ ->
            calls += url
            when {
                url.contains("/auth/v1/token?grant_type=password") -> 200 to token("old", "r1")
                url.contains("/auth/v1/token?grant_type=refresh_token") -> 200 to token("new", "r2")
                url.contains("/rest/v1/rpc/me_coins_beat") -> {
                    dataCalls++
                    if (headers["Authorization"] == "Bearer old") 401 to """{"message":"JWT expired"}"""
                    else 200 to "42"
                }
                else -> 404 to ""
            }
        }
        assertEquals(Cloud.Result.OK, Cloud.signInEmail(dir, "a@b.co", "secret123"))
        assertEquals("42", Cloud.rpc(dir, "me_coins_beat", "{}"))
        assertEquals(2, dataCalls)
        assertEquals(1, calls.count { it.contains("grant_type=refresh_token") })
        assertEquals("r2", store.saved)
        assertEquals("new", Cloud.current(dir)?.access)
    }

    @Test fun nearlyExpiredTokenRefreshesBeforeTheCall() {
        val dir = tmp.newFolder()
        Cloud.transport = { _, url, headers, _ ->
            calls += url
            when {
                url.contains("grant_type=password") -> 200 to token("old", "r1", expiresIn = 30)
                url.contains("grant_type=refresh_token") -> 200 to token("new", "r2")
                url.contains("/rest/v1/rpc/") -> if (headers["Authorization"] == "Bearer new") 200 to "1" else 401 to ""
                else -> 404 to ""
            }
        }
        Cloud.signInEmail(dir, "a@b.co", "secret123")
        assertEquals("1", Cloud.rpc(dir, "me_coins_beat", "{}"))
        assertEquals(1, calls.count { it.contains("/rest/v1/rpc/") })
    }

    @Test fun failedRefreshSignsOut() {
        val dir = tmp.newFolder()
        Cloud.transport = { _, url, _, _ ->
            when {
                url.contains("grant_type=password") -> 200 to token("old", "r1")
                url.contains("grant_type=refresh_token") -> 400 to """{"error_code":"refresh_token_not_found"}"""
                url.contains("/rest/v1/rpc/") -> 401 to ""
                else -> 404 to ""
            }
        }
        Cloud.signInEmail(dir, "a@b.co", "secret123")
        assertEquals("r1", store.saved)
        assertNull(Cloud.rpc(dir, "me_coins_beat", "{}"))
        assertNull(Cloud.current(dir))
        assertNull(store.saved)
    }

    @Test fun offlineRefreshKeepsTheSession() {
        val dir = tmp.newFolder()
        Cloud.transport = { _, url, _, _ ->
            when {
                url.contains("grant_type=password") -> 200 to token("old", "r1")
                else -> null // no network
            }
        }
        Cloud.signInEmail(dir, "a@b.co", "secret123")
        assertNull(Cloud.rpc(dir, "me_coins_beat", "{}"))
        assertEquals("r1", store.saved)
    }

    @Test fun sessionComesBackFromTheStore() {
        val dir = tmp.newFolder()
        store.saved = "kept"
        Cloud.transport = { _, url, _, body ->
            if (url.contains("grant_type=refresh_token") && body.contains("kept")) 200 to token("fresh", "r9") else 404 to ""
        }
        assertEquals("fresh", Cloud.current(dir)?.access)
        assertEquals("r9", store.saved)
    }

    @Test fun aRefusedGoogleSignInIsNotCalledAWrongPassword() {
        Cloud.transport = { _, _, _, _ -> 400 to """{"error_code":"validation_failed","msg":"Unacceptable audience in id_token"}""" }
        assertEquals(Cloud.Result.GOOGLE, Cloud.signInGoogle(java.io.File("/tmp"), "token", "nonce"))
        Cloud.transport = { _, _, _, _ -> null }
        assertEquals(Cloud.Result.OFFLINE, Cloud.signInGoogle(java.io.File("/tmp"), "token", "nonce"))
    }

    @Test fun aRefusedAddressIsNotCalledAWrongPassword() {
        assertEquals(Cloud.Result.NO_MAIL, Cloud.resultOf(400, """{"error_code":"email_address_not_authorized"}"""))
        assertEquals(Cloud.Result.BAD_MAIL, Cloud.resultOf(400, """{"error_code":"email_address_invalid"}"""))
        assertEquals(Cloud.Result.BAD_MAIL, Cloud.resultOf(422, """{"error_code":"validation_failed"}"""))
    }

    @Test fun errorCodesMapToResult() {
        assertEquals(Cloud.Result.WRONG, Cloud.resultOf(400, """{"code":400,"error_code":"invalid_credentials","msg":"x"}"""))
        assertEquals(Cloud.Result.TAKEN, Cloud.resultOf(422, """{"error_code":"user_already_exists"}"""))
        assertEquals(Cloud.Result.TAKEN, Cloud.resultOf(422, """{"error_code":"email_exists"}"""))
        assertEquals(Cloud.Result.WEAK, Cloud.resultOf(422, """{"error_code":"weak_password"}"""))
        assertEquals(Cloud.Result.SLOW, Cloud.resultOf(429, ""))
        assertEquals(Cloud.Result.CHECK_EMAIL, Cloud.resultOf(400, """{"error_code":"email_not_confirmed"}"""))
        assertEquals(Cloud.Result.OFFLINE, Cloud.resultOf(null, null))
        assertEquals(Cloud.Result.WRONG, Cloud.resultOf(400, "garbage"))
    }

    @Test fun signUpWithoutSessionAsksToCheckEmail() {
        val dir = tmp.newFolder()
        Cloud.transport = { _, url, _, _ ->
            if (url.contains("/auth/v1/signup")) 200 to """{"id":"x","email":"a@b.co","confirmation_sent_at":"now"}""" else 404 to ""
        }
        assertEquals(Cloud.Result.CHECK_EMAIL, Cloud.signUpEmail(dir, "a@b.co", "secret123"))
        assertNull(Cloud.current(dir))
    }

    @Test fun signOutForgetsEverything() {
        val dir = tmp.newFolder()
        Cloud.transport = { _, url, _, _ ->
            if (url.contains("grant_type=password")) 200 to token("a", "r") else 204 to ""
        }
        Cloud.signInEmail(dir, "a@b.co", "secret123")
        Cloud.signOut(dir)
        assertNull(Cloud.current(dir))
        assertNull(store.saved)
    }
}
