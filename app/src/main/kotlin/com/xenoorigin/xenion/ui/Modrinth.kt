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
object Modrinth {
    const val API = "https://api.modrinth.com/v2"
    private const val CDN_HOST = "cdn.modrinth.com"
    private const val USER_AGENT = "AqualisClient/2.15.2 (Android)"

    /** ชุดเพิ่ม FPS: Fabric API + ม็อดที่ช่วยเรื่องเฟรมเรตและ RAM */
    /**
     * The FPS pack, fetched from Modrinth when the player installs it (nothing is shipped inside the app).
     * Sodium draws the world faster, Lithium speeds up game logic, FerriteCore saves memory,
     * ImmediatelyFast draws the HUD and text faster, Entity Culling and More Culling skip what can't be seen,
     * BadOptimizations trims small per-frame work, Krypton lightens networking.
     */
    val FPS_PACK = listOf(
        "fabric-api", "sodium", "lithium", "ferrite-core", "immediatelyfast",
        "entityculling", "moreculling", "badoptimizations", "krypton",
    )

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
                )
            }
    }

    private val LOADERS = setOf("fabric", "forge", "neoforge", "quilt", "liteloader", "modloader", "rift")
    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }

    fun projectUrl(id: String) = "$API/project/${enc(id)}"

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

    fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", USER_AGENT)
            c.setRequestProperty("Accept", "application/json")
            if (c.responseCode != 200) throw IllegalStateException("Modrinth answered HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** โหลดลง dir/<filename>.part แล้วตรวจ sha512 ก่อนคืนไฟล์ .part (ผู้เรียกเป็นคนย้ายเข้าที่) */
    fun download(d: ModDownload, dir: File, ext: String = ".jar"): File {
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

/** ผลการติดตั้ง: added = ลงใหม่/อัปเดต, upToDate = มีอยู่แล้ว */
data class ModInstallResult(val added: List<String>, val upToDate: List<String>)

/** วางแผน (หาเวอร์ชัน + ม็อดที่ต้องใช้ทั้งหมด) แล้วค่อยโหลด: ถ้าตัวไหนไม่มีสำหรับเวอร์ชันนี้ จะไม่ลงอะไรเลย */
object ModInstaller {
    fun install(
        projects: List<String>,
        gameVersion: String,
        modsDir: File,
        fetch: (String) -> String = Modrinth::get,
        download: (ModDownload, File) -> File = Modrinth::download,
        onStep: (String) -> Unit = {},
        /** เวอร์ชันที่ผู้ใช้เลือกเอง (ของ project นั้น); null = เลือกตัวเสถียรใหม่สุดให้ */
        pinned: ModVersion? = null,
    ): ModInstallResult {
        // 1) หาเวอร์ชันของทุกตัว รวมถึงตัวที่ต้องใช้ (required) แบบไล่ต่อกันไป
        val plan = LinkedHashMap<String, ModVersion>()
        val seen = HashSet<String>()
        val queue = ArrayDeque(projects)
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            if (!seen.add(p)) continue
            onStep("Finding $p…")
            val v = (if (pinned != null && p == pinned.projectId) pinned else Modrinth.pick(Modrinth.parseVersions(fetch(Modrinth.versionsUrl(p, gameVersion)))))
                ?: throw IllegalStateException("$p has no Fabric version for $gameVersion yet")
            if (!Modrinth.isSafe(v.file)) throw IllegalStateException("$p has a file Aqualis won't download")
            seen.add(v.projectId)
            if (plan.containsKey(v.projectId)) continue
            plan[v.projectId] = v
            v.requires.forEach { if (it !in seen) queue.addLast(it) }
        }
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
        return ModInstallResult(added, upToDate)
    }
}
