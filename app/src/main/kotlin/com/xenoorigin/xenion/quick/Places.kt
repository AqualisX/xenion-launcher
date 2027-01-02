package com.xenoorigin.xenion.quick

import net.kdt.pojavlaunch.QuickJoin
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A singleplayer world in `saves/`: [folder] is what the game is started with, [name] is what players see,
 * [icon] the world's picture (`icon.png`) if it has one, [mode] how it is played ("Survival", "Hardcore"...),
 * [difficulty] "Peaceful" to "Hard", [clock] the world's own time in ticks since its first morning (24000 a day).
 */
data class WorldEntry(
    val folder: String, val name: String, val lastPlayed: Long, val version: String?, val icon: File? = null, val mode: String? = null,
    val difficulty: String? = null, val clock: Long? = null,
) {
    /** The day it is in there, as the game counts them. */
    val day: Long? get() = clock?.takeIf { it >= 0 }?.let { it / 24_000 }
}

object Worlds {
    /** A real level.dat is a few KB (gzip); anything this big is not one we want to read into memory. */
    const val MAX_LEVEL_DAT = 4L * 1024 * 1024

    /** Every world in `<gameDir>/saves` with a readable `level.dat`, last played first. */
    fun list(gameDir: File): List<WorldEntry> {
        val folders = File(gameDir, "saves").listFiles { f -> f.isDirectory } ?: return emptyList()
        return folders.mapNotNull { read(it) }.sortedByDescending { it.lastPlayed }
    }

    private fun read(folder: File): WorldEntry? {
        if (!QuickJoin.validWorld(folder.name)) return null
        val level = File(folder, "level.dat").takeIf { it.isFile && it.length() <= MAX_LEVEL_DAT } ?: return null
        val data = try { Nbt.read(level.readBytes()).map["Data"] as? Tag.Compound } catch (_: IOException) { null } ?: return null
        val name = (data.map["LevelName"] as? Tag.Str)?.v?.takeIf { it.isNotBlank() } ?: folder.name
        val played = (data.map["LastPlayed"] as? Tag.TLong)?.v ?: folder.lastModified()
        val version = ((data.map["Version"] as? Tag.Compound)?.map?.get("Name") as? Tag.Str)?.v
        return WorldEntry(folder.name, name, played, version, File(folder, "icon.png").takeIf { it.isFile }, mode(data), difficulty(data), clock(folder, data))
    }

    /** level.dat up to 1.21.11; 26.1 moved the day into a file of its own. */
    private fun clock(folder: File, data: Tag.Compound): Long? {
        (data.map["DayTime"] as? Tag.TLong)?.let { return it.v }
        val f = File(folder, "data/minecraft/world_clocks.dat").takeIf { it.isFile && it.length() <= MAX_LEVEL_DAT } ?: return null
        val clocks = try { Nbt.read(f.readBytes()).map["data"] as? Tag.Compound } catch (_: IOException) { null }
        return ((clocks?.map?.get("minecraft:overworld") as? Tag.Compound)?.map?.get("total_ticks") as? Tag.TLong)?.v
    }

    private val HOW_HARD = listOf("Peaceful", "Easy", "Normal", "Hard")

    private fun difficulty(data: Tag.Compound): String? =
        (data.map["Difficulty"] as? Tag.TByte)?.v?.toInt()?.let { HOW_HARD.getOrNull(it) }
            ?: ((data.map["difficulty_settings"] as? Tag.Compound)?.map?.get("difficulty") as? Tag.Str)?.v?.let { d -> HOW_HARD.firstOrNull { it.equals(d, ignoreCase = true) } }

    private val MODES = listOf("Survival", "Creative", "Adventure", "Spectator")

    private fun mode(data: Tag.Compound): String? {
        // 26.1 moved the hardcore mark into a group of its own
        val hard = data.map["hardcore"] ?: (data.map["difficulty_settings"] as? Tag.Compound)?.map?.get("hardcore")
        if ((hard as? Tag.TByte)?.v?.toInt() == 1) return "Hardcore"
        return (data.map["GameType"] as? Tag.TInt)?.v?.let { MODES.getOrNull(it) }
    }
}

/** A server in the game's list; [icon] is the Base64 PNG the game cached for it, if any. */
data class ServerEntry(val name: String, val address: String, val icon: String? = null)

sealed class ServerRead {
    data class Ok(val servers: List<ServerEntry>) : ServerRead()
    /** The file is there but can't be read: show nothing and never write over it. */
    object Broken : ServerRead()
}

enum class AddResult { ADDED, BAD_NAME, BAD_ADDRESS, BROKEN_FILE, WRITE_FAILED }

/** The game's own server list (`servers.dat`, raw NBT) in a version's game folder. */
object ServerList {
    const val MAX_NAME = 64

    private fun file(gameDir: File) = File(gameDir, "servers.dat")

    /** null = missing file (an empty list); throws [IOException] when it can't be read. */
    private fun load(gameDir: File): Tag.Compound? {
        val f = file(gameDir)
        if (!f.exists()) return null
        return Nbt.read(f.readBytes())
    }

    private fun entries(root: Tag.Compound?): List<Tag> = (root?.map?.get("servers") as? Tag.NList)?.items.orEmpty()

    fun read(gameDir: File): ServerRead {
        val root = try { load(gameDir) } catch (_: IOException) { return ServerRead.Broken }
        val servers = entries(root).mapNotNull { e ->
            val m = (e as? Tag.Compound)?.map ?: return@mapNotNull null
            if ((m["hidden"] as? Tag.TByte)?.v?.toInt() == 1) return@mapNotNull null
            val ip = (m["ip"] as? Tag.Str)?.v?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ServerEntry((m["name"] as? Tag.Str)?.v?.takeIf { it.isNotBlank() } ?: ip, ip, (m["icon"] as? Tag.Str)?.v)
        }
        return ServerRead.Ok(servers)
    }

    /**
     * Adds a server at the end of the game's list. The old file is copied to `servers.dat.bak` first, the new
     * one is written to `servers.dat.tmp` and moved over; every other entry and tag is kept as it was.
     * Callers must not call this while the game is running (it writes the same file).
     */
    fun add(gameDir: File, name: String, address: String): AddResult {
        val n = name.trim()
        val a = address.trim()
        if (n.isEmpty() || n.length > MAX_NAME) return AddResult.BAD_NAME
        if (!QuickJoin.valid(a)) return AddResult.BAD_ADDRESS
        val root = try { load(gameDir) } catch (_: IOException) { return AddResult.BROKEN_FILE }
        val old = root?.map?.get("servers")
        if (old != null && (old !is Tag.NList || (old.items.isNotEmpty() && old.elementType != Tag.COMPOUND))) return AddResult.BROKEN_FILE
        val entry = Tag.Compound(linkedMapOf("name" to Tag.Str(n), "ip" to Tag.Str(a), "hidden" to Tag.TByte(0)))
        val map = LinkedHashMap(root?.map.orEmpty())
        map["servers"] = Tag.NList(Tag.COMPOUND, entries(root) + entry)
        val bytes = Nbt.write(Tag.Compound(map))

        val target = file(gameDir)
        val tmp = File(gameDir, "servers.dat.tmp")
        return try {
            gameDir.mkdirs()
            if (target.exists()) Files.copy(target.toPath(), File(gameDir, "servers.dat.bak").toPath(), StandardCopyOption.REPLACE_EXISTING)
            java.io.FileOutputStream(tmp).use { it.write(bytes); it.fd.sync() }
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            AddResult.ADDED
        } catch (e: IOException) {
            // full phone, no permission, a file where the folder should be: the old list is untouched
            tmp.delete()
            AddResult.WRITE_FAILED
        }
    }
}
