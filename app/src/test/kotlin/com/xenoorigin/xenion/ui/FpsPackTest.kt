package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FpsPackTest {
    @get:Rule val tmp = TemporaryFolder()
    private val data by lazy { tmp.newFolder("data") }
    private val mods by lazy { File(data, "mods").apply { mkdirs() } }
    private fun jar(name: String) = File(mods, name).apply { writeText("x") }
    private fun wants(key: String, tier: Tier = Tier.LOW, before: Int = 0) = FpsPack.wants(data, mods, key, tier, before)
    private fun log(text: String) = File(data, "logs").apply { mkdirs() }.let { File(it, "latest.log").apply { writeText(text); setLastModified(System.currentTimeMillis() + 5_000) } }
    private val drew = "[Render thread/INFO]: Created: 512x256x0 minecraft:textures/atlas/gui.png-atlas\n"

    /** The bug: added for 1.21.11 once, and no other version ever got the speed mods. */
    @Test fun everyVersionGetsItOnce() {
        assertTrue(wants("1.21.11")); FpsPack.added(data, "1.21.11", emptyList())
        assertFalse(wants("1.21.11"))
        assertTrue(wants("26.4.1")); FpsPack.added(data, "26.4.1", emptyList())
        assertFalse(wants("26.4.1")); assertTrue(wants("26.3"))
    }

    @Test fun strongPhonesAndModpacksAreLeftAlone() {
        assertFalse(wants("26.3", Tier.HIGH)); assertTrue(wants("26.3", Tier.MID))
        assertFalse("a modpack brings its own", wants("26.3+fabulous"))
    }

    /** Someone who got it before this was kept per version, and took a mod out again, doesn't get that mod back. */
    @Test fun theVersionThatHasItAlreadyIsNotDoneAgain() {
        jar("sodium-fabric-0.8.jar.disabled")
        assertFalse(wants("1.21.11", before = Modrinth.FPS_PACK_VERSION))
        assertTrue("an older pack gets the new mods", wants("26.3", before = 1))
    }

    @Test fun whenTheGameGetsThroughItsLoadingScreenTheModsStay() {
        jar("sodium.jar"); FpsPack.added(data, "26.3", listOf("sodium")); log(drew)
        repeat(3) { assertNull(FpsPack.check(data, mods, "26.3")) }
        assertTrue(File(mods, "sodium.jar").isFile)
    }

    @Test fun twoStartsThatNeverDrewTurnThemOff() {
        jar("sodium.jar"); jar("lithium.jar"); jar("mine.jar")
        FpsPack.added(data, "26.3", listOf("sodium", "lithium")); log("[main/INFO]: Loading Minecraft\n")
        assertNull("once can be the player closing it", FpsPack.check(data, mods, "26.3"))
        log("[main/INFO]: Loading Minecraft\n")
        assertEquals(2, FpsPack.check(data, mods, "26.3"))
        assertEquals(setOf("sodium.jar.disabled", "lithium.jar.disabled", "mine.jar"), mods.list()!!.toSet())
        assertFalse("not added again", wants("26.3")); assertNull(FpsPack.check(data, mods, "26.3"))
    }

    @Test fun nothingToCheckWithoutATry() { assertNull(FpsPack.check(data, mods, "26.3")); FpsPack.added(data, "26.3", emptyList()); assertNull(FpsPack.check(data, mods, "26.3")) }
}
