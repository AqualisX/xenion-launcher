package com.xenoorigin.xenion.cloud

import com.xenoorigin.xenion.engine.ClientTools
import com.xenoorigin.xenion.engine.Wear
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Your settings, kept with your Fenix ID: sign in on another phone, or again on this one, and they come
 * back. What travels is a set of small named texts ([NAMES] and one "client/<version>" for each game).
 * Never: Minecraft accounts, tokens, waypoints, worlds, or anything that says what you own.
 */
object SettingsSync {
    const val LAUNCHER = "launcher.json"
    const val PHONE = "phone.json"
    const val WEAR = "wear.json"
    const val LAYOUT = "controls/layout.json"
    const val STYLE = "controls/style.json"
    const val CLIENT = "client/"
    private val NAMES = setOf(LAUNCHER, PHONE, WEAR, LAYOUT, STYLE)
    private val CLIENT_NAME = Regex("client/[0-9]{1,3}(\\.[0-9]{1,3}){1,3}")
    /** The server takes 256 KB; this leaves room for the quoting. */
    private const val MOST = 200_000
    private const val FILE = "settings-sync.json"

    enum class Do { NOTHING, PUSH, PULL }
    /** What this phone and the account last agreed on. */
    data class Mark(val user: String, val rev: Int, val hash: String)
    class Kept(val rev: Int, val files: Map<String, String>)
    /** What the server said: [ok] false = it couldn't be asked. */
    class Answer(val ok: Boolean, val kept: Kept?)

    /** Which way things go. When both sides changed, the phone in your hand wins. */
    fun decide(mark: Mark?, user: String, cloudRev: Int?, hash: String): Do = when {
        cloudRev == null -> Do.PUSH
        mark == null || mark.user != user -> Do.PULL
        hash != mark.hash -> Do.PUSH
        cloudRev != mark.rev -> Do.PULL
        else -> Do.NOTHING
    }

    fun hash(files: Map<String, String>): String {
        val d = MessageDigest.getInstance("SHA-256")
        for ((k, v) in files.toSortedMap()) for (s in listOf(k, v)) { val b = s.toByteArray(); d.update("${b.size}:".toByteArray()); d.update(b) }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    private fun known(name: String) = name in NAMES || CLIENT_NAME.matches(name)
    fun fits(files: Map<String, String>) = files.entries.sumOf { it.key.length + it.value.toByteArray().size } <= MOST
    /** Leaves out the biggest texts until the rest fits. */
    fun trim(files: Map<String, String>): Map<String, String> {
        var f = files.filterKeys(::known)
        while (!fits(f)) f = f - f.maxBy { it.value.length }.key
        return f
    }

    /** settings_get's answer; null when nothing is kept (or it is nonsense). */
    fun parse(json: String): Kept? = runCatching {
        val o = JSONObject(json); val d = o.getJSONObject("data")
        Kept(o.getInt("rev"), d.keys().asSequence().filter(::known).mapNotNull { k -> (d.opt(k) as? String)?.let { k to it } }.toMap())
    }.getOrNull()

    fun get(filesDir: File): Answer {
        val r = Cloud.rpc(filesDir, "settings_get", "{}") ?: return Answer(false, null)
        return if (r.trim() == "null") Answer(true, null) else parse(r).let { Answer(it != null, it) }
    }

    /** The new number, or null when it didn't work. */
    fun put(filesDir: File, files: Map<String, String>): Int? =
        Cloud.rpc(filesDir, "settings_put", JSONObject().put("p_data", JSONObject(trim(files))).toString())?.trim()?.toIntOrNull()?.takeIf { it > 0 }

    fun readMark(filesDir: File): Mark? = runCatching {
        val o = JSONObject(File(filesDir, FILE).readText()); Mark(o.getString("user"), o.getInt("rev"), o.getString("hash"))
    }.getOrNull()
    fun writeMark(filesDir: File, m: Mark) { runCatching { File(filesDir, FILE).writeText(JSONObject().put("user", m.user).put("rev", m.rev).put("hash", m.hash).toString()) } }
    fun forget(filesDir: File) { File(filesDir, FILE).delete() }

    // ---- what is in the texts ----

    /** Set by the launcher itself: what you own (Wear) and the look it copies from Appearance at each start. */
    private val NOT_CLIENT = setOf("gloves", "wings", Wear.CAPE.configKey, Wear.AURA.configKey, "ui_mode", "ui_accent", "ui_still")
    fun clientText(values: Map<String, String>): String = values.filterKeys { it !in NOT_CLIENT }.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" }
    fun clientValues(text: String): Map<String, String> = text.lineSequence().mapNotNull { l ->
        val k = l.substringBefore('=', "").trim(); val v = l.substringAfter('=', "").trim()
        if (k !in NOT_CLIENT && ClientTools.valid(k, v)) k to v else null
    }.toMap()

    /** Settings that fit one phone only (memory, resolution, graphics); [model] is sent as a hash. */
    fun phoneText(model: String, values: Map<String, String>): String =
        JSONObject().put("phone", phone(model)).put("values", JSONObject(values.toSortedMap() as Map<*, *>)).toString()
    fun phoneValues(text: String?, model: String): Map<String, String> = runCatching {
        val o = JSONObject(text!!)
        if (o.getString("phone") != phone(model)) emptyMap() else texts(o.getJSONObject("values"))
    }.getOrDefault(emptyMap())
    private fun phone(model: String) = hash(mapOf("model" to model)).take(16)

    fun texts(o: JSONObject): Map<String, String> = o.keys().asSequence().associateWith { o.opt(it)?.toString().orEmpty() }
}
