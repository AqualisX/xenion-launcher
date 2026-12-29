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

    @Test fun onlyVersionsWithABuildGetTheMod() {
        org.junit.Assert.assertEquals(ClientMod.FILE, ClientMod.assetFor("1.21.11"))
        org.junit.Assert.assertEquals("xenion-client-26.3.jar", ClientMod.assetFor("26.3"))
        org.junit.Assert.assertEquals("xenion-client-26.4.1.jar", ClientMod.assetFor("26.4.1"))
        org.junit.Assert.assertNull(ClientMod.assetFor("1.21.10")); org.junit.Assert.assertNull(ClientMod.assetFor("26.4"))
    }

    @Test fun everyVersionInTheAppHasItsFenixClientInTheApk() {
        for (v in com.xenoorigin.xenion.ui.GameVersions.ALL) {
            val name = ClientMod.assetFor(v.id)!!
            val jar = File("build/clientModAssets/$name")
            assertTrue("$name isn't built", jar.isFile)
            java.util.zip.ZipFile(jar).use { z ->
                val json = z.getInputStream(z.getEntry("fabric.mod.json")).reader().readText()
                assertTrue("$name is made for another game", Regex(""""minecraft"\s*:\s*"[^"]*${Regex.escape(v.id)}""").containsMatchIn(json))
            }
        }
    }

    @Test fun aVersionWithoutABuildHasNoFenixClientInItsMods() {
        val mods = File(tmp.root, "mods").apply { mkdirs() }
        File(mods, ClientMod.FILE).writeBytes(byteArrayOf(1))
        File(mods, "${ClientMod.FILE}.disabled").writeBytes(byteArrayOf(1))
        File(mods, "other.jar").writeBytes(byteArrayOf(1))
        assertFalse(ClientMod.syncBytes(null, mods))
        assertFalse(File(mods, ClientMod.FILE).exists()); assertFalse(File(mods, "${ClientMod.FILE}.disabled").exists())
        assertTrue(File(mods, "other.jar").exists())
    }
}
