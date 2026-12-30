package com.xenoorigin.xenion.quick

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

class PlacesTest {
    private fun dir(): File = Files.createTempDirectory("places").toFile()

    private fun world(game: File, folder: String, name: String?, lastPlayed: Long, version: String) {
        val data = linkedMapOf<String, Tag>("LastPlayed" to Tag.TLong(lastPlayed), "Version" to Tag.Compound(linkedMapOf("Name" to Tag.Str(version))))
        if (name != null) data["LevelName"] = Tag.Str(name)
        val raw = Nbt.write(Tag.Compound(linkedMapOf("Data" to Tag.Compound(data))))
        val gz = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(raw) } }.toByteArray()
        File(game, "saves/$folder").mkdirs()
        File(game, "saves/$folder/level.dat").writeBytes(gz)
    }

    @Test fun lists_worlds_newest_first() {
        val g = dir()
        world(g, "old", "Old Times", 1_000, "1.21.10")
        world(g, "My World", "My World", 5_000, "1.21.11")
        world(g, "noname", null, 3_000, "1.21.11")
        File(g, "saves/empty").mkdirs()
        File(g, "saves/broken").mkdirs(); File(g, "saves/broken/level.dat").writeBytes(byteArrayOf(1, 2, 3))
        assertEquals(listOf(
            WorldEntry("My World", "My World", 5_000, "1.21.11"),
            WorldEntry("noname", "noname", 3_000, "1.21.11"),
            WorldEntry("old", "Old Times", 1_000, "1.21.10"),
        ), Worlds.list(g))
    }

    @Test fun a_world_says_how_it_is_played() {
        fun with(vararg more: Pair<String, Tag>): String? {
            val g = dir(); File(g, "saves/w").mkdirs()
            File(g, "saves/w/level.dat").writeBytes(Nbt.write(Tag.Compound(linkedMapOf("Data" to Tag.Compound(linkedMapOf(*more))))))
            return Worlds.list(g).single().mode
        }
        assertEquals(null, with())
        assertEquals("Survival", with("GameType" to Tag.TInt(0)))
        assertEquals("Creative", with("GameType" to Tag.TInt(1), "hardcore" to Tag.TByte(0)))
        assertEquals("Hardcore", with("GameType" to Tag.TInt(0), "hardcore" to Tag.TByte(1)))
        // where the newest versions keep it
        assertEquals("Hardcore", with("GameType" to Tag.TInt(0), "difficulty_settings" to Tag.Compound(linkedMapOf("hardcore" to Tag.TByte(1)))))
        assertEquals("a number no version uses", null, with("GameType" to Tag.TInt(9)))
    }

    @Test fun no_saves_folder_is_no_worlds() {
        assertEquals(emptyList<WorldEntry>(), Worlds.list(dir()))
    }

    @Test fun missing_server_list_is_empty_and_add_creates_it() {
        val g = dir()
        assertEquals(ServerRead.Ok(emptyList()), ServerList.read(g))
        assertEquals(AddResult.ADDED, ServerList.add(g, "Home", "10.0.0.5"))
        assertEquals(ServerRead.Ok(listOf(ServerEntry("Home", "10.0.0.5"))), ServerList.read(g))
        assertFalse(File(g, "servers.dat.tmp").exists())
    }

    private fun entry(name: String, ip: String, hidden: Int? = null) = Tag.Compound(linkedMapOf<String, Tag>("name" to Tag.Str(name), "ip" to Tag.Str(ip)).also {
        if (hidden != null) it["hidden"] = Tag.TByte(hidden.toByte())
    })

    @Test fun hidden_servers_are_skipped_and_order_is_kept() {
        val g = dir()
        File(g, "servers.dat").writeBytes(Nbt.write(Tag.Compound(linkedMapOf("servers" to Tag.NList(Tag.COMPOUND, listOf(
            entry("B", "b.example.org", 0), entry("Secret", "s.example.org", 1), entry("A", "a.example.org"),
        ))))))
        assertEquals(ServerRead.Ok(listOf(ServerEntry("B", "b.example.org"), ServerEntry("A", "a.example.org"))), ServerList.read(g))
    }

    @Test fun add_keeps_everything_else() {
        val g = dir()
        val first = Tag.Compound(linkedMapOf(
            "name" to Tag.Str("Old"), "ip" to Tag.Str("old.example.org"), "icon" to Tag.Str("iVBORw0KGgo="),
            "acceptTextures" to Tag.TByte(1), "acceptedCodeOfConduct" to Tag.TInt(1), "hidden" to Tag.TByte(0),
        ))
        val before = Nbt.write(Tag.Compound(linkedMapOf("servers" to Tag.NList(Tag.COMPOUND, listOf(first)), "extra" to Tag.TInt(42))))
        File(g, "servers.dat").writeBytes(before)
        assertEquals(AddResult.ADDED, ServerList.add(g, "  Home  ", "10.0.0.5:25565"))
        val after = Nbt.read(File(g, "servers.dat").readBytes())
        assertEquals(Tag.TInt(42), after.map["extra"])
        val list = after.map["servers"] as Tag.NList
        assertEquals(first, list.items[0])
        assertEquals(Tag.Str("Home"), (list.items[1] as Tag.Compound).map["name"])
        assertEquals(Tag.Str("10.0.0.5:25565"), (list.items[1] as Tag.Compound).map["ip"])
        assertEquals(2, list.items.size)
        assertArrayEquals(before, File(g, "servers.dat.bak").readBytes())
    }

    @Test fun broken_file_is_never_written() {
        val g = dir()
        val junk = byteArrayOf(10, 0, 0, 9, 0, 7, 115, 101, 114, 118, 101, 114, 115, 10, 0x7f)
        File(g, "servers.dat").writeBytes(junk)
        assertEquals(ServerRead.Broken, ServerList.read(g))
        assertEquals(AddResult.BROKEN_FILE, ServerList.add(g, "Home", "10.0.0.5"))
        assertArrayEquals(junk, File(g, "servers.dat").readBytes())
        assertFalse(File(g, "servers.dat.bak").exists())
    }

    @Test fun add_checks_name_and_address() {
        val g = dir()
        assertEquals(AddResult.BAD_NAME, ServerList.add(g, "", "10.0.0.5"))
        assertEquals(AddResult.BAD_NAME, ServerList.add(g, "   ", "10.0.0.5"))
        assertEquals(AddResult.BAD_NAME, ServerList.add(g, "x".repeat(65), "10.0.0.5"))
        assertEquals(AddResult.BAD_ADDRESS, ServerList.add(g, "Home", "a b"))
        assertEquals(AddResult.BAD_ADDRESS, ServerList.add(g, "Home", "-x.org"))
        assertFalse(File(g, "servers.dat").exists())
    }

    @Test fun a_failed_write_is_reported_not_thrown() {
        val g = File(dir(), "not-a-folder").also { it.writeText("x") }
        assertEquals(AddResult.WRITE_FAILED, ServerList.add(g, "Home", "10.0.0.5"))
    }

    @Test fun a_world_whose_level_dat_cannot_be_read_is_skipped() {
        val g = dir()
        world(g, "Good", "Good", 1, "1.21.11")
        File(g, "saves/Huge").mkdirs()
        java.io.RandomAccessFile(File(g, "saves/Huge/level.dat"), "rw").use { it.setLength(64L * 1024 * 1024) }
        assertEquals(listOf("Good"), Worlds.list(g).map { it.folder })
    }

    @Test fun worlds_carry_their_picture_and_servers_their_icon() {
        val g = dir()
        world(g, "Pic", "Pic", 2, "1.21.11")
        world(g, "NoPic", "NoPic", 1, "1.21.11")
        File(g, "saves/Pic/icon.png").writeBytes(byteArrayOf(1))
        val w = Worlds.list(g)
        assertEquals(File(g, "saves/Pic/icon.png"), w.first { it.folder == "Pic" }.icon)
        assertEquals(null, w.first { it.folder == "NoPic" }.icon)
        File(g, "servers.dat").writeBytes(Nbt.write(Tag.Compound(linkedMapOf("servers" to Tag.NList(Tag.COMPOUND, listOf(
            Tag.Compound(linkedMapOf("name" to Tag.Str("A"), "ip" to Tag.Str("a.org"), "icon" to Tag.Str("iVBORw0KGgo="))),
        ))))))
        assertEquals("iVBORw0KGgo=", ((ServerList.read(g) as ServerRead.Ok).servers[0]).icon)
    }
}
