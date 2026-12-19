package com.xenoorigin.xenion.mods

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Looks inside a mod .jar for signs of known malware, without running it.
 *
 * It reads the text each .class file carries (class, method and field names, and string
 * constants), including jars packed inside the mod, and checks it against:
 *  - the published signs of the 2023 "fractureiser" malware
 *    (github.com/fractureiser-investigation/fractureiser, docs/tech.md),
 *  - common ways stealers grab Discord tokens, browser passwords and other launchers' accounts,
 *  - code that starts programs or loads code from the internet (flagged, not blocked).
 *
 * A clean result means none of these were found; it does not prove a mod is safe.
 */
object ModScan {
    enum class Level { CLEAN, SUSPICIOUS, DANGEROUS }

    data class Finding(val level: Level, val what: String, val where: String)

    data class Report(val findings: List<Finding>) {
        val level: Level get() = findings.maxOfOrNull { it.level } ?: Level.CLEAN
    }

    private const val MAX_DEPTH = 2
    private const val MAX_NESTED = 64L shl 20
    private const val MAX_CLASS = 8L shl 20

    /** Strings that only malware carries (fractureiser stages 0–3 and its servers). */
    private val MALWARE = listOf(
        "dev/neko/nekoclient", "dev/neko/e/e/e", "dev/neko/nekoinjector",
        "_d1385bd3c36f464882460aa4f0484c53", "_f7dba6a3a72049a78a308a774a847180", "_1685f49242dd46ef9c553d8af1a4e0bb",
        "VMEscape", "CryptocurrencyClipboardLogger", "AutoRunPersistence", "MalwareClientConnectionHandler",
        "neko.run", "libWebGL64.jar", "microsoft-vm-core", "vmd-gnu", "MicrosoftEdgeUpdateTaskMachineVM",
        "retrieveMSACredentials",
        "85.217.144.130", "107.189.3.101", "95.214.27.172",
        "files-8ie.pages.dev", "skyrage.de",
    )

    /** Places stealers read: Discord tokens, saved browser passwords, other launchers' accounts. */
    private val STEALER = listOf(
        "Local Storage/leveldb", "Local Storage\\leveldb", "Login Data", "Local State",
        "launcher_accounts.json", "launcher_accounts_microsoft_store.json", "microsoft_accounts.json",
        ".lunarclient/settings/game/accounts.json", ".feather/accounts.json",
    )

    /** The text in one .class file's constant pool (UTF-8 entries, in order). */
    fun classStrings(bytes: ByteArray): List<String> = runCatching {
        val d = DataInputStream(ByteArrayInputStream(bytes))
        if (d.readInt() != 0xCAFEBABE.toInt()) return@runCatching emptyList()
        d.readUnsignedShort(); d.readUnsignedShort()
        val count = d.readUnsignedShort()
        val out = ArrayList<String>()
        var i = 1
        while (i < count) {
            when (d.readUnsignedByte()) {
                1 -> out += d.readUTF()
                3, 4, 9, 10, 11, 12, 17, 18 -> d.skipBytes(4)
                5, 6 -> { d.skipBytes(8); i++ }
                7, 8, 16, 19, 20 -> d.skipBytes(2)
                15 -> d.skipBytes(3)
                else -> break
            }
            i++
        }
        out
    }.getOrDefault(emptyList())

    /** What one class's strings say about it, worst first. */
    fun judge(strings: List<String>, where: String): List<Finding> {
        val found = ArrayList<Finding>()
        fun has(s: String) = strings.any { it.contains(s) }
        MALWARE.firstOrNull { has(it) }?.let { found += Finding(Level.DANGEROUS, "Matches known malware (fractureiser): $it", where) }
        STEALER.firstOrNull { has(it) }?.let { found += Finding(Level.DANGEROUS, "Reads where passwords or account logins are kept: $it", where) }
        val webhook = has("discord.com/api/webhooks") || has("discordapp.com/api/webhooks")
        if (webhook) found += Finding(Level.SUSPICIOUS, "Sends data to a Discord webhook", where)
        if (has("java/lang/ProcessBuilder") || (has("java/lang/Runtime") && strings.contains("exec")))
            found += Finding(Level.SUSPICIOUS, "Can start other programs", where)
        if (has("java/net/URLClassLoader") && strings.any { it.startsWith("http://") || it.startsWith("https://") })
            found += Finding(Level.SUSPICIOUS, "Loads code from the internet", where)
        if (strings.contains("defineClass") && has("java/util/Base64"))
            found += Finding(Level.SUSPICIOUS, "Builds hidden code at run time", where)
        return found
    }

    fun scan(bytes: ByteArray): Report = scan(ByteArrayInputStream(bytes), "")

    fun scan(file: File): Report = file.inputStream().buffered().use { scan(it, "") }

    private fun scan(input: InputStream, where: String): Report {
        val found = ArrayList<Finding>()
        val entries = runCatching { walk(ZipInputStream(input), where, 0, found) }.getOrDefault(-1)
        if (entries <= 0) found += Finding(Level.SUSPICIOUS, "Couldn't read the file as a mod", "mod")
        return Report(found.distinctBy { it.what + it.where })
    }

    /** Checks every entry; returns how many entries the zip had. */
    private fun walk(z: ZipInputStream, where: String, depth: Int, found: MutableList<Finding>): Int {
        var entries = 0
        while (true) {
            val e = z.nextEntry ?: break
            entries++
            if (e.isDirectory) continue
            val path = if (where.isEmpty()) e.name else "$where!/${e.name}"
            // a file or folder name alone can give it away (e.g. dev/neko/nekoclient/…)
            judge(listOf(e.name), path).filter { it.level == Level.DANGEROUS }.let { found += it }
            when {
                e.name.endsWith(".class") -> found += judge(classStrings(readCapped(z, MAX_CLASS) ?: continue), path)
                e.name.endsWith(".jar") && depth < MAX_DEPTH ->
                    readCapped(z, MAX_NESTED)?.let { runCatching { walk(ZipInputStream(ByteArrayInputStream(it)), path, depth + 1, found) } }
            }
        }
        return entries
    }

    private fun readCapped(input: InputStream, max: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(1 shl 16)
        var total = 0L
        while (true) {
            val n = input.read(buf); if (n < 0) break
            total += n; if (total > max) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** Jars published as infected (fractureiser investigation, docs/tech.md). */
    private val BAD_SHA1 = setOf(
        "33677ca0e4c565b1f34baa74a79c09a3b690bf41", "2db855a7f40c015f8c9ca7cbab69e1f1aafa210b",
        "284a4449e58868036b2bafdfb5a210fd0480ef4a", "0c6576bdc6d1b92d581c18f3a150905ad97fa080",
        "c55c3e9d6a4355f36b0710ab189d5131a290df26", "32536577d5bb074abd493ad98dc12ccc86f30172",
        "a4b6385d1140c111549d95eab25cb51922eefba2",
        "dc43c4685c3f47808ac207d1667cc1eb915b2d82", "52d08736543a240b0cbbbf2da03691ae525bb119",
        "6ec85c8112c25abe4a71998eb32480d266408863", "c2d0c87a1fe99e3c44a52c48d8bcf65a67b3e9a5",
        "e299bf5a025f5c3fff45d017c3c2f467fa599915",
    )
    private val BAD_SHA256 = setOf("1d1aaccdc13244e980c0c024610ecc77ea2674a33a52129edf1bb4ce3b2cc2fc")

    fun byHash(sha1: String, sha256: String): Report? =
        if (sha1.lowercase() in BAD_SHA1 || sha256.lowercase() in BAD_SHA256)
            Report(listOf(Finding(Level.DANGEROUS, "This exact file is a published malware sample", "file")))
        else null
}
