package com.xenoorigin.xenion.cloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CardsTest {
    private val hash = "ab12".repeat(10)
    @Test fun readsACard() {
        val c = Cards.parse("""{"id":"11111111-1111-1111-1111-111111111111","name":"Kim","banner":"aurora","avatar":"ember","frame":"gold","accent":"teal","about":"hi","mc_name":"Kim_MC","skin":"$hash","slim":true,"since":"2026-12-01","shown":["explorer","bogus!"],"badges":4,"cape":"mark","gloves":"vampire","wear":["wings","aura_frost","rm -rf"]}""")!!
        assertEquals("Kim", c.name); assertEquals("ember", c.look.avatar); assertEquals(listOf("explorer"), c.look.shown); assertEquals(hash, c.skin); assertTrue(c.slim)
        assertEquals(listOf("wings", "aura_frost"), c.wear); assertEquals("vampire", c.gloves); assertEquals("mark", c.cape); assertEquals(4, c.badges)
    }
    @Test fun oddValuesFallBack() {
        val c = Cards.parse("""{"id":"11111111-1111-1111-1111-111111111111","name":"<b>","banner":"http://x","avatar":"../x","frame":"huge","accent":"#fff","about":null,"skin":"http://evil/x.png","badges":-3}""")!!
        assertEquals(Look(), c.look); assertNull(c.skin); assertEquals("New player", c.name); assertEquals(0, c.badges)
        assertNull(Cards.parse("""{"id":"x"}""")); assertNull(Cards.parse("null"))
    }
    @Test fun aLookIsKeptOnThePhone() {
        val l = Look("custom", "petals", "gold", "Building all day", listOf("explorer"), "storm")
        assertEquals(l, Look.of(l.text())); assertEquals(Look(), Look.of("junk")); assertEquals(Look(), Look.of(null))
    }
    @Test fun aboutIsOneShortLine() = assertEquals("a b", Look.about("  a\n\tb  ")).also { assertEquals(120, Look.about("x".repeat(500)).length) }
}
