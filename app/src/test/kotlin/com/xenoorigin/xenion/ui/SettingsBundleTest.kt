package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipFile

class SettingsBundleTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun launcherSettingsKeepOnlyKnownValidValues() {
        val json = SettingsBundle.launcherJson(mapOf("theme" to "Ocean", "java_mb" to "2048", "player_uuid" to "secret"))
        assertFalse(json.contains("player_uuid"))
        val back = SettingsBundle.parseLauncher("""{"theme":"Nope","java_mb":"99999","reduce_motion":"true","player_uuid":"x","res_scale":"50"}""")
        assertEquals(mapOf("reduce_motion" to "true", "res_scale" to "50"), back)
    }

    @Test fun findsWhichPartsAFileHas() {
        val files = mapOf(
            "controls/layout.json" to "{}".toByteArray(),
            "launcher.json" to "{}".toByteArray(),
        )
        assertEquals(setOf(SettingsBundle.Part.CONTROLS, SettingsBundle.Part.LAUNCHER), SettingsBundle.parts(files))
        assertEquals(emptySet<SettingsBundle.Part>(), SettingsBundle.parts(emptyMap()))
    }

    @Test fun readsTheSettingsFolderOfAnImportedGameSafely() {
        val g = tmp.newFolder("g")
        File(g, "aqualis-settings/client").mkdirs()
        File(g, "aqualis-settings/client/aqualis-client.properties").writeText("fps=1")
        File(g, "aqualis-settings/client/evil.sh").writeText("x")
        File(g, "aqualis-settings/launcher.json").writeText("{}")
        val files = SettingsBundle.read(FileSource(g))
        assertEquals(setOf("client/aqualis-client.properties", "launcher.json"), files.keys)
    }

    @Test fun exportPutsSettingsInAndKeepsClientFilesOutOfConfig() {
        val g = tmp.newFolder("game")
        File(g, "config").mkdirs()
        File(g, "config/aqualis-client.properties").writeText("fps=1")
        File(g, "config/other.json").writeText("{}")
        val out = File(tmp.root, "o.zip")
        val settings = mapOf("launcher.json" to "{}".toByteArray(), "client/aqualis-client.properties" to "fps=1".toByteArray())
        GameExport.export(g, File(g, "mods"), "1.21.11", emptySet(), out.outputStream(), settings = settings)
        val names = ZipFile(out).use { z -> z.entries().toList().map { it.name }.toSet() }
        assertTrue(names.contains(".minecraft/aqualis-settings/launcher.json"))
        assertTrue(names.contains(".minecraft/aqualis-settings/client/aqualis-client.properties"))
        assertTrue(names.contains(".minecraft/config/other.json"))
        assertFalse(names.contains(".minecraft/config/aqualis-client.properties"))
    }
}
