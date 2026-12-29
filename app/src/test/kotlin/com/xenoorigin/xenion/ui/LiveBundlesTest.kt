package com.xenoorigin.xenion.ui

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Gets the bundles from the real Modrinth, to try them in a real game. Skipped unless AQUALIS_LIVE names a folder:
 *   AQUALIS_LIVE=/tmp/mods ./gradlew :app:testDebugUnitTest --tests '*LiveBundlesTest*'
 * puts them in <folder>/<Minecraft version>/<bundle>.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveBundlesTest {
    @Test fun getThem() {
        val out = System.getenv("AQUALIS_LIVE"); assumeTrue(out != null)
        for (gv in GameVersions.ALL.map { it.id }) for (b in Bundle.ALL) {
            val dir = File(out, "$gv/${b.id}").apply { mkdirs() }
            val r = ModInstaller.install(b.mods.map { it.slug }, gv, dir, skipMissing = true)
            File(out, "$gv/${b.id}.txt").writeText("added ${r.added.size}: ${r.added}\nskipped ${r.skipped}\n")
            assertTrue("$gv ${b.id}: ${r.skipped}", r.added.size >= b.mods.size - 1)
        }
    }
}
