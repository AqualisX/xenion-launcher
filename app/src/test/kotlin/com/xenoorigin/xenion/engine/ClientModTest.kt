package com.xenoorigin.xenion.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ClientModTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun installsAndUpdates() {
        val mods = File(tmp.root, "mods")
        assertTrue(ClientMod.syncBytes(byteArrayOf(1), mods))
        assertArrayEquals(byteArrayOf(1), File(mods, ClientMod.FILE).readBytes())
        assertTrue(ClientMod.syncBytes(byteArrayOf(2), mods))
        assertArrayEquals(byteArrayOf(2), File(mods, ClientMod.FILE).readBytes())
        assertFalse(File(mods, "${ClientMod.FILE}.part").exists())
    }

    @Test fun keepsItOffWhenThePlayerTurnedItOff() {
        val mods = File(tmp.root, "mods").apply { mkdirs() }
        File(mods, "${ClientMod.FILE}.disabled").writeBytes(byteArrayOf(1))
        assertTrue(ClientMod.syncBytes(byteArrayOf(2), mods))
        assertFalse(File(mods, ClientMod.FILE).exists())
        assertArrayEquals(byteArrayOf(2), File(mods, "${ClientMod.FILE}.disabled").readBytes())
    }
}
