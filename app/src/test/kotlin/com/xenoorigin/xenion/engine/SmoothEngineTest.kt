package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SmoothEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun drawingComesBeforeTheWorkBehindIt() {
        val draw = ThreadPlan.nice("Render thread")!!
        // Linux cuts thread names to 15 letters
        listOf("Worker-Main-3", "Chunk Render Ta", "C2 CompilerThre", "C1 CompilerThre", "IO-Worker-12", "Download-1").forEach { assertTrue(it, ThreadPlan.nice(it)!! > draw) }
        assertEquals("the game stands still while it cleans its memory", draw, ThreadPlan.nice("GC Thread#2"))
        assertNull("sound and everything unknown stay as they are", ThreadPlan.nice("Sound engine")); assertNull(ThreadPlan.nice("mali-cmar-backe"))
    }

    /** From 10 on Android moves a thread to the slow cores. */
    @Test fun nothingIsSentToTheSlowCores() = assertTrue(listOf("Worker-Main-1", "IO-Worker-1", "Download-2", "C2 CompilerThre").all { ThreadPlan.nice(it)!! < 10 })

    @Test fun fpsBoostIsOnByItselfOnceOnLightPhones() {
        val dir = tmp.newFolder("a")
        assertTrue(ClientTools.boostOnce(dir)); assertTrue(ClientTools.isOn(ClientTools.read(dir), "boost"))
        ClientTools.save(dir, "boost", false)
        assertFalse("the player turned it off", ClientTools.boostOnce(dir)); assertFalse(ClientTools.isOn(ClientTools.read(dir), "boost"))
        ClientTools.prepare(dir); assertFalse(ClientTools.boostOnce(dir))
    }

    @Test fun steadyFpsBecamePartOfFpsBoost() {
        val dir = tmp.newFolder("b")
        ClientTools.file(dir).apply { parentFile.mkdirs(); writeText("steady_fps=1\nsteady_target=60\nboost=0\n") }
        val v = ClientTools.read(dir)
        assertTrue(ClientTools.isOn(v, "boost")); assertEquals("60", v["boost_target"])
        ClientTools.save(dir, "boost", false)
        assertFalse("only once", ClientTools.isOn(ClientTools.read(dir), "boost"))
        assertNull(ClientTools.tool("steady_fps"))
    }

    @Test fun theGameMayOnlyAskForASofterPictureWithItsToken() {
        val t = "0123456789abcdef"
        assertEquals(2, ClientTools.parsePicture("pic $t 2", t)); assertEquals(0, ClientTools.parsePicture("pic $t 0", t))
        for (bad in listOf("pic wrong 2", "pic $t 9", "pic $t -1", "pic $t", "57 36", "ui $t menu")) assertNull(bad, ClientTools.parsePicture(bad, t))
    }

    @Test fun aSofterPictureStartsFromThePlayersOwn() {
        assertEquals(75, Softer.percent(75, 0)); assertEquals(listOf(66, 57, 48), (1..3).map { Softer.percent(75, it) })
        assertEquals("never mush", 35, Softer.percent(40, 3)); assertEquals("nor sharper than picked", 30, Softer.percent(30, 2))
    }

    @Test fun whyTheGameEndedInPlainWords() {
        assertTrue(LastExit.words(LastExit.LOW_MEMORY, "")!!.contains("ran out of memory"))
        assertTrue(LastExit.words(0, "java.lang.OutOfMemoryError: Java heap space")!!.contains("Minecraft ran out of its own memory"))
        assertNull("closed by the player", LastExit.words(LastExit.ASKED, "")); assertNull(LastExit.words(LastExit.EXITED, "[Render thread/INFO]: Stopping!"))
    }
}
