package com.xenoorigin.xenion.ui

/**
 * Picks game defaults that fit the phone: how much memory Java gets, how sharp the picture is,
 * whether the phone should hold steady clocks, and how far the game draws on the first start.
 * Everything here is only a starting point; the player's own choices always win.
 */
enum class Tier(val label: String) { LOW("Light"), MID("Balanced"), HIGH("Strong") }

/** What the phone says about itself. [soc] is the chip's model, hardware and board names joined and lower-cased. */
data class Hardware(val totalRamMb: Long, val soc: String, val model: String = "")

object DeviceProfile {
    /** Raise this when the numbers below change, so phones get tuned again once. */
    const val VERSION = 1

    /**
     * Chips whose graphics part is weak for Minecraft (checked against their model/board names):
     * Exynos 1330 (s5e8535, Mali-G68 MP2), Exynos 850, Dimensity 6300/700 (mt6835, mt6833), Helio G99/G85/G80
     * (mt6789, mt6769, mt6768), Snapdragon 680/480/460 (sm6225, sm4350, sm4250).
     */
    private val WEAK_CHIPS = listOf("s5e8535", "exynos 1330", "s5e3830", "mt6835", "mt6833", "mt6789", "mt6769", "mt6768", "mt6765", "sm6225", "sm4350", "sm4250")

    fun tier(hw: Hardware): Tier {
        val weak = WEAK_CHIPS.any { hw.soc.contains(it) }
        return when {
            weak || hw.totalRamMb <= 4608 -> Tier.LOW
            hw.totalRamMb <= 8704 -> Tier.MID
            else -> Tier.HIGH
        }
    }

    /**
     * Java memory in MB by the phone's RAM, never more than about 40% of it so Android keeps room for the system.
     * Android reports a bit less than the sticker: a "4 GB" phone shows about 3.7 GB.
     */
    fun memoryMb(totalRamMb: Long): Int = when {
        totalRamMb <= 3072 -> 1024
        totalRamMb <= 4608 -> 1536
        totalRamMb <= 6656 -> 2048
        totalRamMb <= 8704 -> 3072
        else -> 3584
    }

    /** Render resolution in %. A weaker GPU draws fewer pixels. */
    fun resolutionPercent(tier: Tier): Int = when (tier) { Tier.LOW -> 65; Tier.MID -> 80; Tier.HIGH -> 90 }

    /** Android's sustained-performance mode: steady clocks instead of a fast start and a hot slowdown. */
    fun steadyClocks(tier: Tier): Boolean = tier != Tier.HIGH

    /**
     * options.txt values for the first start. Numbers are only ever lowered (a player's smaller value stays),
     * see [LowMemory.lighten]. Low memory mode comes on top of these.
     */
    fun options(tier: Tier): Map<String, String> = when (tier) {
        Tier.LOW -> linkedMapOf(
            "renderDistance" to "8",
            "simulationDistance" to "6",
            "entityDistanceScaling" to "0.75",
            "biomeBlendRadius" to "1",
            "mipmapLevels" to "2",
            "entityShadows" to "false",
            "menuBackgroundBlurriness" to "0",
        )
        Tier.MID -> linkedMapOf(
            "renderDistance" to "10",
            "simulationDistance" to "8",
            "biomeBlendRadius" to "1",
        )
        Tier.HIGH -> emptyMap()
    }

    /** One line for the Settings page. */
    fun summary(hw: Hardware): String {
        val gb = Math.round(hw.totalRamMb / 1024.0).toInt()
        val t = tier(hw)
        return "${if (hw.model.isNotBlank()) hw.model + " · " else ""}$gb GB RAM → ${t.label} profile"
    }

    fun detect(ctx: android.content.Context): Hardware {
        val am = ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val soc = listOf(android.os.Build.SOC_MANUFACTURER, android.os.Build.SOC_MODEL, android.os.Build.HARDWARE, android.os.Build.BOARD)
            .joinToString(" ").lowercase()
        return Hardware(info.totalMem / 1_048_576, soc, android.os.Build.MODEL ?: "")
    }
}
