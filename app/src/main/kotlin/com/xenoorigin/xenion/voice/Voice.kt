package com.xenoorigin.xenion.voice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * What two phones pass each other through the lobby to start a call. [kind]: "hi" (I'm in voice), "offer",
 * "answer", "bye". [from] names this try on the sender's side, [to] the try it is meant for on the other.
 */
data class CallNote(val kind: String, val from: String, val to: String?, val sdp: String?) {
    fun text(): String = JSONObject().put("k", kind).put("s", from).apply { to?.let { put("t", it) }; sdp?.let { put("d", it) } }.toString()

    companion object {
        private const val LONGEST = 15_000
        fun of(text: String): CallNote? = runCatching {
            val o = JSONObject(text)
            val kind = o.getString("k").takeIf { it in setOf("hi", "offer", "answer", "bye") } ?: return null
            val n = CallNote(kind, o.getString("s").take(40), o.optString("t").take(40).ifBlank { null }, o.optString("d").ifBlank { null })
            n.takeIf { it.from.isNotBlank() && (kind == "hi" || kind == "bye" || (n.to != null && n.sdp != null)) }
        }.getOrNull()

        /** A call description with sound in it and nothing else (no video, no files). */
        fun audioOnly(sdp: String): Boolean = sdp.length <= LONGEST && sdp.lineSequence().filter { it.startsWith("m=") }.toList().let { it.size == 1 && it[0].startsWith("m=audio ") }
    }
}

/** The part that carries the sound. Everything is called, and calls back, on the main thread. */
interface Calls {
    interface Link {
        /** The other phone's answer to our offer. */
        fun answered(sdp: String)
        /** Your mic goes to them; off: nothing is recorded for this call. */
        fun mic(on: Boolean)
        /** You hear them. */
        fun heard(on: Boolean)
        val loud: Boolean
        fun close()
    }
    /** Starts a call ([offer] null) or takes one. [ready]: our side of it, to send over. [state]: connected, or it broke. */
    fun start(offer: String?, ready: (String) -> Unit, state: (Boolean) -> Unit): Link
    /** Nobody is left: let go of the sound. */
    fun end()
}

/**
 * Voice with the friends in your lobby: one direct call to each of them who joined voice too. Notes travel
 * through the lobby's mailbox, can get lost and can come again after the game took over from the launcher, so
 * each try has a name of its own and notes for another try are dropped. Of two phones, the one whose id comes
 * first makes the call. Main thread only.
 */
class Voice(
    private val me: () -> String?, private val calls: Calls, private val send: (String, String) -> Unit,
    private val now: () -> Long, private val newId: () -> String,
) {
    enum class At { OUT, CONNECTING, ON, FAILED }
    data class Person(val id: String, val name: String, val at: At, val loud: Boolean, val muted: Boolean)
    private class Peer(var name: String, var mine: String) { var theirs: String? = null; var link: Calls.Link? = null; var at = At.OUT; var since = 0L; var tries = 0 }

    /** You are in voice. */
    var on by mutableStateOf(false); private set
    /** Your mic is open. */
    var mic by mutableStateOf(false); private set
    var people by mutableStateOf<List<Person>>(emptyList()); private set
    var muted: Set<String> = emptySet()
        set(v) { field = v; peers.forEach { (id, p) -> p.link?.heard(id !in v) }; show() }
    private val peers = LinkedHashMap<String, Peer>()

    private fun show() { people = peers.map { (id, p) -> Person(id, p.name, p.at, p.at == At.ON && p.link?.loud == true && id !in muted, id in muted) } }

    /** Who else is in the lobby now: id to name. */
    fun who(names: Map<String, String>) {
        for (id in peers.keys - names.keys) peers.remove(id)?.link?.close()
        for ((id, name) in names) {
            val p = peers[id]
            if (p != null) p.name = name else peers[id] = Peer(name, newId()).also { if (on) hello(id, it) }
        }
        if (on && peers.isEmpty()) leave() else show()
    }

    fun join() {
        if (on || peers.isEmpty()) return
        on = true
        peers.forEach { (id, p) -> p.mine = newId(); p.theirs = null; p.tries = 0; p.at = At.OUT; hello(id, p) }
        show()
    }
    fun leave() {
        if (!on) return
        peers.forEach { (id, p) -> send(id, CallNote("bye", p.mine, null, null).text()); drop(p) }
        on = false; mic = false; calls.end(); show()
    }
    fun mic(open: Boolean) { if (!on) return; mic = open; peers.values.forEach { it.link?.mic(open) } }
    fun mute(id: String, off: Boolean) { muted = if (off) muted + id else muted - id }

    private fun hello(id: String, p: Peer, to: String? = null) { p.since = now(); send(id, CallNote("hi", p.mine, to, null).text()) }
    private fun drop(p: Peer) { p.link?.close(); p.link = null; p.theirs = null; p.at = At.OUT; p.since = now() }
    private fun caller(id: String) = (me() ?: "") < id

    fun receive(from: String, body: String) {
        val p = peers[from] ?: return
        if (!on) return
        val n = CallNote.of(body) ?: return
        when (n.kind) {
            "hi" -> if (caller(from)) {
                if (n.from != p.theirs || p.link == null) { p.theirs = n.from; open(from, p, null) }
            } else {
                p.theirs = n.from
                if (p.link == null) { p.at = At.CONNECTING; p.since = now() }
                if (n.to != p.mine) hello(from, p, n.from)
            }
            "offer" -> if (!caller(from) && n.to == p.mine) { p.theirs = n.from; open(from, p, n.sdp) }
            "answer" -> if (caller(from) && n.to == p.mine) p.link?.answered(n.sdp!!)
            "bye" -> if (p.theirs == null || p.theirs == n.from) drop(p)
        }
        show()
    }

    private fun open(id: String, p: Peer, offer: String?) {
        p.link?.close(); p.link = null
        if (offer == null) p.mine = newId()
        val mine = p.mine; val theirs = p.theirs
        p.at = At.CONNECTING; p.since = now()
        var link: Calls.Link? = null; var gone: Boolean? = null
        fun current() = on && peers[id] === p && p.link === link
        fun state(ok: Boolean) {
            if (ok) { p.at = At.ON; p.tries = 0 } else again(id, p)
            show()
        }
        val l = calls.start(offer, { sdp -> if (on && p.mine == mine && p.theirs == theirs) send(id, CallNote(if (offer == null) "offer" else "answer", mine, theirs, sdp).text()) }) { ok ->
            if (link == null) gone = ok else if (current()) state(ok)
        }
        link = l; p.link = l
        l.mic(mic); l.heard(id !in muted)
        gone?.let { state(it) }
    }

    /** A try didn't work out: another one, a few times. */
    private fun again(id: String, p: Peer) {
        if (++p.tries > TRIES) { p.link?.close(); p.link = null; p.at = At.FAILED; return }
        if (caller(id) && p.theirs != null) open(id, p, null)
        else { p.link?.close(); p.link = null; p.mine = newId(); p.at = At.CONNECTING; hello(id, p) }
    }

    /** Call every second or two. */
    fun tick() {
        if (!on) return
        for ((id, p) in peers.entries.toList()) {
            val waited = now() - p.since
            if (p.at == At.CONNECTING && waited > (if (caller(id)) 20_000 else 32_000)) again(id, p)
            else if (p.at == At.OUT && waited > 30_000) hello(id, p)
        }
        show()
    }
    /** Who is talking right now. */
    fun listen() { if (on) show() }
    val connecting: Boolean get() = on && people.any { it.at == At.CONNECTING }

    private companion object { const val TRIES = 4 }
}
