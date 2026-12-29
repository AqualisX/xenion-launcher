package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VulkanTrialTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun theBackendLineIsReplacedOrAdded() {
        assertEquals(listOf("fov:0.5", "preferredGraphicsBackend:\"vulkan\""),
            VulkanTrial.withBackend(listOf("fov:0.5", "preferredGraphicsBackend:\"opengl\""), "vulkan"))
        assertEquals(listOf("fov:0.5", "preferredGraphicsBackend:\"default\""),
            VulkanTrial.withBackend(listOf("fov:0.5"), "default"))
    }

    @Test fun theLogSaysWhichBackendRan() {
        assertEquals("Vulkan", VulkanTrial.backendFromLog("[12:00:01] [Render thread/INFO]: Using graphics backend Vulkan, using drivers: Mali"))
        assertEquals("OpenGL", VulkanTrial.backendFromLog("x\n[Render thread/INFO]: Using graphics backend OpenGL, using drivers: MobileGlues\n"))
        assertNull(VulkanTrial.backendFromLog("[Render thread/INFO]: Backend library: LWJGL"))
    }

    @Test fun itOnlyCountsAsRunningOnceTheGameHasDrawnItsLoadingScreen() {
        val start = "[Render thread/INFO]: Using graphics backend Vulkan, using drivers: X\n"
        assertFalse("died on its first frames", VulkanTrial.drewFromLog(start + "[Render thread/INFO]: Created window using SDL video driver: android\n"))
        assertTrue(VulkanTrial.drewFromLog(start + "[Render thread/INFO]: Created: 2048x2048x4 minecraft:textures/atlas/blocks.png-atlas\n"))
    }

    private fun plan(on: Boolean, pending: Boolean = false, last: String? = null, drew: Boolean = last != null) = VulkanTrial.plan("26.4.1", on, pending, last, drew)

    @Test fun vulkanOnAsksForVulkanAndRemembersTheTry() {
        val p = plan(on = true)
        assertEquals("vulkan", p.backend); assertTrue(p.markTry); assertFalse(p.turnOff); assertNull(p.note)
    }

    @Test fun vulkanOffAlwaysAsksForOpenGl() {
        // from 26.4 on the game's own "default" tries Vulkan first, and a Vulkan pick inside the game must not lock it out
        for (v in listOf("26.3", "26.4.1")) {
            val p = VulkanTrial.plan(v, on = false, pending = false, lastBackend = null, drew = false)
            assertEquals("opengl", p.backend); assertFalse(p.markTry); assertFalse(p.turnOff); assertNull(p.note)
        }
    }

    @Test fun aTryThatNeverReachedAGraphicsBackendTurnsVulkanOff() {
        val p = plan(on = true, pending = true)
        assertEquals("opengl", p.backend); assertTrue(p.turnOff); assertFalse(p.markTry)
        assertTrue(p.note!!.contains("OpenGL")); assertTrue(p.note!!.contains("26.4.1"))
    }

    @Test fun aTryThatDiedOnItsFirstFramesTurnsVulkanOff() {
        val p = plan(on = true, pending = true, last = "Vulkan", drew = false)
        assertEquals("opengl", p.backend); assertTrue(p.turnOff); assertFalse(p.markTry)
    }

    @Test fun aTryThatFellBackToOpenGlTurnsVulkanOff() {
        val p = plan(on = true, pending = true, last = "OpenGL")
        assertEquals("opengl", p.backend); assertTrue(p.turnOff)
        assertTrue(p.note!!.contains("can't run"))
    }

    @Test fun aTryThatRanKeepsVulkanAndSaysNothing() {
        val p = plan(on = true, pending = true, last = "Vulkan")
        assertEquals("vulkan", p.backend); assertFalse(p.turnOff); assertTrue(p.markTry); assertNull(p.note)
    }

    private val ran = "[Render thread/INFO]: Using graphics backend Vulkan, using drivers: X\n[Render thread/INFO]: Created: 512x256x0 minecraft:textures/atlas/gui.png-atlas\n"

    @Test fun prepareWritesOptionsAndTheMarker() {
        val dir = tmp.newFolder("26.3")
        File(dir, "options.txt").writeText("fov:0.5\n")
        assertNull(VulkanTrial.prepare(dir, "26.3", on = true).note)
        assertTrue(File(dir, "options.txt").readText().contains("preferredGraphicsBackend:\"vulkan\""))
        assertTrue(File(dir, VulkanTrial.MARKER).isFile)
    }

    @Test fun prepareAfterACrashedTryTurnsOff() {
        val dir = tmp.newFolder("26.3")
        VulkanTrial.prepare(dir, "26.3", on = true)
        // the game never wrote a log after the try
        val p = VulkanTrial.prepare(dir, "26.3", on = true)
        assertTrue(p.turnOff)
        assertTrue(File(dir, "options.txt").readText().contains("preferredGraphicsBackend:\"opengl\""))
        assertFalse(File(dir, VulkanTrial.MARKER).exists())
    }

    @Test fun prepareReadsTheLogWrittenAfterTheTry() {
        val dir = tmp.newFolder("26.3")
        VulkanTrial.prepare(dir, "26.3", on = true)
        val marker = File(dir, VulkanTrial.MARKER)
        marker.setLastModified(System.currentTimeMillis() - 60_000)
        File(dir, "logs").mkdirs()
        File(dir, "logs/latest.log").writeText(ran)
        val p = VulkanTrial.prepare(dir, "26.3", on = true)
        assertFalse(p.turnOff)
        assertEquals("Vulkan", p.ran)
    }

    @Test fun anOldLogFromBeforeTheTryDoesNotCount() {
        val dir = tmp.newFolder("26.3")
        File(dir, "logs").mkdirs()
        val log = File(dir, "logs/latest.log").apply { writeText(ran) }
        log.setLastModified(System.currentTimeMillis() - 120_000)
        VulkanTrial.prepare(dir, "26.3", on = true)
        assertTrue(VulkanTrial.prepare(dir, "26.3", on = true).turnOff)
    }
}

class VulkanSettingTest {
    @Test fun theVulkanSwitchIsInGraphicsAndStartsOff() {
        assertTrue(Setting.Vulkan263 in Setting.all); assertEquals(Tab2.GRAPHICS, Setting.Vulkan263.tab)
        assertFalse(Setting.Vulkan263.default)
        assertFalse("the version isn't in the name: it is for every new game", Setting.Vulkan263.title.contains("26"))
    }
}
