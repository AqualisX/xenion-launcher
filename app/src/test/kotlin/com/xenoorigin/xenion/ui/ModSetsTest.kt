package com.xenoorigin.xenion.ui

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModSetsTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun jar(dir: File, name: String, id: String, mc: String, java: String? = null): File {
        dir.mkdirs()
        val f = File(dir, name)
        val deps = buildString { append("\"minecraft\": $mc"); if (java != null) append(", \"java\": \"$java\"") }
        ZipOutputStream(f.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("fabric.mod.json"))
            z.write("""{"schemaVersion":1,"id":"$id","version":"1","depends":{$deps}}""".toByteArray())
            z.closeEntry()
        }
        return f
    }

    @Test fun rangesFromTheFailedLaunchAreRejectedFor1_21_11() {
        // จาก log จริง: ม็อดของ 26.3 ถูกใส่ไว้ในเกม 1.21.11 ที่ใช้ Java 21
        assertEquals(false, ModCompat.allows("~26.3-", "1.21.11"))
        assertEquals(false, ModCompat.allows(">=26.1 <27", "1.21.11"))
        assertEquals(false, ModCompat.allows("26.3.x", "1.21.11"))
        assertEquals(false, ModCompat.allows(">=26.1-rc.2", "1.21.11"))
        assertEquals(false, ModCompat.allows(">=25", "21"))
        assertEquals(true, ModCompat.allows("~26.3-", "26.3"))
        assertEquals(true, ModCompat.allows("26.3.x", "26.3.1"))
        assertEquals(true, ModCompat.allows(">=26.1 <27", "26.3"))
    }

    @Test fun rangesThatFit1_21_11() {
        assertEquals(true, ModCompat.allows("~1.21.11", "1.21.11"))
        assertEquals(false, ModCompat.allows("~1.21.11", "1.22"))
        assertEquals(true, ModCompat.allows(">=1.21.9 <=1.21.11", "1.21.11"))
        assertEquals(true, ModCompat.allows("1.21.x", "1.21.11"))
        assertEquals(true, ModCompat.allows("*", "1.21.11"))
        assertEquals(true, ModCompat.allows(null, "1.21.11"))
        assertEquals(true, ModCompat.allows(JSONArray(listOf("1.21.10", "1.21.11")), "1.21.11"))
        assertEquals(false, ModCompat.allows(JSONArray(listOf("1.21.9", "1.21.10")), "1.21.11"))
        assertEquals(true, ModCompat.allows("^1.2.0", "1.9"))
        assertEquals(false, ModCompat.allows("^1.2.0", "2.0"))
        assertEquals(false, ModCompat.allows("1.21.11", "1.21.10"))
    }

    @Test fun unclearRangesNeverTurnAModOff() {
        assertNull(ModCompat.allows("banana", "1.21.11"))
        assertNull(ModCompat.allows(">=1.21", "25w14a"))
        assertEquals(true, ModCompat.allows(JSONArray(listOf("banana", "1.21.11")), "1.21.11"))
    }

    @Test fun launchTurnsOffModsForOtherVersionsAndBringsThemBackLater() {
        val dir = tmp.newFolder("mods")
        jar(dir, "sodium-26.3.jar", "sodium", "\"26.3.x\"")
        jar(dir, "fabric-api-26.3.jar", "fabric-api", "\"~26.3-\"", ">=25")
        jar(dir, "lithium-1.21.11.jar", "lithium", "\"~1.21.11\"")
        jar(dir, "mine.jar", "mine", "\"26.3.x\"")
        // ผู้เล่นปิดเองไว้: ไม่ยุ่ง
        File(dir, "mine.jar").renameTo(File(dir, "mine.jar.disabled"))

        val r = ModCompat.reconcile(dir, "1.21.11", 21)
        assertEquals(listOf("fabric-api-26.3", "sodium-26.3"), r.turnedOff)
        assertTrue(File(dir, "sodium-26.3.jar.disabled").isFile)
        assertTrue(File(dir, "lithium-1.21.11.jar").isFile)

        val back = ModCompat.reconcile(dir, "26.3", 25)
        assertEquals(listOf("fabric-api-26.3", "sodium-26.3"), back.turnedOn.sorted())
        assertEquals(listOf("lithium-1.21.11"), back.turnedOff)
        assertTrue(File(dir, "mine.jar.disabled").isFile)
    }

    @Test fun sharedFolderIsSplitAndEachVersionKeepsItsOwnMods() {
        val game = tmp.newFolder("game")
        val live = ModSets.live(game)
        jar(live, "sodium-1.21.11.jar", "sodium", "\"~1.21.11\"")
        jar(live, "sodium-26.3.jar", "sodium", "\"26.3.x\"")
        jar(live, "both.jar", "both", "\"*\"")
        File(live, ".xenion-modrinth.txt").writeText("AANobbMI sodium-26.3.jar\n")

        ModSets.migrate(game, listOf("1.21.11", "26.3"), preferred = "1.21.11")
        assertEquals("1.21.11", ModSets.owner(game))
        assertEquals(setOf("sodium-1.21.11.jar", "both.jar"), Mods.list(Mods.dir(game, "1.21.11")).map { it.file.name }.toSet())
        assertEquals(setOf("sodium-26.3.jar"), Mods.list(Mods.dir(game, "26.3")).map { it.file.name }.toSet())
        assertTrue(ModIndex(Mods.dir(game, "26.3")).isInstalled("AANobbMI"))

        // เปิดเกม 26.3: ชุดของ 26.3 เข้ามาใน mods/, ชุดของ 1.21.11 ไปพัก
        ModSets.activate(game, "26.3")
        assertEquals(setOf("sodium-26.3.jar"), Mods.list(live).map { it.file.name }.toSet())
        assertEquals(live, Mods.dir(game, "26.3"))
        assertEquals(setOf("sodium-1.21.11.jar", "both.jar"), Mods.list(Mods.dir(game, "1.21.11")).map { it.file.name }.toSet())

        ModSets.activate(game, "1.21.11")
        assertEquals(setOf("sodium-1.21.11.jar", "both.jar"), Mods.list(live).map { it.file.name }.toSet())
        assertFalse(File(ModSets.parked(game, "1.21.11"), "both.jar").exists())

        // แยกแล้วไม่แยกซ้ำ
        ModSets.migrate(game, listOf("1.21.11", "26.3"), preferred = "26.3")
        assertEquals("1.21.11", ModSets.owner(game))
    }

    @Test fun turningAModBackOnByHandStopsAutomaticChanges() {
        val dir = tmp.newFolder("m")
        jar(dir, "x.jar", "x", "\"26.3.x\"")
        ModCompat.reconcile(dir, "1.21.11", 21)
        val f = Mods.setEnabled(ModFile(File(dir, "x.jar.disabled")), true)
        assertEquals(File(dir, "x.jar"), f)
        assertFalse(File(dir, ".xenion-autooff").exists())
    }
}
