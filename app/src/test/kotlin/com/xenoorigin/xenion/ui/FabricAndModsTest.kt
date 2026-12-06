package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FabricAndModsTest {
    @get:Rule val tmp = TemporaryFolder()
    private val anyJava: (Int) -> Boolean = { true }

    private fun install(g: File, id: String, json: String = """{"id":"$id"}""") {
        File(g, "versions/$id").mkdirs()
        File(g, "versions/$id/$id.json").writeText(json)
        InstalledVersions.markInstalled(g, id, 21)
    }

    @Test fun labelsReadFabricIds() {
        val id = "fabric-loader-0.20.1-1.21.11"
        assertTrue(VersionLabel.isFabric(id))
        assertEquals("1.21.11", VersionLabel.gameVersion(id))
        assertEquals("0.20.1", VersionLabel.loaderVersion(id))
        assertEquals("1.21.11 Fabric", VersionLabel.title(id))
        assertEquals("Vanilla", VersionLabel.loader("1.21.11"))
        assertEquals("1.21.11", VersionLabel.title("1.21.11"))
    }

    @Test fun fabricNeedsItsVanillaParent() {
        val g = tmp.root
        val fid = "fabric-loader-0.20.1-1.21.11"
        install(g, fid, """{"id":"$fid", "inheritsFrom" : "1.21.11"}""")
        assertFalse(InstalledVersions.isInstalled(g, fid, anyJava))
        install(g, "1.21.11")
        assertTrue(InstalledVersions.isInstalled(g, fid, anyJava))
        assertEquals(fid, InstalledVersions.fabricFor(g, "1.21.11", anyJava))
        assertNull(InstalledVersions.fabricFor(g, "1.20.1", anyJava))
    }

    @Test fun selfInheritingVersionIsNotInstalled() {
        val g = tmp.root
        install(g, "x", """{"id":"x","inheritsFrom":"x"}""")
        assertFalse(InstalledVersions.isInstalled(g, "x", anyJava))
    }

    @Test fun modsToggleByRenaming() {
        val g = tmp.root
        val dir = Mods.dir(g, "1.21.11").apply { mkdirs() }
        File(dir, "sodium.jar").writeText("a")
        File(dir, "notes.txt").writeText("b")
        val list = Mods.list(dir)
        assertEquals(listOf("sodium"), list.map { it.name })
        val off = Mods.setEnabled(list[0], false)!!
        assertEquals("sodium.jar.disabled", off.name)
        val m = Mods.list(dir).single()
        assertFalse(m.enabled)
        assertEquals("sodium.jar", Mods.setEnabled(m, true)!!.name)
    }

    @Test fun toggleRefusesToOverwrite() {
        val dir = Mods.dir(tmp.root, "1.21.11").apply { mkdirs() }
        File(dir, "a.jar").writeText("new")
        File(dir, "a.jar.disabled").writeText("old")
        val on = Mods.list(dir).first { it.enabled }
        assertNull(Mods.setEnabled(on, false))
        assertEquals("old", File(dir, "a.jar.disabled").readText())
    }

    @Test fun safeNameAcceptsOnlyPlainJarNames() {
        assertEquals("fabric-api.jar", Mods.safeName("fabric-api.jar"))
        assertEquals("x.jar", Mods.safeName("Download/x.jar"))
        assertNull(Mods.safeName("x.zip"))
        assertNull(Mods.safeName(".jar"))
        assertNull(Mods.safeName(".hidden.jar"))
        assertNull(Mods.safeName(null))
        assertNull(Mods.safeName("a\\b.jar"))
    }

    @Test fun fabricGetsACopyOfTheParentJar() {
        val g = tmp.root
        val fid = "fabric-loader-0.20.1-1.21.11"
        install(g, "1.21.11")
        install(g, fid, """{"id":"$fid","inheritsFrom":"1.21.11"}""")
        assertFalse(InstalledVersions.ensureClientJar(g, fid))
        File(g, "versions/1.21.11/1.21.11.jar").writeText("game")
        assertTrue(InstalledVersions.ensureClientJar(g, fid))
        assertEquals("game", File(g, "versions/$fid/$fid.jar").readText())
        assertFalse(File(g, "versions/$fid/$fid.jar.part").exists())
        assertFalse(InstalledVersions.ensureClientJar(g, "1.21.11".replace("1", "9")))
    }
}
