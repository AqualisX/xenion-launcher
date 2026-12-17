package com.xenoorigin.xenion.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** State for the Texture packs / Shaders / Modpacks pages (lives in [LauncherViewModel]). */
class PacksModel(
    private val scope: CoroutineScope,
    private val dataDir: () -> File,
    private val cacheDir: File,
    private val gameVersion: () -> String?,
    private val onModsChanged: () -> Unit,
) {
    var query by mutableStateOf("")
    var hits by mutableStateOf<List<ModHit>>(emptyList())
        private set
    /** Which kind [hits] belong to. */
    var hitsKind by mutableStateOf<PackKind?>(null)
        private set
    var searching by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Project id (or "iris") being installed; null = idle. */
    var busy by mutableStateOf<String?>(null)
        private set
    var status by mutableStateOf("")
    /** Goes up whenever files change, so lists reload. */
    var rev by mutableStateOf(0)
        internal set
    private var searchJob: Job? = null

    fun folder(kind: PackKind) = File(dataDir(), kind.folder)

    fun search(kind: PackKind, debounce: Boolean = false) {
        val gv = gameVersion() ?: return
        val q = query
        searchJob?.cancel()
        searchJob = scope.launch {
            if (debounce) delay(400)
            searching = true; error = null
            val r = withContext(Dispatchers.IO) { runCatching { Modrinth.parseSearch(Modrinth.get(Packs.searchUrl(kind, q, gv))) } }
            searching = false
            r.onSuccess { hits = it; hitsKind = kind }.onFailure { error = "Couldn't reach Modrinth. Check your internet and try again." }
        }
    }

    fun changed() { rev++ }

    fun isInstalled(kind: PackKind, projectId: String): Boolean {
        rev.let { }
        return if (kind == PackKind.MODPACK) Packs.modpacks(dataDir()).any { it.projectId == projectId }
        else folder(kind).let { dir -> Packs.index(dir).any { it.value.first == projectId && File(dir, it.key).exists() } }
    }

    // ---------------------------------------------------------------- shaders need Iris

    fun irisInstalled(): Boolean {
        rev.let { }
        val gv = gameVersion() ?: return false
        val dir = Mods.dir(dataDir(), gv)
        if (ModIndex(dir).isInstalled(IRIS)) return true
        return dir.listFiles()?.any { it.name.startsWith("iris", ignoreCase = true) && it.name.endsWith(".jar") } == true
    }

    fun installIris() {
        val gv = gameVersion() ?: return
        if (busy != null) return
        busy = "iris"; status = "Getting Iris…"
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = Mods.dir(dataDir(), gv)
                    ModInstaller.install(listOf(IRIS), gv, dir, onStep = { s -> scope.launch { status = s } })
                        .also { ModIndex(dir).putMeta(IRIS, "Iris Shaders", null) }
                }
            }
            busy = null; rev++; onModsChanged()
            status = r.fold({ "Iris is ready. Pick a shader below." }, { "Couldn't install Iris: ${it.message ?: "network error"}" })
        }
    }

    // ---------------------------------------------------------------- install from Modrinth

    fun install(kind: PackKind, hit: ModHit) {
        val gv = gameVersion() ?: return
        if (busy != null) return
        busy = hit.id; status = "Getting ${hit.title}…"
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val v = Modrinth.pick(Modrinth.parseVersions(Modrinth.get(Packs.versionsUrl(kind, hit.id, gv))))
                        ?: throw IllegalStateException("${hit.title} has no version for $gv yet")
                    if (!Modrinth.isSafe(v.file, kind.ext)) throw IllegalStateException("${hit.title} has a file Aqualis won't download")
                    when (kind) {
                        PackKind.MODPACK -> installModpack(hit, v, gv)
                        else -> {
                            val dir = folder(kind)
                            scope.launch { status = "Downloading ${v.file.filename}…" }
                            val tmp = Modrinth.download(v.file, dir, kind.ext)
                            val dest = File(dir, v.file.filename)
                            if (!tmp.renameTo(dest)) { dest.delete(); if (!tmp.renameTo(dest)) { tmp.delete(); throw IllegalStateException("Couldn't save ${v.file.filename}") } }
                            // an older file of the same pack goes away
                            Packs.index(dir).filter { it.value.first == hit.id && it.key != dest.name }.keys.forEach { old ->
                                File(dir, old).delete()
                                if (kind == PackKind.RESOURCE) Packs.setResourcePack(dataDir(), old, false)
                            }
                            Packs.putIndex(dir, dest.name, hit.id, hit.title, hit.iconUrl)
                            when (kind) {
                                PackKind.RESOURCE -> Packs.setResourcePack(dataDir(), dest.name, true)
                                PackKind.SHADER -> Packs.setShader(dataDir(), dest.name)
                                else -> {}
                            }
                            when (kind) {
                                PackKind.RESOURCE -> "${hit.title} is on. It shows next time you play."
                                else -> "${hit.title} is picked." + if (irisInstalledNow(gv)) "" else " Install Iris to see it."
                            }
                        }
                    }
                }
            }
            busy = null; rev++
            if (kind == PackKind.MODPACK) onModsChanged()
            status = r.fold({ it }, { "Couldn't install ${hit.title}: ${it.message ?: "network error"}" })
        }
    }

    private fun irisInstalledNow(gv: String): Boolean {
        val dir = Mods.dir(dataDir(), gv)
        return ModIndex(dir).isInstalled(IRIS) || dir.listFiles()?.any { it.name.startsWith("iris", true) && it.name.endsWith(".jar") } == true
    }

    private fun installModpack(hit: ModHit, v: ModVersion, gv: String): String {
        val key = Packs.setKey(gv, hit.slug.ifEmpty { hit.id })
        val cache = File(cacheDir, "mrpack").apply { mkdirs() }
        scope.launch { status = "Downloading ${hit.title}…" }
        val tmp = Modrinth.download(v.file, cache, ".mrpack")
        try {
            val dir = ModSets.dirFor(dataDir(), key)
            Packs.installMrpack(tmp, dataDir(), dir, gv, download = { urls, sha, dest ->
                var last: Exception? = null
                for (u in urls) {
                    try { Modrinth.downloadTo(u, sha, dest); return@installMrpack } catch (e: Exception) { last = e }
                }
                throw last ?: IllegalStateException("Couldn't download ${dest.name}")
            }, onStep = { s -> scope.launch { status = s } })
        } finally { tmp.delete() }
        Packs.putModpack(dataDir(), Packs.Modpack(key, hit.title, hit.iconUrl, hit.id))
        ModSets.setActive(dataDir(), gv, key)
        return "${hit.title} is installed and picked. Your own mods are kept: pick \"My mods\" to go back."
    }

    // ---------------------------------------------------------------- what's in the game folder

    fun list(kind: PackKind): List<PackItem> = Packs.list(dataDir(), kind)

    fun toggleResource(item: PackItem, on: Boolean) = io { Packs.setResourcePack(dataDir(), item.file, on) }

    fun pickShader(file: String?) = io { Packs.setShader(dataDir(), file) }

    fun remove(item: PackItem) = io {
        File(folder(item.kind), item.file).deleteRecursively()
        when (item.kind) {
            PackKind.RESOURCE -> Packs.setResourcePack(dataDir(), item.file, false)
            PackKind.SHADER -> if (Packs.activeShader(dataDir()) == item.file) Packs.setShader(dataDir(), null)
            else -> {}
        }
        status = "Removed ${item.title}."
    }

    fun modpacks(): List<Packs.Modpack> { rev.let { }; return Packs.modpacks(dataDir()) }

    fun activeSet(): String? { rev.let { }; return gameVersion()?.let { ModSets.activeKey(dataDir(), it) } }

    fun useSet(key: String) {
        val gv = gameVersion() ?: return
        io(after = onModsChanged) { ModSets.setActive(dataDir(), gv, key) }
    }

    fun removeModpack(p: Packs.Modpack) {
        val gv = gameVersion() ?: return
        if (busy != null) return
        busy = p.key
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { Packs.removeModpack(dataDir(), gv, p.key) } }
            busy = null; rev++; onModsChanged()
            status = "Removed ${p.title}."
        }
    }

    private fun io(after: () -> Unit = {}, block: () -> Unit) {
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching(block) }
            r.onFailure { status = "Couldn't save that: ${it.message ?: "file error"}" }
            rev++
            after()
        }
    }

    companion object {
        /** Iris Shaders on Modrinth (needs Sodium, which the installer adds). */
        const val IRIS = "YL57xq9U"
    }
}
