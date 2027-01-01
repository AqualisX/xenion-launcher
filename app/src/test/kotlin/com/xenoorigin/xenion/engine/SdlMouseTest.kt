package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/** 26.x: the SDL jar that is shipped has to tell the launcher when the game takes the mouse, or a finger can't turn the camera. */
class SdlMouseTest {
    private val shipped = File(System.getProperty("fenix.lwjglSdl")!!)
    private val engine = File("../third_party/amethyst/app_pojavlauncher/src/main/assets/components/lwjgl3/3.4.1")

    @Test fun theShippedMouseTellsTheLauncher() {
        val mouse = ZipFile(shipped).use { z -> z.getInputStream(z.getEntry("org/lwjgl/sdl/SDLMouse.class")).readBytes() }.toString(Charsets.ISO_8859_1)
        assertTrue("nativeSetGrabbing" in mouse && "org/lwjgl/glfw/CallbackBridge" in mouse)
    }

    @Test fun nothingElseInTheJarIsLost() {
        fun names(f: File) = ZipFile(f).use { z -> z.entries().asSequence().filter { !it.isDirectory }.map { it.name }.toSortedSet() }
        assertEquals(names(File(engine, "lwjgl-sdl.jar")), names(shipped))
    }

    @Test fun phonesThatHaveTheOldJarTakeTheNewOne() {
        assertTrue(File(shipped.parentFile, "version").readText() != File(engine, "version").readText())
    }
}
