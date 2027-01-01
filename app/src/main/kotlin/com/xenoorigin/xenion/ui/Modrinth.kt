package com.xenoorigin.xenion.ui

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** ม็อดหนึ่งตัวในผลค้นหาของ Modrinth */
data class ModHit(
    val id: String,
    val slug: String,
    val title: String,
    val author: String,
    val description: String,
    val downloads: Long,
    val iconUrl: String? = null,
    /** หมวด (ไม่รวมชื่อ loader) เช่น optimization, utility */
    val categories: List<String> = emptyList(),
    val license: String = "",
    val follows: Long = 0,
    /** A wide picture of it in the game, where there is one. */
    val picture: String? = null,
    /** The colour Modrinth took from its icon. */
    val colour: Int? = null,
) {
    val pageUrl get() = "https://modrinth.com/mod/${slug.ifEmpty { id }}"
}

/** ไฟล์ .jar ที่จะโหลด พร้อม hash ไว้ตรวจว่าโหลดมาครบและไม่ถูกแก้ */
data class ModDownload(val url: String, val filename: String, val sha512: String, val size: Long)

/** เวอร์ชันของม็อดที่เข้ากับเกมเวอร์ชันนี้ + Fabric */
data class ModVersion(
    val id: String,
    val projectId: String,
    val number: String,
    val type: String,
    val file: ModDownload,
    /** project id ของม็อดที่ต้องลงคู่กัน (required) */
    val requires: List<String>,
    val name: String = "",
    /** วันที่ปล่อย "2025-12-09" */
    val published: String = "",
    val downloads: Long = 0,
)

/** คุยกับ Modrinth API v2 (https://docs.modrinth.com/api/) — เฉพาะม็อด Fabric */
object Modrinth : Store {
    const val API = "https://api.modrinth.com/v2"
    private const val CDN_HOST = "cdn.modrinth.com"
    private const val USER_AGENT = "FenixClient/2.15.2 (Android)"

    /** The FPS pack (see [Bundle.FPS]), fetched from Modrinth when it is installed: nothing is shipped inside the app. */
    val FPS_PACK = Bundle.FPS.mods.map { it.slug }

    /** Raise when [FPS_PACK] gains mods, so lighter phones get the new ones added once. */
    const val FPS_PACK_VERSION = 2

    /** Add the FPS pack by itself before a start? Only on Light/Balanced phones, only for Fabric, once per pack version. */
    fun autoAddFpsPack(tier: Tier, addedVersion: Int, fabric: Boolean): Boolean =
        fabric && tier != Tier.HIGH && addedVersion < FPS_PACK_VERSION

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** popular = ไม่มีคำค้น เรียงตามยอดดาวน์โหลด */
    fun searchUrl(query: String, gameVersion: String, limit: Int = PAGE, page: Int = 0): String {
        val facets = """[["categories:fabric"],["versions:$gameVersion"],["project_type:mod"]]"""
        val q = query.trim()
        val index = if (q.isEmpty()) "downloads" else "relevance"
        return "$API/search?limit=$limit&offset=${page.coerceAtLeast(0) * limit}&index=$index&facets=${enc(facets)}" + (if (q.isEmpty()) "" else "&query=${enc(q)}")
    }

    /** Results per page of a search. */
    const val PAGE = 30

    /** How many hits the whole search has (Modrinth's "total_hits"); 0 when it doesn't say. */
    fun totalHits(json: String): Int = JSONObject(json).optInt("total_hits", 0)

    /** Pages of [PAGE] for [total] hits; always at least one. */
    fun pageCount(total: Int): Int = ((total + PAGE - 1) / PAGE).coerceAtLeast(1)

    fun versionsUrl(project: String, gameVersion: String): String =
        "$API/project/${enc(project)}/version?loaders=${enc("[\"fabric\"]")}&game_versions=${enc("[\"$gameVersion\"]")}"

    fun parseSearch(json: String): List<ModHit> {
        val hits = JSONObject(json).getJSONArray("hits")
        return (0 until hits.length()).map { hits.getJSONObject(it) }
            // ม็อดที่ไม่รองรับฝั่งเครื่องเล่น (ฝั่งเซิร์ฟเวอร์อย่างเดียว) ลงไปก็ไม่มีผล
            .filter { it.optString("client_side") != "unsupported" }
            .map {
                ModHit(
                    id = it.getString("project_id"),
                    slug = it.optString("slug"),
                    title = it.optString("title"),
                    author = it.optString("author"),
                    description = it.optString("description"),
                    downloads = it.optLong("downloads"),
                    iconUrl = it.optString("icon_url").takeIf { u -> u.startsWith("https://") },
                    categories = it.optJSONArray("display_categories").strings().filter { c -> c !in LOADERS },
                    license = it.optString("license"),
                    follows = it.optLong("follows"),
                    picture = (listOf(it.optString("featured_gallery")) + it.optJSONArray("gallery").strings()).firstOrNull { u -> u.startsWith("https://") },
                    colour = if (it.isNull("color")) null else 0xFF000000.toInt() or it.optInt("color"),
                )
            }
    }

    private val LOADERS = setOf("fabric", "forge", "neoforge", "quilt", "liteloader", "modloader", "rift")
    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }

    fun projectUrl(id: String) = "$API/project/${enc(id)}"

    /** Several projects at once, for the names and icons of mods that came along with others. */
    fun projectsUrl(ids: List<String>) = "$API/projects?ids=${enc(JSONArray(ids).toString())}"
    fun parseProjects(json: String): List<ModHit> = JSONArray(json).let { a -> (0 until a.length()).map { parseProject(a.getJSONObject(it).toString()) } }

    /** ข้อมูลม็อดจาก /project/{id} (ใช้ตอนเปิด Info ของม็อดที่ลงไว้แล้ว) */
    fun parseProject(json: String): ModHit {
        val o = JSONObject(json)
        return ModHit(
            id = o.getString("id"),
            slug = o.optString("slug"),
            title = o.optString("title"),
            author = "",
            description = o.optString("description"),
            downloads = o.optLong("downloads"),
            iconUrl = o.optString("icon_url").takeIf { it.startsWith("https://") },
            categories = o.optJSONArray("categories").strings().filter { it !in LOADERS },
            license = o.optJSONObject("license")?.optString("id").orEmpty(),
            follows = o.optLong("followers"),
            picture = o.optJSONArray("gallery")?.let { g -> (0 until g.length()).map { g.getJSONObject(it) } }?.let { g -> (g.firstOrNull { it.optBoolean("featured") } ?: g.firstOrNull())?.optString("url") }?.takeIf { it.startsWith("https://") },
            colour = if (o.isNull("color")) null else 0xFF000000.toInt() or o.optInt("color"),
        )
    }

    fun parseVersions(json: String): List<ModVersion> {
        val arr = JSONArray(json)
        return (0 until arr.length()).mapNotNull { i ->
            val v = arr.getJSONObject(i)
            val files = v.getJSONArray("files")
            val all = (0 until files.length()).map { files.getJSONObject(it) }
            val f = all.firstOrNull { it.optBoolean("primary") } ?: all.firstOrNull() ?: return@mapNotNull null
            val sha512 = f.optJSONObject("hashes")?.optString("sha512").orEmpty()
            val deps = v.optJSONArray("dependencies") ?: JSONArray()
            val requires = (0 until deps.length()).map { deps.getJSONObject(it) }
                .filter { it.optString("dependency_type") == "required" && !it.isNull("project_id") }
                .map { it.getString("project_id") }
            ModVersion(
                id = v.getString("id"),
                projectId = v.getString("project_id"),
                number = v.optString("version_number"),
                type = v.optString("version_type"),
                file = ModDownload(f.getString("url"), f.getString("filename"), sha512, f.optLong("size")),
                requires = requires.distinct(),
                name = v.optString("name"),
                published = v.optString("date_published").take(10),
                downloads = v.optLong("downloads"),
            )
        }
    }

    /** Modrinth ส่งเวอร์ชันใหม่สุดมาก่อน: เลือกตัวเสถียรใหม่สุด ถ้าไม่มีเลยค่อยเอา beta/alpha ใหม่สุด */
    fun pick(list: List<ModVersion>): ModVersion? = list.firstOrNull { it.type == "release" } ?: list.firstOrNull()

    /** โหลดเฉพาะจาก CDN ของ Modrinth ผ่าน https, ชื่อไฟล์ต้องเป็น .jar ปลอดภัย และต้องมี sha512 */
    fun isSafe(d: ModDownload, ext: String = ".jar"): Boolean {
        val u = runCatching { URL(d.url) }.getOrNull() ?: return false
        val nameOk = if (ext == ".jar") Mods.safeName(d.filename) == d.filename else Packs.safeName(d.filename, ext) == d.filename
        return u.protocol == "https" && u.host == CDN_HOST && nameOk && d.sha512.matches(Regex("^[0-9a-f]{128}$"))
    }

    /** Downloads [url] (Modrinth CDN, https only) into [dest], checking SHA-512 before it lands. */
    fun downloadTo(url: String, sha512: String, dest: File) {
        val u = URL(url)
        require(u.protocol == "https" && u.host == CDN_HOST) { "Unsafe download: $url" }
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, dest.name + ".part")
        val c = u.openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            if (c.responseCode != 200) throw IllegalStateException("Download failed: HTTP ${c.responseCode}")
            c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        } catch (e: Exception) { tmp.delete(); throw e } finally { c.disconnect() }
        if (sha512(tmp) != sha512) { tmp.delete(); throw IllegalStateException("${dest.name} didn't download correctly") }
        if (!tmp.renameTo(dest)) { dest.delete(); if (!tmp.renameTo(dest)) { tmp.delete(); throw IllegalStateException("Couldn't save ${dest.name}") } }
    }

    override fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) throw IllegalStateException("Modrinth answered HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    override fun download(d: ModDownload, dir: File, ext: String): File {
        require(isSafe(d, ext)) { "Unsafe download: ${d.filename}" }
        dir.mkdirs()
        val tmp = File(dir, "${d.filename}.part")
        val c = URL(d.url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            if (c.responseCode != 200) throw IllegalStateException("Download failed: HTTP ${c.responseCode}")
            c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        } catch (e: Exception) { tmp.delete(); throw e } finally { c.disconnect() }
        if (sha512(tmp) != d.sha512) { tmp.delete(); throw IllegalStateException("${d.filename} didn't download correctly") }
        return tmp
    }

    fun sha512(f: File): String {
        val md = MessageDigest.getInstance("SHA-512")
        f.inputStream().use { i -> val b = ByteArray(64 * 1024); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * จำว่าม็อดไหนโหลดมาจาก Modrinth เป็นไฟล์อะไร (mods/.xenion-modrinth.txt, บรรทัดละ "projectId filename")
 * Fabric โหลดแค่ไฟล์ .jar จึงไม่สนไฟล์นี้
 */
class ModIndex(private val modsDir: File) {
    private val file = File(modsDir, ".xenion-modrinth.txt")
    private val map = LinkedHashMap<String, String>()

    init {
        if (file.isFile) file.readLines().forEach { line ->
            val parts = line.trim().split(' ', limit = 2)
            if (parts.size == 2 && Mods.safeName(parts[1]) == parts[1]) map[parts[0]] = parts[1]
        }
    }

    /** ไฟล์ของม็อดนี้ที่ยังอยู่ในเครื่อง (เปิดหรือปิดอยู่ก็ได้) */
    fun fileOf(projectId: String): File? {
        val name = map[projectId] ?: return null
        return listOf(File(modsDir, name), File(modsDir, "$name.disabled")).firstOrNull { it.isFile }
    }

    fun isInstalled(projectId: String) = fileOf(projectId) != null

    /** ชื่อไฟล์ที่ลงไว้ของม็อดนี้ (ไม่สนว่าเปิด/ปิด) */
    fun filenameOf(projectId: String): String? = map[projectId]

    /** project id ของไฟล์ม็อดในเครื่อง (ไฟล์ที่ไม่ได้มาจาก Modrinth = null) */
    fun projectOf(filename: String): String? {
        val n = filename.removeSuffix(".disabled")
        return map.entries.firstOrNull { it.value == n }?.key
    }

    // ชื่อและไอคอนของม็อด (mods/.aqualis-meta.txt บรรทัดละ "projectId<TAB>title<TAB>iconUrl")
    private val metaFile = File(modsDir, ".aqualis-meta.txt")
    private val meta = LinkedHashMap<String, Pair<String, String>>()

    init {
        if (metaFile.isFile) metaFile.readLines().forEach { line ->
            val p = line.split('\t')
            if (p.size == 3) meta[p[0]] = p[1] to p[2]
        }
    }

    fun titleOf(projectId: String): String? = meta[projectId]?.first?.ifBlank { null }
    /** Mods whose name was never written down (they came along with another). */
    fun nameless(): List<String> = map.keys.filter { titleOf(it) == null && fileOf(it) != null }
    fun iconOf(projectId: String): String? = meta[projectId]?.second?.takeIf { it.startsWith("https://") }

    fun putMeta(projectId: String, title: String, iconUrl: String?) {
        fun clean(x: String) = x.replace('\t', ' ').replace('\n', ' ')
        meta[projectId] = clean(title) to clean(iconUrl.orEmpty())
        modsDir.mkdirs()
        val tmp = File(modsDir, ".aqualis-meta.txt.part")
        tmp.writeText(meta.entries.joinToString("") { "${it.key}\t${it.value.first}\t${it.value.second}\n" })
        if (!tmp.renameTo(metaFile)) { metaFile.delete(); tmp.renameTo(metaFile) }
    }

    fun put(projectId: String, filename: String) {
        map[projectId] = filename
        modsDir.mkdirs()
        val tmp = File(modsDir, ".xenion-modrinth.txt.part")
        tmp.writeText(map.entries.joinToString("") { "${it.key} ${it.value}\n" })
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}

/** What an install did: new or updated files, ones that were there already, and (for a bundle) what has no version for this game. */
data class ModInstallResult(val added: List<String>, val upToDate: List<String>, val skipped: List<String> = emptyList())

/** Finds a version of everything first, with what each needs, and only then downloads. Something without a version stops it all, or is left out when [install] is told to skip. */
object ModInstaller {
    const val IRIS = "YL57xq9U"

    /** How many older versions of a mod to look at before giving up on finding one that fits. */
    private const val TRIES = 5

    /**
     * The newest of each mod don't always go together: a new Sodium refuses to start with Iris until Iris catches up, and Sodium Extra
     * wants one exact Sodium. The game won't start then, so the mods' own files are asked who they get along with, and whoever can't stay
     * steps back to its newest version that can. With Iris in the game Sodium follows Iris, and everything else follows Sodium.
     * [keep] is the player's own pick, which is left alone. Returns the files put in, by the name of the file they replace.
     */
    private fun settle(dir: File, index: ModIndex, gv: String, keep: String?, fetch: (String) -> String, download: (ModDownload, File) -> File, onStep: (String) -> Unit): Map<String, String> {
        val swapped = LinkedHashMap<String, String>(); val stuck = HashSet<String>()
        repeat(12) {
            val here = ModCompat.active(dir)
            val (mover, pid) = ModCompat.clashes(here).firstNotNullOfOrNull { (a, b) ->
                // who steps back: Sodium for Iris, otherwise whoever isn't Sodium, and first the one that complains
                val order = if (setOf(a.meta.id, b.meta.id) == setOf("sodium", "iris")) listOf(a, b).sortedByDescending { it.meta.id == "sodium" } else listOf(a, b).filter { it.meta.id != "sodium" }
                order.firstNotNullOfOrNull { m -> index.projectOf(m.file.name)?.takeIf { it != keep && it !in stuck }?.let { m to it } }
            } ?: return swapped
            onStep("Finding the ${mover.meta.id} that fits…")
            val others = here.filter { it !== mover && (mover.meta.id != "sodium" || it.meta.id == "iris") }
            val all = Modrinth.parseVersions(fetch(Modrinth.versionsUrl(pid, gv)))
            val older = all.drop(all.indexOfFirst { it.file.filename == mover.file.name } + 1).filter { it.type == "release" && Modrinth.isSafe(it.file) }.take(TRIES)
            val found = older.firstOrNull { v ->
                val tmp = download(v.file, dir); val meta = ModCompat.readMeta(tmp); val dest = File(dir, v.file.filename)
                val fits = meta != null && ModCompat.fits(meta, gv, null) != false && others.none { ModCompat.clash(meta, it.meta) || ModCompat.clash(it.meta, meta) }
                (fits && tmp.renameTo(dest)).also { if (!it) tmp.delete() }
            }
            if (found == null) stuck += pid else { mover.file.delete(); index.put(pid, found.file.filename); swapped[mover.file.name] = found.file.filename }
        }
        return swapped
    }

    private class NoVersion(what: String, gv: String) : IllegalStateException("$what has no Fabric version for $gv yet")

    fun install(
        projects: List<String>,
        gameVersion: String,
        modsDir: File,
        fetch: (String) -> String = Modrinth::get,
        download: (ModDownload, File) -> File = { d, dir -> Modrinth.download(d, dir) },
        onStep: (String) -> Unit = {},
        /** เวอร์ชันที่ผู้ใช้เลือกเอง (ของ project นั้น); null = เลือกตัวเสถียรใหม่สุดให้ */
        pinned: ModVersion? = null,
        /** For a bundle: leave out what has no version for this game (or needs something that has none). */
        skipMissing: Boolean = false,
    ): ModInstallResult {
        // 1) a version of each, and of everything it needs
        val plan = LinkedHashMap<String, ModVersion>()
        val seen = HashSet<String>()
        fun find(roots: List<String>) {
            val queue = ArrayDeque(roots)
            while (queue.isNotEmpty()) {
                val p = queue.removeFirst()
                if (!seen.add(p)) continue
                onStep("Finding $p…")
                val v = (if (pinned != null && p == pinned.projectId) pinned else Modrinth.pick(Modrinth.parseVersions(fetch(Modrinth.versionsUrl(p, gameVersion)))))
                    ?: throw NoVersion(p, gameVersion)
                if (!Modrinth.isSafe(v.file)) throw IllegalStateException("$p has a file Fenix won't download")
                seen.add(v.projectId)
                if (plan.containsKey(v.projectId)) continue
                plan[v.projectId] = v
                v.requires.forEach { if (it !in seen) queue.addLast(it) }
            }
        }
        val skipped = ArrayList<String>()
        if (!skipMissing) find(projects) else for (p in projects) {
            val before = LinkedHashMap(plan); val met = HashSet(seen)
            try { find(listOf(p)) } catch (_: NoVersion) { skipped += p; plan.clear(); plan.putAll(before); seen.clear(); seen.addAll(met) }
        }
        if (plan.isEmpty()) throw IllegalStateException("nothing in it has a Fabric version for $gameVersion yet")
        // 2) โหลดเฉพาะตัวที่ยังไม่มี หรือมีแต่เป็นไฟล์เวอร์ชันอื่น
        val index = ModIndex(modsDir)
        val added = ArrayList<String>()
        val upToDate = ArrayList<String>()
        for ((pid, v) in plan) {
            val name = v.file.filename
            val existing = index.fileOf(pid)
            val same = listOf(File(modsDir, name), File(modsDir, "$name.disabled")).firstOrNull { it.isFile }
            if (same != null) { index.put(pid, name); upToDate += name.removeSuffix(".jar"); continue }
            onStep("Downloading $name…")
            val tmp = download(v.file, modsDir)
            val dest = File(modsDir, name)
            if (!tmp.renameTo(dest)) { tmp.delete(); throw IllegalStateException("Couldn't save $name") }
            // ไฟล์เก่าของม็อดเดียวกันต้องออก ไม่งั้น Fabric จะเจอม็อดซ้ำแล้วเกมไม่เปิด
            if (existing != null && existing.name != name && existing.name != "$name.disabled") existing.delete()
            index.put(pid, name)
            added += name.removeSuffix(".jar")
        }
        // 3) the ones that don't go together
        runCatching { settle(modsDir, index, gameVersion, pinned?.projectId, fetch, download, onStep) }.getOrNull()?.forEach { (old, new) ->
            if (added.remove(old.removeSuffix(".jar"))) added += new.removeSuffix(".jar")
        }
        return ModInstallResult(added, upToDate, skipped)
    }
}
