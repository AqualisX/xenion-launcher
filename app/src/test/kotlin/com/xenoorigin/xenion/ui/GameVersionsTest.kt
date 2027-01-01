package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameVersionsTest {
    @Test fun versionsOldestFirst() = assertEquals(listOf("1.21.11", "26.1.2", "26.2", "26.3", "26.4.1"), GameVersions.ALL.map { it.id })

    @Test fun oneTwentyOneElevenIsTheDefaultInItsOldFolder() {
        val v = GameVersions.DEFAULT
        assertEquals("1.21.11", v.id); assertEquals(21, v.java); assertEquals(".minecraft", v.folder); assertFalse(v.test)
    }

    @Test fun twentySixThreeNeedsJava25AndItsOwnFolder() {
        val v = GameVersions.byId("26.3")!!
        assertEquals(25, v.java); assertEquals("aqualis-26.3", v.folder); assertFalse("it is as stable as 1.21.11", v.test)
        assertEquals("Wilderness Bound", v.name)
    }

    @Test fun theTwoBetweenHaveTheirOwnFoldersToo() {
        val a = GameVersions.byId("fabric-loader-0.20.1-26.1.2")!!; val b = GameVersions.byId("26.2")!!
        assertEquals(listOf("Tiny Takeover", "aqualis-26.1.2", 25), listOf(a.name, a.folder, a.java))
        assertEquals(listOf("Chaos Cubed", "aqualis-26.2", 25), listOf(b.name, b.folder, b.java))
        assertNull("only the last fix of an update", GameVersions.byId("26.1"))
    }

    @Test fun everyVersionHasFenixClientAndAPictureOfItsOwn() {
        for (v in GameVersions.ALL) org.junit.Assert.assertNotNull(v.id, com.xenoorigin.xenion.engine.ClientMod.assetFor(v.id))
        assertEquals(GameVersions.ALL.size, GameVersions.ALL.map { it.art!!.url }.toSet().size)
    }

    @Test fun theNewestHasItsOwnFolderSoOlderWorldsStayOpenable() {
        val v = GameVersions.byId("fabric-loader-0.20.1-26.4.1")!!
        assertEquals("26.4.1", v.id); assertEquals(25, v.java); assertEquals("aqualis-26.4.1", v.folder); assertEquals("Deep Freeze", v.name)
        assertEquals("no two versions share a folder", GameVersions.ALL.size, GameVersions.ALL.map { it.folder }.toSet().size)
    }

    @Test fun allAreOfferedAndTheNewOnesAreMarkedTesting() {
        assertEquals(GameVersions.ALL, GameVersions.offered())
        assertEquals(listOf("26.1.2", "26.2", "26.4.1"), GameVersions.offered().filter { it.test }.map { it.id })
    }

    @Test fun vulkanIsForTheNewGamesOnly() {
        assertEquals(listOf("26.3", "26.4.1"), GameVersions.ALL.filter { it.vulkan }.map { it.id })
    }

    @Test fun fabricIdsFindTheirGame() {
        assertEquals("26.3", GameVersions.byId("fabric-loader-0.20.1-26.3")!!.id)
        assertEquals("1.21.11", GameVersions.byId("fabric-loader-0.18.4-1.21.11")!!.id)
        assertNull(GameVersions.byId("1.20.1")); assertNull(GameVersions.byId(null))
    }

    @Test fun dataFolders() {
        val home = File("/x/files")
        assertEquals(File(home, ".minecraft"), GameVersions.dataDir(home, GameVersions.DEFAULT))
        assertEquals(File(home, "aqualis-26.3"), GameVersions.dataDir(home, GameVersions.byId("26.3")!!))
    }

    @Test fun savedVersionIsKeptAndUnknownFallsBack() {
        assertEquals("26.3", GameVersions.pick("fabric-loader-0.20.1-26.3").id)
        assertEquals("1.21.11", GameVersions.pick(null).id)
        assertEquals("1.21.11", GameVersions.pick("1.8.9").id)
    }
}
