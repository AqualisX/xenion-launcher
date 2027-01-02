package com.xenoorigin.xenion.quick

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Copying a world, keeping it as a .zip, and bringing one in: always whole, never over another, never outside saves/. */
class WorldFilesTest {
    @get:Rule val tmp = TemporaryFolder()
    private val game by lazy { tmp.newFolder("game") }

    private fun level(name: String, more: Map<String, Tag> = emptyMap()) = ByteArrayOutputStream().also { o ->
        GZIPOutputStream(o).use { it.write(Nbt.write(Tag.Compound(linkedMapOf("Data" to Tag.Compound(linkedMapOf<String, Tag>("LevelName" to Tag.Str(name), "LastPlayed" to Tag.TLong(7)).also { m -> m.putAll(more) }))))) }
    }.toByteArray()

    private fun world(folder: String, name: String = folder) = File(game, "saves/$folder").also {
        File(it, "region").mkdirs(); File(it, "level.dat").writeBytes(level(name)); File(it, "region/r.0.0.mca").writeBytes(ByteArray(5000) { i -> i.toByte() }); File(it, "session.lock").writeText("x")
    }
    private fun names() = Worlds.list(game).associate { it.folder to it.name }

    @Test fun aCopyIsWholeAndHasItsOwnName() {
        world("My World", "Home")
        val how = mutableListOf<Float>()
        assertEquals("My World copy", WorldFiles.copy(game, "My World") { how += it })
        assertEquals("My World copy (2)", WorldFiles.copy(game, "My World"))
        assertEquals(mapOf("My World" to "Home", "My World copy" to "Home copy", "My World copy (2)" to "Home copy (2)"), names())
        val c = File(game, "saves/My World copy")
        assertEquals(5000L, File(c, "region/r.0.0.mca").length())
        assertFalse("nobody has the copy open", File(c, "session.lock").exists())
        assertEquals(1f, how.last(), 0f)
        assertFalse("nothing is left lying about", File(game, ".fenix-world").exists())
    }

    @Test fun outAndInAgain() {
        world("My World", "Home")
        val zip = tmp.newFile("w.zip")
        zip.outputStream().use { WorldFiles.zip(game, "My World", it) }
        ZipFile(zip).use { z -> assertEquals(setOf("My World/level.dat", "My World/region/r.0.0.mca"), z.entries().asSequence().map { it.name }.toSet()) }
        assertEquals("the first one is never written over", "My World (2)", WorldFiles.bring(zip, game, "w"))
        assertEquals(mapOf("My World" to "Home", "My World (2)" to "Home"), names())
        assertTrue(File(game, "saves/My World/region/r.0.0.mca").readBytes().contentEquals(File(game, "saves/My World (2)/region/r.0.0.mca").readBytes()))
    }

    private fun zip(vararg files: Pair<String, ByteArray>) = tmp.newFile().also { f -> ZipOutputStream(f.outputStream()).use { z -> for ((n, b) in files) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } } }

    @Test fun aZipWithoutAFolderIsNamedAfterItself() {
        assertEquals("Sky_Block", WorldFiles.bring(zip("level.dat" to level("Sky"), "region/a.mca" to ByteArray(9)), game, "Sky:Block"))
        assertEquals(mapOf("Sky_Block" to "Sky"), names())
    }

    @Test fun onlyTheWorldOfABiggerZipComesIn() {
        WorldFiles.bring(zip("readme.txt" to ByteArray(3), "maps/Castle/level.dat" to level("Castle"), "maps/Castle/icon.png" to ByteArray(4)), game, "x")
        assertEquals(listOf("icon.png", "level.dat"), File(game, "saves/Castle").list()!!.sorted())
    }

    @Test fun nothingLandsOutsideAndNothingHalfStays() {
        val bad = zip("w/level.dat" to level("W"), "w/../../../evil.txt" to ByteArray(3))
        assertThrows(WorldFiles.Problem::class.java) { WorldFiles.bring(bad, game, "x") }
        assertFalse(File(game, "evil.txt").exists()); assertFalse(File(game.parentFile, "evil.txt").exists())
        assertEquals(emptyMap<String, String>(), names())
        assertThrows(WorldFiles.Problem::class.java) { WorldFiles.bring(zip("mods/a.jar" to ByteArray(3)), game, "x") }
        assertThrows(WorldFiles.Problem::class.java) { WorldFiles.bring(tmp.newFile("no.zip").also { it.writeText("hello") }, game, "x") }
        assertThrows(WorldFiles.Problem::class.java) { WorldFiles.copy(game, "../secret") }
        assertFalse(File(game, ".fenix-world").exists())
    }

    @Test fun theDayAndHowHardItIs() {
        world("old").let { File(it, "level.dat").writeBytes(level("old", mapOf("DayTime" to Tag.TLong(24_000L * 318 + 5), "Difficulty" to Tag.TByte(2)))) }
        // as 26.1 and later keep it
        world("new").let {
            File(it, "level.dat").writeBytes(level("new", mapOf("Time" to Tag.TLong(99), "difficulty_settings" to Tag.Compound(linkedMapOf("difficulty" to Tag.Str("easy"), "hardcore" to Tag.TByte(0))))))
            File(it, "data/minecraft").mkdirs()
            File(it, "data/minecraft/world_clocks.dat").writeBytes(ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { g ->
                g.write(Nbt.write(Tag.Compound(linkedMapOf("data" to Tag.Compound(linkedMapOf("minecraft:overworld" to Tag.Compound(linkedMapOf("total_ticks" to Tag.TLong(49_000)))))))))
            } }.toByteArray())
        }
        world("plain")
        val w = Worlds.list(game).associateBy { it.folder }
        assertEquals(318L, w["old"]!!.day); assertEquals("Normal", w["old"]!!.difficulty)
        assertEquals(2L, w["new"]!!.day); assertEquals("Easy", w["new"]!!.difficulty)
        assertEquals(null, w["plain"]!!.day); assertEquals(null, w["plain"]!!.difficulty)
    }
}
