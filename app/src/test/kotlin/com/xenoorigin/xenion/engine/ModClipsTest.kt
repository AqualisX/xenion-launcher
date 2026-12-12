package com.xenoorigin.xenion.engine

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Every in-game mod has its recorded clip, still, switch-on time and its own icon colour. */
@RunWith(RobolectricTestRunner::class)
class ModClipsTest {
    private val dir = listOf(File("src/main/assets/mod_clips"), File("app/src/main/assets/mod_clips")).first { it.isDirectory }

    @Test fun everyModHasAClipAndStill() {
        val index = JSONObject(File(dir, "index.json").readText())
        ClientTools.TOOLS.forEach { t ->
            assertTrue("${t.key}.mp4", File(dir, "${t.key}.mp4").length() > 10_000)
            assertTrue("${t.key}.jpg", File(dir, "${t.key}.jpg").length() > 2_000)
            val at = index.optInt(t.key, -1)
            assertTrue("${t.key} switch-on time $at", at in 200..4000)
        }
        // nothing left over from a mod that no longer exists
        val keys = ClientTools.TOOLS.map { it.key }.toSet()
        dir.listFiles()!!.filter { it.extension == "mp4" || it.extension == "jpg" }.forEach { assertTrue(it.name, it.nameWithoutExtension in keys) }
        assertEquals(keys, index.keys().asSequence().toSet())
    }

    @Test fun everyModHasItsOwnColour() {
        val fallback = tileColors("no-such-mod")
        ClientTools.TOOLS.forEach { assertNotEquals(it.key, fallback, tileColors(it.key)) }
    }
}
