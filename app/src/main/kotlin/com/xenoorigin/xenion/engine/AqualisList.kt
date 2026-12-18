package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.BuildConfig
import java.io.File
import java.security.SecureRandom

/**
 * The Aqualis player list (Supabase, see supabase/ in the repo): lets players who turned on
 * "Show to other Aqualis players" see each other's Aqualis mark and preset cape.
 *
 * Sends only the player name, Minecraft UUID, a per-install secret (the server keeps its hash) and
 * the preset cape and whether you wear the free vampire gloves; and, to look players up, the names of players near you. Pictures you upload as
 * a cape are never sent. Call everything here off the main thread.
 */
object AqualisList {
    private val URL_BASE = BuildConfig.AQUALIS_URL.trimEnd('/')
    private val KEY = BuildConfig.AQUALIS_KEY
    val PRESETS = setOf("tide", "aurora", "mark", "frost", "abyss", "coral")
    val GLOVES = setOf("vampire", "vampire_plain")

    /** Shop items others may see on you (the server keeps only those your wallet owns). */
    val WEAR = setOf("vampire_wings")

    /** What another Aqualis player shows: their preset cape, gloves and Shop items ("vampire_wings"); null = none. */
    data class Look(val cape: String?, val gloves: String? = null, val wear: String? = null)
    private val NAME = Regex("[A-Za-z0-9_]{1,16}")
    private val UUID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val SECRET = Regex("[0-9a-f]{64}")

    val configured: Boolean get() = URL_BASE.startsWith("https://") && KEY.isNotBlank()

    fun validName(name: String) = NAME.matches(name)

    /** The cape others may see: the Aqualis cape only (older designs count as it), never "custom" (your own picture). */
    fun sharedCape(style: String?): String? = style?.takeIf { it in PRESETS }?.let { "mark" }

    /** The gloves others may see: "vampire" (with mist and bats), "vampire_plain", or null. */
    fun sharedGloves(on: Boolean, aura: Boolean): String? = if (!on) null else if (aura) "vampire" else "vampire_plain"

    // ---- this install's secret and the name it registered (app-private files) ----

    /** 64 hex chars made once per install; only its SHA-256 is stored on the server. */
    fun secret(filesDir: File): String {
        val f = File(filesDir, "aqualis-list.key")
        f.takeIf { it.isFile }?.readText()?.trim()?.takeIf { SECRET.matches(it) }?.let { return it }
        val b = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val s = b.joinToString("") { "%02x".format(it) }
        f.writeText(s)
        return s
    }

    private fun marker(filesDir: File) = File(filesDir, "aqualis-list.name")
    fun registeredName(filesDir: File): String? = marker(filesDir).takeIf { it.isFile }?.readText()?.trim()?.takeIf { validName(it) }

    /**
     * Brings the server in line with the player's choice: registers (or updates the cape) when sharing
     * is on; removes the entry this install made when it is off. Returns a line for the engine log.
     */
    fun sync(filesDir: File, share: Boolean, name: String?, uuid: String?, capeStyle: String?, gloves: String? = null, wear: String? = null): String {
        if (!configured) return "Aqualis player list: not set up in this build"
        val secret = secret(filesDir)
        val old = registeredName(filesDir)
        if (!share) {
            if (old == null) return "Aqualis player list: off"
            val ok = forget(old, secret)
            if (ok != null) marker(filesDir).delete()
            return "Aqualis player list: off, entry removed = $ok"
        }
        if (name == null || !validName(name) || uuid == null || !UUID.matches(uuid)) return "Aqualis player list: no usable player name"
        if (old != null && !old.equals(name, ignoreCase = true)) forget(old, secret)
        val ok = if (AquaCoins.signedIn(filesDir)) claimMe(filesDir, name, uuid, secret, capeStyle, gloves, wear)
            else claim(name, uuid, secret, sharedCape(capeStyle), gloves, AquaCoins.existingSecret(filesDir), wear)
        if (ok == true) marker(filesDir).writeText(name)
        return when (ok) {
            true -> "Aqualis player list: on as $name"
            false -> "Aqualis player list: the name $name is already used by another Aqualis install"
            null -> "Aqualis player list: could not reach the server"
        }
    }

    enum class Deleted { DONE, NOTHING, OFFLINE, REFUSED }

    /**
     * "Delete my Aqualis data": removes this install's entry from the player list, then forgets the
     * install's key and name on the phone. [forgetFn] is the server call (name, secret) -> removed? / null offline.
     */
    fun deleteMyData(filesDir: File, forgetFn: (String, String) -> Boolean? = ::forget): Deleted {
        val name = registeredName(filesDir)
        val keyFile = File(filesDir, "aqualis-list.key")
        if (name == null) { keyFile.delete(); return Deleted.NOTHING }
        val secret = secret(filesDir)
        return when (forgetFn(name, secret)) {
            null -> Deleted.OFFLINE
            false -> Deleted.REFUSED
            true -> { marker(filesDir).delete(); keyFile.delete(); Deleted.DONE }
        }
    }

    // ---- requests ----

    fun claimBody(name: String, uuid: String, secret: String, cape: String?, gloves: String?) =
        """{"p_name":"$name","p_uuid":"$uuid","p_secret":"$secret","p_cape":${cape?.let { "\"$it\"" } ?: "null"},"p_gloves":${gloves?.takeIf { it in GLOVES }?.let { "\"$it\"" } ?: "null"}}"""

    /** Shop items to share: only known ones, at most 4, or null. */
    fun sharedWear(wear: String?): String? =
        wear.orEmpty().split(',').map { it.trim() }.filter { it in WEAR }.distinct().take(4).joinToString(",").ifEmpty { null }

    /** claim_look plus the wallet, so the server can check the gloves and Shop items are yours before others see them. */
    fun claimWearBody(name: String, uuid: String, secret: String, cape: String?, gloves: String?, wallet: String, wear: String? = null) =
        claimBody(name, uuid, secret, cape, gloves).dropLast(1) +
            ""","p_wallet":"$wallet","p_wear":${sharedWear(wear)?.let { "\"$it\"" } ?: "null"}}"""

    fun lookupBody(names: List<String>) =
        names.filter { validName(it) }.distinctBy { it.lowercase() }.take(100).joinToString(",", """{"p_names":[""", "]}") { "\"$it\"" }

    fun forgetBody(name: String, secret: String) = """{"p_name":"$name","p_secret":"$secret"}"""

    /**
     * true/false from the server, or null when it could not be reached. With a wallet it goes through
     * claim_wear, which links the wallet: others see your gloves only while that wallet owns them.
     */
    fun claim(name: String, uuid: String, secret: String, cape: String?, gloves: String? = null, wallet: String? = null, wear: String? = null): Boolean? {
        if (wallet != null && SECRET.matches(wallet)) {
            rpc("claim_wear", claimWearBody(name, uuid, secret, sharedCape(cape), gloves, wallet, wear))?.trim()?.toBooleanStrictOrNull()?.let { return it }
        }
        return rpc("claim_look", claimBody(name, uuid, secret, sharedCape(cape), gloves))?.trim()?.toBooleanStrictOrNull()
    }

    /** Signed in: the same claim, but the gloves and Shop items are checked against the account's wallet. */
    fun claimMe(filesDir: File, name: String, uuid: String, secret: String, cape: String?, gloves: String?, wear: String?): Boolean? =
        com.xenoorigin.xenion.cloud.Cloud.rpc(filesDir, "me_claim_wear", claimMeBody(name, uuid, secret, sharedCape(cape), gloves, wear))
            ?.trim()?.toBooleanStrictOrNull()

    fun claimMeBody(name: String, uuid: String, secret: String, cape: String?, gloves: String?, wear: String?) =
        claimBody(name, uuid, secret, cape, gloves).dropLast(1) + ""","p_wear":${sharedWear(wear)?.let { "\"$it\"" } ?: "null"}}"""

    fun forget(name: String, secret: String): Boolean? =
        rpc("forget", forgetBody(name, secret))?.trim()?.toBooleanStrictOrNull()

    /** Which of these names use Aqualis, with their preset cape and gloves; null when offline. */
    fun lookup(names: List<String>): Map<String, Look>? {
        val body = lookupBody(names)
        if (body == """{"p_names":[]}""") return emptyMap()
        return (rpc("lookup_wear", body) ?: rpc("lookup_look", body))?.let { parseLookup(it) }
    }

    /** `[{"name":"Steve","cape":"tide","gloves":"vampire"},…]` → name to look. Ignores anything odd. */
    fun parseLookup(json: String): Map<String, Look> {
        val out = LinkedHashMap<String, Look>()
        Regex("""\{[^{}]*\}""").findAll(json).forEach { m ->
            val o = m.value
            val name = Regex(""""name"\s*:\s*"([A-Za-z0-9_]{1,16})"""").find(o)?.groupValues?.get(1) ?: return@forEach
            val cape = Regex(""""cape"\s*:\s*"([a-z]{1,12})"""").find(o)?.groupValues?.get(1)?.takeIf { it in PRESETS }
            val gloves = Regex(""""gloves"\s*:\s*"([a-z_]{1,16})"""").find(o)?.groupValues?.get(1)?.takeIf { it in GLOVES }
            val wear = sharedWear(Regex(""""wear"\s*:\s*"([a-z0-9_,]{1,140})"""").find(o)?.groupValues?.get(1))
            out[name] = Look(cape, gloves, wear)
        }
        return out
    }

    /** "<token> peers Steve=mark/vampire Alex=/vampire_plain Kim=//vampire_wings Bob" for the mod (see Badges.setPeers). */
    fun peersMessage(token: String, found: Map<String, Look>): String? {
        if (found.isEmpty()) return null
        return found.entries.take(100).joinToString(" ", "$token peers ") { (n, l) ->
            when {
                l.wear != null -> "$n=${l.cape ?: ""}/${l.gloves ?: ""}/${l.wear}"
                l.gloves != null -> "$n=${l.cape ?: ""}/${l.gloves}"
                l.cape != null -> "$n=${l.cape}"
                else -> n
            }
        }
    }

    /** What the mod saw: the server key ("-" in single player) and the players around you. */
    data class Near(val server: String, val names: List<String>)

    /** "near <token> <server key> name …" from the mod, or null if the token is wrong. */
    fun parseNear(packet: String, token: String): Near? {
        val w = packet.trim().split(' ')
        if (w.size < 3 || w[0] != "near" || token.length < 16) return null
        if (!java.security.MessageDigest.isEqual(w[1].toByteArray(), token.toByteArray())) return null
        val server = w[2].takeIf { it == "-" || Regex("[0-9a-f]{16}").matches(it) } ?: return null
        return Near(server, w.drop(3).filter { validName(it) }.take(100))
    }

    /** Calls a public server function with the publishable key only (no account). */
    internal fun rpc(fn: String, body: String): String? = com.xenoorigin.xenion.cloud.Cloud.anonRpc(fn, body)
}
