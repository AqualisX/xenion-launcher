package com.xenoorigin.xenion.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Pictures of how packs and shaders look in the game: wide ones, a few kept while you go along. */
internal object ModCovers {
    const val WIDE = 640
    /** For a picture that fills a whole panel. */
    const val FULL = 1920
    private val kept = LruCache<String, Bitmap>(12)

    /** Mods show their icon; what changes how the game looks shows that, when Modrinth has a picture of it. */
    fun url(h: Hall, p: Piece): String? = p.picture.takeIf { h != Hall.MODS && p.bundle == null }
    private fun key(url: String, side: Int) = if (side == WIDE) url else "$side $url"
    fun cached(url: String, side: Int = WIDE): Bitmap? = kept.get(key(url, side))
    fun load(url: String, ctx: Context, side: Int = WIDE): Bitmap? = cached(url, side) ?: ModIcons.load(url, ctx.cacheDir, side)?.also { kept.put(key(url, side), it) }
    /** Has [p]'s picture ready before its card turns up. */
    fun ready(h: Hall, p: Piece, ctx: Context) { val u = url(h, p); if (u != null) load(u, ctx) else p.icon?.let { ModIcons.load(it, ctx.cacheDir) } }

    /** The project's own colour, dark and quiet enough to stand behind its icon and white words. */
    fun ground(p: Piece): Color {
        if (p.own?.builtIn == true) return Color(0xFF7E1019)
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(p.colour ?: return Color(0xFF3D2529), hsv)
        return Color.hsv(hsv[0], (hsv[1] * 0.75f).coerceAtMost(0.62f), 0.42f)
    }
}

/** The top of a card: how it looks in the game, or its icon standing in its own colour. */
@Composable
internal fun ModCover(h: Hall, p: Piece, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val url = ModCovers.url(h, p)
    val picture by produceState(url?.let { ModCovers.cached(it) }?.asImageBitmap(), url) {
        if (value == null && url != null) value = withContext(Dispatchers.IO) { ModCovers.load(url, ctx)?.asImageBitmap() }
    }
    val ground = when (p.bundle) { null -> ModCovers.ground(p); Bundle.FPS -> Color(0xFFB4141E); else -> Color(0xFF4A3337) }
    BoxWithConstraints(
        modifier.background(Brush.verticalGradient(listOf(ground, Color(ground.red * 0.42f, ground.green * 0.42f, ground.blue * 0.42f))))
            // light from behind the icon
            .drawBehind { drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent), Offset(size.width / 2, size.height * 0.46f), size.minDimension * 0.95f)) },
        contentAlignment = Alignment.Center,
    ) {
        val icon = min(maxHeight * 0.66f, 84.dp)
        val now = picture
        when {
            now != null -> Image(now, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            p.bundle != null -> BundleMark(p.bundle, Modifier.size(icon))
            p.own?.builtIn == true -> XenionMark(icon)
            p.icon != null -> ModIcon(p.icon, icon)
            else -> Box(Modifier.size(icon).clip(soft(18.dp)).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                BasicText(p.title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?", style = Type.Title.copy(fontSize = 34.sp, color = Color.White))
            }
        }
    }
}

/** A bolt for the FPS pack, a star for the essentials. */
@Composable
private fun BundleMark(b: Bundle, modifier: Modifier) = Canvas(modifier) {
    val shape = Path().apply {
        if (b == Bundle.FPS) { moveTo(13.6f, 2f); lineTo(5f, 13.6f); lineTo(11f, 13.6f); lineTo(9.4f, 22f); lineTo(19f, 10f); lineTo(12.8f, 10f); close() }
        else {
            for (i in 0..9) {
                val a = Math.toRadians(-90.0 + i * 36); val r = if (i % 2 == 0) 9.6 else 4.3
                val x = (12 + r * kotlin.math.cos(a)).toFloat(); val y = (12.6 + r * kotlin.math.sin(a)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
    }
    scale(size.minDimension / 24f, Offset.Zero) { drawPath(shape, Color(0xFFFFF3EE)) }
}
