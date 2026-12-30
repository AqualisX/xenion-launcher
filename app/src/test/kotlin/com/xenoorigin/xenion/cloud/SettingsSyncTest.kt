package com.xenoorigin.xenion.cloud

import com.xenoorigin.xenion.cloud.SettingsSync.Do
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Settings kept with the Fenix ID: what goes up, what comes down, and which side wins. */
@RunWith(RobolectricTestRunner::class)
class SettingsSyncTest {
    @get:Rule val tmp = TemporaryFolder()
    private val mine = mapOf("launcher.json" to "{\"accent\":\"Red\"}", "client/1.21.11" to "fps=1")

    private fun mark(user: String = "u1", rev: Int = 3, of: Map<String, String> = mine) = SettingsSync.Mark(user, rev, SettingsSync.hash(of))

    @Test fun signingInBringsYourSettingsBack() = assertEquals(Do.PULL, SettingsSync.decide(null, "u1", 5, SettingsSync.hash(mine)))
    @Test fun anotherAccountsMarkMeansNothing() = assertEquals(Do.PULL, SettingsSync.decide(mark(user = "someone"), "u1", 3, SettingsSync.hash(mine)))
    @Test fun aNewAccountGetsWhatThisPhoneHas() = assertEquals(Do.PUSH, SettingsSync.decide(null, "u1", null, SettingsSync.hash(mine)))
    @Test fun nothingChangedNothingSent() = assertEquals(Do.NOTHING, SettingsSync.decide(mark(), "u1", 3, SettingsSync.hash(mine)))
    @Test fun aChangeHereGoesUp() = assertEquals(Do.PUSH, SettingsSync.decide(mark(), "u1", 3, SettingsSync.hash(mine + ("launcher.json" to "{}"))))
    @Test fun aChangeOnAnotherPhoneComesDown() = assertEquals(Do.PULL, SettingsSync.decide(mark(), "u1", 4, SettingsSync.hash(mine)))
    @Test fun changedOnBothTheOneInYourHandWins() = assertEquals(Do.PUSH, SettingsSync.decide(mark(), "u1", 4, SettingsSync.hash(mine + ("launcher.json" to "{}"))))

    @Test fun orderDoesNotMatterToTheHash() =
        assertEquals(SettingsSync.hash(linkedMapOf("a" to "1", "b" to "2")), SettingsSync.hash(linkedMapOf("b" to "2", "a" to "1")))

    @Test fun onlyKnownNamesComeIn() {
        val got = SettingsSync.parse("""{"rev":7,"data":{"launcher.json":"{}","client/1.21.11":"fps=1","client/../../x":"bad","evil":"x","wear.json":5}}""")!!
        assertEquals(7, got.rev); assertEquals(setOf("launcher.json", "client/1.21.11"), got.files.keys)
        assertNull("none kept yet", SettingsSync.parse("null")); assertNull(SettingsSync.parse("<html>"))
    }

    @Test fun markIsRemembered() {
        val dir = tmp.newFolder()
        assertNull(SettingsSync.readMark(dir))
        SettingsSync.writeMark(dir, mark()); assertEquals(mark(), SettingsSync.readMark(dir))
        SettingsSync.forget(dir); assertNull(SettingsSync.readMark(dir))
    }

    @Test fun tooBigIsNotSent() {
        assertFalse(SettingsSync.fits(mapOf("controls/layout.json" to "x".repeat(300_000))))
        assertEquals("the big layout stays home, the rest goes", setOf("launcher.json"), SettingsSync.trim(mapOf("launcher.json" to "{}", "controls/layout.json" to "x".repeat(300_000))).keys)
    }

    @Test fun shopThingsAndTheGamesKeyNeverTravelInTheClientFile() {
        val text = SettingsSync.clientText(mapOf("fps" to "1", "wings" to "1", "gloves" to "1", "shop_cape" to "ember", "shop_aura" to "frost", "ui_mode" to "dark"))
        assertEquals("fps=1", text)
        assertEquals(mapOf("fps" to "0"), SettingsSync.clientValues("fps=0\nwings=1\ntoken=abc\nnope=1\nfps_=2\n"))
    }

    @Test fun phoneOnlyThingsComeBackOnlyToTheSamePhone() {
        val t = SettingsSync.phoneText("Pixel 9", mapOf("java_mb" to "2048"))
        assertEquals(mapOf("java_mb" to "2048"), SettingsSync.phoneValues(t, "Pixel 9"))
        assertEquals(emptyMap<String, String>(), SettingsSync.phoneValues(t, "Pixel 4"))
        assertFalse("the phone's name isn't sent", t.contains("Pixel"))
        assertEquals("2048", JSONObject(t).getJSONObject("values").getString("java_mb"))
    }
}
