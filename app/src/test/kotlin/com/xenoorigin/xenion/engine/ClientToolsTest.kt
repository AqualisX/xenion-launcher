package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ClientToolsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun everythingStartsOffWithDefaultSettings() {
        val v = ClientTools.read(tmp.root)
        assertTrue(ClientTools.TOOLS.filter { !it.defaultOn }.none { ClientTools.isOn(v, it.key) })
        // the Fenix pause menu starts on, and stays off once turned off
        assertTrue(ClientTools.isOn(v, "pause_menu"))
        assertTrue(ClientTools.save(tmp.root, "pause_menu", false))
        assertFalse(ClientTools.isOn(ClientTools.read(tmp.root), "pause_menu"))
        assertEquals("plus", v["crosshair_style"])
        assertEquals("4", v["zoom_level"])
        assertEquals("box", v["hud_style"])
        assertTrue(v.keys.none { it.startsWith("hud.") })
    }

    @Test fun catalogHasEveryGroupAndUniqueKeys() {
        ClientTools.Group.entries.forEach { g -> assertTrue(g.title, ClientTools.TOOLS.count { it.group == g } >= 2) }
        val keys = ClientTools.TOOLS.map { it.key } + ClientTools.TOOLS.flatMap { t -> t.settings.map { it.key } } + ClientTools.HUD_SETTINGS.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        // every setting's default is one of its choices
        (ClientTools.TOOLS.flatMap { it.settings } + ClientTools.HUD_SETTINGS).forEach { s ->
            assertTrue(s.key, s.choices.any { it.value == s.default })
        }
        // the mod splits messages on spaces: keys and values must not contain any
        (ClientTools.TOOLS.flatMap { it.settings } + ClientTools.HUD_SETTINGS).flatMap { it.choices }.forEach { assertFalse(it.value.contains(' ')) }
    }

    @Test fun skyGroupHoldsEverySkyTool() {
        val sky = ClientTools.TOOLS.filter { it.group == ClientTools.Group.SKY }.map { it.key }
        assertEquals(listOf("time_changer", "clear_weather"), sky) // clear_weather is the weather changer
    }

    /** Taken out of the game: a file from before must not bring them back. */
    @Test fun modsThatLookLikeCheatsAreGone() {
        val gone = listOf("trajectory", "target_hud", "sky_colors", "skybox")
        File(tmp.root, "config").mkdirs()
        ClientTools.file(tmp.root).writeText(gone.joinToString("\n") { "$it=1" } + "\nfps=1\nhud.target_hud=0.1,0.1,1\n")
        val v = ClientTools.read(tmp.root)
        gone.forEach { assertEquals(it, null, ClientTools.tool(it)); assertFalse(it, it in v); assertFalse(it, ClientTools.valid(it, "1")) }
        assertFalse("hud.target_hud" in v)
        assertTrue(ClientTools.isOn(v, "fps"))
    }

    @Test fun motionBlurStartsOffAtMediumStrength() {
        val v = ClientTools.read(tmp.root)
        assertFalse(ClientTools.isOn(v, "motion_blur"))
        assertEquals("medium", v["motion_blur_strength"])
        assertEquals(ClientTools.Group.VISUAL, ClientTools.tool("motion_blur")?.group)
        assertTrue(ClientTools.valid("motion_blur_strength", "high"))
        assertFalse(ClientTools.valid("motion_blur_strength", "max"))
    }

    @Test fun keepsChoicesAndChangesTokenEachLaunch() {
        val first = ClientTools.prepare(tmp.root)
        assertEquals(32, first.length)
        assertTrue(ClientTools.save(tmp.root, "keystrokes", true))
        assertTrue(ClientTools.save(tmp.root, "crosshair_style", "dot"))
        assertTrue(ClientTools.save(tmp.root, "hud.fps", ClientTools.place(0.5f, 0.25f, 1.5f)))
        assertFalse(ClientTools.save(tmp.root, "not-a-tool", true))
        assertFalse(ClientTools.save(tmp.root, "crosshair_style", "giant"))
        assertFalse(ClientTools.save(tmp.root, "hud.fps", "2,0,1"))
        assertFalse(ClientTools.save(tmp.root, "hud.fullbright", "0.1,0.1,1"))
        assertEquals(first, ClientTools.token(tmp.root))
        val second = ClientTools.prepare(tmp.root)
        assertNotEquals(first, second)
        val v = ClientTools.read(tmp.root)
        assertTrue(ClientTools.isOn(v, "keystrokes"))
        assertFalse(ClientTools.isOn(v, "zoom"))
        assertEquals("dot", v["crosshair_style"])
        assertEquals("0.5000,0.2500,1.50", v["hud.fps"])
        assertFalse(v.containsKey("not-a-tool"))
        val text = ClientTools.file(tmp.root).readText()
        assertTrue(text.contains("keystrokes=1"))
        assertTrue(text.contains("token=$second"))

        ClientTools.resetPlaces(tmp.root)
        assertNull(ClientTools.read(tmp.root)["hud.fps"])
        assertEquals(second, ClientTools.token(tmp.root))
    }

    @Test fun readsTheOldOnOffFile() {
        ClientTools.file(tmp.root).apply { parentFile!!.mkdirs(); writeText("fps=1\nboost=1\nzoom=0\ntoken=abc\n") }
        val v = ClientTools.read(tmp.root)
        assertTrue(ClientTools.isOn(v, "fps"))
        assertTrue(ClientTools.isOn(v, "boost"))
        assertFalse(ClientTools.isOn(v, "freelook"))
    }

    @Test fun messagesMatchWhatTheModReads() {
        assertEquals("abc set toggle_sprint 1", ClientTools.setMessage("abc", "toggle_sprint", true))
        assertEquals("abc set zoom_level 6", ClientTools.setMessage("abc", "zoom_level", "6"))
        assertEquals("abc zoom 0", ClientTools.zoomMessage("abc", false))
        assertEquals("abc freelook 1", ClientTools.freelookMessage("abc", true))
        assertEquals("abc edit 1", ClientTools.editMessage("abc", true))
        assertEquals("0.0000,1.0000,3.00", ClientTools.place(-1f, 4f, 9f))
    }

    @Test fun readsTheModsHudReport() {
        val boxes = ClientTools.parseBoxes("hud fps,0.0100,0.0200,0.0500,0.0300,1.0000 coords,0.5,0.5,0.1,0.05,2 bogus,1,1,1,1,1 cps,x,0,0,0,1")!!
        assertEquals(listOf("fps", "coords"), boxes.map { it.key })
        assertEquals(2f, boxes[1].scale)
        assertNull(ClientTools.parseBoxes("60 45"))
        assertEquals(emptyList<ClientTools.Box>(), ClientTools.parseBoxes("hud"))
    }

    @Test fun pauseMenuRequestsNeedTheTokenAndAKnownAction() {
        val t = "0123456789abcdef0123456789abcdef"
        assertEquals("menu", ClientTools.parseUi("ui $t menu", t))
        assertEquals("discord", ClientTools.parseUi("ui $t discord\n", t))
        assertEquals("waypoints", ClientTools.parseUi("ui $t waypoints", t))
        assertNull(ClientTools.parseUi("ui wrongtoken0000000000000000000000 menu", t))
        assertNull(ClientTools.parseUi("ui $t https://example.com", t))
        assertNull(ClientTools.parseUi("ui $t menu extra", t))
        assertNull(ClientTools.parseUi("ui  menu", ""))
        assertNull(ClientTools.parseUi("57 40", t))
    }

    @Test fun theAppsLookIsPassedToTheGame() {
        assertEquals(mapOf("ui_mode" to "light", "ui_accent" to "1D68FF", "ui_still" to "0"), ClientTools.look(light = true, accentRgb = 0xFF1D68FF.toInt()))
        assertEquals("dark", ClientTools.look(light = false, accentRgb = 0)["ui_mode"])
        assertTrue(ClientTools.valid("ui_mode", "dark")); assertFalse(ClientTools.valid("ui_mode", "dim"))
        assertTrue(ClientTools.valid("ui_accent", "36C6FF")); assertFalse(ClientTools.valid("ui_accent", "36C6FFAA"))
        assertFalse(ClientTools.valid("ui_accent", "zzzzzz"))
    }

    @Test fun theLookSurvivesOtherSaves() {
        val dir = tmp.newFolder()
        ClientTools.saveLook(dir, light = true, accentRgb = 0x8B5CF6)
        ClientTools.save(dir, "fps", true)
        assertEquals("light", ClientTools.read(dir)["ui_mode"])
        assertEquals("8B5CF6", ClientTools.read(dir)["ui_accent"])
    }

    // Reduce motion in the app also keeps the game's own camera still when you join
    @Test fun reducedMotionReachesTheGame() {
        val dir = java.nio.file.Files.createTempDirectory("still").toFile()
        ClientTools.saveLook(dir, light = false, accentRgb = 0xD61F35, still = true)
        assertEquals("1", ClientTools.read(dir)["ui_still"])
        ClientTools.saveLook(dir, light = false, accentRgb = 0xD61F35, still = false)
        assertEquals("0", ClientTools.read(dir)["ui_still"])
    }
}
