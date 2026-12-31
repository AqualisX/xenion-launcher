package com.xenoorigin.xenion.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.xenoorigin.xenion.engine.GlovesGate
import com.xenoorigin.xenion.engine.Wear
import com.xenoorigin.xenion.engine.WingsGate
import com.xenoorigin.xenion.ui.world.Island
import com.xenoorigin.xenion.ui.world.PlanetKind
import com.xenoorigin.xenion.ui.world.Sky
import com.xenoorigin.xenion.ui.world.WorldArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * The pictures that come with the app, unpacked away from the main thread and kept. Unpacking one takes a
 * few thousandths of a second on a phone; six of them in the frame a page opens in is a stop you can see.
 */
internal object Art {
    private val kept = ConcurrentHashMap<Int, ImageBitmap>()
    private val reading = Dispatchers.IO.limitedParallelism(2)
    /** The thread the last picture was unpacked on (for the test of exactly that). */
    @Volatile internal var lastReadOn: Thread? = null

    /** The picture if it is there already; asking never unpacks it. */
    fun ready(@DrawableRes id: Int): ImageBitmap? = kept[id]

    suspend fun read(c: Context, @DrawableRes id: Int): ImageBitmap? = kept[id] ?: withContext(reading) {
        kept[id] ?: BitmapFactory.decodeResource(c.resources, id, BitmapFactory.Options().apply { inScaled = false })?.let { b ->
            lastReadOn = Thread.currentThread()
            b.setHasMipMap(true) // drawn much smaller than it is, it stays clear instead of crumbling
            b.prepareToDraw() // handed to the GPU before it is needed, too
            kept.getOrPut(id) { b.asImageBitmap() }
        }
    }

    /** Unpacks what the pages open with, one after the other, while nothing else is going on. */
    suspend fun readAhead(c: Context) { for (id in PAGES) read(c, id) }

    /** The pictures a page can open with, about 14 MB unpacked. */
    val PAGES: List<Int> = (PlanetKind.entries.map { WorldArt.of(it) } + LookCode.READY.map { lookArt(it.name) } + CapeArt.PRESETS.map { it.art } +
        listOfNotNull(itemArt(WingsGate.ITEM), itemArt(GlovesGate.ITEM)) + (Wear.CAPE.items + Wear.AURA.items).mapNotNull { itemArt(it) } + Island.entries.flatMap { i -> Sky.entries.map { WorldArt.of(i, it, dark = true) } }).distinct()

    internal fun forget() = kept.clear()
}

/** One of the app's own pictures. Not there yet: its place stays free, and it comes in softly. */
@Composable
internal fun ArtImage(@DrawableRes id: Int, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop, alpha: Float = 1f) {
    val c = LocalContext.current
    var pic by remember(id) { mutableStateOf(Art.ready(id)) }
    val there = remember(id) { Animatable(if (pic != null) 1f else 0f) }
    LaunchedEffect(id) { if (pic == null) { pic = Art.read(c.applicationContext, id); there.animateTo(1f, tween(160)) } }
    Spacer(modifier.clipToBounds().drawBehind {
        val p = pic ?: return@drawBehind
        val f = contentScale.computeScaleFactor(Size(p.width.toFloat(), p.height.toFloat()), size)
        val w = p.width * f.scaleX; val h = p.height * f.scaleY
        drawImage(p, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha * there.value)
    })
}

/**
 * How many of [n] pieces of a page to make: one more each frame. A long page then opens at once and fills up
 * within a few frames, instead of holding everything still until all of it is made.
 */
@Composable
internal fun inSteps(n: Int, first: Int = 1): Int {
    var made by remember { mutableIntStateOf(first) }
    LaunchedEffect(n) { while (made < n) withFrameNanos { made++ } }
    return minOf(made, n)
}

/** Makes [content] [frames] frames later: what has to answer the finger (the tab, the camera) goes first, the page follows. */
@Composable
internal fun Later(frames: Int = 1, content: @Composable () -> Unit) { if (inSteps(frames, first = 0) >= frames) content() }
