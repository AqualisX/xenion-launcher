package com.xenoorigin.xenion.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileTest {
    // Galaxy A16 5G: Exynos 1330 (s5e8535). Android reports about 3.7 GB for the 4 GB model.
    private val a16x4 = Hardware(3700, "samsung s5e8535 s5e8535 s5e8535", "SM-A166B")
    private val a16x8 = Hardware(7400, "samsung s5e8535 s5e8535 s5e8535", "SM-A166B")

    @Test fun a16With4GbIsLight() {
        assertEquals(Tier.LOW, DeviceProfile.tier(a16x4))
        assertEquals(1536, DeviceProfile.memoryMb(a16x4.totalRamMb))
    }

    @Test fun a16WithMoreRamStaysLightBecauseTheGpuIsWeak() {
        assertEquals(Tier.LOW, DeviceProfile.tier(a16x8))
        assertEquals(3072, DeviceProfile.memoryMb(a16x8.totalRamMb)) // memory still follows the RAM
    }

    @Test fun strongerPhonesGetMore() {
        assertEquals(Tier.MID, DeviceProfile.tier(Hardware(5500, "qualcomm sm7325")))
        assertEquals(Tier.HIGH, DeviceProfile.tier(Hardware(11800, "qualcomm sm8650")))
        assertTrue(DeviceProfile.resolutionPercent(Tier.HIGH) > DeviceProfile.resolutionPercent(Tier.LOW))
    }

    @Test fun javaNeverGetsMoreThanAboutFortyPercentOfRam() {
        listOf(2800L, 3700L, 5500L, 7400L, 11800L).forEach { ram ->
            val mb = DeviceProfile.memoryMb(ram)
            assertTrue("$ram MB RAM gave $mb", mb <= ram * 0.45)
            assertTrue(mb in Setting.javaMemoryRange(ram))
        }
    }

    @Test fun steadyClocksOnForAllButTheStrongest() {
        assertTrue(DeviceProfile.steadyClocks(Tier.LOW) && DeviceProfile.steadyClocks(Tier.MID))
        assertTrue(!DeviceProfile.steadyClocks(Tier.HIGH))
    }

    @Test fun lightTierLowersOnlyAndKeepsSmallerPlayerValues() {
        val before = listOf("renderDistance:12", "simulationDistance:4", "entityShadows:true", "biomeBlendRadius:2")
        val after = LowMemory.lighten(before, DeviceProfile.options(Tier.LOW))
        assertTrue("renderDistance:8" in after)
        assertTrue("simulationDistance:4" in after) // the player's smaller value stays
        assertTrue("entityShadows:false" in after)
        assertTrue("biomeBlendRadius:1" in after)
    }

    @Test fun strongTierChangesNothing() {
        val before = listOf("renderDistance:16")
        assertEquals(before, LowMemory.lighten(before, DeviceProfile.options(Tier.HIGH)))
    }

    @Test fun summaryNamesTheModelAndProfile() {
        assertEquals("SM-A166B · 4 GB RAM → Light profile", DeviceProfile.summary(a16x4))
    }
}
