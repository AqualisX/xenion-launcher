package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsAndVersionsTest {
    @get:Rule val tmp = TemporaryFolder()

    // ---------- Settings ----------
    private class MapStore : KeyValue {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String) { m[key] = value }
    }

    @Test fun unsetSettingReturnsItsDefault() {
        val s = Settings(MapStore())
        assertEquals(100, s.int(Setting.ButtonSize))
        assertFalse(s.bool(Setting.ReduceMotion))
        assertEquals("Fenix", s.choice(Setting.AppTheme))
    }

    @Test fun appIsRedOnBlackLiquidGlassByDefault() {
        val s = Settings(MapStore())
        assertEquals("Dark", s.choice(Setting.UiMode))
        assertEquals("Fenix", s.choice(Setting.AppTheme))
        assertEquals("Liquid", s.choice(Setting.GlassStyle))
        assertEquals("Top", s.choice(Setting.TabsPlace))
        assertEquals(58, s.int(Setting.PanelWidth))
        // everything about the look can be changed in Settings
        assertTrue(Setting.all.containsAll(listOf(Setting.UiMode, Setting.GlassStyle, Setting.BlurStrength, Setting.GlassTint, Setting.Corners,
            Setting.ButtonLook, Setting.FontSet, Setting.TabsPlace, Setting.PanelSide, Setting.PanelWidth)))
    }

    @Test fun numbersAreClampedToTheirRange() {
        val s = Settings(MapStore())
        s.set(Setting.ButtonSize, 999)
        assertEquals(Setting.ButtonSize.max, s.int(Setting.ButtonSize))
        s.set(Setting.ButtonSize, -5)
        assertEquals(Setting.ButtonSize.min, s.int(Setting.ButtonSize))
    }

    @Test fun valuesPersistAcrossInstances() {
        val store = MapStore()
        Settings(store).set(Setting.ReduceMotion, true)
        assertTrue(Settings(store).bool(Setting.ReduceMotion))
    }

    @Test fun corruptStoredValueFallsBackToDefault() {
        val store = MapStore().apply { m[Setting.BlurStrength.key] = "banana" }
        assertEquals(Setting.BlurStrength.default, Settings(store).int(Setting.BlurStrength))
    }

    @Test fun choiceOutsideOptionsFallsBackToDefault() {
        val store = MapStore().apply { m[Setting.Renderer.key] = "nonsense" }
        assertEquals(Setting.Renderer.defaultChoice, Settings(store).choice(Setting.Renderer))
    }

    @Test fun javaMemoryRangeFollowsDeviceRam() {
        val r = Setting.javaMemoryRange(totalRamMb = 3700)
        assertEquals(512, r.first)
        assertTrue(r.last <= 3700 / 2)
    }

    // ---------- Versions ----------
    @Test fun versionListSplitsReleasesAndSnapshots() {
        val v = VersionList.parse("26.4-rc-1\tsnapshot\n26.3\trelease\nb1.7\told_beta\n1.21.11\trelease")
        assertEquals(listOf("26.3", "1.21.11"), v.releases)
        assertEquals(listOf("26.4-rc-1"), v.snapshots)
    }

    @Test fun errorAnswerGivesEmptyListsAndMessage() {
        val v = VersionList.parse("ERR:no internet")
        assertTrue(v.releases.isEmpty())
        assertEquals("no internet", v.error)
    }

    @Test fun installedNeedsMarkerAndJava() {
        val game = tmp.root
        var javaReady = false
        val javaOk = { major: Int -> javaReady && major == 21 }
        assertFalse(InstalledVersions.isInstalled(game, "1.21.11", javaOk))
        InstalledVersions.markInstalled(game, "1.21.11", javaMajor = 21)
        assertTrue(File(game, "versions/1.21.11/.xenion-ok").isFile)
        assertFalse("java missing", InstalledVersions.isInstalled(game, "1.21.11", javaOk))
        javaReady = true
        assertFalse("version json missing", InstalledVersions.isInstalled(game, "1.21.11", javaOk))
        File(game, "versions/1.21.11/1.21.11.json").writeText("{}")
        assertTrue(InstalledVersions.isInstalled(game, "1.21.11", javaOk))
        assertEquals(listOf("1.21.11"), InstalledVersions.list(game, javaOk))
    }

    @Test fun aVersionDeletedWhileItIsBeingLookedAtIsJustNotThere() {
        InstalledVersions.markInstalled(tmp.root, "1.21.11", javaMajor = 21)
        val json = File(tmp.root, "versions/1.21.11/1.21.11.json").apply { writeText("{}") }
        // the question about Java comes between finding the file and reading it
        assertEquals(emptyList<String>(), InstalledVersions.list(tmp.root) { json.delete(); true })
    }

    @Test fun markerRejectsUnsafeVersionIds() {
        assertFalse(InstalledVersions.markInstalled(tmp.root, "../evil", 21))
        assertFalse(File(tmp.root, "evil").exists())
    }

    @Test fun settingsPageOnlyListsSettingsThatWork() {
        val shown = Setting.all.map { it.key }
        listOf("fps", "btn_size", "btn_alpha", "look", "vibrate", "update_later", "terms_accepted").forEach { assertFalse(it, it in shown) }
        assertTrue("auto_update" in shown && "renderer" in shown)
    }

    @Test fun rendererOffersOnlyWhatShipsInTheApp() {
        assertEquals(listOf("Auto", "MobileGlues", "Zink (Vulkan)"), Setting.Renderer.options)
        val old = MapStore().apply { m[Setting.Renderer.key] = "GL4ES" } // GL4ES is not in the APK: falls back to Auto
        assertEquals("Auto", Settings(old).choice(Setting.Renderer))
        assertEquals("opengles3_desktopgl_zink_kopper", com.xenoorigin.xenion.engine.GameBridge.rendererId("Zink (Vulkan)"))
        assertEquals(null, com.xenoorigin.xenion.engine.GameBridge.rendererId("Auto"))
    }
}
