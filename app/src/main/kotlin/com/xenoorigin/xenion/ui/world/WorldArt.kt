package com.xenoorigin.xenion.ui.world

import com.xenoorigin.xenion.R

/** Small pictures of the islands and planets for buttons, made from the 3D world itself (see WorldShots). */
object WorldArt {
    private val ISLANDS = mapOf(
        Island.CHERRY to intArrayOf(R.drawable.world_cherry_morning, R.drawable.world_cherry_day, R.drawable.world_cherry_sunset, R.drawable.world_cherry_night),
        Island.MEADOW to intArrayOf(R.drawable.world_meadow_morning, R.drawable.world_meadow_day, R.drawable.world_meadow_sunset, R.drawable.world_meadow_night),
        Island.AUTUMN to intArrayOf(R.drawable.world_autumn_morning, R.drawable.world_autumn_day, R.drawable.world_autumn_sunset, R.drawable.world_autumn_night),
        Island.PINES to intArrayOf(R.drawable.world_pines_morning, R.drawable.world_pines_day, R.drawable.world_pines_sunset, R.drawable.world_pines_night),
        Island.OASIS to intArrayOf(R.drawable.world_oasis_morning, R.drawable.world_oasis_day, R.drawable.world_oasis_sunset, R.drawable.world_oasis_night),
    )

    fun of(island: Island, sky: Sky, dark: Boolean): Int = ISLANDS.getValue(island)[sky.resolve(dark).ordinal - 1]

    fun of(planet: PlanetKind): Int = when (planet) {
        PlanetKind.GREEN -> R.drawable.planet_green
        PlanetKind.BLOSSOM -> R.drawable.planet_blossom
        PlanetKind.DESERT -> R.drawable.planet_desert
        PlanetKind.FROST -> R.drawable.planet_frost
        PlanetKind.EMBER, PlanetKind.METEOR -> R.drawable.planet_ember
        PlanetKind.CRYSTAL -> R.drawable.planet_crystal
        PlanetKind.COPPER -> R.drawable.planet_copper
        PlanetKind.END -> R.drawable.planet_end
    }
}
