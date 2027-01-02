package com.xenoorigin.xenion.ui.world

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** An island of ours at a time of day: what a world or server looks like in the launcher. */
data class WorldLook(val island: Island, val sky: Sky) {
    /** Its picture from [LobbyCamera.CHOOSE], without you in it. */
    val picture get() = "worlds/${island.name.lowercase()}_${sky.name.lowercase()}.webp"
}

/**
 * Covers the lobby world with a still picture of another island while that one is made, so that choosing a world answers
 * at once: the picture comes in over the old island, the real one is put under it, and the picture goes again.
 */
internal class Cover {
    private class Sheet(val picture: ImageBitmap) { val there = Animatable(0f); val near = Animatable(1f) }
    private var under by mutableStateOf<Sheet?>(null)
    private var over by mutableStateOf<Sheet?>(null)

    /** Brings in the picture of [look]; true once it covers everything, false when there is none. */
    suspend fun show(assets: AssetManager, look: WorldLook, still: Boolean): Boolean {
        val p = withContext(Dispatchers.IO) { runCatching { assets.open(look.picture).use { BitmapFactory.decodeStream(it) }?.also { it.prepareToDraw() }?.asImageBitmap() }.getOrNull() } ?: return false
        // one that was still coming in stays under this one
        over?.let { under = it }
        val s = Sheet(p); over = s
        if (still) s.there.snapTo(1f)
        else coroutineScope {
            launch { s.near.snapTo(1.07f); s.near.animateTo(1f, tween(520, easing = LinearOutSlowInEasing)) }
            s.there.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
        }
        under = null
        return true
    }

    suspend fun hide(still: Boolean) {
        under = null
        val s = over ?: return
        if (still) s.there.snapTo(0f) else s.there.animateTo(0f, tween(380, easing = FastOutSlowInEasing))
        if (over === s) over = null
    }

    @Composable fun Draw(modifier: Modifier) {
        val sheets = listOfNotNull(under, over)
        if (sheets.isNotEmpty()) Spacer(modifier.drawBehind {
            for (s in sheets) {
                // as high as the screen, like the camera's own picture; wider screens only cut a little off the top
                val k = maxOf(size.height / s.picture.height, size.width / s.picture.width)
                val w = (s.picture.width * k).roundToInt(); val h = (s.picture.height * k).roundToInt()
                scale(s.near.value, Offset(size.width * 0.62f, size.height * 0.5f)) {
                    drawImage(s.picture, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()), dstSize = IntSize(w, h), alpha = s.there.value, filterQuality = FilterQuality.Medium)
                }
            }
        })
    }
}
