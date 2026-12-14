package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameVersionsTest {
    @Test fun twoVersionsOldestFirst() = assertEquals(listOf("1.21.11", "26.3"), GameVersions.ALL.map { it.id })

    @Test fun oneTwentyOneElevenIsTheDefaultInItsOldFolder() {
        val v = GameVersions.DEFAULT
        assertEquals("1.21.11", v.id); assertEquals(21, v.java); assertEquals(".minecraft", v.folder); assertFalse(v.test)
    }

    @Test fun twentySixThreeNeedsJava25AndItsOwnFolder() {
        val v = GameVersions.byId("26.3")!!
        assertEquals(25, v.java); assertEquals("aqualis-26.3", v.folder); assertTrue(v.test)
        assertEquals("Wilderness Bound", v.name)
    }

    @Test fun testVersionsOnlyWhenTheSwitchIsOn() {
        assertEquals(listOf("1.21.11"), GameVersions.offered(false).map { it.id })
        assertEquals(listOf("1.21.11", "26.3"), GameVersions.offered(true).map { it.id })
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

    @Test fun savedTestVersionFallsBackWhenTheSwitchIsOff() {
        assertEquals("1.21.11", GameVersions.pick("fabric-loader-0.20.1-26.3", testVersions = false).id)
        assertEquals("26.3", GameVersions.pick("fabric-loader-0.20.1-26.3", testVersions = true).id)
        assertEquals("1.21.11", GameVersions.pick(null, testVersions = true).id)
        assertEquals("1.21.11", GameVersions.pick("1.8.9", testVersions = true).id)
    }
}
