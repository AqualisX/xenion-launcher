package com.xenoorigin.xenion.ui

import java.io.File

/** Where mods and packs come from. The app uses [Modrinth]; tests play their own. */
interface Store {
    fun get(url: String): String
    /** Downloads into [dir] as "<filename>.part", checked against its SHA-512. */
    fun download(d: ModDownload, dir: File, ext: String = ".jar"): File
}

/** Puts texture packs, shaders and modpacks from Modrinth into a game. Everything here waits for the network: not for the main thread. */
class PackInstaller(private val store: Store, private val gameDir: File, private val cacheDir: File, private val gv: String, private val say: (String) -> Unit) {
    /** Installs [hit], or its version [pinned]; returns what to tell the player. */
    fun install(kind: PackKind, hit: ModHit, pinned: ModVersion? = null): String {
        val v = pinned ?: Modrinth.pick(Modrinth.parseVersions(store.get(Packs.versionsUrl(kind, hit.id, gv))))
            ?: throw IllegalStateException("${hit.title} has no version for $gv yet")
        if (!Modrinth.isSafe(v.file, kind.ext)) throw IllegalStateException("${hit.title} has a file Fenix won't download")
        if (kind == PackKind.MODPACK) return modpack(hit, v)
        // a shader without Iris shows nothing, so Iris goes in first
        if (kind == PackKind.SHADER && !irisThere()) iris()
        say("Downloading ${hit.title}…")
        val dir = File(gameDir, kind.folder)
        val tmp = store.download(v.file, dir, kind.ext)
        val dest = File(dir, v.file.filename)
        if (!tmp.renameTo(dest)) { dest.delete(); if (!tmp.renameTo(dest)) { tmp.delete(); throw IllegalStateException("Couldn't save ${v.file.filename}") } }
        // an older file of the same pack goes away
        Packs.index(dir).filter { it.value.first == hit.id && it.key != dest.name }.keys.forEach { old ->
            File(dir, old).delete()
            if (kind == PackKind.RESOURCE) Packs.setResourcePack(gameDir, old, false)
        }
        Packs.putIndex(dir, dest.name, hit.id, hit.title, hit.iconUrl)
        if (kind == PackKind.RESOURCE) Packs.setResourcePack(gameDir, dest.name, true) else Packs.setShader(gameDir, dest.name)
        return "${hit.title} is on. You'll see it next time you play."
    }

    private fun irisThere(): Boolean {
        val dir = Mods.dir(gameDir, gv)
        return ModIndex(dir).isInstalled(IRIS) || dir.list()?.any { it.startsWith("iris", ignoreCase = true) && it.endsWith(".jar") } == true
    }

    private fun iris() {
        say("Adding Iris, which draws shaders…")
        val dir = Mods.dir(gameDir, gv)
        ModInstaller.install(listOf(IRIS), gv, dir, store::get, { d, to -> store.download(d, to) }, say)
        ModIndex(dir).putMeta(IRIS, "Iris Shaders", null)
    }

    private fun modpack(hit: ModHit, v: ModVersion): String {
        val key = Packs.setKey(gv, hit.slug.ifEmpty { hit.id })
        say("Downloading ${hit.title}…")
        val tmp = store.download(v.file, File(cacheDir, "mrpack").apply { mkdirs() }, ".mrpack")
        try {
            Packs.installMrpack(tmp, gameDir, ModSets.dirFor(gameDir, key), gv, download = { urls, sha, dest ->
                var last: Exception? = null
                for (u in urls) try { Modrinth.downloadTo(u, sha, dest); return@installMrpack } catch (e: Exception) { last = e }
                throw last ?: IllegalStateException("Couldn't download ${dest.name}")
            }, onStep = say)
        } finally { tmp.delete() }
        Packs.putModpack(gameDir, Packs.Modpack(key, hit.title, hit.iconUrl, hit.id))
        ModSets.setActive(gameDir, gv, key)
        return "${hit.title} is a game of its own now. You'll find it in Games."
    }

    companion object {
        /** Iris Shaders on Modrinth (needs Sodium, which comes along). */
        const val IRIS = ModInstaller.IRIS
    }
}
