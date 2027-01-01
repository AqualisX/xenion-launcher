package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Installs the bundles in every version from what Modrinth really had, and looks whether the mods would start together.
 * Tests have no network, so the answers are saved first: AQUALIS_RECORDED names a folder with lists/<Minecraft version>_<mod>.json
 * (Modrinth's list of versions) and jars/<file name> (only each one's fabric.mod.json is needed). Skipped without it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveBundlesTest {
    @Test fun theModsOfEveryVersionGoTogether() {
        val from = System.getenv("AQUALIS_RECORDED"); assumeTrue(from != null)
        val said = StringBuilder()
        for (v in GameVersions.ALL) for (order in listOf(Bundle.ALL, Bundle.ALL.reversed())) {
            val dir = File.createTempFile("mods", "").let { it.delete(); it.mkdirs(); it }
            for (b in order) {
                val r = ModInstaller.install(b.mods.map { it.slug }, v.id, dir, skipMissing = true,
                    fetch = { u -> File(from, "lists/${v.id}_${u.substringAfter("/project/").substringBefore('/')}.json").readText() },
                    download = { d, to -> File(from, "jars/${d.filename}").copyTo(File(to, d.filename + ".part"), overwrite = true) })
                said.append("${v.id} ${b.id}: ${r.added}, skipped ${r.skipped}\n")
                assertTrue("${v.id} ${b.id}: ${r.skipped}", r.skipped.size <= 1)
            }
            val on = ModCompat.active(dir)
            said.append("   = ${on.filter { it.meta.id in setOf("sodium", "iris", "sodium-extra", "moreculling") }.map { it.meta.id + " " + it.meta.version }}\n")
            assertEquals(v.id, emptyList<String>(), ModCompat.clashes(on).map { (a, b) -> "${a.file.name} with ${b.file.name}" })
            assertEquals(v.id, emptyList<String>(), ModCompat.reconcile(dir, v.id, v.java).turnedOff)
            dir.deleteRecursively()
        }
        File(from, "said.txt").writeText(said.toString())
    }
}
