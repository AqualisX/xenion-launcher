package com.xenoorigin.xenion.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xenoorigin.xenion.mods.ModGuard
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Mods page's four parts: one for each kind of thing to add to a game. */
enum class Hall { MODS, TEXTURES, SHADERS, PACKS }

internal val Hall.label get() = when (this) { Hall.MODS -> "Mods"; Hall.TEXTURES -> "Textures"; Hall.SHADERS -> "Shaders"; Hall.PACKS -> "Packs" }
/** One of them, in a sentence. */
internal val Hall.noun get() = when (this) { Hall.MODS -> "mod"; Hall.TEXTURES -> "texture pack"; Hall.SHADERS -> "shader"; Hall.PACKS -> "modpack" }
internal val Hall.kind get() = when (this) { Hall.MODS -> null; Hall.TEXTURES -> PackKind.RESOURCE; Hall.SHADERS -> PackKind.SHADER; Hall.PACKS -> PackKind.MODPACK }
/** A project's page on Modrinth. */
internal fun Hall.page(id: String) = "https://modrinth.com/" + when (this) { Hall.MODS -> "mod"; Hall.TEXTURES -> "resourcepack"; Hall.SHADERS -> "shader"; Hall.PACKS -> "modpack" } + "/$id"
internal val PackKind.hall get() = Hall.entries.first { it.kind == this }

/** Mods that go in with one tap, each fetched from Modrinth. */
class Bundle(val id: String, val title: String, val about: String, val mods: List<Mod>) {
    class Mod(val slug: String, val id: String)
    /** How many of its mods are there, by Modrinth's project id. */
    fun there(installed: (String) -> Boolean): Int = mods.count { installed(it.id) }

    companion object {
        /**
         * Everything that makes the game run faster. Sodium draws the world faster, Lithium speeds up game logic,
         * FerriteCore saves memory, ImmediatelyFast draws the HUD and text faster, Entity Culling and More Culling skip
         * what can't be seen, BadOptimizations trims small per-frame work, Krypton lightens networking.
         */
        val FPS = Bundle(
            "fps", "FPS pack", "Sodium, Lithium, Entity Culling and more. Everything that helps the frame rate, in one go.",
            listOf(
                Mod("fabric-api", "P7dR8mSH"), Mod("sodium", "AANobbMI"), Mod("lithium", "gvQqBUqZ"), Mod("ferrite-core", "uXXizFIs"), Mod("immediatelyfast", "5ZwdcRci"),
                Mod("entityculling", "NNAgCjsB"), Mod("moreculling", "51shyZVL"), Mod("badoptimizations", "g96Z4WVZ"), Mod("krypton", "fQEb0iXm"),
            ),
        )
        val ESSENTIALS = Bundle(
            "essentials", "Essentials", "Mod Menu, Iris for shaders, connected glass, better hands and how much food fills you up.",
            listOf(
                Mod("fabric-api", "P7dR8mSH"), Mod("modmenu", "mOgUt4GM"), Mod("sodium-extra", "PtjYWJkn"), Mod("iris", "YL57xq9U"),
                Mod("continuity", "1IjD5062"), Mod("not-enough-animations", "MPCX6s5C"), Mod("appleskin", "EsAfCjCV"),
            ),
        )
        val ALL = listOf(FPS, ESSENTIALS)
    }
}

/** What is known about something that is on the phone. */
data class Own(
    val file: String, val on: Boolean, val projectId: String? = null,
    /** What the mod check found; null while it looks, or when there is nothing to check. */
    val verdict: ModGuard.Verdict? = null,
    /** The app's own mod: it can be switched off but not taken away. */
    val builtIn: Boolean = false,
    /** For a modpack: the game it is. */
    val game: Game? = null,
)

/** One thing on the Mods page: found on Modrinth ([hit]), a [bundle], or something the player has ([own]). */
data class Piece(
    val id: String, val title: String, val about: String = "", val by: String = "", val icon: String? = null,
    /** A wide picture of how it looks in the game, and the colour Modrinth gives it. */
    val picture: String? = null, val colour: Int? = null,
    val hit: ModHit? = null, val bundle: Bundle? = null, val own: Own? = null,
) {
    companion object {
        fun of(h: ModHit) = Piece(h.id, h.title, h.description, listOf(h.author, "${shortCount(h.downloads)} downloads").filter { it.isNotBlank() }.joinToString("  ·  "), h.iconUrl, h.picture, h.colour, hit = h)
        fun of(b: Bundle) = Piece("bundle:${b.id}", b.title, b.about, "${b.mods.size} mods in one tap", bundle = b)
        fun of(p: PackItem) = Piece(p.file, p.title, by = p.file, icon = p.iconUrl, own = Own(p.file, p.active, p.projectId))
        fun of(g: Game, projectId: String?) = Piece(g.id, g.name, g.about, "Minecraft ${g.version.id}", icon = g.icon, own = Own(g.set, on = true, projectId = projectId, game = g))
    }

    /** Something on the phone, with what Modrinth says about it. */
    fun with(h: ModHit) = copy(title = if (own?.game != null) title else h.title, about = about.ifEmpty { h.description }, icon = icon ?: h.iconUrl, picture = h.picture, colour = h.colour)
}

/** What one part of the page shows from Modrinth: the most downloaded, or what [query] finds, growing as you go along it. */
class Shelf internal constructor(
    val hall: Hall, private val scope: CoroutineScope, private val gameVersion: () -> String?, private val fetch: (String) -> String, private val io: CoroutineDispatcher,
) {
    private val first = if (hall == Hall.MODS) Bundle.ALL.map { Piece.of(it) } else emptyList()

    var query by mutableStateOf("")
    var found by mutableStateOf(first); private set
    /** Goes up when [found] is another list, not when the same one grows. */
    var list by mutableStateOf(0); private set
    var searching by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    private var asked: Pair<String, String>? = null
    private var page = 0
    private var pages = 1
    private var job: Job? = null

    private fun url(gv: String, q: String, page: Int) = hall.kind.let { k -> if (k == null) Modrinth.searchUrl(q, gv, page = page) else Packs.searchUrl(k, q, gv, page = page) }

    /** Looks for [query], unless that is what it shows already. [typing]: waits for the next letter first. */
    fun look(typing: Boolean = false) {
        val gv = gameVersion() ?: return
        val now = gv to query.trim()
        if (now == asked && error == null) return
        // the same words for another version of the game: the same list, so you stay where you are
        val same = error == null && asked?.second == now.second
        asked = now
        ask(now, 0, typing, same)
    }

    /** Asks once more for what failed. */
    fun again() { val now = asked ?: return look(); ask(now, failed, same = failed == 0 && found.isNotEmpty()) }
    private var failed = 0
    /** The front of the list couldn't be fetched, not just more of it. */
    val failedAtFront get() = error != null && failed == 0

    /** The next page, at the end of the list. */
    fun more() {
        val now = asked ?: return
        if (searching || page + 1 >= pages) return
        ask(now, page + 1)
    }

    private fun ask(now: Pair<String, String>, at: Int, typing: Boolean = false, same: Boolean = false) {
        job?.cancel()
        searching = true
        job = scope.launch {
            if (typing) delay(350)
            val r = withContext(io) { runCatching { fetch(url(now.first, now.second, at)).let { Modrinth.parseSearch(it).map(Piece::of) to Modrinth.pageCount(Modrinth.totalHits(it)) } } }
            searching = false
            r.onSuccess { (hits, n) ->
                error = null; page = at; pages = n
                if (at == 0) { found = (if (now.second.isEmpty()) first else emptyList()) + hits; if (!same) list++ }
                else { val have = found.mapTo(HashSet()) { it.id }; found = found + hits.filter { have.add(it.id) } }
            }.onFailure {
                error = "Couldn't reach Modrinth. Check your internet."; failed = at
                // what was found for other words is no answer to these
                if (at == 0 && !same) { val none = if (now.second.isEmpty()) first else emptyList(); if (found != none) { found = none; list++ } }
            }
        }
    }
}

/**
 * The Mods page: which part of it is open, what that lists, and which one of them you picked. Each part keeps
 * its own search and its own place, for what is on Modrinth and for what you have.
 */
class Showroom(scope: CoroutineScope, gameVersion: () -> String?, fetch: (String) -> String = Modrinth::get, io: CoroutineDispatcher = Dispatchers.IO) {
    enum class Step { LIST, VERSIONS, GAMES }

    var hall by mutableStateOf(Hall.MODS); private set
    /** Showing what the player has, not what there is to get. */
    var yours by mutableStateOf(false)
    /** What stands beside the list: the picked one, its versions, or which game to install it to. */
    var step by mutableStateOf(Step.LIST)
    /** What the other steps are about; null when [Step.GAMES] only changes which game the page is for. */
    var asking by mutableStateOf<Piece?>(null)
    private val shelves = Hall.entries.map { Shelf(it, scope, gameVersion, fetch, io) }
    val shelf get() = shelves[hall.ordinal]

    private val own = mutableStateMapOf<Hall, List<Piece>>()
    private class Spot(val id: String?, val index: Int, val list: Int)
    private val spots = mutableStateMapOf<Pair<Hall, Boolean>, Spot>()

    val pieces: List<Piece> get() = if (yours) own[hall].orEmpty() else shelf.found
    private val listNow get() = if (yours) -1 else shelf.list
    /** Changes when other things are shown, so they can come in anew. */
    val showing: String get() = "$hall $yours $listNow"

    /** Which of [pieces] is picked; it stays picked when the list changes around it. */
    val at: Int get() {
        val s = spots[hall to yours] ?: return 0
        if (s.list != listNow) return 0
        val l = pieces
        val i = if (l.getOrNull(s.index)?.id == s.id) s.index else l.indexOfFirst { it.id == s.id }
        return if (i >= 0) i else s.index.coerceIn(0, maxOf(0, l.size - 1))
    }
    /** The picked one: the first of a new list, until you pick another. */
    val chosen: Piece? get() = pieces.getOrNull(at)

    fun pick(p: Piece) {
        val i = pieces.indexOfFirst { it.id == p.id }
        if (i < 0) return
        spots[hall to yours] = Spot(p.id, i, listNow)
        step = Step.LIST
    }

    fun open(h: Hall) { hall = h; step = Step.LIST }

    /** What the player has of this kind; null when it hasn't been read yet. */
    fun own(h: Hall): List<Piece>? = own[h]
    fun setOwn(h: Hall, l: List<Piece>) { own[h] = l; there[h] = l.mapNotNullTo(HashSet()) { it.own?.projectId } }
    private val there = mutableStateMapOf<Hall, Set<String>>()
    /** Whether the player has Modrinth's project [id]. */
    fun has(h: Hall, id: String): Boolean = there[h]?.contains(id) == true
    /** Whether the player has [p]: the project itself, or all of a bundle. */
    fun has(h: Hall, p: Piece): Boolean = p.bundle?.let { b -> b.there { has(Hall.MODS, it) } == b.mods.size } ?: p.hit?.let { has(h, it.id) } ?: false

    companion object {
        /** The mods in [dir], the app's own first; [verdicts] by file name, from the mod check. */
        fun mods(dir: java.io.File, verdicts: Map<String, ModGuard.Verdict>): List<Piece> {
            val index = ModIndex(dir)
            return Mods.list(dir).map { m ->
                val pid = index.projectOf(m.file.name)
                val built = m.file.name.removeSuffix(".disabled") == com.xenoorigin.xenion.engine.ClientMod.FILE
                Piece(
                    m.file.name.removeSuffix(".disabled"), if (built) "Fenix Client" else pid?.let { index.titleOf(it) } ?: m.name,
                    about = if (built) "Comes with the app. Turn its mods on and off in the Fenix menu while you play." else "",
                    by = if (built) "${com.xenoorigin.xenion.engine.ClientTools.TOOLS.size} in-game mods, built in" else if (pid != null) "From Modrinth" else "Your own file",
                    icon = pid?.let { index.iconOf(it) }, own = Own(m.file.name, m.enabled, pid, verdicts[m.file.name], built),
                )
            }.sortedByDescending { it.own!!.builtIn }
        }
    }
}

/** 1234567 → "1.2M" */
internal fun shortCount(n: Long): String = when {
    n >= 1_000_000 -> "%.1fM".format(java.util.Locale.US, n / 1_000_000.0)
    n >= 1_000 -> "%.1fK".format(java.util.Locale.US, n / 1_000.0)
    else -> n.toString()
}.replace(".0M", "M").replace(".0K", "K")
