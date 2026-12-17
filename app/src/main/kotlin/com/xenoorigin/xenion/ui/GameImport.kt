package com.xenoorigin.xenion.ui

import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/** A folder or file to import from: a plain folder, or one the player picked with the system file picker. */
interface ImportSource {
    val name: String
    val isDir: Boolean
    fun children(): List<ImportSource>
    fun open(): InputStream
    fun child(n: String): ImportSource? = children().firstOrNull { it.name == n }
}

class FileSource(private val f: File) : ImportSource {
    override val name: String get() = f.name
    override val isDir: Boolean get() = f.isDirectory
    override fun children(): List<ImportSource> = f.listFiles()?.sortedBy { it.name }?.map { FileSource(it) }.orEmpty()
    override fun open(): InputStream = f.inputStream()
}

/**
 * Bringing a game in from another launcher (PojavLauncher / Amethyst, Zalith, FCL, or any .minecraft folder).
 * What comes in: mods (.jar only) as a new mod set, plus config, resource packs, shader packs and worlds.
 * What never does: options.txt, the game itself, libraries, accounts.
 */
object GameImport {
    enum class ZipKind { MRPACK, CURSEFORGE, GAME }

    private val FOLDERS = listOf("config", "resourcepacks", "shaderpacks")
    private const val MAX_ZIP_FILES = 50_000
    private const val MAX_ZIP_BYTES = 8L shl 30

    class ImportError(message: String) : Exception(message)

    /** What kind of .zip / .mrpack this is. CurseForge packs carry manifest.json and are refused. */
    fun zipKind(zip: File): ZipKind = ZipFile(zip).use { z ->
        when {
            z.getEntry("modrinth.index.json") != null -> ZipKind.MRPACK
            z.getEntry("manifest.json") != null && z.getEntry("modrinth.index.json") == null &&
                runCatching { JSONObject(z.getInputStream(z.getEntry("manifest.json")).bufferedReader().use { it.readText() }).has("minecraft") }.getOrDefault(false) -> ZipKind.CURSEFORGE
            else -> ZipKind.GAME
        }
    }

    /** Unpacks a game .zip into [dest]; entries that would land outside it are refused. */
    fun unzip(zip: File, dest: File) {
        val root = dest.canonicalFile
        var files = 0; var bytes = 0L
        ZipFile(zip).use { z ->
            for (e in z.entries()) {
                val rel = cleanPath(e.name) ?: throw ImportError("The zip has an unsafe file path: ${e.name}")
                val out = File(root, rel).canonicalFile
                if (!out.path.startsWith(root.path + File.separator)) throw ImportError("The zip has an unsafe file path: ${e.name}")
                if (e.isDirectory) { out.mkdirs(); continue }
                if (++files > MAX_ZIP_FILES) throw ImportError("The zip has too many files")
                out.parentFile?.mkdirs()
                z.getInputStream(e).use { i -> out.outputStream().use { o -> bytes += i.copyTo(o) } }
                if (bytes > MAX_ZIP_BYTES) throw ImportError("The zip is too big")
            }
        }
    }

    private fun cleanPath(p: String): String? {
        val s = p.replace('\\', '/').trimEnd('/')
        if (s.isEmpty() || s.startsWith("/") || s.contains('\u0000') || s.contains(':')) return null
        val parts = s.split('/')
        if (parts.any { it.isEmpty() || it == "." || it == ".." }) return null
        return parts.joinToString("/")
    }

    private fun looksLikeGame(s: ImportSource) = s.isDir && s.children().any { it.isDir && it.name in setOf("mods", "versions", "saves") }

    /** The game folder inside what was picked: itself, its .minecraft / minecraft, or the one folder it holds. */
    fun findGameRoot(picked: ImportSource): ImportSource? {
        if (looksLikeGame(picked)) return picked
        for (n in listOf(".minecraft", "minecraft")) picked.child(n)?.takeIf { looksLikeGame(it) }?.let { return it }
        val dirs = picked.children().filter { it.isDir }
        if (dirs.size == 1) return findGameRoot(dirs[0])
        return null
    }

    /** The Minecraft version of a Fabric install in versions/ (its json "inheritsFrom"), if it's one of [supported]. */
    fun versionFromInstalls(root: ImportSource, supported: List<String>): String? {
        val found = root.child("versions")?.children().orEmpty().filter { it.isDir }.mapNotNull { v ->
            val json = v.child("${v.name}.json") ?: return@mapNotNull null
            runCatching {
                val o = JSONObject(json.open().bufferedReader().use { it.readText() })
                val fabric = o.optString("id").contains("fabric", true) || o.optString("mainClass").contains("fabric", true)
                o.optString("inheritsFrom").takeIf { fabric && it in supported }
            }.getOrNull()
        }.distinct()
        return found.singleOrNull() ?: found.maxByOrNull { supported.indexOf(it) }
    }

    /** The version every Fabric mod in [jars] can run on; null when they say nothing or disagree. */
    fun versionFromMods(jars: List<File>, supported: List<String>): String? {
        val metas = jars.mapNotNull { ModCompat.readMeta(it) }.filter { it.minecraft != null }
        if (metas.isEmpty()) return null
        return supported.lastOrNull { gv -> metas.all { ModCompat.allows(it.minecraft, gv) == true } }
    }

    /** Copies the mods (.jar files only) of [root] into [dir]. Returns how many. */
    fun stageMods(root: ImportSource, dir: File): Int {
        dir.mkdirs()
        var n = 0
        for (m in root.child("mods")?.children().orEmpty()) {
            if (m.isDir) continue
            val safe = Mods.safeName(m.name) ?: continue
            val tmp = File(dir, "$safe.part")
            m.open().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            if (!tmp.renameTo(File(dir, safe))) { tmp.delete(); continue }
            n++
        }
        return n
    }

    data class Copied(val files: Int, val worlds: List<String>)

    /** How many files [copyGame] will copy, for the "Importing X of Y" line. */
    fun countFiles(root: ImportSource): Int =
        (FOLDERS + "saves").sumOf { n -> root.child(n)?.let { count(it) } ?: 0 }

    private fun count(s: ImportSource): Int = if (s.isDir) s.children().sumOf { count(it) } else 1

    /**
     * Copies config, resource packs and shader packs (keeping files [gameDir] already has) and worlds
     * (a world whose name is taken gets " (2)", " (3)"… ). options.txt and everything else stay behind.
     */
    fun copyGame(root: ImportSource, gameDir: File, onFile: (Int) -> Unit = {}): Copied {
        var done = 0
        fun copyTree(s: ImportSource, to: File, keepExisting: Boolean) {
            val n = cleanPath(s.name)?.takeIf { !it.contains('/') } ?: return
            val dest = File(to, n)
            if (s.isDir) { s.children().forEach { copyTree(it, dest, keepExisting) }; return }
            onFile(++done)
            if (keepExisting && dest.exists()) return
            dest.parentFile?.mkdirs()
            val tmp = File(dest.parentFile, dest.name + ".part")
            s.open().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            if (!tmp.renameTo(dest)) { dest.delete(); tmp.renameTo(dest) }
        }
        for (f in FOLDERS) root.child(f)?.takeIf { it.isDir }?.children()?.forEach { copyTree(it, File(gameDir, f), keepExisting = true) }
        val worlds = mutableListOf<String>()
        val saves = File(gameDir, "saves")
        root.child("saves")?.children().orEmpty().filter { it.isDir }.forEach { w ->
            val base = cleanPath(w.name)?.takeIf { !it.contains('/') } ?: return@forEach
            var name = base; var i = 2
            while (File(saves, name).exists()) name = "$base (${i++})"
            val dest = File(saves, name)
            w.children().forEach { copyTree(it, dest, keepExisting = false) }
            dest.mkdirs()
            worlds += name
        }
        return Copied(done, worlds)
    }
}
