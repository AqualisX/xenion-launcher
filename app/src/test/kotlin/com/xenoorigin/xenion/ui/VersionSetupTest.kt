package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VersionSetupTest {
    @get:Rule val tmp = TemporaryFolder()
    private val tuning = mapOf("renderDistance" to "8")

    @Test fun aNewVersionFolderStartsFromThePlayersSettingsTunedForThePhone() {
        val shared = tmp.newFolder(".minecraft").apply { File(this, "options.txt").writeText("renderDistance:12\nguiScale:3\nkey_key.jump:key.keyboard.space\n") }
        val v = File(tmp.root, "aqualis-26.3")
        assertTrue(VersionSetup.seed(v, shared, tuning))
        val o = File(v, "options.txt").readText()
        assertTrue(o.contains("renderDistance:8")); assertTrue(o.contains("guiScale:3")); assertTrue(o.contains("key_key.jump:key.keyboard.space"))
    }

    @Test fun withoutSharedSettingsItStillGetsThePhoneTuning() {
        val v = File(tmp.root, "aqualis-26.3")
        assertTrue(VersionSetup.seed(v, File(tmp.root, "none"), tuning))
        assertEquals("renderDistance:8", File(v, "options.txt").readText().trim())
    }

    @Test fun aFolderThatAlreadyHasSettingsIsLeftAlone() {
        val v = tmp.newFolder("aqualis-26.3").apply { File(this, "options.txt").writeText("renderDistance:16\n") }
        assertFalse(VersionSetup.seed(v, File(tmp.root, "none"), tuning))
        assertEquals("renderDistance:16", File(v, "options.txt").readText().trim())
    }
}
