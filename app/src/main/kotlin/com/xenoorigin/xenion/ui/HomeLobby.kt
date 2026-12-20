package com.xenoorigin.xenion.ui

import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

/** The lobby scene behind Home: a loop filmed in our own world (animals, clouds, a slow camera). */
internal object Lobby {
    const val CLIP = "lobby/lobby.mp4"
    const val STILL = "lobby/lobby.jpg"
}

/**
 * Home's world: the lobby loop filling the screen (cropped to fill, like a wallpaper), with its first
 * frame shown until the video draws. With reduce motion on it stays a still picture. The video stops
 * while the app is in the background. On top: a light shade so the panels read well, and pollen
 * drifting in the air.
 */
@Composable
fun LobbyBackdrop(still: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val picture by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { ctx.assets.open(Lobby.STILL).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull() }
    }
    var shown by remember { mutableStateOf(false) }
    val holder = remember { arrayOfNulls<MediaPlayer>(1) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            val p = holder[0] ?: return@LifecycleEventObserver
            runCatching { if (e == Lifecycle.Event.ON_PAUSE && p.isPlaying) p.pause() else if (e == Lifecycle.Event.ON_RESUME) p.start() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); holder[0]?.release(); holder[0] = null }
    }
    Box(modifier.background(Color(0xFF7FA8D8))) {
        if (!still) AndroidView(
            factory = { c ->
                TextureView(c).apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            val p = runCatching {
                                MediaPlayer().apply {
                                    c.assets.openFd(Lobby.CLIP).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                                    isLooping = true
                                    setVolume(0f, 0f)
                                }
                            }.getOrNull() ?: return
                            holder[0]?.release(); holder[0] = p
                            p.setSurface(Surface(st))
                            p.setOnVideoSizeChangedListener { _, vw, vh -> cropToFill(this@apply, vw, vh) }
                            p.setOnInfoListener { _, what, _ -> if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) shown = true; false }
                            p.setOnPreparedListener { it.start() }
                            p.prepareAsync()
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                            holder[0]?.let { p -> runCatching { cropToFill(this@apply, p.videoWidth, p.videoHeight) } }
                        }
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            holder[0]?.release(); holder[0] = null; shown = false
                            return true
                        }
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        val cover by animateFloatAsState(if (shown) 0f else 1f, tween(if (still) 0 else 400), label = "cover")
        picture?.let { if (cover > 0f) Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = cover) }
        // a shade so the glass and text read well: darker for dark mode, a soft white wash at the bottom for light
        val light = Xc.light
        Box(
            Modifier.fillMaxSize().background(
                if (light) Brush.verticalGradient(0f to Color.White.copy(alpha = 0.25f), 0.3f to Color.Transparent, 0.75f to Color.Transparent, 1f to Color.White.copy(alpha = 0.35f))
                else Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.3f to Color.Black.copy(alpha = 0.12f), 0.7f to Color.Black.copy(alpha = 0.15f), 1f to Color.Black.copy(alpha = 0.55f)),
            ),
        )
        if (!still) Pollen(Modifier.fillMaxSize())
    }
}

/** Scales the video so it fills [view] edge to edge, cut evenly on the long side (no stretching). */
private fun cropToFill(view: TextureView, vw: Int, vh: Int) {
    val w = view.width.toFloat(); val h = view.height.toFloat()
    if (vw <= 0 || vh <= 0 || w <= 0f || h <= 0f) return
    val scale = maxOf(w / vw, h / vh)
    val sx = vw * scale / w; val sy = vh * scale / h
    view.setTransform(Matrix().apply { setScale(sx, sy, w / 2f, h / 2f) })
}

/** A few specks of pollen and light floating up and sideways, slow and faint, so the air moves too. */
@Composable
private fun Pollen(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "pollen").animateFloat(0f, 1f, infiniteRepeatable(tween(26_000, easing = LinearEasing)), label = "t")
    val specks = remember { List(22) { i -> floatArrayOf(((i * 37) % 100) / 100f, ((i * 61) % 100) / 100f, 0.6f + (i % 5) * 0.35f, (i % 3).toFloat()) } }
    Canvas(modifier) {
        specks.forEach { (x0, y0, speed, kind) ->
            val p = (t * speed + y0) % 1f
            val x = (x0 + 0.04f * sin((p * 2 * PI * 2 + x0 * 10).toFloat())) * size.width
            val y = (1f - p) * size.height
            val fade = sin((p * PI).toFloat()).coerceAtLeast(0f)
            val r = (1.4f + kind) * density
            val c = if (kind == 2f) Color(0xFFFFF3B0) else Color.White
            drawCircle(c.copy(alpha = 0.10f * fade), r * 3.2f, Offset(x, y))
            drawCircle(c.copy(alpha = 0.55f * fade), r, Offset(x, y))
        }
    }
}
