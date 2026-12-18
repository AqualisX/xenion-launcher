package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.engine.ClientMod
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Packs a game into a .zip that GameImport reads back (e.g. in Aqualis Test):
 * mods, config, resource/shader packs, the worlds the player picked, and a small
 * versions/ marker so the import knows the game version even with no mods.
 * Never included: options.txt, logs, accounts, launcher files, the Aqualis Client jar.
 */
object GameExport {
    data class World(val name: String, val bytes: Long)

    private const val ROOT = ".minecraft/"
    private val FOLDERS = listOf("config", "resourcepacks", "shaderpacks")

    fun worlds(gameDir: File): List<World> =
        File(gameDir, "saves").listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }
            ?.map { d -> World(d.name, d.walkTopDown().filter { it.isFile }.sumOf { it.length() }) }.orEmpty()

    /** Total bytes [export] will write before compression, for a progress bar. */
    fun size(gameDir: File, modsDir: File, worlds: Set<String>): Long =
        files(gameDir, modsDir, worlds).sumOf { it.first.length() }

    fun export(
        gameDir: File, modsDir: File, gv: String, worlds: Set<String>, out: OutputStream,
        settings: Map<String, ByteArray> = emptyMap(), onBytes: (Long) -> Unit = {},
    ) {
        var done = 0L
        ZipOutputStream(out.buffered()).use { z ->
            val id = "fabric-loader-aqualis-$gv"
            val marker = JSONObject().put("id", id).put("inheritsFrom", gv)
                .put("mainClass", "net.fabricmc.loader.impl.launch.knot.KnotClient").toString()
            z.putNextEntry(ZipEntry("${ROOT}versions/$id/$id.json")); z.write(marker.toByteArray()); z.closeEntry()
            for ((path, bytes) in settings) {
                z.putNextEntry(ZipEntry("$ROOT${SettingsBundle.FOLDER}/$path")); z.write(bytes); z.closeEntry()
            }
            for ((f, path) in files(gameDir, modsDir, worlds)) {
                z.putNextEntry(ZipEntry(ROOT + path).apply { time = f.lastModified() })
                f.inputStream().use { i ->
                    val buf = ByteArray(64 * 1024)
                    while (true) { val n = i.read(buf); if (n < 0) break; z.write(buf, 0, n); done += n; onBytes(done) }
                }
                z.closeEntry()
            }
        }
    }

    private fun files(gameDir: File, modsDir: File, worlds: Set<String>): List<Pair<File, String>> {
        val out = mutableListOf<Pair<File, String>>()
        modsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".jar") && it.name != ClientMod.FILE }
            ?.sortedBy { it.name }?.forEach { out += it to "mods/${it.name}" }
        fun tree(dir: File, prefix: String) {
            dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") }.forEach {
                out += it to prefix + it.relativeTo(dir).invariantSeparatorsPath
            }
        }
        for (name in FOLDERS) File(gameDir, name).takeIf { it.isDirectory }?.let { tree(it, "$name/") }
        // Aqualis Client settings travel only in aqualis-settings/, when the player picks them
        out.removeAll { (_, path) -> SettingsBundle.CLIENT_FILES.any { path == "config/$it" } }
        val saves = File(gameDir, "saves")
        for (w in worlds.sorted()) {
            val d = File(saves, w)
            if (w.contains('/') || w.contains('\\') || w == ".." || !d.isDirectory) continue
            tree(d, "saves/$w/")
        }
        return out
    }
}
