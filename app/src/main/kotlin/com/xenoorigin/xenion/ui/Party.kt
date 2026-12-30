package com.xenoorigin.xenion.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenoorigin.xenion.cloud.Card
import com.xenoorigin.xenion.cloud.Lobbies
import com.xenoorigin.xenion.cloud.Lobby
import com.xenoorigin.xenion.cloud.Talk
import com.xenoorigin.xenion.cloud.Worn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** The friends who stand in your lobby with you, and the invites that wait for you. Only with a Fenix ID. */
class Party(
    private val scope: CoroutineScope, private val files: File,
    private val user: () -> String?, private val worn: () -> Worn,
    /** Something to tell the player. */
    private val say: (String) -> Unit,
    /** Someone came or an invite went out: the friends list and the achievements may be different now. */
    private val changed: suspend () -> Unit,
) {
    private var lobby by mutableStateOf<Lobby?>(null)
    /** Friends beside you, each at the place they came to (null = free). */
    var seats by mutableStateOf<List<Card?>>(NOBODY); private set
    /** Friends who ask you into their lobby. */
    var invites by mutableStateOf<List<Card>>(emptyList()); private set
    /** Work under way. */
    var busy by mutableStateOf(false); private set
    private val lock = Mutex()

    // ---- talking ----
    /** Something said here. [at]: when this phone read it (its own clock since start). */
    data class Line(val id: Long, val from: String, val name: String, val text: String, val mine: Boolean, val at: Long)
    /** What was said since you came, oldest first. Nothing of it stays once you leave. */
    var lines by mutableStateOf<List<Line>>(emptyList()); private set
    /** Lines from others you haven't had open. */
    var unread by mutableStateOf(0); private set
    /** The server knows chat. */
    var talks by mutableStateOf(false); private set
    /** The chat is open in front of you. */
    var reading = false
        set(on) { field = on; if (on) unread = 0 }
    /** Someone's phone wants to start a voice call: who, and what it sent. */
    var onCall: ((String, String) -> Unit)? = null
    private var last = 0L
    private var fresh = true
    private val mail = Mutex()

    /** Fetches what was said since the last look. */
    suspend fun read() = mail.withLock {
        val room = lobby?.host
        if (user() == null || !together || room == null) return@withLock
        val m = withContext(Dispatchers.IO) { Talk.mail(files, last) } ?: return@withLock
        if (lobby?.host != room) return@withLock // left meanwhile
        talks = true; last = maxOf(last, m.last)
        val me = user()
        // what was said before this phone looked goes in the list, not over anyone's head
        val now = if (fresh) 0L else android.os.SystemClock.uptimeMillis(); fresh = false
        val new = m.notes.filter { !it.call }.map { n -> Line(n.id, n.from, if (n.from == me) "You" else nameOf(n.from), n.body, n.from == me, now) }
        if (new.isNotEmpty()) { lines = (lines + new).takeLast(100); if (!reading) unread += new.count { !it.mine } }
        m.notes.filter { it.call }.forEach { onCall?.invoke(it.from, it.body) }
    }
    private fun nameOf(id: String) = lobby?.members?.firstOrNull { it.id == id }?.name ?: "Someone"

    /** Says [text] to everyone here; [done] gets why it didn't work, or null. */
    fun say(text: String, done: (String?) -> Unit) {
        scope.launch {
            val r = withContext(Dispatchers.IO) { Talk.say(files, text.trim().take(Talk.LONGEST)) }
            done(Talk.message(r)); if (r == "ok") read()
        }
    }
    private fun hush() { lines = emptyList(); unread = 0; fresh = true }

    /** The server answered, so there are lobbies. */
    val ready: Boolean get() = lobby != null
    /** Whose lobby you stand in. */
    val host: String? get() = lobby?.host
    val together: Boolean get() = seats.any { it != null }
    /** It is your own lobby and there is someone in it. */
    val hosting: Boolean get() = lobby?.hostedBy(user()) == true
    val canInvite: Boolean get() = lobby?.canInvite(user()) == true

    /** Asks how the lobby is and says you're still here. */
    suspend fun beat() = lock.withLock { ask() }
    fun soon() = work { }

    private suspend fun ask() {
        val u = user() ?: return clear()
        val l = withContext(Dispatchers.IO) { Lobbies.beat(files, worn()) }
        if (user() != u) return
        if (l == null) return // no connection for a moment: everyone stays where they are
        val here = l.others(u).associateBy { it.id }
        val before = seats.mapNotNull { it?.id }.toSet()
        if (l.host != lobby?.host) hush()
        lobby = l; invites = l.invites
        seats = seat(seats.map { it?.id }, here.keys.toList()).map { it?.let(here::get) }
        if (here.keys.any { it !in before }) changed()
    }

    /** One thing at a time, with a fresh look at the lobby after it. */
    private fun work(what: suspend () -> Unit) {
        if (user() == null) return
        busy = true
        scope.launch { try { lock.withLock { what(); ask() } } finally { busy = false } }
    }

    fun invite(id: String, name: String) = work { tell(withContext(Dispatchers.IO) { Lobbies.invite(files, id) }, name); changed() }
    fun answer(from: Card, accept: Boolean) {
        invites = invites.filter { it.id != from.id }
        work { tell(withContext(Dispatchers.IO) { Lobbies.answer(files, from.id, accept) }, from.name) }
    }
    fun leave() { clear(); work { withContext(Dispatchers.IO) { Lobbies.leave(files) } } }
    fun remove(id: String) = work { withContext(Dispatchers.IO) { Lobbies.remove(files, id) } }

    private fun tell(r: String, name: String) { Lobbies.message(r, name)?.let(say) }
    fun clear() { hush(); lobby = null; seats = NOBODY; invites = emptyList() }

    /** For pictures of the app: as if the server had said so. */
    internal fun preview(l: Lobby) { lobby = l; invites = l.invites; seats = l.others(user()).take(3).let { o -> List(3) { o.getOrNull(it) } } }

    companion object {
        private val NOBODY = List<Card?>(3) { null }
        /** Who stands where: those already here stay at their place, new ones take the first free one. */
        fun seat(before: List<String?>, now: List<String>): List<String?> {
            val kept = before.map { it?.takeIf(now::contains) }.toMutableList()
            for (n in now) if (n !in kept) { val free = kept.indexOf(null); if (free >= 0) kept[free] = n }
            return kept
        }
    }
}
