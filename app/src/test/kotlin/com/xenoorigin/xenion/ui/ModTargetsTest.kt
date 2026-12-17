package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModTargetsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun eachGameListsOwnModsThenItsModpacks() {
        val a = tmp.newFolder("a"); val b = tmp.newFolder("b")
        Packs.putModpack(a, Packs.Modpack("1.21.11+fabulously", "Fabulously Optimized", null, "p1"))
        Packs.putModpack(a, Packs.Modpack("26.3+other", "Wrong game", null, "p2"))
        val t = ModTargets.list(listOf("1.21.11" to a, "26.3" to b))
        assertEquals(listOf("1.21.11 · My mods", "1.21.11 · Fabulously Optimized", "26.3 · My mods"), t.map { it.label })
        assertEquals(listOf(true, false, true), t.map { it.own })
    }

    @Test fun currentFollowsTheActiveSetAndFallsBackToOwnMods() {
        val a = tmp.newFolder("a")
        Packs.putModpack(a, Packs.Modpack("1.21.11+fo", "FO", null, "p1"))
        val t = ModTargets.list(listOf("1.21.11" to a))
        assertEquals("1.21.11+fo", ModTargets.current(t, "1.21.11", "1.21.11+fo")?.key)
        assertEquals("1.21.11", ModTargets.current(t, "1.21.11", "1.21.11+gone")?.key)
        assertEquals(null, ModTargets.current(t, "26.3", "26.3"))
    }
}
