package com.xenoorigin.xenion.cloud

import com.xenoorigin.xenion.BuildConfig
import com.xenoorigin.xenion.engine.AqualisList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Fenix accounts (optional): signing in with email or Google through Supabase Auth, keeping the
 * session, and calling the account's server functions with its token. The server checks the token and
 * only ever acts for that user, so nothing here can touch anyone else's coins or items.
 *
 * The test app ("Fenix Test") has them too; only its coins are pretend and stay on the phone (see AquaCoins).
 * Call everything here off the main thread.
 */
object Cloud {
    enum class Result { OK, CHECK_EMAIL, WRONG, TAKEN, WEAK, OFFLINE, SLOW, NO_MAIL, BAD_MAIL, GOOGLE }

    /** Where the refresh token is kept (the Keystore one on a phone; a stand-in in JVM tests). */
    interface Store {
        fun save(filesDir: File, refresh: String)
        fun load(filesDir: File): String?
        fun clear(filesDir: File)
    }

    private val URL_BASE = BuildConfig.AQUALIS_URL.trimEnd('/')
    private val KEY = BuildConfig.AQUALIS_KEY

    val enabled: Boolean get() = AqualisList.configured

    @Volatile internal var store: Store = SessionStore
    @Volatile internal var clock: () -> Long = System::currentTimeMillis

    /** (method, url, headers, body) → (HTTP status, answer), or null when the network is not there. */
    @Volatile internal var transport: (String, String, Map<String, String>, String) -> Pair<Int, String>? = ::http

    /** The same for pictures: (method, url, headers, bytes or null) → (status, bytes), or null offline. */
    @Volatile internal var bytesTransport: (String, String, Map<String, String>, ByteArray?) -> Pair<Int, ByteArray>? = ::httpBytes

    private val lock = Any()
    @Volatile private var session: Session? = null
    @Volatile private var loaded = false
    private val _state = MutableStateFlow<Session?>(null)
    /** The signed-in account, or null; the UI watches this. */
    val state: StateFlow<Session?> = _state

    private fun set(s: Session?) { session = s; _state.value = s }

    internal fun resetForTest() {
        synchronized(lock) { set(null); loaded = false }
        transport = ::http
        bytesTransport = ::httpBytes
        clock = System::currentTimeMillis
    }

    /** The signed-in session (brought back from the saved refresh token on first use), or null. */
    fun current(filesDir: File): Session? {
        session?.let { return it }
        synchronized(lock) {
            session?.let { return it }
            if (loaded) return null
            val saved = store.load(filesDir)
            if (saved == null) { loaded = true; return null }
            when (refreshWith(filesDir, saved)) {
                Refresh.OK -> loaded = true
                Refresh.REJECTED -> loaded = true
                Refresh.OFFLINE -> Unit // keep the token; try again next time
            }
            return session
        }
    }

    // ---- signing in and out ----

    fun signInEmail(filesDir: File, email: String, password: String): Result =
        tokenCall(filesDir, "password", JSONObject().put("email", email.trim()).put("password", password))

    /** A refusal here is about Google's token or the server's settings, never about a password. */
    fun signInGoogle(filesDir: File, idToken: String, rawNonce: String): Result =
        tokenCall(filesDir, "id_token", JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", rawNonce))
            .let { if (it == Result.OK || it == Result.OFFLINE || it == Result.SLOW) it else Result.GOOGLE }

    fun signUpEmail(filesDir: File, email: String, password: String): Result {
        val body = JSONObject().put("email", email.trim()).put("password", password).toString()
        val (code, text) = transport("POST", "$URL_BASE/auth/v1/signup", headers(null), body) ?: return Result.OFFLINE
        if (code !in 200..299) return resultOf(code, text)
        val s = Session.Parse.token(text, clock()) ?: return Result.CHECK_EMAIL // email confirmation is on
        keep(filesDir, s)
        return Result.OK
    }

    /** Sends a reset link. true = sent, false = refused, null = no network. */
    fun resetPassword(email: String): Boolean? {
        val body = JSONObject().put("email", email.trim()).toString()
        val (code, _) = transport("POST", "$URL_BASE/auth/v1/recover", headers(null), body) ?: return null
        return code in 200..299
    }

    fun signOut(filesDir: File) {
        val s = session
        synchronized(lock) {
            store.clear(filesDir)
            set(null); loaded = true
        }
        if (s != null) runCatching { transport("POST", "$URL_BASE/auth/v1/logout?scope=local", headers(s.access), "{}") }
    }

    private fun tokenCall(filesDir: File, grant: String, body: JSONObject): Result {
        val (code, text) = transport("POST", "$URL_BASE/auth/v1/token?grant_type=$grant", headers(null), body.toString())
            ?: return Result.OFFLINE
        if (code !in 200..299) return resultOf(code, text)
        val s = Session.Parse.token(text, clock()) ?: return Result.WRONG
        keep(filesDir, s)
        return Result.OK
    }

    private fun keep(filesDir: File, s: Session) = synchronized(lock) {
        store.save(filesDir, s.refresh)
        set(s); loaded = true
    }

    // ---- the account's server functions ----

    /**
     * Calls a server function as the signed-in user. Refreshes the token first when it has under a
     * minute left, and once more if the server says it ran out. If the refresh is refused the
     * account is signed out here (quietly). null = not signed in, no network, or the call failed.
     */
    fun rpc(filesDir: File, fn: String, body: String): String? =
        call(filesDir, "POST", "/rest/v1/rpc/$fn", body)?.takeIf { it.first in 200..299 }?.second

    /** Any request as the signed-in user, with the same refresh rules; (status, answer) or null. */
    fun call(filesDir: File, method: String, path: String, body: String, extra: Map<String, String> = emptyMap()): Pair<Int, String>? =
        authed(filesDir) { s -> transport(method, URL_BASE + path, headers(s.access) + extra, body) }

    /** A picture up or down as the signed-in user (Storage); (status, bytes) or null. */
    fun callBytes(filesDir: File, method: String, path: String, body: ByteArray?, extra: Map<String, String> = emptyMap()): Pair<Int, ByteArray>? =
        authed(filesDir) { s -> bytesTransport(method, URL_BASE + path, headers(s.access) + extra, body) }

    private fun <T> authed(filesDir: File, send: (Session) -> Pair<Int, T>?): Pair<Int, T>? {
        var s = current(filesDir) ?: return null
        if (s.expiresAt - clock() < 60_000L) s = renew(filesDir, s) ?: return null
        val first = send(s) ?: return null
        if (first.first != 401) return first
        s = renew(filesDir, s) ?: return null
        return send(s)
    }

    /** A public server function with only the publishable key (the player list, the device wallet). */
    fun anonRpc(fn: String, body: String): String? {
        val (code, text) = transport("POST", "$URL_BASE/rest/v1/rpc/$fn", headers(null), body) ?: return null
        return text.takeIf { code in 200..299 }
    }

    /** A fresh session after [old], or null (signed out when the server refused the refresh token). */
    private fun renew(filesDir: File, old: Session): Session? = synchronized(lock) {
        val now = session ?: return null
        if (now.access != old.access) return now // another call already renewed it
        when (refreshWith(filesDir, now.refresh)) {
            Refresh.OK -> session
            Refresh.REJECTED -> null
            Refresh.OFFLINE -> null
        }
    }

    private enum class Refresh { OK, REJECTED, OFFLINE }

    /**
     * Must hold [lock]. The game runs in its own process and uses the same account, and the server
     * hands out a new refresh token each time (reusing an old one can end the session), so this takes a
     * file lock both processes share and uses whatever token is saved now: if the other process just
     * refreshed, its newer token is the one to use.
     */
    private fun refreshWith(filesDir: File, given: String): Refresh = withFileLock(filesDir) {
        val saved = store.load(filesDir)
        if (saved == null && session != null) { set(null); return@withFileLock Refresh.REJECTED } // signed out in the other process
        refreshNow(filesDir, saved ?: given)
    }

    private fun <T> withFileLock(filesDir: File, block: () -> T): T {
        val ch = runCatching { java.io.RandomAccessFile(File(filesDir, "account.lock"), "rw").channel }.getOrNull() ?: return block()
        return ch.use { c ->
            val l = runCatching { c.lock() }.getOrNull()
            try { block() } finally { runCatching { l?.release() } }
        }
    }

    private fun refreshNow(filesDir: File, refresh: String): Refresh {
        val body = JSONObject().put("refresh_token", refresh).toString()
        val (code, text) = transport("POST", "$URL_BASE/auth/v1/token?grant_type=refresh_token", headers(null), body)
            ?: return Refresh.OFFLINE
        if (code >= 500 || code == 429) return Refresh.OFFLINE
        val s = if (code in 200..299) Session.Parse.token(text, clock()) else null
        if (s == null) {
            store.clear(filesDir)
            set(null)
            return Refresh.REJECTED
        }
        store.save(filesDir, s.refresh)
        set(s)
        return Refresh.OK
    }

    /**
     * "Delete my Fenix data" while signed in: the profile banner and picture, then the account (its
     * wallet, items, profile and friends go with it), then signs out here. true done, false refused,
     * null no network.
     */
    fun deleteAccount(filesDir: File): Boolean? {
        val s = current(filesDir) ?: return false
        call(filesDir, "DELETE", "/storage/v1/object/banners/${s.userId}/banner.webp", "") ?: return null
        call(filesDir, "DELETE", "/storage/v1/object/avatars/${s.userId}/avatar.webp", "") ?: return null
        val r = call(filesDir, "POST", "/rest/v1/rpc/account_delete", "{}") ?: return null
        if (r.first !in 200..299) return false
        synchronized(lock) { store.clear(filesDir); set(null); loaded = true }
        return true
    }

    // ---- helpers ----

    /** Supabase Auth's error answer → what the sign-in sheet says. */
    internal fun resultOf(code: Int?, body: String?): Result {
        if (code == null) return Result.OFFLINE
        if (code == 429) return Result.SLOW
        val err = runCatching { JSONObject(body ?: "") }.getOrNull()
            ?.let { it.optString("error_code").ifBlank { it.optString("error") } }.orEmpty()
        return when (err) {
            "user_already_exists", "email_exists" -> Result.TAKEN
            "weak_password" -> Result.WEAK
            // the server's own mail service only writes to the project's team until another one is set up
            "email_address_not_authorized" -> Result.NO_MAIL
            "email_address_invalid", "validation_failed" -> Result.BAD_MAIL
            "email_not_confirmed" -> Result.CHECK_EMAIL
            "over_request_rate_limit", "over_email_send_rate_limit" -> Result.SLOW
            else -> if (code >= 500) Result.OFFLINE else Result.WRONG
        }
    }

    private fun headers(access: String?): Map<String, String> = buildMap {
        put("apikey", KEY)
        put("Content-Type", "application/json")
        put("User-Agent", "FenixClient (Android)")
        if (access != null) put("Authorization", "Bearer $access")
    }

    private fun http(method: String, url: String, headers: Map<String, String>, body: String): Pair<Int, String>? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.doOutput = method != "GET"
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (c.doOutput) c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.use { it.readBytes().take(262144).toByteArray().toString(Charsets.UTF_8) }.orEmpty()
            code to text
        } finally { c.disconnect() }
    }.getOrNull()

    private fun httpBytes(method: String, url: String, headers: Map<String, String>, body: ByteArray?): Pair<Int, ByteArray>? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 10000; c.readTimeout = 15000
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body) } }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            code to (stream?.use { it.readBytes().take(1_048_576).toByteArray() } ?: ByteArray(0))
        } finally { c.disconnect() }
    }.getOrNull()
}
