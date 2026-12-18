package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The wings reach the game only while the server says you own them (or within a week offline). */
@RunWith(RobolectricTestRunner::class)
class WingsGateTest {
    @get:Rule val tmp = TemporaryFolder()
    private val day = 24L * 3600 * 1000
    private val now = 1_000_000_000_000L
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("xenion", 0).also { it.edit().clear().commit() }

    @Test fun pickedAndOwnedTurnsThemOnWithoutTouchingTheGloves() {
        val dir = tmp.newFolder()
        prefs.edit().putString(WingsGate.CHOICE, "1").commit()
        assertTrue(WingsGate.sync(prefs, dir, true, now))
        assertEquals("1", ClientTools.read(dir)["wings"])
        assertEquals("0", ClientTools.read(dir)["gloves"])
        assertEquals("on", ClientTools.read(dir)["wings_mist"])
    }

    @Test fun editingTheGameFileGivesNothing() {
        val dir = tmp.newFolder()
        ClientTools.save(dir, "wings", "1") // as if someone edited the file
        prefs.edit().putString(WingsGate.CHOICE, "1").commit()
        assertFalse(WingsGate.sync(prefs, dir, false, now))
        assertEquals("0", ClientTools.read(dir)["wings"])
    }

    @Test fun offlineTheLastYesHoldsForAWeek() {
        val dir = tmp.newFolder()
        prefs.edit().putString(WingsGate.CHOICE, "1").commit()
        WingsGate.sync(prefs, dir, true, now)
        assertTrue(WingsGate.sync(prefs, dir, null, now + 6 * day))
        assertEquals("1", ClientTools.read(dir)["wings"])
        assertFalse(WingsGate.sync(prefs, dir, null, now + 8 * day))
        assertEquals("0", ClientTools.read(dir)["wings"])
    }

    @Test fun takenOffStaysOffEvenWhenOwned() {
        val dir = tmp.newFolder()
        prefs.edit().putString(WingsGate.CHOICE, "0").commit()
        WingsGate.sync(prefs, dir, true, now)
        assertEquals("0", ClientTools.read(dir)["wings"])
    }
}
