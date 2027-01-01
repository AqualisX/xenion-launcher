package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.lwjgl.glfw.SdlPointer
import java.io.File

/** 26.3 and later: letting go of a button has to reach the game wherever the pointer has wandered to, or it breaks and places by itself. */
class SdlPointerTest {
    private val w = 2400
    private val h = 1080

    /** SDL 3.4 (SDL_mouse.c): a place outside the window takes the pointer away from it, and the event then belongs to no window. */
    private fun reachesTheGame(p: SdlPointer) = p.relative || (p.x >= 0 && p.y >= 0 && p.x < w && p.y < h)

    @Test fun letGoAfterLookingFarRound() {
        for (x in listOf(-9000f, -1f, 0f, 1200f, 2400f, 50_000f)) for (y in listOf(-7000f, 540f, 1080f, 30_000f)) {
            val p = SdlPointer.forButton(true, x, y, w, h)
            assertTrue("$x $y", reachesTheGame(p))
            assertEquals("a button doesn't turn the camera", 0f, p.x + p.y, 0f)
        }
    }

    @Test fun aMenuGetsThePlaceThatWasTouched() {
        val p = SdlPointer.forButton(false, 300f, 200f, w, h)
        assertFalse(p.relative); assertEquals(300f, p.x, 0f); assertEquals(200f, p.y, 0f)
        for ((x, y) in listOf(-5000f to 200f, 9000f to 9000f)) assertTrue(reachesTheGame(SdlPointer.forButton(false, x, y, w, h)))
        assertEquals("no size yet", 300f, SdlPointer.forButton(false, 300f, 200f, 0, 0).x, 0f)
    }

    @Test fun theEngineUsesIt() {
        val bridge = File("../engine/src/patched/java/xenion_patches/CallbackBridge.java").readText()
        assertTrue("SdlPointer.forButton(isGrabbing, mouseX, mouseY, windowWidth, windowHeight)" in bridge)
        // our copy differs from the engine's file in nothing but this
        val theirs = File("../third_party/amethyst/app_pojavlauncher/src/main/java/org/lwjgl/glfw/CallbackBridge.java").readLines()
        assertEquals(3, bridge.lines().dropLastWhile { it.isEmpty() }.count { it !in theirs })
    }
}
