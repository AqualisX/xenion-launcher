package com.xenoorigin.xenion.mods

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModScanTest {
    /** A minimal .class file whose constant pool holds [strings] (enough for ModScan to read). */
    private fun classWith(vararg strings: String): ByteArray {
        val b = ByteArrayOutputStream()
        DataOutputStream(b).apply {
            writeInt(0xCAFEBABE.toInt()); writeShort(0); writeShort(65)
            writeShort(strings.size + 3) // 1 + strings + an Integer + a Long (takes two slots)
            strings.forEach { writeByte(1); writeUTF(it) }
            writeByte(3); writeInt(7)
            writeByte(5); writeLong(9L)
            writeShort(0x21); writeShort(0); writeShort(0)
        }
        return b.toByteArray()
    }

    private fun jar(vararg entries: Pair<String, ByteArray>): ByteArray {
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { z -> entries.forEach { (n, d) -> z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() } }
        return b.toByteArray()
    }

    @Test fun readsConstantPoolStrings() {
        assertEquals(listOf("a/B", "hello"), ModScan.classStrings(classWith("a/B", "hello")))
    }

    @Test fun ordinaryModIsClean() {
        val r = ModScan.scan(jar("fabric.mod.json" to "{}".toByteArray(), "a/Mod.class" to classWith("a/Mod", "net/minecraft/client/MinecraftClient")))
        assertEquals(ModScan.Level.CLEAN, r.level)
        assertTrue(r.findings.isEmpty())
    }

    @Test fun fractureiserStage0IsDangerous() {
        val r = ModScan.scan(jar("a/Mod.class" to classWith("a/Mod", "_d1385bd3c36f464882460aa4f0484c53")))
        assertEquals(ModScan.Level.DANGEROUS, r.level)
    }

    @Test fun nekoPackageIsDangerous() {
        val r = ModScan.scan(jar("dev/neko/nekoclient/Client.class" to classWith("dev/neko/nekoclient/Client")))
        assertEquals(ModScan.Level.DANGEROUS, r.level)
    }

    @Test fun tokenStealerStringsAreDangerous() {
        val r = ModScan.scan(jar("x/S.class" to classWith("x/S", "discord", "Local Storage/leveldb", "https://discord.com/api/webhooks/1/abc")))
        assertEquals(ModScan.Level.DANGEROUS, r.level)
    }

    @Test fun runningProgramsIsSuspicious() {
        val r = ModScan.scan(jar("x/S.class" to classWith("x/S", "java/lang/ProcessBuilder", "start")))
        assertEquals(ModScan.Level.SUSPICIOUS, r.level)
    }

    @Test fun loadingCodeFromTheWebIsSuspicious() {
        val r = ModScan.scan(jar("x/S.class" to classWith("x/S", "java/net/URLClassLoader", "http://example.invalid/p.jar")))
        assertEquals(ModScan.Level.SUSPICIOUS, r.level)
    }

    @Test fun looksInsideNestedJars() {
        val inner = jar("evil/E.class" to classWith("evil/E", "connect.skyrage.de"))
        val r = ModScan.scan(jar("META-INF/jars/lib.jar" to inner))
        assertEquals(ModScan.Level.DANGEROUS, r.level)
        assertTrue(r.findings.first().where.contains("lib.jar"))
    }

    @Test fun knownInfectedHashIsDangerous() {
        assertEquals(ModScan.Level.DANGEROUS, ModScan.byHash(sha1 = "33677ca0e4c565b1f34baa74a79c09a3b690bf41", sha256 = "")?.level)
        assertEquals(null, ModScan.byHash(sha1 = "00", sha256 = "00"))
    }

    @Test fun brokenFileDoesNotCrash() {
        val r = ModScan.scan("not a zip".toByteArray())
        assertEquals(ModScan.Level.SUSPICIOUS, r.level)
    }
}
