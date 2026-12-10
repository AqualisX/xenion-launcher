package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LowMemoryTest {
    @Test fun capsMemoryAtOneGigabyteWithoutRaisingIt() {
        assertEquals(1024, LowMemory.memory(3072))
        assertEquals(768, LowMemory.memory(768))
    }

    @Test fun lowersHeavySettingsButNeverRaisesThem() {
        val out = LowMemory.lighten(listOf("renderDistance:12", "simulationDistance:4", "entityShadows:true", "fov:0.0", "renderClouds:\"true\""))
        assertTrue("renderDistance:6" in out)
        assertTrue("simulationDistance:4" in out) // already lower: kept
        assertTrue("entityShadows:false" in out)
        assertTrue("renderClouds:\"false\"" in out)
        assertTrue("fov:0.0" in out)
        assertTrue("biomeBlendRadius:0" in out) // missing: added
    }

    @Test fun nothingChangesTheSecondTime() {
        val once = LowMemory.lighten(listOf("renderDistance:10"))
        assertEquals(once, LowMemory.lighten(once))
    }
}
