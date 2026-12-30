package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BootStagesTest {
    private fun BootStages.Reader.stage(s: String) = feed(s)?.stage

    @Test fun fabricStartIsLoadingMods() {
        assertEquals(1, BootStages.Reader().stage("[18:25:55] [main/INFO] (FabricLoader/GameProvider) Loading Minecraft 1.21.11 with Fabric Loader 0.20.1\n"))
    }

    @Test fun settingUserIsStartingMinecraft() {
        assertEquals(2, BootStages.Reader().stage("[18:26:10] [Render thread/INFO] (Minecraft) Setting user: Player424\n"))
    }

    @Test fun backendIsOpeningTheGame() {
        assertEquals(3, BootStages.Reader().stage("[18:26:11] [Render thread/INFO] (Minecraft) Backend library: LWJGL version 3.3.3\n"))
    }

    // a game without Fenix in it can't say when it is ready, so its own loading screen takes over
    @Test fun withoutFenixTheMojangScreenMeansDone() {
        assertEquals(BootStages.DONE, BootStages.Reader().stage("[18:26:13] [Render thread/INFO] (Minecraft) Reloading ResourceManager: vanilla\n"))
    }

    @Test fun withFenixItStaysUntilTheGameSaysReady() {
        val r = BootStages.Reader()
        assertNull(r.feed("[18:26:12] [Render thread/INFO] (Minecraft) [STDOUT]: [Fenix Client] follow\n"))
        assertEquals(BootStages.RESOURCES, r.stage("[18:26:13] [Render thread/INFO] (Minecraft) Reloading ResourceManager: vanilla, fabric\n"))
        val half = r.feed("[STDOUT]: [Fenix Client] loading 50\n")!!
        assertEquals(BootStages.RESOURCES, half.stage); assertEquals(0.5f, half.part, 0f)
        assertEquals(BootStages.WORLD, r.stage("[STDOUT]: [Fenix Client] joining\n"))
        assertEquals(BootStages.DONE, r.stage("[STDOUT]: [Fenix Client] ready\n"))
    }

    @Test fun otherLinesChangeNothing() {
        val r = BootStages.Reader()
        assertNull(r.feed("[18:26:17] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/particles.png-atlas\n"))
        assertNull(r.feed(""))
        assertNull(r.feed("[Fenix Client] loading soon\n"))
    }

    // someone in chat writing the game's words must not close or move the loading screen
    @Test fun chatLinesAreNotRead() {
        val r = BootStages.Reader(); r.feed("[STDOUT]: [Fenix Client] follow\n")
        assertNull(r.feed("[18:26:17] [Render thread/INFO] (Minecraft) [CHAT] <Bob> [Fenix Client] ready\n"))
    }

    @Test fun aWordForEveryStage() {
        assertEquals(BootStages.DONE, BootStages.LABELS.size)
        assertEquals("Starting Java", BootStages.LABELS.first())
    }

    @Test fun markerSplitAcrossTwoChunksIsStillSeen() {
        val r = BootStages.Reader()
        assertNull(r.feed("[18:26:13] [Render thread/INFO] (Minecraft) Reloading Resource"))
        assertEquals(BootStages.DONE, r.stage("Manager: vanilla\n[18:26:14] next line"))
    }

    @Test fun readerGivesTheFurthestStepInAChunk() {
        val r = BootStages.Reader()
        assertEquals(3, r.stage("Setting user: A\nBackend library: LWJGL\n"))
        assertNull(r.feed("nothing new here"))
    }

    @Test fun theLineOnlyEverMovesForward() {
        var last = 0f
        for (s in 0 until BootStages.DONE) for (p in listOf(0f, 0.5f, 1f)) { val m = BootStages.mark(s, p); assertTrue("$s $p", m >= last); last = m }
        assertEquals(1f, BootStages.mark(BootStages.DONE, 0f), 0f)
    }
}
