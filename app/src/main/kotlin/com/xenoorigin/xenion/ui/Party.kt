package com.xenoorigin.xenion.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenoorigin.xenion.cloud.Card
import com.xenoorigin.xenion.cloud.Lobbies
import com.xenoorigin.xenion.cloud.Lobby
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

    /** The server answered, so there are lobbies. */
    val ready: Boolean get() = lobby != null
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
    fun clear() { lobby = null; seats = NOBODY; invites = emptyList() }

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
