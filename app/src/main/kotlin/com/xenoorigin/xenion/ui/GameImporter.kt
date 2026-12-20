package com.xenoorigin.xenion.ui

import android.app.Application
import java.io.File

/**
 * Brings a game from another launcher in as its own mod set: a folder, a .zip of one, or a Modrinth .mrpack.
 * Runs on a background thread; [post] shows progress, [onSettings] gets settings found in an Aqualis export.
 */
internal class GameImporter(
    private val app: Application,
    private val gameHome: File,
    private val offered: List<GameVersion>,
    private val mainFabric: (GameVersion) -> String?,
    private val post: (String) -> Unit,
    private val onSettings: (GameVersion, Map<String, ByteArray>) -> Unit,
) {
    /** Imports a picked folder ([tree] = true) or a .zip / .mrpack file as its own mod set. Background thread. */
    fun run(uri: android.net.Uri, tree: Boolean): Pair<GameVersion, String> {
        val cr = app.contentResolver
        val stage = File(app.cacheDir, "import").apply { deleteRecursively(); mkdirs() }
        try {
            val supported = offered.map { it.id }
            val src: ImportSource
            val name: String
            if (tree) {
                src = SafSource.root(cr, uri); name = src.name
            } else {
                val display = cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "game.zip"
                name = display.substringBeforeLast('.')
                val file = File(stage, "picked.zip")
                post("Copying ${display}…")
                (cr.openInputStream(uri) ?: throw GameImport.ImportError("Couldn't open $display")).use { i -> file.outputStream().use { o -> i.copyTo(o) } }
                val kind = runCatching { GameImport.zipKind(file) }.getOrElse { throw GameImport.ImportError("$display isn't a .zip or .mrpack Aqualis can read.") }
                when (kind) {
                    GameImport.ZipKind.CURSEFORGE -> throw GameImport.ImportError("That's a CurseForge pack, which Aqualis can't install. Pick the game folder, or a Modrinth .mrpack.")
                    GameImport.ZipKind.MRPACK -> return importMrpack(file, supported)
                    GameImport.ZipKind.GAME -> {}
                }
                post("Unpacking ${display}…")
                GameImport.unzip(file, File(stage, "unzipped"))
                file.delete()
                src = FileSource(File(stage, "unzipped"))
            }
            val root = GameImport.findGameRoot(src) ?: throw GameImport.ImportError("Couldn't find a Minecraft game in there. Pick the folder that has mods or saves inside.")
            post("Reading mods…")
            val staged = File(stage, "mods")
            val modCount = GameImport.stageMods(root, staged)
            val gv = GameImport.versionFromInstalls(root, supported)
                ?: GameImport.versionFromMods(staged.listFiles()?.toList().orEmpty(), supported)
                ?: throw GameImport.ImportError("That game isn't Minecraft ${supported.joinToString(" or ")} with Fabric, so Aqualis can't play it.")
            val game = offered.first { it.id == gv }
            if (mainFabric(game) == null) throw GameImport.ImportError("Install Fabric $gv first (Versions page), then import again.")
            val dir = GameVersions.dataDir(gameHome, game)
            val key = freeKey(dir, gv, "import-$name")
            val modsDir = ModSets.dirFor(dir, key)
            try {
                modsDir.mkdirs()
                staged.listFiles()?.forEach { j -> if (!j.renameTo(File(modsDir, j.name))) { j.copyTo(File(modsDir, j.name), true); j.delete() } }
                val total = GameImport.countFiles(root)
                val copied = GameImport.copyGame(root, dir) { n -> if (n % 20 == 0 || n == total) post("Importing $n of $total") }
                val title = name.take(40).ifBlank { "Imported game" }
                Packs.putModpack(dir, Packs.Modpack(key, title, null, "import"))
                ModSets.setActive(dir, gv, key)
                // settings from an Aqualis export wait for the player to choose which to use
                val bundle = SettingsBundle.read(root)
                if (bundle.isNotEmpty()) onSettings(game, bundle)
                val w = copied.worlds.size
                return game to "$title is in as its own mod set for $gv: $modCount mod${if (modCount == 1) "" else "s"}" +
                    (if (w > 0) ", $w world${if (w == 1) "" else "s"}" else "") + ". Change it any time from the Mods page."
            } catch (e: Exception) {
                ModSets.parked(dir, key).deleteRecursively()
                throw e
            }
        } finally { stage.deleteRecursively() }
    }

    /** A local .mrpack: every file is downloaded from Modrinth and must match its SHA-512, or nothing is switched on. */
    private fun importMrpack(file: File, supported: List<String>): Pair<GameVersion, String> {
        val idx = java.util.zip.ZipFile(file).use { z ->
            val e = z.getEntry("modrinth.index.json")
            if (e.size > 8_000_000) throw GameImport.ImportError("The modpack index is too big")
            Packs.parseIndex(z.getInputStream(e).bufferedReader().use { it.readText() })
        }
        val gv = idx.minecraft?.takeIf { it in supported } ?: throw GameImport.ImportError("This modpack is for Minecraft ${idx.minecraft ?: "an unknown version"}; Aqualis plays ${supported.joinToString(" or ")}.")
        val game = offered.first { it.id == gv }
        if (mainFabric(game) == null) throw GameImport.ImportError("Install Fabric $gv first (Versions page), then import again.")
        val dir = GameVersions.dataDir(gameHome, game)
        val title = idx.name.take(40).ifBlank { "Modpack" }
        val key = freeKey(dir, gv, title)
        try {
            Packs.installMrpack(file, dir, ModSets.dirFor(dir, key), gv, download = { urls, sha, dest ->
                var last: Exception? = null
                for (u in urls) { try { Modrinth.downloadTo(u, sha, dest); return@installMrpack } catch (e: Exception) { last = e } }
                throw last ?: IllegalStateException("Couldn't download ${dest.name}")
            }, onStep = { post(it) })
        } catch (e: Exception) {
            ModSets.parked(dir, key).deleteRecursively()
            throw GameImport.ImportError("The modpack didn't install, so nothing changed: ${e.message}")
        }
        Packs.putModpack(dir, Packs.Modpack(key, title, null, "import"))
        ModSets.setActive(dir, gv, key)
        return game to "$title is installed as its own mod set for $gv. Change it any time from the Mods page."
    }

    /** A mod set key for [name] that no set in [dir] uses yet. */
    private fun freeKey(dir: File, gv: String, name: String): String {
        val used = Packs.modpacks(dir).map { it.key }.toSet()
        val n = name.take(40) // room for "-2", "-3"… within the key's length limit
        val base = Packs.setKey(gv, n)
        var k = base; var i = 2
        while (k in used || ModSets.parked(dir, k).exists()) k = Packs.setKey(gv, "$n-${i++}")
        return k
    }
}
