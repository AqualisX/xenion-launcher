package com.xenoorigin.xenion.engine

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Capes and auras from the Shop: one of each at a time, and only what the server says you own. */
@RunWith(RobolectricTestRunner::class)
class WearSlotTest {
    @get:Rule val tmp = TemporaryFolder()
    private val day = 24L * 3600 * 1000
    private val now = 1_000_000_000_000L
    private val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("xenion", 0).also { it.edit().clear().commit() }
    private fun on(dir: java.io.File) = ClientTools.read(dir).let { it["shop_cape"] to it["shop_aura"] }

    @Test fun nothingPickedMeansNothingOn() {
        val dir = tmp.newFolder()
        Wear.sync(prefs, dir, listOf("cape_ember", "aura_frost"), now)
        assertEquals("none" to "none", on(dir))
        assertEquals(false, Wear.wanted(prefs, ClientTools.read(dir)))
    }

    @Test fun oneCapeAndOneAuraAtATime() {
        val dir = tmp.newFolder(); val owned = Wear.CAPE.items + Wear.AURA.items
        Wear.CAPE.choose(prefs, "cape_ember"); Wear.AURA.choose(prefs, "aura_petals")
        Wear.sync(prefs, dir, owned, now); assertEquals("ember" to "petals", on(dir))
        Wear.CAPE.choose(prefs, "cape_night"); Wear.sync(prefs, dir, owned, now); assertEquals("night" to "petals", on(dir))
        Wear.AURA.choose(prefs, null); Wear.sync(prefs, dir, owned, now); assertEquals("night" to "none", on(dir))
        assertEquals(true, Wear.wanted(prefs, ClientTools.read(dir)))
    }

    @Test fun whatYouDontOwnStaysOffEvenWhenTheFileIsEdited() {
        val dir = tmp.newFolder()
        ClientTools.save(dir, "shop_aura", "frost")
        Wear.AURA.choose(prefs, "aura_frost")
        Wear.sync(prefs, dir, listOf("aura_petals"), now); assertEquals("none" to "none", on(dir))
        ClientTools.save(dir, "shop_aura", "frost"); Wear.sync(prefs, dir, null, now); assertEquals("none" to "none", on(dir))
    }

    @Test fun offlineTheLastYesHoldsForAWeek() {
        val dir = tmp.newFolder(); Wear.CAPE.choose(prefs, "cape_forest")
        Wear.sync(prefs, dir, listOf("cape_forest"), now)
        Wear.sync(prefs, dir, null, now + 6 * day); assertEquals("forest", on(dir).first)
        Wear.sync(prefs, dir, null, now + 8 * day); assertEquals("none", on(dir).first)
    }

    @Test fun othersSeeWhatIsOn() {
        assertEquals(emptyList<String>(), Wear.shared(mapOf("shop_cape" to "none", "shop_aura" to "none", "cape" to "1")))
        assertEquals(listOf("vampire_wings", "cape_ember", "aura_frost"), Wear.shared(mapOf("wings" to "1", "cape" to "1", "shop_cape" to "ember", "shop_aura" to "frost")))
        assertEquals("capes are off", emptyList<String>(), Wear.shared(mapOf("cape" to "0", "shop_cape" to "ember")))
        assertEquals("vampire_wings,cape_ember", AqualisList.sharedWear("vampire_wings,cape_ember,hacked"))
    }
}
