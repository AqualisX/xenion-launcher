package com.xenoorigin.xenion

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Tests once filled the real server with made-up wallets and players online. */
class NoRealServerTest {
    @Test fun aTestCannotReachTheRealServer() {
        val reached = try {
            val c = URL(BuildConfig.AQUALIS_URL).openConnection() as HttpURLConnection
            c.requestMethod = "HEAD"
            c.connectTimeout = 5_000; c.readTimeout = 5_000
            c.responseCode > 0
        } catch (_: IOException) {
            false
        }
        assertTrue("a unit test reached ${BuildConfig.AQUALIS_URL}", !reached)
    }
}
