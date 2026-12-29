package com.xenoorigin.xenion.ui

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.net.URLEncoder
import java.util.zip.ZipFile

/**
 * Texture packs, shaders and modpacks from Modrinth (https://docs.modrinth.com/api/).
 *
 * - Texture packs go to .minecraft/resourcepacks and are switched on in options.txt.
 * - Shaders go to .minecraft/shaderpacks and need Iris (installed from Modrinth as a mod, with Sodium);
 *   the chosen pack is written to config/iris.properties.
 * - A modpack (.mrpack) becomes its own mod set (see [ModSets]): picking it swaps the mods the game
 *   loads, and picking "My mods" swaps yours back. Files come only from the hosts the .mrpack format allows,
 *   and each is checked against its SHA-512.
 */
enum class PackKind(val label: String, val projectType: String, val folder: String, val ext: String, val loader: String) {
    RESOURCE("Texture packs", "resourcepack", "resourcepacks", ".zip", "minecraft"),
    SHADER("Shaders", "shader", "shaderpacks", ".zip", "iris"),
    MODPACK("Modpacks", "modpack", "", ".mrpack", "fabric");
}

/** One thing in the game folder: a texture pack, shader or modpack the player has. */
data class PackItem(val kind: PackKind, val file: String, val title: String, val iconUrl: String?, val active: Boolean, val projectId: String?)

object Packs {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun searchUrl(kind: PackKind, query: String, gameVersion: String, limit: Int = Modrinth.PAGE, page: Int = 0): String {
        val facets = when (kind) {
            PackKind.RESOURCE -> """[["project_type:resourcepack"],["versions:$gameVersion"]]"""
            PackKind.SHADER -> """[["project_type:shader"],["categories:iris"]]"""
            PackKind.MODPACK -> """[["project_type:modpack"],["categories:fabric"],["versions:$gameVersion"]]"""
        }
        val q = query.trim()
        val index = if (q.isEmpty()) "downloads" else "relevance"
        return "${Modrinth.API}/search?limit=$limit&offset=${page.coerceAtLeast(0) * limit}&index=$index&facets=${enc(facets)}" + (if (q.isEmpty()) "" else "&query=${enc(q)}")
    }

    /** Shader packs rarely list game versions, so they're filtered by loader only. */
    fun versionsUrl(kind: PackKind, project: String, gameVersion: String): String {
        val base = "${Modrinth.API}/project/${enc(project)}/version?loaders=${enc("[\"${kind.loader}\"]")}"
        return if (kind == PackKind.SHADER) base else base + "&game_versions=${enc("[\"$gameVersion\"]")}"
    }

    /** A file name that is safe inside the pack folder (no folders, no hidden files, right extension). */
    fun safeName(name: String?, ext: String): String? {
        val n = name?.substringAfterLast('/')?.trim() ?: return null
        if (!n.endsWith(ext, ignoreCase = true) || n.length <= ext.length || n.startsWith(".")) return null
        if (n.any { it == '\\' || it == '\u0000' || it == ':' }) return null
        return n
    }

    // ------------------------------------------------------------------ index (title + icon per file)

    private fun indexFile(dir: File) = File(dir, ".aqualis-packs.txt")

    /** file -> (projectId, title, icon) */
    fun index(dir: File): Map<String, Triple<String, String, String>> {
        val f = indexFile(dir)
        if (!f.isFile) return emptyMap()
        return f.readLines().mapNotNull { l -> l.split('\t').takeIf { it.size == 4 }?.let { it[0] to Triple(it[1], it[2], it[3]) } }.toMap()
    }

    fun putIndex(dir: File, file: String, projectId: String, title: String, icon: String?) {
        fun clean(x: String) = x.replace('\t', ' ').replace('\n', ' ')
        val m = LinkedHashMap(index(dir))
        m[file] = Triple(projectId, clean(title), clean(icon.orEmpty()))
        dir.mkdirs()
        val tmp = File(dir, ".aqualis-packs.txt.part")
        tmp.writeText(m.entries.joinToString("") { "${it.key}\t${it.value.first}\t${it.value.second}\t${it.value.third}\n" })
        if (!tmp.renameTo(indexFile(dir))) { indexFile(dir).delete(); tmp.renameTo(indexFile(dir)) }
    }

    // ------------------------------------------------------------------ texture packs: options.txt

    private val RP_LINE = Regex("^resourcePacks:(.*)$")

    /** Packs switched on in options.txt, like ["vanilla","file/MyPack.zip"]. */
    fun enabledResourcePacks(gameDir: File): List<String> {
        val f = File(gameDir, "options.txt")
        if (!f.isFile) return emptyList()
        val line = f.readLines().firstNotNullOfOrNull { RP_LINE.find(it.trim())?.groupValues?.get(1) } ?: return emptyList()
        return runCatching { JSONArray(line).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
    }

    /** Switches a texture pack on or off for the next game start (it goes on top of the others). */
    fun setResourcePack(gameDir: File, file: String, on: Boolean) {
        val id = "file/$file"
        val now = enabledResourcePacks(gameDir).ifEmpty { listOf("vanilla") }.filter { it != id }
        val list = if (on) now + id else now
        val value = "resourcePacks:" + JSONArray(list).toString()
        val f = File(gameDir, "options.txt")
        val lines = if (f.isFile) f.readLines().toMutableList() else mutableListOf()
        val i = lines.indexOfFirst { RP_LINE.matches(it.trim()) }
        if (i >= 0) lines[i] = value else lines += value
        // a pack the game once marked as "made for another version" is otherwise refused
        if (on) lines.indices.forEach { j ->
            val t = lines[j].trim()
            if (t.startsWith("incompatibleResourcePacks:")) runCatching {
                val a = JSONArray(t.removePrefix("incompatibleResourcePacks:"))
                val keep = (0 until a.length()).map { a.getString(it) }.filter { it != id } + id
                lines[j] = "incompatibleResourcePacks:" + JSONArray(keep).toString()
            }
        }
        writeLines(f, lines)
    }

    // ------------------------------------------------------------------ shaders: config/iris.properties

    private fun irisFile(gameDir: File) = File(gameDir, "config/iris.properties")

    fun activeShader(gameDir: File): String? {
        val p = java.util.Properties()
        irisFile(gameDir).takeIf { it.isFile }?.reader()?.use { p.load(it) } ?: return null
        if (p.getProperty("enableShaders", "false").trim() != "true") return null
        return p.getProperty("shaderPack")?.trim()?.ifEmpty { null }
    }

    /** Picks a shader pack (or none). Keeps Iris's other settings. */
    fun setShader(gameDir: File, file: String?) {
        val f = irisFile(gameDir)
        val lines = (if (f.isFile) f.readLines() else emptyList()).filterNot {
            val t = it.trim(); t.startsWith("shaderPack=") || t.startsWith("enableShaders=")
        }.toMutableList()
        lines += "enableShaders=${file != null}"
        if (file != null) lines += "shaderPack=" + file.replace("\\", "\\\\").replace(":", "\\:").replace("=", "\\=")
        writeLines(f, lines)
    }

    private fun writeLines(f: File, lines: List<String>) {
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".part")
        tmp.writeText(lines.joinToString("\n", postfix = "\n"))
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    /** Texture packs or shaders in the game folder. */
    fun list(gameDir: File, kind: PackKind): List<PackItem> {
        val dir = File(gameDir, kind.folder)
        val idx = index(dir)
        val enabled = if (kind == PackKind.RESOURCE) enabledResourcePacks(gameDir).toSet() else emptySet()
        val shader = if (kind == PackKind.SHADER) activeShader(gameDir) else null
        return (dir.listFiles() ?: emptyArray())
            .filter { (it.isFile && it.name.endsWith(".zip", true)) || (it.isDirectory && !it.name.startsWith(".")) }
            .sortedBy { it.name.lowercase() }
            .map { f ->
                val meta = idx[f.name]
                PackItem(kind, f.name, meta?.second ?: f.name.removeSuffix(".zip"), meta?.third?.takeIf { it.startsWith("https://") },
                    active = if (kind == PackKind.RESOURCE) "file/${f.name}" in enabled else shader == f.name, projectId = meta?.first)
            }
    }

    // ------------------------------------------------------------------ modpacks (.mrpack)

    /** Modpack files are downloaded only from Modrinth's own CDN (packs on Modrinth host their mods there). */
    val MRPACK_HOSTS = setOf("cdn.modrinth.com")

    data class PackFile(val path: String, val urls: List<String>, val sha512: String, val size: Long)
    data class PackIndex(val name: String, val versionId: String, val minecraft: String?, val fabric: String?, val files: List<PackFile>, val skipped: Int)

    /**
     * Where a path from a modpack may go: relative, inside the game folder, never into the engine's own files.
     * Returns the cleaned path or null.
     */
    fun safePackPath(path: String): String? {
        val p = path.replace('\\', '/').trim()
        if (p.isEmpty() || p.startsWith("/") || p.contains('\u0000') || p.contains(':')) return null
        val parts = p.split('/')
        if (parts.any { it.isEmpty() || it == "." || it == ".." }) return null
        val top = parts.first()
        if (top in setOf("versions", "libraries", "assets", "natives") || top.startsWith(".")) return null
        return parts.joinToString("/")
    }

    fun parseIndex(json: String): PackIndex {
        val o = JSONObject(json)
        if (o.optInt("formatVersion") != 1 || o.optString("game") != "minecraft") throw IllegalStateException("This isn't a Minecraft modpack Fenix can read")
        val deps = o.optJSONObject("dependencies") ?: JSONObject()
        val arr = o.optJSONArray("files") ?: JSONArray()
        var skipped = 0
        val files = (0 until arr.length()).mapNotNull { i ->
            val f = arr.getJSONObject(i)
            if (f.optJSONObject("env")?.optString("client") == "unsupported") { skipped++; return@mapNotNull null }
            val path = safePackPath(f.optString("path")) ?: throw IllegalStateException("The modpack has an unsafe file path: ${f.optString("path")}")
            val sha = f.optJSONObject("hashes")?.optString("sha512").orEmpty()
            if (!sha.matches(Regex("^[0-9a-f]{128}$"))) throw IllegalStateException("The modpack has no SHA-512 for $path")
            val urls = f.optJSONArray("downloads")?.let { d -> (0 until d.length()).map { d.getString(it) } }.orEmpty()
                .filter { u -> runCatching { URL(u) }.getOrNull()?.let { it.protocol == "https" && it.host in MRPACK_HOSTS } == true }
            if (urls.isEmpty()) throw IllegalStateException("$path isn't hosted on Modrinth, so Fenix won't download it")
            PackFile(path, urls, sha, f.optLong("fileSize"))
        }
        return PackIndex(o.optString("name"), o.optString("versionId"), deps.optString("minecraft").ifEmpty { null },
            deps.optString("fabric-loader").ifEmpty { null }, files, skipped)
    }

    private val KEEP_IF_PRESENT = setOf("options.txt", "servers.dat")

    /** Mod set key for a modpack (see [ModSets]). */
    fun setKey(gameVersion: String, slug: String) = "$gameVersion+" + slug.replace(Regex("[^A-Za-z0-9._-]"), "_").take(48)

    /**
     * Installs a downloaded .mrpack: mods (and other files) are fetched and checked, overrides are unpacked.
     * Files under mods/ go to the pack's own mod set [modsDir]; everything else to [gameDir].
     */
    fun installMrpack(
        mrpack: File, gameDir: File, modsDir: File, gameVersion: String,
        download: (urls: List<String>, sha512: String, dest: File) -> Unit,
        onStep: (String) -> Unit = {},
    ): PackIndex {
        ZipFile(mrpack).use { zip ->
            val entry = zip.getEntry("modrinth.index.json") ?: throw IllegalStateException("This modpack has no modrinth.index.json")
            if (entry.size > 8_000_000) throw IllegalStateException("The modpack index is too big")
            val idx = parseIndex(zip.getInputStream(entry).bufferedReader().use { it.readText() })
            if (idx.minecraft != null && idx.minecraft != gameVersion) throw IllegalStateException("This modpack is for Minecraft ${idx.minecraft}, not $gameVersion")
            if (idx.fabric == null) throw IllegalStateException("This modpack doesn't use Fabric")
            fun target(path: String) = if (path.startsWith("mods/")) File(modsDir, path.removePrefix("mods/")) else File(gameDir, path)
            modsDir.mkdirs()
            idx.files.forEachIndexed { i, f ->
                onStep("Downloading ${i + 1} of ${idx.files.size}: ${f.path.substringAfterLast('/')}")
                val dest = target(f.path)
                if (dest.isFile && Modrinth.sha512(dest) == f.sha512) return@forEachIndexed
                download(f.urls, f.sha512, dest)
            }
            // overrides, then client-overrides on top
            onStep("Unpacking settings…")
            for (prefix in listOf("overrides/", "client-overrides/")) {
                val entries = zip.entries().toList().filter { it.name.startsWith(prefix) && !it.isDirectory }
                for (e in entries) {
                    val rel = safePackPath(e.name.removePrefix(prefix)) ?: continue
                    val dest = target(rel)
                    // keep the player's own settings and key binds
                    if (rel in KEEP_IF_PRESENT && dest.isFile) continue
                    dest.parentFile?.mkdirs()
                    val tmp = File(dest.parentFile, dest.name + ".part")
                    zip.getInputStream(e).use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                    if (!tmp.renameTo(dest)) { dest.delete(); tmp.renameTo(dest) }
                }
            }
            return idx
        }
    }

    // modpacks the player installed: xenion-mods/.packs.txt, "key<TAB>title<TAB>icon<TAB>projectId"
    private fun packsFile(gameDir: File) = File(gameDir, "xenion-mods/.packs.txt")

    data class Modpack(val key: String, val title: String, val iconUrl: String?, val projectId: String)

    fun modpacks(gameDir: File): List<Modpack> {
        val f = packsFile(gameDir)
        if (!f.isFile) return emptyList()
        return f.readLines().mapNotNull { l -> l.split('\t').takeIf { it.size == 4 }?.let { Modpack(it[0], it[1], it[2].takeIf { u -> u.startsWith("https://") }, it[3]) } }
    }

    fun putModpack(gameDir: File, p: Modpack) {
        fun clean(x: String) = x.replace('\t', ' ').replace('\n', ' ')
        val list = modpacks(gameDir).filter { it.key != p.key } + p
        val f = packsFile(gameDir)
        writeLines(f, list.map { "${clean(it.key)}\t${clean(it.title)}\t${clean(it.iconUrl.orEmpty())}\t${clean(it.projectId)}" })
    }

    fun removeModpack(gameDir: File, gameVersion: String, key: String) {
        if (ModSets.activeKey(gameDir, gameVersion) == key) ModSets.setActive(gameDir, gameVersion, gameVersion)
        // the pack's mods may be the ones in mods/ right now: put the player's own back first
        if (ModSets.owner(gameDir) == key) ModSets.activate(gameDir, gameVersion)
        ModSets.parked(gameDir, key).deleteRecursively()
        val rest = modpacks(gameDir).filter { it.key != key }
        writeLines(packsFile(gameDir), rest.map { "${it.key}\t${it.title}\t${it.iconUrl.orEmpty()}\t${it.projectId}" })
    }
}
