package com.xenoorigin.xenion.engine

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * The Aqualis title screen's background: "beach landscape panorama with shaders" by GAMING_SHORTS(RAMA),
 * CC BY 4.0 (modrinth.com/resourcepack/beach-landscape-panorama-with-shaders). The pinned file is
 * downloaded once, checked against its SHA-512, and only its six panorama pictures are kept, as a small
 * resource pack folder the Aqualis Client mod adds itself (see the mod's MenuPack). The pack also hides
 * the "Java Edition" line under the logo, where the mod draws the Aqualis name and version.
 */
object MenuBackground {
    const val URL = "https://cdn.modrinth.com/data/tA5o4tAg/versions/eZeXooPL/beach%20landscape.zip"
    const val SHA512 = "4d5bc99f7b8874a4e950a4a0a48c79f16e226e0fb3db80c55992bc49d6bed35514d4a74abb14fb3ff58227b9f8f770eb909ac2fc2aa5eeddfcde4557a38687b1"
    private const val BG = "assets/minecraft/textures/gui/title/background"
    private val FACES = (0..5).map { "$BG/panorama_$it.png" }
    private const val MAX_FACE = 8L * 1024 * 1024
    private val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    /** A 1×1 see-through PNG, used in place of the "Java Edition" picture. */
    private val CLEAR_PNG = java.util.Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNgYGBgAAAABQABeqhXUAAAAABJRU5ErkJggg==")

    fun dir(gameDir: File) = File(gameDir, "config/aqualis/menu-pack")

    fun installed(gameDir: File): Boolean {
        val d = dir(gameDir)
        return File(d, "pack.mcmeta").isFile && FACES.all { File(d, it).isFile }
    }

    /**
     * Makes sure the pack folder is there. [fetch] downloads a URL to a file. Returns false (and leaves the
     * game folder as it was) when the download fails or doesn't match; the game then shows its own background.
     */
    fun install(gameDir: File, fetch: (String) -> File, sha512: String = SHA512, now: Long = System.currentTimeMillis()): Boolean {
        if (installed(gameDir)) return true
        // a failed download isn't tried again on every Play, only once a day
        val failed = File(dir(gameDir).parentFile, "menu-pack.failed")
        val last = runCatching { failed.readText().trim().toLong() }.getOrNull()
        if (last != null && now - last in 0 until RETRY_MS) return false
        val ok = tryInstall(gameDir, fetch, sha512)
        if (ok) failed.delete() else runCatching { failed.parentFile?.mkdirs(); failed.writeText(now.toString()) }
        return ok
    }

    private const val RETRY_MS = 24L * 60 * 60 * 1000

    private fun tryInstall(gameDir: File, fetch: (String) -> File, sha512: String): Boolean {
        val zip = runCatching { fetch(URL) }.getOrNull() ?: return false
        val tmp = File(dir(gameDir).parentFile, "menu-pack.part")
        try {
            if (!zip.isFile || hash(zip) != sha512) return false
            val out = dir(gameDir)
            tmp.deleteRecursively(); tmp.mkdirs()
            var faces = 0
            ZipFile(zip).use { z ->
                for (name in FACES) {
                    val e = z.getEntry(name) ?: continue
                    if (e.isDirectory || e.size > MAX_FACE) continue
                    val bytes = z.getInputStream(e).use { com.xenoorigin.xenion.core.Streams.readUpTo(it, MAX_FACE.toInt() + 1) }
                    if (bytes.size > MAX_FACE || bytes.size < PNG.size || !bytes.copyOf(PNG.size).contentEquals(PNG)) continue
                    File(tmp, name).apply { parentFile?.mkdirs() }.writeBytes(bytes)
                    faces++
                }
            }
            if (faces != FACES.size) return false
            File(tmp, "assets/minecraft/textures/gui/title/edition.png").writeBytes(CLEAR_PNG)
            File(tmp, "pack.mcmeta").writeText(
                """{"pack":{"pack_format":75,"description":"Aqualis title screen. Background: GAMING_SHORTS(RAMA), CC BY 4.0"}}""")
            out.deleteRecursively()
            return tmp.renameTo(out)
        } catch (t: Throwable) {
            return false
        } finally {
            tmp.deleteRecursively() // gone after a successful rename; leftovers after a failure
        }
    }

    private fun hash(f: File): String {
        val md = MessageDigest.getInstance("SHA-512")
        f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
