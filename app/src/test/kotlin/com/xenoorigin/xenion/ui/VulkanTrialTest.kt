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

    @Test fun vulkanOnAsksForVulkanAndRemembersTheTry() {
        val p = VulkanTrial.plan(on = true, pending = false, lastBackend = null)
        assertEquals("vulkan", p.backend); assertTrue(p.markTry); assertFalse(p.turnOff); assertNull(p.note)
    }

    @Test fun vulkanOffAlwaysWritesDefaultSoAnInGameVulkanPickCannotLockTheGameOut() {
        val p = VulkanTrial.plan(on = false, pending = false, lastBackend = null)
        assertEquals("default", p.backend); assertFalse(p.markTry); assertFalse(p.turnOff)
    }

    @Test fun aTryThatNeverReachedAGraphicsBackendTurnsVulkanOff() {
        val p = VulkanTrial.plan(on = true, pending = true, lastBackend = null)
        assertEquals("default", p.backend); assertTrue(p.turnOff); assertFalse(p.markTry)
        assertTrue(p.note!!.contains("OpenGL"))
    }

    @Test fun aTryThatFellBackToOpenGlTurnsVulkanOff() {
        val p = VulkanTrial.plan(on = true, pending = true, lastBackend = "OpenGL")
        assertEquals("default", p.backend); assertTrue(p.turnOff)
        assertTrue(p.note!!.contains("can't run"))
    }

    @Test fun aTryThatRanVulkanKeepsIt() {
        val p = VulkanTrial.plan(on = true, pending = true, lastBackend = "Vulkan")
        assertEquals("vulkan", p.backend); assertFalse(p.turnOff); assertTrue(p.markTry)
        assertTrue(p.note!!.contains("Vulkan"))
    }

    @Test fun prepareWritesOptionsAndTheMarker() {
        val dir = tmp.newFolder("26.3")
        File(dir, "options.txt").writeText("fov:0.5\n")
        assertNull(VulkanTrial.prepare(dir, on = true).note)
        assertTrue(File(dir, "options.txt").readText().contains("preferredGraphicsBackend:\"vulkan\""))
        assertTrue(File(dir, VulkanTrial.MARKER).isFile)
    }

    @Test fun prepareAfterACrashedTryTurnsOff() {
        val dir = tmp.newFolder("26.3")
        VulkanTrial.prepare(dir, on = true)
        // the game never wrote a log after the try
        val p = VulkanTrial.prepare(dir, on = true)
        assertTrue(p.turnOff)
        assertTrue(File(dir, "options.txt").readText().contains("preferredGraphicsBackend:\"default\""))
        assertFalse(File(dir, VulkanTrial.MARKER).exists())
    }

    @Test fun prepareReadsTheLogWrittenAfterTheTry() {
        val dir = tmp.newFolder("26.3")
        VulkanTrial.prepare(dir, on = true)
        val marker = File(dir, VulkanTrial.MARKER)
        marker.setLastModified(System.currentTimeMillis() - 60_000)
        File(dir, "logs").mkdirs()
        File(dir, "logs/latest.log").writeText("[Render thread/INFO]: Using graphics backend Vulkan, using drivers: X\n")
        val p = VulkanTrial.prepare(dir, on = true)
        assertFalse(p.turnOff)
        assertEquals("Vulkan", p.ran)
    }

    @Test fun anOldLogFromBeforeTheTryDoesNotCount() {
        val dir = tmp.newFolder("26.3")
        File(dir, "logs").mkdirs()
        val log = File(dir, "logs/latest.log").apply { writeText("Using graphics backend Vulkan, using drivers: X\n") }
        log.setLastModified(System.currentTimeMillis() - 120_000)
        VulkanTrial.prepare(dir, on = true)
        assertTrue(VulkanTrial.prepare(dir, on = true).turnOff)
    }
}

class VulkanSettingTest {
    @Test fun theVulkanSwitchOnlyShowsWithTestVersions() {
        assertFalse(Setting.Vulkan263 in Setting.shown(testVersions = false))
        assertTrue(Setting.Vulkan263 in Setting.shown(testVersions = true))
        assertFalse(Setting.Vulkan263.default)
    }
}
