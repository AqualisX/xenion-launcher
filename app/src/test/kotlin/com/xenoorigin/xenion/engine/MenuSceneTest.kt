package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.Sky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MenuSceneTest {
    @get:Rule val tmp = TemporaryFolder()

    private val given = mutableListOf<String>()
    private fun prepare(island: Island, sky: Sky, dark: Boolean = true, still: Boolean = false, ok: Boolean = true) =
        MenuScene.prepare(tmp.root, island, sky, dark, still) { name, to -> given += name; if (ok) to.writeText(name); ok }

    private fun words() = File(tmp.root, "config/aqualis/menu.txt").readLines().associate { it.substringBefore('=') to it.substringAfter('=') }

    @Test fun theGameGetsThePictureOfYourIsland() {
        assertTrue(prepare(Island.AUTUMN, Sky.NIGHT))
        assertEquals(listOf("autumn_night"), given)
        assertEquals("autumn_night", File(tmp.root, "config/aqualis/menu.png").readText())
        assertEquals("autumn_night", words()["key"]); assertEquals("leaves", words()["drift"]); assertEquals("0", words()["still"])
    }

    @Test fun autoGoesWithDarkAndLight() {
        prepare(Island.CHERRY, Sky.AUTO, dark = true); prepare(Island.CHERRY, Sky.AUTO, dark = false)
        assertEquals(listOf("cherry_sunset", "cherry_day"), given)
    }

    @Test fun theSamePictureIsNotMadeTwice() {
        prepare(Island.PINES, Sky.DAY); prepare(Island.PINES, Sky.DAY)
        assertEquals(1, given.size)
        // ...but a change that is only words still reaches the game
        prepare(Island.PINES, Sky.DAY, still = true)
        assertEquals(1, given.size); assertEquals("1", words()["still"])
    }

    @Test fun youStandLeftOfTheMiddleWithYourFeetOnTheGround() {
        for (i in Island.entries) {
            prepare(i, Sky.DAY)
            val (x, y) = words().getValue("feet").split(',').map { it.toFloat() }; val head = words().getValue("head").toFloat()
            assertTrue("$i $x", x in 0.2f..0.45f); assertTrue("$i $y", y in 0.6f..0.95f); assertTrue("$i $head", head in 0.05f..y - 0.3f)
        }
    }

    @Test fun aPictureThatFailsLeavesTheGameItsOwnMenu() {
        assertFalse(prepare(Island.OASIS, Sky.DAY, ok = false))
        assertFalse(File(tmp.root, "config/aqualis/menu.png").exists()); assertFalse(File(tmp.root, "config/aqualis/menu.txt").exists())
    }

    @Test fun theOldDownloadedBackgroundIsCleanedUp() {
        val old = File(tmp.root, "config/aqualis/menu-pack/assets").apply { mkdirs() }; File(old, "a.png").writeText("x")
        val failed = File(tmp.root, "config/aqualis/menu-pack.failed").apply { writeText("1") }
        prepare(Island.CHERRY, Sky.DAY)
        assertFalse(old.exists()); assertFalse(old.parentFile!!.exists()); assertFalse(failed.exists())
    }

    @Test fun everyPictureShipsWithTheApp() {
        for (i in Island.entries) for (s in Sky.entries) for (d in listOf(true, false)) {
            val f = File("src/main/assets/" + MenuScene.asset(MenuScene.key(i, s, d))); assertTrue(f.path, f.isFile)
        }
    }
}
