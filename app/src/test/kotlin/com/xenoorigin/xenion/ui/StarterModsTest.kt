package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class StarterModsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val h = "a".repeat(128)
    private val day = 24L * 60 * 60 * 1000

    /** One release of [slug] (project id = slug), file "<slug>.jar", needing [deps]. */
    private fun version(slug: String, deps: List<String> = emptyList()) = """
        [{"id":"v-$slug","project_id":"$slug","version_number":"1","version_type":"release",
          "dependencies":[${deps.joinToString(",") { """{"project_id":"$it","dependency_type":"required"}""" }}],
          "files":[{"url":"https://cdn.modrinth.com/data/$slug/$slug.jar","filename":"$slug.jar","primary":true,"size":3,"hashes":{"sha512":"$h"}}]}]
    """

    /** Answers like Modrinth: every starter mod has a build, Mod Menu needs Fabric API; [missing] have none. */
    private fun fetch(missing: Set<String> = emptySet(), log: MutableList<String> = mutableListOf()): (String) -> String = { url ->
        val slug = java.net.URLDecoder.decode(url.substringAfter("/project/").substringBefore("/version"), "UTF-8")
        log += slug
        when {
            slug in missing -> "[]"
            slug == "modmenu" -> version(slug, listOf("fabric-api"))
            else -> version(slug)
        }
    }

    private fun writeJar(f: File, id: String) {
        ZipOutputStream(f.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("fabric.mod.json"))
            z.write("""{"schemaVersion":1,"id":"$id","version":"1"}""".toByteArray())
            z.closeEntry()
        }
    }

    /** Writes a real jar whose fabric.mod.json id is the slug (fabric-api's id is fabric-api too). */
    private fun download(log: MutableList<String> = mutableListOf()): (ModDownload, File) -> File = { d, dir ->
        log += d.filename
        File(dir.apply { mkdirs() }, "${d.filename}.part").also { writeJar(it, d.filename.removeSuffix(".jar")) }
    }

    @Test fun firstLaunchPutsInEveryStarterModAndFabricApi() {
        val mods = tmp.newFolder("mods")
        val r = StarterMods.ensure(mods, "1.21.11", now = 0, fetch = fetch(), download = download())
        assertFalse(r.offline)
        StarterMods.MODS.forEach { assertTrue("$it missing", File(mods, "$it.jar").isFile) }
        assertTrue(File(mods, "fabric-api.jar").isFile)
        assertTrue(StarterMods.pending(mods, now = 0).isEmpty())
        assertFalse("Sodium stays opt-in", File(mods, "sodium.jar").exists())
    }

    @Test fun aRemovedStarterModIsNotPutBack() {
        val mods = tmp.newFolder("mods")
        StarterMods.ensure(mods, "1.21.11", now = 0, fetch = fetch(), download = download())
        File(mods, "xaeros-minimap.jar").delete()
        val got = mutableListOf<String>()
        val r = StarterMods.ensure(mods, "1.21.11", now = 0, fetch = fetch(), download = download(got))
        assertTrue(r.added.isEmpty())
        assertTrue(got.isEmpty())
        assertFalse(File(mods, "xaeros-minimap.jar").exists())
    }

    @Test fun aModThePlayerAlreadyHasUnderAnotherNameIsNotDoubled() {
        val mods = tmp.newFolder("mods")
        writeJar(File(mods, "Lithium-old-build.jar.disabled"), "lithium")
        StarterMods.ensure(mods, "1.21.11", now = 0, fetch = fetch(), download = download())
        assertFalse(File(mods, "lithium.jar").exists())
        assertTrue(File(mods, "Lithium-old-build.jar.disabled").isFile)
        assertFalse(File(mods, "lithium.jar.part").exists())
    }

    @Test fun aModWithNoBuildYetIsTriedAgainAfterAWeek() {
        val mods = tmp.newFolder("mods")
        StarterMods.ensure(mods, "1.21.11", now = 0, fetch = fetch(missing = setOf("appleskin")), download = download())
        assertFalse(File(mods, "appleskin.jar").exists())
        assertTrue(File(mods, "lithium.jar").isFile)
        assertTrue(StarterMods.pending(mods, now = 6 * day).isEmpty())
        assertEquals(listOf("appleskin"), StarterMods.pending(mods, now = 7 * day))
        StarterMods.ensure(mods, "1.21.11", now = 7 * day, fetch = fetch(), download = download())
        assertTrue(File(mods, "appleskin.jar").isFile)
        assertTrue(StarterMods.pending(mods, now = 30 * day).isEmpty())
    }

    @Test fun offlineMarksNothingAndNeverThrows() {
        val mods = tmp.newFolder("mods")
        val r = StarterMods.ensure(mods, "1.21.11", now = 0, fetch = { throw IOException("no internet") }, download = download())
        assertTrue(r.offline)
        assertEquals(StarterMods.MODS, StarterMods.pending(mods, now = 0))
    }
}
