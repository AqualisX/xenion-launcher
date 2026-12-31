package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.xenoorigin.xenion.R

/** The names players see for the preset banners. */
val BANNER_NAMES = mapOf(
    "tide" to "Tide", "aurora" to "Aurora", "abyss" to "Abyss", "frost" to "Frost",
    "reef" to "Reef", "storm" to "Storm", "nebula" to "Nebula", "midnight" to "Midnight", "custom" to "Your picture",
)

/** The picture of a preset banner: a small scene of 128x40 square pixels (art/gen_banners.py). */
internal fun bannerArt(id: String): Int = when (id) {
    "aurora" -> R.drawable.banner_aurora
    "abyss" -> R.drawable.banner_abyss
    "frost" -> R.drawable.banner_frost
    "reef" -> R.drawable.banner_reef
    "storm" -> R.drawable.banner_storm
    "nebula" -> R.drawable.banner_nebula
    "midnight" -> R.drawable.banner_midnight
    else -> R.drawable.banner_tide
}

/** A profile banner: one of the 8 Fenix presets, or the player's own picture when [id] is "custom" and it has loaded (until then, Tide). */
@Composable
fun ProfileBanner(id: String, custom: ImageBitmap?, modifier: Modifier = Modifier, shape: Shape? = null) {
    val m = (if (shape != null) modifier.clip(shape) else modifier).semantics { contentDescription = "Banner: ${BANNER_NAMES[id] ?: "Tide"}" }
    if (id == "custom" && custom != null) Image(custom, null, m, contentScale = ContentScale.Crop)
    else Image(ImageBitmap.imageResource(bannerArt(id)), null, m, contentScale = ContentScale.Crop, filterQuality = FilterQuality.None)
}
