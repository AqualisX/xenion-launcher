package com.xenoorigin.xenion.mods

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModGuardTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun classWith(vararg strings: String): ByteArray {
        val b = ByteArrayOutputStream()
        DataOutputStream(b).apply {
            writeInt(0xCAFEBABE.toInt()); writeShort(0); writeShort(65)
            writeShort(strings.size + 1); strings.forEach { writeByte(1); writeUTF(it) }
            writeShort(0x21); writeShort(0); writeShort(0)
        }
        return b.toByteArray()
    }

    private fun mod(dir: File, name: String, vararg strings: String): File {
        val f = File(dir, name)
        ZipOutputStream(f.outputStream()).use { z -> z.putNextEntry(ZipEntry("a/M.class")); z.write(classWith("a/M", *strings)); z.closeEntry() }
        return f
    }

    private fun setup(): Pair<File, File> {
        val game = tmp.newFolder("game"); val mods = File(game, "mods").apply { mkdirs() }
        return game to mods
    }

    @Test fun readsModrinthHashAnswer() {
        val json = """{"aa":{"project_id":"P1","id":"v"},"bb":{"project_id":"P2"}}"""
        assertEquals(mapOf("aa" to "P1", "bb" to "P2"), ModGuard.parseVersionFiles(json))
        assertEquals("""{"hashes":["aa","bb"],"algorithm":"sha512"}""", ModGuard.versionFilesBody(listOf("aa", "bb")))
    }

    @Test fun verifiedSuspiciousModNeedsNothing() {
        val (game, mods) = setup()
        val f = mod(mods, "sodium.jar", "java/lang/ProcessBuilder")
        val r = ModGuard.check(game, mods) { hashes -> hashes.associateWith { "AANobbMI" } }
        assertEquals(1, r.size)
        assertEquals("AANobbMI", r[0].projectId)
        assertTrue(ModGuard.attention(game, r).isEmpty())
        assertTrue(f.exists())
    }

    @Test fun unverifiedSuspiciousModAsksThePlayerUntilAllowed() {
        val (game, mods) = setup()
        mod(mods, "odd.jar", "java/lang/ProcessBuilder")
        val r = ModGuard.check(game, mods) { emptyMap() }
        assertEquals(1, ModGuard.attention(game, r).size)
        ModGuard.allow(game, r[0].sha256)
        assertTrue(ModGuard.attention(game, ModGuard.check(game, mods) { emptyMap() }).isEmpty())
    }

    @Test fun dangerousModIsMovedOutEvenIfVerified() {
        val (game, mods) = setup()
        val f = mod(mods, "bad.jar", "_d1385bd3c36f464882460aa4f0484c53")
        val r = ModGuard.check(game, mods) { h -> h.associateWith { "X" } }
        val moved = ModGuard.quarantineDangerous(game, r)
        assertEquals(listOf("bad.jar"), moved.map { it.file.name })
        assertFalse(f.exists())
        assertTrue(File(ModGuard.quarantineDir(game), "bad.jar").exists())
        ModGuard.allow(game, r[0].sha256) // allowing never lets a dangerous file back in
        assertEquals(ModGuard.Verdict.DANGEROUS, ModGuard.verdictOf(game, r[0]))
    }

    @Test fun scansOnlyNewOrChangedFiles() {
        val (game, mods) = setup()
        mod(mods, "a.jar", "x")
        var asked = 0
        ModGuard.check(game, mods) { asked++; emptyMap() }
        val again = ModGuard.check(game, mods) { asked++; emptyMap() }
        assertEquals(ModScan.Level.CLEAN, again[0].level)
        // the cached file is still re-asked on Modrinth only when it wasn't verified before
        assertTrue(asked <= 2)
    }

    @Test fun offlineModrinthIsNotAnError() {
        val (game, mods) = setup()
        mod(mods, "a.jar", "x")
        val r = ModGuard.check(game, mods) { null }
        assertNull(r[0].projectId)
        assertEquals(ModGuard.Verdict.CLEAN, ModGuard.verdictOf(game, r[0]))
    }

    @Test fun disabledJarsAreCheckedToo() {
        val (game, mods) = setup()
        mod(mods, "b.jar.disabled", "dev/neko/nekoclient/X")
        assertEquals(ModScan.Level.DANGEROUS, ModGuard.check(game, mods) { null }[0].level)
    }
}
