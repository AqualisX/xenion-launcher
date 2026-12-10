package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ClientToolsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun everythingStartsOff() {
        assertTrue(ClientTools.read(tmp.root).values.none { it })
        assertEquals(ClientTools.TOOLS.size, ClientTools.read(tmp.root).size)
    }

    @Test fun keepsChoicesAndChangesTokenEachLaunch() {
        val first = ClientTools.prepare(tmp.root)
        assertEquals(32, first.length)
        ClientTools.save(tmp.root, "keystrokes", true)
        ClientTools.save(tmp.root, "not-a-tool", true)
        assertEquals(first, ClientTools.token(tmp.root))
        val second = ClientTools.prepare(tmp.root)
        assertNotEquals(first, second)
        val v = ClientTools.read(tmp.root)
        assertTrue(v.getValue("keystrokes"))
        assertFalse(v.getValue("zoom"))
        assertFalse(v.containsKey("not-a-tool"))
        val text = ClientTools.file(tmp.root).readText()
        assertTrue(text.contains("keystrokes=1"))
        assertTrue(text.contains("token=$second"))
    }

    @Test fun messagesMatchWhatTheModReads() {
        assertEquals("abc set toggle_sprint 1", ClientTools.setMessage("abc", "toggle_sprint", true))
        assertEquals("abc zoom 0", ClientTools.zoomMessage("abc", false))
    }
}
