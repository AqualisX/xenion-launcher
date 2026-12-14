package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BootStagesTest {
    @Test fun fabricStartIsLoadingMods() {
        assertEquals(1, BootStages.stageOf("[18:25:55] [main/INFO] (FabricLoader/GameProvider) Loading Minecraft 1.21.11 with Fabric Loader 0.20.1"))
    }

    @Test fun settingUserIsStartingMinecraft() {
        assertEquals(2, BootStages.stageOf("[18:26:10] [Render thread/INFO] (Minecraft) Setting user: Player424"))
    }

    @Test fun backendIsOpeningTheGame() {
        assertEquals(3, BootStages.stageOf("[18:26:11] [Render thread/INFO] (Minecraft) Backend library: LWJGL version 3.3.3"))
    }

    @Test fun resourceReloadMeansDone() {
        assertEquals(BootStages.DONE, BootStages.stageOf("[18:26:13] [Render thread/INFO] (Minecraft) Reloading ResourceManager: vanilla"))
    }

    @Test fun otherLinesChangeNothing() {
        assertNull(BootStages.stageOf("[18:26:17] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/particles.png-atlas"))
        assertNull(BootStages.stageOf(""))
    }

    @Test fun labelsForEveryStageBeforeDone() {
        assertEquals(listOf("Starting Java", "Loading mods", "Starting Minecraft", "Opening the game"), BootStages.LABELS)
    }

    @Test fun markerSplitAcrossTwoChunksIsStillSeen() {
        val r = BootStages.Reader()
        assertNull(r.feed("[18:26:13] [Render thread/INFO] (Minecraft) Reloading Resource"))
        assertEquals(BootStages.DONE, r.feed("Manager: vanilla\n[18:26:14] next line"))
    }

    @Test fun readerGivesTheHighestStageInAChunk() {
        val r = BootStages.Reader()
        assertEquals(3, r.feed("Setting user: A\nBackend library: LWJGL\n"))
        assertNull(r.feed("nothing new here"))
    }
}
