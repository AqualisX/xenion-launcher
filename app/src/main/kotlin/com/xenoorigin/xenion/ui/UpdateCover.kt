package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.pixel.PixelFx

/** "3.0.0: A new Fenix" or "3.0.0" -> "3.0": how the picture is named to a screen reader. Nothing that looks like a version: null. */
internal fun coverVersion(text: String): String? =
    Regex("""\b(\d+)\.(\d+)(?:\.(\d+))?\b""").find(text)?.destructured?.let { (a, b, c) -> if (c.isEmpty() || c == "0") "$a.$b" else "$a.$b.$c" }

/**
 * The picture of an update (art/update_cover.py): the Fenix star on white. It opens like a stage: the
 * white settles back as the star comes forward. [version] is only said aloud; the text beside the picture shows it.
 */
@Composable
internal fun UpdateCover(version: String?, modifier: Modifier = Modifier) {
    val up = remember(version) { Animatable(if (PixelFx.reducedMotion) 1f else 0f) }
    LaunchedEffect(version) { up.animateTo(1f, spring(0.7f, 70f)) }
    Box(modifier.clip(soft(14.dp)).semantics { contentDescription = if (version != null) "Fenix Client $version" else "Fenix Client" }, contentAlignment = Alignment.Center) {
        ArtImage(R.drawable.update_back, Modifier.matchParentSize().graphicsLayer { val s = 1.08f - 0.08f * up.value; scaleX = s; scaleY = s })
        ArtImage(R.drawable.update_front, Modifier.matchParentSize().graphicsLayer { val s = 0.94f + 0.06f * up.value; scaleX = s; scaleY = s })
    }
}
