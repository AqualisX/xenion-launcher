package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.cloud.Cloud
import java.io.File
import java.security.SecureRandom

/**
 * Fenix Coins (Supabase, see supabase/migrations/20261218000000_aqua_coins.sql). The balance and what
 * you own live only on the server, so editing files on the phone changes nothing: the app keeps just
 * a per-install wallet secret (the server stores its hash) and asks the server for everything else.
 *
 * Nothing is sent until the player opens the Shop for the first time (that makes the wallet). Sends
 * only that secret and, to buy, the item's id. Call everything here off the main thread.
 */
object AquaCoins {
    private val SECRET = Regex("[0-9a-f]{64}")
    private val ITEM = Regex("[a-z0-9_]{1,32}")
    private const val KEY_FILE = "aqua-wallet.key"

    /** [endless]: the coins never run out (a maker's account, switched on by hand on the server; or the test app). */
    data class Wallet(val balance: Int, val earnedToday: Int, val owned: List<String>, val endless: Boolean = false) {
        /** How many, as the app writes it. */
        val shown: String get() = if (endless) "∞" else "$balance"
        fun pays(price: Int) = endless || balance >= price
    }
    data class Offer(val item: String, val kind: String, val title: String, val price: Int, val nextInSeconds: Int)
    enum class Buy { OK, OWNED, NOT_TODAY, TOO_POOR, REFUSED, OFFLINE }
    enum class Redeem { OK, OWNED, REFUSED, OFFLINE }

    /** Coins a day can earn, and how often the game reports play (the server checks both by its own clock). */
    const val DAILY_CAP = 120
    const val BEAT_MS = 5 * 60_000L

    /**
     * The "Fenix Test" app (the sandbox build): unlimited coins and free buys, kept in a file on the
     * phone. It never sends a wallet secret or calls the coin functions, so nothing here is real on the
     * server or shown to other players.
     */
    var sandbox: Boolean = com.xenoorigin.xenion.BuildConfig.SANDBOX
    const val SANDBOX_BALANCE = 999_999
    private const val SANDBOX_FILE = "sandbox-owned.txt"
    /** What the test app offers: everything there is. */
    val SANDBOX_OFFERS = listOf(
        Offer("vampire_wings", "back", "Vampire Wings", 600, 86_400),
        Offer("aura_embers", "aura", "Phoenix Embers", 450, 86_400), Offer("cape_ember", "cape", "Ember Cape", 250, 86_400),
        Offer("aura_petals", "aura", "Falling Petals", 400, 86_400), Offer("cape_blossom", "cape", "Blossom Cape", 250, 86_400),
        Offer("aura_frost", "aura", "Frost Ring", 450, 86_400), Offer("cape_night", "cape", "Night Cape", 250, 86_400),
        Offer("aura_fireflies", "aura", "Fireflies", 400, 86_400), Offer("cape_forest", "cape", "Forest Cape", 250, 86_400),
    )

    fun sandboxOwned(filesDir: File): List<String> =
        runCatching { File(filesDir, SANDBOX_FILE).readLines() }.getOrDefault(emptyList()).map { it.trim() }.filter { ITEM.matches(it) }.distinct()

    private fun sandboxTake(filesDir: File, item: String): Boolean {
        val owned = sandboxOwned(filesDir)
        if (item in owned) return false
        File(filesDir, SANDBOX_FILE).writeText((owned + item).joinToString("\n"))
        return true
    }

    val configured: Boolean get() = sandbox || AqualisList.configured

    fun keyFile(filesDir: File) = File(filesDir, KEY_FILE)
    fun hasWallet(filesDir: File): Boolean = sandbox || signedIn(filesDir) || existingSecret(filesDir) != null

    /** Signed in to a Fenix account: the coins and items are the account's (the me_* functions). */
    fun signedIn(filesDir: File): Boolean = !sandbox && Cloud.enabled && Cloud.current(filesDir) != null

    fun existingSecret(filesDir: File): String? = if (sandbox) null else
        keyFile(filesDir).takeIf { it.isFile }?.readText()?.trim()?.takeIf { SECRET.matches(it) }

    /** This install's wallet secret: 64 hex chars made once; only its SHA-256 is kept on the server. */
    fun secret(filesDir: File): String {
        existingSecret(filesDir)?.let { return it }
        val s = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        keyFile(filesDir).writeText(s)
        return s
    }

    // ---- bodies and parsing (pure, tested) ----

    fun secretBody(secret: String) = """{"p_secret":"$secret"}"""
    fun buyBody(secret: String, item: String) = """{"p_secret":"$secret","p_item":"$item"}"""
    fun itemBody(item: String) = """{"p_item":"$item"}"""

    private fun int(o: String, k: String) = Regex(""""$k"\s*:\s*(-?\d{1,9})""").find(o)?.groupValues?.get(1)?.toIntOrNull()
    private fun str(o: String, k: String) = Regex(""""$k"\s*:\s*"([^"\\]{0,64})"""").find(o)?.groupValues?.get(1)
    private fun firstObject(json: String) = Regex("""\{[^{}]*\}""").find(json)?.value

    /** `[{"balance":300,"earned_today":0,"owned":["aqua_crown"]}]` → wallet; null for `[]` (refused) or anything odd. */
    fun parseWallet(json: String): Wallet? {
        val o = firstObject(json) ?: return null
        val balance = int(o, "balance")?.takeIf { it >= 0 } ?: return null
        val earned = (int(o, "earned_today") ?: 0).coerceIn(0, DAILY_CAP)
        val owned = Regex(""""owned"\s*:\s*\[([^\]]*)\]""").find(o)?.groupValues?.get(1).orEmpty()
            .split(',').map { it.trim().trim('"') }.filter { ITEM.matches(it) }
        return Wallet(balance, earned, owned)
    }

    /** `[{"balance":305,"earned_today":5}]` → (balance, earned today). */
    fun parseBeat(json: String): Pair<Int, Int>? {
        val o = firstObject(json) ?: return null
        val b = int(o, "balance")?.takeIf { it >= 0 } ?: return null
        return b to (int(o, "earned_today") ?: 0).coerceIn(0, DAILY_CAP)
    }

    fun parseLineup(json: String, most: Int = 3): List<Offer> =
        Regex("""\{[^{}]*\}""").findAll(json).mapNotNull { m ->
            val o = m.value
            val item = str(o, "item")?.takeIf { ITEM.matches(it) } ?: return@mapNotNull null
            val price = int(o, "price")?.takeIf { it > 0 } ?: return@mapNotNull null
            Offer(item, str(o, "kind").orEmpty(), str(o, "title")?.take(40) ?: item, price, (int(o, "next_in") ?: 0).coerceIn(0, 86_400))
        }.take(most).toList()

    /** `[{"result":"ok","balance":0}]` → result and the balance after. */
    fun parseBuy(json: String?): Pair<Buy, Int?> {
        if (json == null) return Buy.OFFLINE to null
        val o = firstObject(json) ?: return Buy.REFUSED to null
        val r = when (str(o, "result")) {
            "ok" -> Buy.OK; "owned" -> Buy.OWNED; "not_today" -> Buy.NOT_TODAY; "too_poor" -> Buy.TOO_POOR
            else -> Buy.REFUSED
        }
        return r to int(o, "balance")?.takeIf { it >= 0 }
    }

    /** `"ok"` / `"owned"` / `"refused"` (a JSON string) → result; null = offline. */
    fun parseRedeem(json: String?): Redeem = when (json?.trim()?.trim('"')) {
        null -> Redeem.OFFLINE
        "ok" -> Redeem.OK
        "owned" -> Redeem.OWNED
        else -> Redeem.REFUSED
    }

    // ---- server calls (null = offline or refused) ----

    /** Makes the wallet on first use (with the starting coins) and returns it. */
    fun open(filesDir: File): Wallet? {
        if (sandbox) return Wallet(SANDBOX_BALANCE, 0, sandboxOwned(filesDir), endless = true)
        if (!configured) return null
        if (signedIn(filesDir)) return Cloud.rpc(filesDir, "me_coins_open", "{}")?.let(::parseWallet)
            ?.let { it.copy(endless = Cloud.rpc(filesDir, "me_coins_unlimited", "{}")?.trim() == "true") }
        return AqualisList.rpc("coins_open", secretBody(secret(filesDir)))?.let(::parseWallet)
    }

    /** Reports that the game is being played; only for an existing wallet. */
    fun beat(filesDir: File): Pair<Int, Int>? {
        if (sandbox) return SANDBOX_BALANCE to 0
        if (!configured) return null
        if (signedIn(filesDir)) return Cloud.rpc(filesDir, "me_coins_beat", "{}")?.let(::parseBeat)
        val s = existingSecret(filesDir) ?: return null
        return AqualisList.rpc("coins_beat", secretBody(s))?.let(::parseBeat)
    }

    /** What is for sale now. Whose coins are [endless] can have all of it on any day. */
    fun lineup(filesDir: File, endless: Boolean = false): List<Offer>? {
        if (sandbox) return SANDBOX_OFFERS // the test app sells all of it, whatever is on the server today
        if (!configured) return null
        if (endless) Cloud.rpc(filesDir, "me_coins_lineup", "{}")?.let { parseLineup(it, 64) }?.let { return it }
        return AqualisList.rpc("coins_lineup", "{}")?.let(::parseLineup)
    }

    fun buy(filesDir: File, item: String): Pair<Buy, Int?> {
        if (!configured || !ITEM.matches(item)) return Buy.REFUSED to null
        if (sandbox) return (if (sandboxTake(filesDir, item)) Buy.OK else Buy.OWNED) to SANDBOX_BALANCE
        if (signedIn(filesDir)) return parseBuy(Cloud.rpc(filesDir, "me_coins_buy", itemBody(item)))
        val s = existingSecret(filesDir) ?: return Buy.REFUSED to null
        return parseBuy(AqualisList.rpc("coins_buy", buyBody(s, item)))
    }

    /** Takes a free item (the vampire gloves) once; makes the wallet first if there isn't one. */
    fun redeem(filesDir: File, item: String): Redeem {
        if (!configured || !ITEM.matches(item)) return Redeem.REFUSED
        if (sandbox) return if (sandboxTake(filesDir, item)) Redeem.OK else Redeem.OWNED
        if (signedIn(filesDir)) return parseRedeem(Cloud.rpc(filesDir, "me_coins_redeem", itemBody(item)))
        return parseRedeem(AqualisList.rpc("coins_redeem", buyBody(secret(filesDir), item)))
    }

    /**
     * Right after signing in: moves this phone's wallet (if it has one) into the account, merging it
     * with the account's own. Returns "linked" or "merged" (the phone's key is then deleted), or null
     * (nothing to move, or no network: the key stays and this is tried again next time).
     */
    fun linkAfterSignIn(filesDir: File): String? {
        if (sandbox) return null
        val s = existingSecret(filesDir) ?: return null
        val r = Cloud.rpc(filesDir, "account_link_wallet", secretBody(s)) ?: return null
        val result = Regex(""""result"\s*:\s*"([a-z]{1,10})"""").find(r)?.groupValues?.get(1)
        if (result != "linked" && result != "merged") return null
        keyFile(filesDir).delete()
        return result
    }

    /**
     * Part of "Delete my Fenix data": deletes the wallet (coins and items) on the server, then the
     * key on the phone. [forgetFn] is the server call: true deleted, false none there, null offline.
     */
    fun deleteMyData(filesDir: File, forgetFn: (String) -> Boolean? = { s -> AqualisList.rpc("coins_forget", secretBody(s))?.trim()?.toBooleanStrictOrNull() }): AqualisList.Deleted {
        if (sandbox) return if (File(filesDir, SANDBOX_FILE).delete()) AqualisList.Deleted.DONE else AqualisList.Deleted.NOTHING
        val s = existingSecret(filesDir) ?: run { keyFile(filesDir).delete(); return AqualisList.Deleted.NOTHING }
        return when (forgetFn(s)) {
            null -> AqualisList.Deleted.OFFLINE
            false -> { keyFile(filesDir).delete(); AqualisList.Deleted.NOTHING } // no wallet on the server
            true -> { keyFile(filesDir).delete(); AqualisList.Deleted.DONE }
        }
    }
}
