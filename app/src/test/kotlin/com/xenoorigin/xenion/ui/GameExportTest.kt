package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipFile

class GameExportTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun write(root: File, path: String, text: String = "x") = File(root, path).apply { parentFile.mkdirs(); writeText(text) }

    private fun names(zip: File) = ZipFile(zip).use { z -> z.entries().toList().filter { !it.isDirectory }.map { it.name }.toSet() }

    private fun game(): File = tmp.newFolder("game").also { g ->
        write(g, "mods/a.jar"); write(g, "mods/xenion-client.jar"); write(g, "mods/.xenion-owner", "1.21.11"); write(g, "mods/notes.txt")
        write(g, "config/a.json"); write(g, "resourcepacks/p.zip"); write(g, "shaderpacks/s.zip")
        write(g, "saves/Home/level.dat"); write(g, "saves/Home/region/r.0.0.mca"); write(g, "saves/Other/level.dat")
        write(g, "options.txt"); write(g, "xenion-mods/26.3/b.jar"); write(g, "logs/latest.log")
    }

    @Test fun listsWorldsWithTheirSize() {
        val g = game()
        val w = GameExport.worlds(g)
        assertEquals(listOf("Home", "Other"), w.map { it.name })
        assertEquals(2L, w.first { it.name == "Home" }.bytes)
        assertEquals(emptyList<GameExport.World>(), GameExport.worlds(tmp.newFolder("none")))
    }

    @Test fun zipsModsSettingsAndOnlyTheChosenWorlds() {
        val g = game()
        val out = File(tmp.root, "out.zip")
        GameExport.export(g, File(g, "mods"), "1.21.11", setOf("Home"), out.outputStream())
        val n = names(out)
        assertTrue(n.contains(".minecraft/mods/a.jar"))
        assertTrue(n.contains(".minecraft/config/a.json"))
        assertTrue(n.contains(".minecraft/resourcepacks/p.zip"))
        assertTrue(n.contains(".minecraft/shaderpacks/s.zip"))
        assertTrue(n.contains(".minecraft/saves/Home/level.dat"))
        assertTrue(n.contains(".minecraft/saves/Home/region/r.0.0.mca"))
        assertFalse(n.any { it.contains("saves/Other") })
        assertFalse(n.any { it.endsWith("xenion-client.jar") })
        assertFalse(n.any { it.endsWith("notes.txt") || it.endsWith(".xenion-owner") })
        assertFalse(n.any { it.endsWith("options.txt") || it.contains("logs/") || it.contains("xenion-mods") })
    }

    @Test fun theZipImportsBackAsTheSameVersion() {
        val g = game()
        val out = File(tmp.root, "out.zip")
        GameExport.export(g, File(g, "mods"), "1.21.11", emptySet(), out.outputStream())
        assertEquals(GameImport.ZipKind.GAME, GameImport.zipKind(out))
        val dest = tmp.newFolder("back")
        GameImport.unzip(out, dest)
        val root = GameImport.findGameRoot(FileSource(dest))!!
        assertEquals("1.21.11", GameImport.versionFromInstalls(root, listOf("1.21.11", "26.3")))
        assertFalse(names(out).any { it.contains("saves/") })
    }

    @Test fun anEmptyGameStillCarriesItsVersion() {
        val g = tmp.newFolder("bare")
        val out = File(tmp.root, "bare.zip")
        GameExport.export(g, File(g, "mods"), "26.3", emptySet(), out.outputStream())
        val dest = tmp.newFolder("bareback")
        GameImport.unzip(out, dest)
        assertEquals("26.3", GameImport.versionFromInstalls(GameImport.findGameRoot(FileSource(dest))!!, listOf("1.21.11", "26.3")))
    }
}
