package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PadActionsTest {
    private val options = """
        version:4900
        key_key.jump:key.keyboard.g
        key_key.attack:key.mouse.left
        key_key.smoothCamera:key.keyboard.unknown
        key_key.hotbar.3:key.keyboard.3
        key_key.debug.crash:key.keyboard.c
        key_key.xaero.open_map:key.keyboard.m
        key_iris.keybind.shaderPackSelection:key.keyboard.o
        key_key.modmenu.open_menu:key.keyboard.unknown
        key_zoomKey:key.keyboard.keypad.4
    """.trimIndent()

    @Test fun readsTheGamesKeys() {
        val b = PadActions.binds(options)
        assertEquals(71, b["key.jump"]); assertEquals(-3, b["key.attack"]); assertEquals(77, b["key.xaero.open_map"]); assertEquals(324, b["zoomKey"])
        assertNull("no key set", b["key.smoothCamera"])
        assertEquals(emptyMap<String, Int>(), PadActions.binds("")); assertEquals(emptyMap<String, Int>(), PadActions.binds("key_\nkey_a\nkey_:"))
    }

    @Test fun usesTheKeysThePlayerSetAndListsTheOnesOfMods() {
        val g = PadActions.groups(PadActions.binds(options))
        assertEquals(listOf(71), g[0].actions.first { it.name == "Jump" }.keys)
        assertEquals("not set in the game: the usual key", listOf(340), g[0].actions.first { it.name == "Sneak" }.keys)
        val mods = g.last(); assertEquals("Your mods", mods.name)
        assertEquals(listOf("Zoom key" to null, "Shader pack selection" to "Iris", "Open map" to "Xaero"), mods.actions.map { it.name to it.from })
        assertTrue("no mods, no group", PadActions.groups().none { it.name == "Your mods" })
    }

    @Test fun keysHaveNames() {
        assertEquals("Ctrl + Q", PadActions.keysName(listOf(341, 81, 0, 0))); assertEquals("F5", PadActions.keyName(294)); assertEquals("Num 4", PadActions.keyName(324))
        assertEquals("every key on the board once", PadActions.BOARD.flatten().size, PadActions.BOARD.flatten().toSet().size)
        PadActions.BOARD.flatten().forEach { assertTrue("$it", !PadActions.keyName(it).startsWith("Key ")) }
    }

    @Test fun everyActionHasANameAndAnIconWeHave() {
        PadActions.groups().forEach { g ->
            assertTrue(g.icon, Ph.has(g.icon)); assertEquals("names are told apart", g.actions.size, g.actions.map { it.name }.toSet().size)
            g.actions.forEach { a -> a.icon?.let { assertTrue(it, Ph.has(it)) }; assertTrue(a.keys.size in 1..PadActions.MOST) }
        }
    }

    @Test fun theWheelTurnsTheRightWay() {
        val hotbar = PadActions.groups().first { it.name == "Hotbar" }.actions
        // the engine's -7 turns the wheel down, which is the next slot in the game, and -8 up
        assertEquals(listOf(-7), hotbar.first { it.name == "Next slot" }.keys); assertEquals(listOf(-8), hotbar.first { it.name == "Slot before" }.keys)
    }
}
