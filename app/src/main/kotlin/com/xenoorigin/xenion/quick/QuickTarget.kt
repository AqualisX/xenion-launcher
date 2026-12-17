package com.xenoorigin.xenion.quick

import com.xenoorigin.xenion.ui.ServerMode
import com.xenoorigin.xenion.ui.ServerModes
import net.kdt.pojavlaunch.QuickJoin

/** Where Play takes you: the game's main menu, a singleplayer world (by folder) or a server (by address). */
sealed class QuickTarget {
    object MainMenu : QuickTarget() { override fun toString() = "MainMenu" }
    data class World(val folder: String) : QuickTarget()
    data class Server(val address: String) : QuickTarget()

    /** `world:<folder>` / `server:<address>`; null for the main menu (nothing saved). */
    fun encode(): String? = when (this) {
        MainMenu -> null
        is World -> "world:$folder"
        is Server -> "server:$address"
    }

    companion object {
        /** Anything unknown or no longer valid reads as the main menu. */
        fun decode(s: String?): QuickTarget = when {
            s == null -> MainMenu
            s.startsWith("world:") -> s.removePrefix("world:").takeIf { QuickJoin.validWorld(it) }?.let(::World) ?: MainMenu
            s.startsWith("server:") -> s.removePrefix("server:").takeIf { QuickJoin.valid(it) }?.let(::Server) ?: MainMenu
            else -> MainMenu
        }
    }
}

/** A pick checked against what is on disk now: [name] is what to show, [worldVersion] the version a world was last played in. */
data class Resolved(val target: QuickTarget, val name: String?, val worldVersion: String?)

object QuickTargets {
    const val RECENT_MAX = 3
    private val MAIN = Resolved(QuickTarget.MainMenu, null, null)

    /** A world or server that is gone (deleted, renamed, removed from the list) becomes the main menu. */
    fun resolve(t: QuickTarget, worlds: List<WorldEntry>, servers: List<ServerEntry>): Resolved = when (t) {
        QuickTarget.MainMenu -> MAIN
        is QuickTarget.World -> worlds.firstOrNull { it.folder == t.folder }?.let { Resolved(t, it.name, it.version) } ?: MAIN
        is QuickTarget.Server -> servers.firstOrNull { it.address == t.address }?.let { Resolved(t, it.name, null) } ?: MAIN
    }

    /** Newest first, no repeats, at most [RECENT_MAX]; the main menu is never recorded. */
    fun pushRecent(recent: List<QuickTarget>, t: QuickTarget): List<QuickTarget> =
        if (t == QuickTarget.MainMenu) recent else (listOf(t) + recent.filter { it != t }).take(RECENT_MAX)

    fun encodeRecent(recent: List<QuickTarget>): String = recent.mapNotNull { it.encode() }.joinToString("\n")

    fun decodeRecent(s: String?): List<QuickTarget> =
        s.orEmpty().lines().map { QuickTarget.decode(it) }.filter { it != QuickTarget.MainMenu }.distinct().take(RECENT_MAX)

    /** (server address, world folder) for the launch: a mode's own server wins over the pick. */
    fun extras(mode: ServerMode, picked: QuickTarget): Pair<String?, String?> {
        ServerModes.joinAddress(mode)?.let { return it to null }
        return when (picked) {
            QuickTarget.MainMenu -> null to null
            is QuickTarget.World -> null to picked.folder
            is QuickTarget.Server -> picked.address to null
        }
    }
}

/** "just now", "5 minutes ago", "3 hours ago", "2 days ago", then a date. */
fun playedAgo(ms: Long, now: Long = System.currentTimeMillis()): String {
    val d = (now - ms).coerceAtLeast(0) / 1000
    fun n(v: Long, unit: String) = "$v $unit${if (v == 1L) "" else "s"} ago"
    return when {
        d < 60 -> "just now"
        d < 3600 -> n(d / 60, "minute")
        d < 86_400 -> n(d / 3600, "hour")
        d < 30 * 86_400 -> n(d / 86_400, "day")
        else -> java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.ENGLISH).format(java.util.Date(ms))
    }
}
