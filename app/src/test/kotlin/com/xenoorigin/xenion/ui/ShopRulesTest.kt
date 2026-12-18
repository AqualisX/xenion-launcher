package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.engine.AqualisList.Deleted
import com.xenoorigin.xenion.engine.ClientTools
import com.xenoorigin.xenion.ui.skin.Cosmetic.AQUA_CROWN
import com.xenoorigin.xenion.ui.skin.Cosmetic.ANGEL_HALO
import com.xenoorigin.xenion.ui.skin.Cosmetic.DRAGON_WINGS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShopRulesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun oneHatAtATime() {
        var w = ShopRules.toggle(emptySet(), AQUA_CROWN, true)
        w = ShopRules.toggle(w, DRAGON_WINGS, true)
        assertEquals(setOf(AQUA_CROWN, DRAGON_WINGS), w)
        w = ShopRules.toggle(w, ANGEL_HALO, true)
        assertEquals(setOf(DRAGON_WINGS, ANGEL_HALO), w)
        assertEquals(setOf(ANGEL_HALO), ShopRules.toggle(w, DRAGON_WINGS, false))
    }

    @Test fun onlyOwnedItemsCount() {
        val chosen = setOf(AQUA_CROWN, DRAGON_WINGS)
        assertEquals(setOf(DRAGON_WINGS), ShopRules.allowed(chosen, listOf("dragon_wings")))
        assertEquals(emptySet<Any>(), ShopRules.allowed(chosen, null)) // offline: nothing
        assertEquals(chosen, ShopRules.parse(ShopRules.format(chosen)))
        assertEquals(setOf(AQUA_CROWN), ShopRules.parse("aqua_crown,made_up,,"))
    }

    @Test fun gameFileKeepsOnlyValidWear() {
        val dir = tmp.root
        assertTrue(ClientTools.save(dir, ClientTools.WEAR, "aqua_crown,dragon_wings"))
        assertEquals("aqua_crown,dragon_wings", ClientTools.read(dir)[ClientTools.WEAR])
        assertFalse(ClientTools.save(dir, ClientTools.WEAR, "Aqua Crown; rm -rf"))
        assertTrue(ClientTools.save(dir, ClientTools.WEAR, ""))
        assertEquals(null, ClientTools.read(dir)[ClientTools.WEAR])
    }

    @Test fun countdownReads() {
        assertEquals("5h 12m", ShopRules.countdown(5 * 3600 + 12 * 60 + 9))
        assertEquals("12m", ShopRules.countdown(12 * 60))
        assertEquals("under a minute", ShopRules.countdown(-4))
    }

    @Test fun deleteMessages() {
        assertTrue(myDataStatus(Deleted.DONE, Deleted.OFFLINE).startsWith("Couldn't reach"))
        assertEquals("Deleted. You never shared your name. Your Aqua Coins wallet is deleted. Sharing is off.", myDataStatus(Deleted.NOTHING, Deleted.DONE))
    }
}
