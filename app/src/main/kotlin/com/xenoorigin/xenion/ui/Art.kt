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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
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

    private data class Small(val id: Int, val w: Int, val h: Int)
    private val small = android.util.LruCache<Small, ImageBitmap>(40)
    fun smallReady(@DrawableRes id: Int, w: Int, h: Int): ImageBitmap? = small[Small(id, w, h)]

    /**
     * The picture made exactly [w] x [h], every point the mean of all it covers. The GPU only mixes the two
     * nearest of its half-size copies, which makes a picture shown at a third of its size soft.
     */
    suspend fun smaller(@DrawableRes id: Int, from: ImageBitmap, w: Int, h: Int): ImageBitmap = smallReady(id, w, h) ?: withContext(Dispatchers.Default) {
        val b = from.asAndroidBitmap(); val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        android.graphics.Bitmap.createBitmap(shrink(px, b.width, b.height, w, h), w, h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
            .also { it.prepareToDraw(); small.put(Small(id, w, h), it) }
    }

    /** [px] ([w] x [h], ARGB) made [tw] x [th] by averaging what each new point covers, see-through ones counting less. */
    internal fun shrink(px: IntArray, w: Int, h: Int, tw: Int, th: Int): IntArray {
        val out = IntArray(tw * th)
        for (y in 0 until th) {
            val y0 = y * h / th.toFloat(); val y1 = (y + 1) * h / th.toFloat()
            for (x in 0 until tw) {
                val x0 = x * w / tw.toFloat(); val x1 = (x + 1) * w / tw.toFloat()
                var a = 0f; var r = 0f; var g = 0f; var b = 0f; var all = 0f
                var sy = y0.toInt()
                while (sy < y1 && sy < h) {
                    val ky = minOf(y1, sy + 1f) - maxOf(y0, sy.toFloat())
                    var sx = x0.toInt()
                    while (sx < x1 && sx < w) {
                        val k = ky * (minOf(x1, sx + 1f) - maxOf(x0, sx.toFloat())); val c = px[sy * w + sx]; val ca = (c ushr 24) * k
                        all += k; a += ca; r += (c shr 16 and 255) * ca; g += (c shr 8 and 255) * ca; b += (c and 255) * ca
                        sx++
                    }
                    sy++
                }
                if (a > 0f) out[y * tw + x] = ((a / all).roundToInt() shl 24) or ((r / a).roundToInt() shl 16) or ((g / a).roundToInt() shl 8) or (b / a).roundToInt()
            }
        }
        return out
    }

    internal fun forget() { kept.clear(); small.evictAll() }
}

/** One of the app's own pictures. Not there yet: its place stays free, and it comes in softly. */
@Composable
internal fun ArtImage(@DrawableRes id: Int, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop, alpha: Float = 1f) {
    val c = LocalContext.current
    var pic by remember(id) { mutableStateOf(Art.ready(id)) }
    val there = remember(id) { Animatable(if (pic != null) 1f else 0f) }
    LaunchedEffect(id) { if (pic == null) { pic = Art.read(c.applicationContext, id); there.animateTo(1f, tween(160)) } }
    // shown well below its own size: a copy made for exactly this size stays sharp
    var place by remember { mutableStateOf(IntSize.Zero) }
    fun sized(p: ImageBitmap): IntSize? {
        if (place.width <= 0 || place.height <= 0) return null
        val f = contentScale.computeScaleFactor(Size(p.width.toFloat(), p.height.toFloat()), Size(place.width.toFloat(), place.height.toFloat()))
        return IntSize((p.width * f.scaleX).roundToInt(), (p.height * f.scaleY).roundToInt()).takeIf { f.scaleX < 0.75f && f.scaleY < 0.75f && it.width in 1..480 && it.height in 1..480 }
    }
    var fit by remember(id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(id, pic, place) { val p = pic ?: return@LaunchedEffect; fit = sized(p)?.let { Art.smaller(id, p, it.width, it.height) } }
    Spacer(modifier.clipToBounds().onSizeChanged { place = it }.drawBehind {
        val whole = pic ?: return@drawBehind
        val f = contentScale.computeScaleFactor(Size(whole.width.toFloat(), whole.height.toFloat()), size)
        val w = whole.width * f.scaleX; val h = whole.height * f.scaleY
        val p = (fit ?: Art.smallReady(id, w.roundToInt(), h.roundToInt()))?.takeIf { it.width == w.roundToInt() && it.height == h.roundToInt() } ?: whole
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
