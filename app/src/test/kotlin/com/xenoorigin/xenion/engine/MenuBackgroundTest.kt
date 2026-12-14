package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MenuBackgroundTest {
    @get:Rule val tmp = TemporaryFolder()

    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)

    private fun zip(extra: Map<String, ByteArray> = emptyMap(), faces: Int = 6): File {
        val f = tmp.newFile("pack.zip")
        ZipOutputStream(f.outputStream()).use { z ->
            for (i in 0 until faces) { z.putNextEntry(ZipEntry("assets/minecraft/textures/gui/title/background/panorama_$i.png")); z.write(png); z.closeEntry() }
            extra.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() }
        }
        return f
    }

    private fun sha(f: File) = MessageDigest.getInstance("SHA-512").digest(f.readBytes()).joinToString("") { "%02x".format(it) }

    @Test fun goodPackInstallsSixPanoramasAndHidesEdition() {
        val game = tmp.newFolder("game"); val z = zip(mapOf("pack.png" to png))
        assertTrue(MenuBackground.install(game, { z }, sha(z)))
        val bg = File(MenuBackground.dir(game), "assets/minecraft/textures/gui/title/background")
        assertEquals((0..5).map { "panorama_$it.png" }.toSet(), bg.list()!!.toSet())
        assertTrue(File(MenuBackground.dir(game), "pack.mcmeta").isFile)
        val edition = javax.imageio.ImageIO.read(File(MenuBackground.dir(game), "assets/minecraft/textures/gui/title/edition.png"))
        // fully see-through: the Aqualis name is drawn where "Java Edition" was
        assertEquals(0, edition.getRGB(0, 0) ushr 24)
        assertFalse(File(MenuBackground.dir(game), "pack.png").exists())
        assertTrue(MenuBackground.installed(game))
    }

    @Test fun wrongChecksumWritesNothing() {
        val game = tmp.newFolder("game"); val z = zip()
        assertFalse(MenuBackground.install(game, { z }, "0".repeat(128)))
        assertFalse(MenuBackground.dir(game).exists())
    }

    @Test fun pathTricksAndNonPicturesAreIgnored() {
        val game = tmp.newFolder("game")
        val z = zip(mapOf("../evil.png" to png, "assets/minecraft/textures/gui/title/background/../../../../../x.png" to png))
        assertTrue(MenuBackground.install(game, { z }, sha(z)))
        assertFalse(File(game, "evil.png").exists()); assertFalse(File(tmp.root, "evil.png").exists())
        assertEquals(6, File(MenuBackground.dir(game), "assets/minecraft/textures/gui/title/background").list()!!.size)
    }

    @Test fun missingFaceMeansNotInstalled() {
        val game = tmp.newFolder("game"); val z = zip(faces = 5)
        assertFalse(MenuBackground.install(game, { z }, sha(z)))
        assertFalse(MenuBackground.installed(game))
    }

    @Test fun alreadyInstalledDoesNotDownloadAgain() {
        val game = tmp.newFolder("game"); val z = zip()
        assertTrue(MenuBackground.install(game, { z }, sha(z)))
        var asked = false
        assertTrue(MenuBackground.install(game, { asked = true; z }, sha(z)))
        assertFalse(asked)
    }

    @Test fun noNetworkMeansFalseNotACrash() {
        val game = tmp.newFolder("game")
        assertFalse(MenuBackground.install(game, { throw java.io.IOException("offline") }, "0".repeat(128)))
    }

    @Test fun aFailedDownloadIsNotTriedAgainTheSameDay() {
        val game = tmp.newFolder("game"); var asks = 0
        val fail: (String) -> File = { asks++; throw java.io.IOException("offline") }
        assertFalse(MenuBackground.install(game, fail, "0".repeat(128), now = 1_000_000L))
        assertFalse(MenuBackground.install(game, fail, "0".repeat(128), now = 1_000_000L + 60 * 60 * 1000L))
        assertEquals(1, asks)
        assertFalse(MenuBackground.install(game, fail, "0".repeat(128), now = 1_000_000L + 25 * 60 * 60 * 1000L))
        assertEquals(2, asks)
    }
}
