package com.xenoorigin.xenion.quick

import net.kdt.pojavlaunch.QuickJoin
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Whole worlds: a copy beside the first one, a .zip to keep or give away, and a .zip from someone else.
 * Everything is made next to `saves/` first and moved in when it is complete, so half a world never shows up
 * in the game. Call off the main thread, and not while the game runs (it writes the same files).
 */
object WorldFiles {
    class Problem(message: String) : Exception(message)

    /** The game's own mark that a world is open; it never goes along. */
    private const val LOCK = "session.lock"
    private const val MAX_FILES = 200_000
    private const val MAX_BYTES = 12L * 1024 * 1024 * 1024
    /** Kept free on the phone after a copy. */
    private const val SPARE = 64L * 1024 * 1024

    private fun saves(gameDir: File) = File(gameDir, "saves")
    private fun of(gameDir: File, folder: String): File =
        File(saves(gameDir), folder).takeIf { QuickJoin.validWorld(folder) && it.isDirectory } ?: throw Problem("That world is gone.")

    private fun files(world: File) = world.walkTopDown().filter { it.isFile && it.name != LOCK }

    fun size(world: File): Long = files(world).sumOf { it.length() }

    /** [name], or with " (2)", " (3)"… behind it when there is one already. */
    fun free(saves: File, name: String): String {
        if (!File(saves, name).exists()) return name
        var i = 2
        while (File(saves, "$name ($i)").exists()) i++
        return "$name ($i)"
    }

    /** Somewhere on the same disk that is not looked at by the game; always empty to begin with. */
    private fun <T> aside(gameDir: File, make: (File) -> T): T {
        val dir = File(gameDir, ".fenix-world").also { it.deleteRecursively(); it.mkdirs() }
        try { return make(dir) } finally { dir.deleteRecursively() }
    }

    private fun room(gameDir: File, bytes: Long) {
        if (gameDir.usableSpace in 1 until bytes + SPARE) throw Problem("Not enough free space on the phone.")
    }

    private fun settle(from: File, saves: File, name: String): String {
        saves.mkdirs()
        val to = free(saves, name)
        if (!from.renameTo(File(saves, to))) throw Problem("Couldn't put the world in its place.")
        return to
    }

    /** A second one of [folder], called "… copy" in the game too. Gives back the new folder's name. */
    fun copy(gameDir: File, folder: String, done: (Float) -> Unit = {}): String {
        val world = of(gameDir, folder); val all = size(world).coerceAtLeast(1)
        room(gameDir, all)
        return aside(gameDir) { tmp ->
            val to = File(tmp, "world"); var sofar = 0L
            for (f in files(world)) {
                val out = File(to, f.relativeTo(world).path)
                out.parentFile?.mkdirs(); f.copyTo(out)
                sofar += f.length(); done((sofar.toFloat() / all).coerceAtMost(1f))
            }
            val name = free(saves(gameDir), "$folder copy")
            rename(File(to, "level.dat")) { old -> "$old copy" + name.removePrefix("$folder copy") }
            settle(to, saves(gameDir), name)
        }
    }

    /** Gives the world of this level.dat another name; left as it is when it can't be read. */
    private fun rename(level: File, to: (String) -> String) {
        val root = try { Nbt.read(level.readBytes()) } catch (_: IOException) { return }
        val data = root.map["Data"] as? Tag.Compound ?: return
        val name = (data.map["LevelName"] as? Tag.Str)?.v ?: return
        val changed = Tag.Compound(LinkedHashMap(root.map).also { it["Data"] = Tag.Compound(LinkedHashMap(data.map).also { d -> d["LevelName"] = Tag.Str(to(name)) }) })
        level.writeBytes(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(Nbt.write(changed)) } }.toByteArray())
    }

    /** [folder] as a .zip that any Minecraft launcher understands: the world's folder with everything in it. */
    fun zip(gameDir: File, folder: String, out: OutputStream, done: (Float) -> Unit = {}) {
        val world = of(gameDir, folder); val all = size(world).coerceAtLeast(1); var sofar = 0L
        ZipOutputStream(out.buffered()).use { z ->
            z.setLevel(3) // the game's region files are packed already
            for (f in files(world)) {
                z.putNextEntry(ZipEntry(folder + "/" + f.relativeTo(world).path.replace(File.separatorChar, '/')))
                f.inputStream().use { it.copyTo(z) }
                z.closeEntry()
                sofar += f.length(); done((sofar.toFloat() / all).coerceAtMost(1f))
            }
        }
    }

    /**
     * The world in [zip] (its files at the top, or in a folder or two), put into `saves/`. [called]: its name when the
     * .zip has no folder to name it after. Gives back the new folder's name.
     */
    fun bring(zip: File, gameDir: File, called: String, done: (Float) -> Unit = {}): String {
        val z = try { ZipFile(zip) } catch (_: IOException) { throw Problem("That isn't a .zip file.") }
        return z.use {
            val each = it.entries().asSequence().filter { e -> !e.isDirectory }.map { e -> e to e.name.replace('\\', '/') }.toList()
            val level = each.map { (_, n) -> n }.filter { n -> n.substringAfterLast('/') == "level.dat" && n.count { c -> c == '/' } <= 2 }.minByOrNull { n -> n.count { c -> c == '/' } }
                ?: throw Problem("There's no world in that .zip.")
            val top = level.removeSuffix("level.dat")
            val mine = each.filter { (_, n) -> n.startsWith(top) && n.substringAfterLast('/') != LOCK }
            val all = mine.sumOf { (e, _) -> e.size.coerceAtLeast(0) }
            if (mine.size > MAX_FILES || all > MAX_BYTES) throw Problem("That world is too big.")
            room(gameDir, all)
            aside(gameDir) { tmp ->
                val to = File(tmp, "world").canonicalFile; var bytes = 0L
                for ((e, n) in mine) {
                    val f = File(to, n.removePrefix(top)).canonicalFile
                    if (!f.path.startsWith(to.path + File.separator)) throw Problem("That .zip isn't safe to open.")
                    f.parentFile?.mkdirs()
                    it.getInputStream(e).use { i -> f.outputStream().use { o ->
                        val b = ByteArray(64 * 1024)
                        while (true) { val k = i.read(b); if (k < 0) break; o.write(b, 0, k); bytes += k; if (bytes > MAX_BYTES) throw Problem("That world is too big.") }
                    } }
                    done((bytes.toFloat() / all.coerceAtLeast(1)).coerceAtMost(1f))
                }
                val name = tidy(top.trimEnd('/').substringAfterLast('/').ifEmpty { called })
                settle(to, saves(gameDir), name)
            }
        }
    }

    /** A folder name the game can be started with. */
    fun tidy(name: String): String {
        val s = name.map { c -> if (c.code < 32 || c in "\\/:*?\"<>|") '_' else c }.joinToString("").trim().trimEnd('.').take(60).trim()
        return s.takeIf { it.isNotEmpty() && QuickJoin.validWorld(it) } ?: "World"
    }
}
