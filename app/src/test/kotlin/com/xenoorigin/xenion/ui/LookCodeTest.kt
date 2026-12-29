package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookCodeTest {
    private class MapStore : KeyValue {
        val m = HashMap<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String) { m[key] = value }
    }

    private fun changed() = Settings(MapStore()).apply {
        set(Setting.AppTheme, "Forest"); set(Setting.GlassStyle, "Clear"); set(Setting.GlassTint, 41)
        set(Setting.TabsPlace, "Side"); set(Setting.ShowCoins, false)
    }

    @Test fun aLookTravelsInAShortCode() {
        val code = LookCode.write(changed())
        assertTrue(code, code.startsWith("FENIX1-"))
        assertTrue("${code.length} letters", code.length < 200)
        assertTrue("only letters that survive a chat message", code.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertEquals(mapOf("theme" to "Forest", "glass_style" to "Clear", "glass_tint" to "41", "nav_place" to "Side", "show_coins" to "false"), LookCode.read(code))
    }

    @Test fun findsTheCodeInsideAMessage() {
        val code = LookCode.write(changed())
        assertEquals(LookCode.read(code), LookCode.read("try my look!\n $code  \nit's green"))
    }

    @Test fun usingALookSetsAllOfItAndNothingElse() {
        val mine = Settings(MapStore()).apply { set(Setting.FontSet, "Pixel"); set(Setting.JavaMemory, 2048); set(Setting.UiSize, "Large") }
        LookCode.use(LookCode.read(LookCode.write(changed()))!!, mine)
        assertEquals("Forest", mine.choice(Setting.AppTheme))
        assertEquals("what the look doesn't mention is its default", "Fenix", mine.choice(Setting.FontSet))
        assertEquals(2048, mine.int(Setting.JavaMemory))
        assertEquals("the size that fits this phone stays", "Large", mine.choice(Setting.UiSize))
        assertEquals(LookCode.write(changed()), LookCode.write(mine))
    }

    @Test fun ignoresAnythingThatIsNotALookValue() {
        val code = LookCode.pack("""{"theme":"Nope","glass_tint":"9999","corners":"Round","java_mb":"4096","player_uuid":"x","show_coins":"maybe"}""")
        assertEquals(mapOf("corners" to "Round"), LookCode.read(code))
    }

    @Test fun badCodesAreRefused() {
        for (bad in listOf("", "hello", "FENIX1-", "FENIX1-!!!!", "FENIX1-abcd", LookCode.write(changed()).dropLast(9), "FENIX1-" + "A".repeat(100_000), LookCode.pack("[1,2]"), LookCode.pack("not json")))
            assertNull(bad.take(40), LookCode.read(bad))
        // a small code that unpacks to something huge
        assertNull(LookCode.read(LookCode.pack("""{"theme":"${"a".repeat(2_000_000)}"}""")))
    }

    @Test fun everyReadyMadeLookIsValidAndDifferent() {
        assertEquals("Fenix", LookCode.READY.first().name)
        assertTrue(LookCode.READY.first().values.isEmpty())
        for (l in LookCode.READY) assertEquals(l.name, l.values, LookCode.read(LookCode.pack(org.json.JSONObject(l.values).toString())))
        assertEquals(LookCode.READY.size, LookCode.READY.map { it.values }.toSet().size)
    }

    @Test fun everyReadyMadeLookHasAPlaceOfItsOwn() {
        val places = LookCode.READY.map { it.values["world_place"] to (it.values["world_time"] ?: it.values["ui_mode"]) }
        assertEquals(places.size, places.toSet().size)
    }

    @Test fun coversEverythingInAppearanceExceptWhatFitsOnePhone() {
        val left = Setting.all.filter { SettingsSection.of(it) == SettingsSection.APPEARANCE && it !in LookCode.PARTS }
        assertEquals(setOf(Setting.UiSize, Setting.SimpleWorld, Setting.ReduceMotion, Setting.ButtonSounds, Setting.ButtonParticles), left.toSet())
        assertFalse(LookCode.PARTS.any { SettingsSection.of(it) != SettingsSection.APPEARANCE })
    }
}
