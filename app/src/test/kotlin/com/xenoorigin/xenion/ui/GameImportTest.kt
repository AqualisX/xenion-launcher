package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GameImportTest {
    @get:Rule val tmp = TemporaryFolder()
    private val supported = listOf("1.21.11", "26.3")

    private fun write(root: File, path: String, text: String = "x") = File(root, path).apply { parentFile.mkdirs(); writeText(text) }

    private fun zip(f: File, entries: Map<String, String>) = f.apply {
        ZipOutputStream(outputStream()).use { z -> entries.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
    }

    private fun modJar(f: File, mc: String) = zip(f, mapOf("fabric.mod.json" to """{"id":"m${f.nameWithoutExtension}","depends":{"minecraft":"$mc"}}"""))

    @Test fun findsTheGameInsideAnInstanceFolder() {
        val pick = tmp.newFolder("instance")
        write(pick, ".minecraft/mods/a.jar")
        assertEquals(".minecraft", GameImport.findGameRoot(FileSource(pick))?.name)
        val wrapped = tmp.newFolder("wrap")
        write(wrapped, "only/saves/World/level.dat")
        assertEquals("only", GameImport.findGameRoot(FileSource(wrapped))?.name)
        assertNull(GameImport.findGameRoot(FileSource(tmp.newFolder("empty"))))
    }

    @Test fun readsTheVersionFromAFabricInstall() {
        val g = tmp.newFolder("g")
        write(g, "versions/fabric-loader-0.17.2-1.21.11/fabric-loader-0.17.2-1.21.11.json", """{"id":"fabric-loader-0.17.2-1.21.11","inheritsFrom":"1.21.11","mainClass":"net.fabricmc.loader.impl.launch.knot.KnotClient"}""")
        write(g, "versions/1.20.1/1.20.1.json", """{"id":"1.20.1"}""")
        assertEquals("1.21.11", GameImport.versionFromInstalls(FileSource(g), supported))
        val old = tmp.newFolder("old")
        write(old, "versions/fabric-loader-0.15-1.20.1/fabric-loader-0.15-1.20.1.json", """{"id":"fabric-loader-0.15-1.20.1","inheritsFrom":"1.20.1"}""")
        assertNull(GameImport.versionFromInstalls(FileSource(old), supported))
    }

    @Test fun readsTheVersionFromTheMods() {
        val d = tmp.newFolder("mods")
        val a = modJar(File(d, "a.jar"), "~1.21.11"); val b = modJar(File(d, "b.jar"), ">=1.21")
        assertEquals("1.21.11", GameImport.versionFromMods(listOf(a, b), supported))
        val c = modJar(File(d, "c.jar"), "1.20.1")
        assertNull(GameImport.versionFromMods(listOf(a, c), supported))
    }

    @Test fun onlyJarModsComeIn() {
        val g = tmp.newFolder("g")
        write(g, "mods/sodium.jar"); write(g, "mods/readme.txt"); write(g, "mods/.hidden.jar"); write(g, "mods/sub/x.jar")
        val out = tmp.newFolder("out")
        assertEquals(1, GameImport.stageMods(FileSource(g), out))
        assertEquals(listOf("sodium.jar"), out.list()!!.toList())
    }

    @Test fun copiesSettingsAndWorldsButNotOptions() {
        val g = tmp.newFolder("g")
        write(g, "options.txt", "theirs"); write(g, "config/sodium.json", "theirs"); write(g, "config/new.json", "new")
        write(g, "resourcepacks/Faithful.zip"); write(g, "saves/Survival/level.dat", "imported")
        val game = tmp.newFolder("game")
        write(game, "options.txt", "mine"); write(game, "config/sodium.json", "mine"); write(game, "saves/Survival/level.dat", "mine")
        assertEquals(4, GameImport.countFiles(FileSource(g)))
        val r = GameImport.copyGame(FileSource(g), game)
        assertEquals("mine", File(game, "options.txt").readText())
        assertEquals("mine", File(game, "config/sodium.json").readText())
        assertEquals("new", File(game, "config/new.json").readText())
        assertTrue(File(game, "resourcepacks/Faithful.zip").isFile)
        assertEquals(listOf("Survival (2)"), r.worlds)
        assertEquals("imported", File(game, "saves/Survival (2)/level.dat").readText())
        assertEquals("mine", File(game, "saves/Survival/level.dat").readText())
    }

    @Test fun tellsZipsApart() {
        assertEquals(GameImport.ZipKind.MRPACK, GameImport.zipKind(zip(tmp.newFile("a.mrpack"), mapOf("modrinth.index.json" to "{}"))))
        assertEquals(GameImport.ZipKind.CURSEFORGE, GameImport.zipKind(zip(tmp.newFile("b.zip"), mapOf("manifest.json" to """{"minecraft":{"version":"1.21.11"}}"""))))
        assertEquals(GameImport.ZipKind.GAME, GameImport.zipKind(zip(tmp.newFile("c.zip"), mapOf(".minecraft/mods/a.jar" to "x"))))
    }

    @Test fun refusesZipPathsThatEscape() {
        val bad = zip(tmp.newFile("bad.zip"), mapOf("../evil.txt" to "x"))
        val dest = tmp.newFolder("dest")
        try { GameImport.unzip(bad, dest); fail("should refuse") } catch (e: GameImport.ImportError) {}
        assertFalse(File(dest.parentFile, "evil.txt").exists())
        val good = zip(tmp.newFile("good.zip"), mapOf(".minecraft/saves/W/level.dat" to "x"))
        GameImport.unzip(good, dest)
        assertTrue(File(dest, ".minecraft/saves/W/level.dat").isFile)
    }
}
