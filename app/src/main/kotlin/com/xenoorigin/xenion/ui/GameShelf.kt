package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.ui.world.PlanetKind
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What a game is made of: picked after a version is downloaded. */
enum class GameKind(val label: String, val about: String) {
    FENIX("Fenix Client", "In-game menu, HUD tools, more FPS."),
    VANILLA("Vanilla", "Plain Minecraft."),
    PACK("Modpack", "Mods someone put together."),
    IMPORTED("From another launcher", "Your old game and its worlds."),
}

/** One game to play: a planet in space. [set] is the mods it runs (see [ModSets]); the version's own id = "My mods". */
data class Game(
    val id: String, val version: GameVersion, val kind: GameKind, val set: String,
    val name: String, val about: String, val tags: List<String>, val planet: PlanetKind, val ready: Boolean, val icon: String? = null,
)

/**
 * The player's games, and what they wrote about each: a name, a line of text, tags and which planet it
 * is. The games themselves come from what is installed; [file] only keeps the player's words, the order
 * they came in, and which one is picked.
 */
class GameShelf(private val file: File) {
    private class Note(var name: String = "", var about: String = "", var tags: List<String> = emptyList(), var planet: PlanetKind? = null)
    private val notes = LinkedHashMap<String, Note>()
    private val vanilla = LinkedHashSet<String>()
    private var pickedId: String? = null

    init { runCatching { read(JSONObject(file.readText())) } }

    private fun read(o: JSONObject) {
        pickedId = o.optString("picked").takeIf { it.isNotEmpty() }
        o.optJSONArray("vanilla")?.let { a -> for (i in 0 until a.length()) vanilla += a.optString(i) }
        val games = o.optJSONArray("games") ?: return
        for (i in 0 until games.length()) {
            val g = games.optJSONObject(i) ?: continue
            val id = g.optString("id").takeIf { it.isNotEmpty() } ?: continue
            val t = g.optJSONArray("tags")
            notes[id] = Note(name(g.optString("name")), text(g.optString("about"), ABOUT_MAX), tags(List(t?.length() ?: 0) { t!!.optString(it) }),
                PlanetKind.entries.firstOrNull { it.name == g.optString("planet") })
        }
    }

    @Synchronized private fun save() {
        val o = JSONObject().put("picked", pickedId ?: "").put("vanilla", JSONArray(vanilla.toList()))
        o.put("games", JSONArray().apply { notes.forEach { (id, n) -> put(JSONObject().put("id", id).put("name", n.name).put("about", n.about).put("tags", JSONArray(n.tags)).put("planet", n.planet?.name ?: "")) } })
        runCatching {
            val tmp = File(file.path + ".part")
            tmp.writeText(o.toString())
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        }
    }

    /**
     * Every game on this phone, in the order they came. A version with nothing in it yet is listed as a
     * Fenix game that isn't [Game.ready], so there is something to install.
     */
    @Synchronized fun list(versions: List<GameVersion>, fabric: (GameVersion) -> Boolean, base: (GameVersion) -> Boolean, packs: (GameVersion) -> List<Packs.Modpack>): List<Game> {
        val found = versions.flatMap { v ->
            val f = fabric(v)
            val more = buildList {
                if (v.id in vanilla) add(Game("vanilla:${v.id}", v, GameKind.VANILLA, v.id, "Vanilla ${v.id}", "", emptyList(), PlanetKind.GREEN, base(v)))
                for (p in packs(v)) {
                    val kind = when (p.projectId) { "import" -> GameKind.IMPORTED; OWN -> GameKind.FENIX; else -> GameKind.PACK }
                    add(Game("pack:${p.key}", v, kind, p.key, p.title, "", emptyList(), PlanetKind.GREEN, f, p.iconUrl))
                }
            }
            if (f || more.isEmpty()) listOf(Game("fenix:${v.id}", v, GameKind.FENIX, v.id, v.name, "", emptyList(), PlanetKind.GREEN, f)) + more else more
        }
        var changed = false
        val taken = found.mapNotNull { notes[it.id]?.planet }.toMutableList()
        for (g in found) {
            val n = notes.getOrPut(g.id) { changed = true; Note() }
            if (n.planet == null) {
                n.planet = fresh(taken)
                taken += n.planet!!; changed = true
            }
        }
        if (changed) save()
        val order = notes.keys.withIndex().associate { (i, k) -> k to i }
        return found.sortedBy { order.getValue(it.id) }.map { g ->
            val n = notes.getValue(g.id)
            g.copy(name = n.name.ifEmpty { g.name }, about = n.about, tags = n.tags, planet = n.planet!!)
        }
    }

    @Synchronized fun edit(g: Game, name: String, about: String, tags: List<String>, planet: PlanetKind) {
        val n = notes.getOrPut(g.id) { Note() }
        n.name = name(name); n.about = text(about, ABOUT_MAX); n.tags = tags(tags); n.planet = planet
        save()
    }

    @Synchronized fun addVanilla(v: GameVersion) { if (vanilla.add(v.id)) save() }
    @Synchronized fun removeVanilla(v: GameVersion) { vanilla.remove(v.id); forget("vanilla:${v.id}") }
    @Synchronized fun forget(id: String) { notes.remove(id); if (pickedId == id) pickedId = null; save() }

    @Synchronized fun pick(g: Game) { if (pickedId != g.id) { pickedId = g.id; save() } }

    /** The game Play opens. Nothing picked yet: the Fenix game of [version], the one played before games had planets. */
    fun picked(games: List<Game>, version: GameVersion): Game =
        games.firstOrNull { it.id == pickedId } ?: games.firstOrNull { it.version == version && it.set == version.id && it.kind == GameKind.FENIX }
            ?: games.firstOrNull { it.version == version } ?: games.first()

    companion object {
        const val NAME_MAX = 32
        const val ABOUT_MAX = 140
        const val TAG_MAX = 14
        const val TAGS = 4
        /** Tags to tap; the player can write others. */
        val IDEAS = listOf("PvP", "Survival", "SMP", "Building", "Minigames", "Redstone", "Hardcore", "Creative")
        /** The planet fewest of [taken] are. */
        fun fresh(taken: List<PlanetKind>): PlanetKind = PlanetKind.entries.minBy { k -> taken.count { it == k } }

        /** Marks a mod set the player made here, not a modpack (see [Packs.Modpack.projectId]). */
        const val OWN = "fenix"

        private fun text(s: String, max: Int) = s.trim().replace(Regex("\\s+"), " ").take(max).trim()
        private fun name(s: String) = text(s, NAME_MAX)
        fun tags(l: List<String>): List<String> = l.map { text(it, TAG_MAX) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(TAGS)

        /** A mod set key for a new game called [name] that isn't [used] yet. */
        fun freeSet(gv: String, name: String, used: (String) -> Boolean): String {
            val base = text(name, NAME_MAX).ifEmpty { "game" }
            return generateSequence(1) { it + 1 }.map { Packs.setKey(gv, if (it == 1) base else "$base-$it") }.first { !used(it) }
        }
    }
}
