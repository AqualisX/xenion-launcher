package com.xenoorigin.xenion.ui

import com.xenoorigin.xenion.engine.ClientTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StoreTest {
    private fun modSet(name: String): Set<String> {
        val src = File("../client-mod/src/main/java/com/xenoorigin/xenion/client/KillFx.java").readText()
        val body = Regex("""Set<String> $name = Set\.of\(([^)]*)\)""").find(src)!!.groupValues[1]
        return Regex("\"([a-z]+)\"").findAll(body).map { it.groupValues[1] }.toSet()
    }

    @Test fun freeEffectsMatchTheSettingAndTheMod() {
        val choices = ClientTools.tool("kill_effect")!!.settings.first { it.key == "kill_effect_style" }.choices.map { it.value }.toSet()
        assertEquals(Store.FREE.map { it.id }.toSet(), choices)
        assertEquals(Store.FREE.map { it.id }.toSet(), modSet("FREE"))
        assertEquals(Store.PAID.map { it.id }.toSet(), modSet("PAID"))
    }

    @Test fun pricesAreInRangeAndThePackSaves() {
        assertTrue(Store.PAID.all { it.priceThb in 29..49 })
        assertTrue(Store.PACK_THB < Store.PAID.sumOf { it.priceThb })
        assertTrue(Store.packSaves > 0)
        assertEquals(Store.EFFECTS.size, Store.EFFECTS.map { it.id }.toSet().size)
    }

    @Test fun buyingIsNotOpenYet() = assertFalse(Store.SELLING)
}
