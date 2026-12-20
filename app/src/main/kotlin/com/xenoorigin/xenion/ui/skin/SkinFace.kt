package com.xenoorigin.xenion.ui.skin

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The front of a skin's head, flat: the 8×8 face with the hat layer laid over it. */
object SkinFace {
    /** [skin] is the 64×64 skin's pixels (ARGB, not premultiplied), row by row. Returns 8×8 ARGB pixels. */
    fun face(skin: IntArray): IntArray {
        require(skin.size == 64 * 64) { "not a 64x64 skin" }
        return IntArray(64) { i ->
            val x = i % 8; val y = i / 8
            val base = skin[(8 + y) * 64 + 8 + x] or (0xFF shl 24) // the face itself is always solid
            val hat = skin[(8 + y) * 64 + 40 + x]
            over(hat, base)
        }
    }

    /** Lays [top] over the solid [bottom] by its alpha. */
    internal fun over(top: Int, bottom: Int): Int {
        val a = (top ushr 24) and 0xFF
        if (a == 0) return bottom
        if (a == 0xFF) return top
        fun ch(shift: Int) = (((top ushr shift) and 0xFF) * a + ((bottom ushr shift) and 0xFF) * (255 - a)) / 255
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun bitmap(skin: Bitmap): Bitmap? {
        if (skin.width != 64 || skin.height != 64) return null
        val px = IntArray(64 * 64)
        skin.getPixels(px, 0, 64, 0, 0, 64, 64)
        return Bitmap.createBitmap(face(px), 8, 8, Bitmap.Config.ARGB_8888)
    }
}

/** The face of the skin the player wears in game (see [PlayerSkin]), sharp pixels, filling [modifier]. */
@Composable
fun SkinFaceImage(skinHash: String?, uuid: String?, gameDir: java.io.File, modifier: Modifier, refresh: Any? = null) {
    val ctx = LocalContext.current
    val face by produceState<ImageBitmap?>(null, skinHash, uuid, refresh) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                PlayerSkin.load(ctx, gameDir, skinHash, uuid)?.let { SkinFace.bitmap(it.bitmap) }?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(modifier.background(com.xenoorigin.xenion.ui.Xc.faint(0.06f))) {
        face?.let { Image(it, contentDescription = null, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None, modifier = Modifier.fillMaxSize()) }
    }
}
