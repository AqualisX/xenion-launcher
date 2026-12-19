package com.xenoorigin.xenion.mods

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Checks the mods in a mod folder before the game starts:
 *  - asks Modrinth whether each file is one it hosts (by SHA-512; only the hashes are sent),
 *  - looks inside each file with [ModScan],
 *  - moves files that match known malware into xenion-mods/quarantine/.
 *
 * Results are kept in xenion-mods/.scan.tsv so only new or changed files are read again.
 * Files the player chose to keep anyway are listed in xenion-mods/.allowed.txt
 * (that never lets back a file that matched known malware).
 */
object ModGuard {
    /** Bump when ModScan's rules change, so every file is looked at again. */
    const val RULES = 1

    enum class Verdict { CLEAN, VERIFIED, ALLOWED, SUSPICIOUS, DANGEROUS }

    data class Checked(
        val file: File, val sha256: String, val sha512: String,
        val level: ModScan.Level, val projectId: String?, val note: String,
    )

    private fun base(gameDir: File) = File(gameDir, "xenion-mods").apply { mkdirs() }
    private fun cacheFile(gameDir: File) = File(base(gameDir), ".scan.tsv")
    private fun allowFile(gameDir: File) = File(base(gameDir), ".allowed.txt")
    fun quarantineDir(gameDir: File) = File(base(gameDir), "quarantine")

    private data class Row(
        val name: String, val size: Long, val mtime: Long, val sha256: String, val rules: Int,
        val level: ModScan.Level, val sha512: String, val projectId: String, val note: String,
    ) {
        fun line() = listOf(name, size, mtime, sha256, rules, level.name, sha512, projectId, note.replace('\t', ' ').replace('\n', ' ')).joinToString("\t")
    }

    private fun readCache(gameDir: File): List<Row> = runCatching {
        cacheFile(gameDir).readLines().mapNotNull { l ->
            val p = l.split('\t')
            if (p.size < 9) null else runCatching {
                Row(p[0], p[1].toLong(), p[2].toLong(), p[3], p[4].toInt(), ModScan.Level.valueOf(p[5]), p[6], p[7], p[8])
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    private fun writeCache(gameDir: File, rows: List<Row>) {
        val f = cacheFile(gameDir)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(rows.takeLast(2000).joinToString("\n") { it.line() })
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    fun isMod(f: File) = f.isFile && (f.name.endsWith(".jar") || f.name.endsWith(".jar.disabled"))

    /**
     * Checks every mod in [modsDir]. [verify] gets SHA-512 hashes and returns hash → Modrinth
     * project id for the files Modrinth hosts, or null when Modrinth can't be reached.
     */
    @Synchronized
    fun check(gameDir: File, modsDir: File, verify: (List<String>) -> Map<String, String>? = ::modrinthVerify): List<Checked> {
        val cache = readCache(gameDir).toMutableList()
        val rows = modsDir.listFiles().orEmpty().filter(::isMod).sortedBy { it.name }.map { f ->
            val quick = cache.lastOrNull { it.name == f.name && it.size == f.length() && it.mtime == f.lastModified() && it.rules == RULES }
            if (quick != null) return@map f to quick
            val (sha1, sha256, sha512) = hashes(f)
            val known = cache.lastOrNull { it.sha256 == sha256 && it.rules == RULES }
            val row = if (known != null) known.copy(name = f.name, size = f.length(), mtime = f.lastModified())
            else {
                val report = ModScan.byHash(sha1, sha256) ?: runCatching { ModScan.scan(f) }.getOrElse {
                    ModScan.Report(listOf(ModScan.Finding(ModScan.Level.SUSPICIOUS, "Couldn't read the file as a mod", "mod")))
                }
                val first = report.findings.maxByOrNull { it.level }
                Row(f.name, f.length(), f.lastModified(), sha256, RULES, report.level, sha512, "",
                    first?.let { "${it.what} (${it.where})" }.orEmpty())
            }
            f to row
        }.toMutableList()
        // ask Modrinth only about files it hasn't already confirmed
        val ask = rows.filter { it.second.projectId.isEmpty() }.map { it.second.sha512 }.distinct()
        if (ask.isNotEmpty()) verify(ask)?.let { found ->
            for (i in rows.indices) {
                val r = rows[i].second
                found[r.sha512]?.let { rows[i] = rows[i].first to r.copy(projectId = it) }
            }
        }
        val names = rows.map { it.second.sha256 }.toSet()
        writeCache(gameDir, cache.filter { it.sha256 !in names } + rows.map { it.second })
        return rows.map { (f, r) -> Checked(f, r.sha256, r.sha512, r.level, r.projectId.ifEmpty { null }, r.note) }
    }

    private fun allowed(gameDir: File): Set<String> = runCatching { allowFile(gameDir).readLines().map { it.trim() }.toSet() }.getOrDefault(emptySet())

    fun allow(gameDir: File, sha256: String) {
        if (sha256 in allowed(gameDir)) return
        allowFile(gameDir).appendText(sha256 + "\n")
    }

    fun verdictOf(gameDir: File, c: Checked, allowedSet: Set<String> = allowed(gameDir)): Verdict = when {
        c.level == ModScan.Level.DANGEROUS -> Verdict.DANGEROUS
        c.projectId != null -> Verdict.VERIFIED
        c.level == ModScan.Level.SUSPICIOUS && c.sha256 in allowedSet -> Verdict.ALLOWED
        c.level == ModScan.Level.SUSPICIOUS -> Verdict.SUSPICIOUS
        else -> Verdict.CLEAN
    }

    /** The files the player has to hear about before playing. */
    fun attention(gameDir: File, list: List<Checked>): List<Checked> {
        val ok = allowed(gameDir)
        return list.filter { verdictOf(gameDir, it, ok).let { v -> v == Verdict.DANGEROUS || v == Verdict.SUSPICIOUS } }
    }

    /** Moves one file to the quarantine folder; returns where it went, or null. */
    fun quarantine(gameDir: File, c: Checked): File? {
        if (!c.file.exists()) return null
        val dir = quarantineDir(gameDir).apply { mkdirs() }
        var dest = File(dir, c.file.name)
        var n = 2
        while (dest.exists()) dest = File(dir, "${n++}-${c.file.name}")
        return if (c.file.renameTo(dest) || runCatching { c.file.copyTo(dest); c.file.delete() }.getOrDefault(false)) dest else null
    }

    /** Moves every file that matched known malware out of the mod folder. */
    fun quarantineDangerous(gameDir: File, list: List<Checked>): List<Checked> =
        list.filter { it.level == ModScan.Level.DANGEROUS && quarantine(gameDir, it) != null }

    fun versionFilesBody(hashes: List<String>): String =
        JSONObject().put("hashes", JSONArray(hashes)).put("algorithm", "sha512").toString()

    fun parseVersionFiles(json: String): Map<String, String> = runCatching {
        val o = JSONObject(json)
        o.keys().asSequence().mapNotNull { k -> o.optJSONObject(k)?.optString("project_id")?.takeIf { it.isNotEmpty() }?.let { k to it } }.toMap()
    }.getOrDefault(emptyMap())

    /** Modrinth "get versions from hashes" (POST /v2/version_files). Null when it can't be reached. */
    fun modrinthVerify(hashes: List<String>): Map<String, String>? = runCatching {
        val c = URL("https://api.modrinth.com/v2/version_files").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            c.setRequestProperty("User-Agent", "AqualisClient (Android)")
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(versionFilesBody(hashes).toByteArray()) }
            if (c.responseCode != 200) return@runCatching null
            parseVersionFiles(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }.getOrNull()

    private fun hashes(f: File): Triple<String, String, String> {
        val a = MessageDigest.getInstance("SHA-1"); val b = MessageDigest.getInstance("SHA-256"); val c = MessageDigest.getInstance("SHA-512")
        f.inputStream().use { i -> val buf = ByteArray(1 shl 16); while (true) { val n = i.read(buf); if (n < 0) break; a.update(buf, 0, n); b.update(buf, 0, n); c.update(buf, 0, n) } }
        fun hex(x: ByteArray) = x.joinToString("") { "%02x".format(it) }
        return Triple(hex(a.digest()), hex(b.digest()), hex(c.digest()))
    }
}
