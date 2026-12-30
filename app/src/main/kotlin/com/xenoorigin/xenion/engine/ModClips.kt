package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.soft
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * The short clips recorded in the game for each mod (assets/mod_clips): `<key>.mp4` loops the mod
 * being switched from off to on, `<key>.jpg` is a still with it on, and `index.json` says when in
 * each clip the mod is switched on (ms), so the player can show Off / On over it.
 */
internal object ModClips {
    private const val DIR = "mod_clips"
    @Volatile private var names: Set<String>? = null
    @Volatile private var onAt: Map<String, Int>? = null
    private val thumbs = HashMap<String, ImageBitmap>()

    private fun names(ctx: Context): Set<String> = names ?: (runCatching { ctx.assets.list(DIR)?.toSet() }.getOrNull() ?: emptySet()).also { names = it }

    fun hasClip(ctx: Context, key: String) = "$key.mp4" in names(ctx)

    /** When the mod is switched on in its clip, in ms from the start; 0 if not known. */
    fun onAt(ctx: Context, key: String): Int {
        val m = onAt ?: runCatching {
            val o = JSONObject(ctx.assets.open("$DIR/index.json").bufferedReader().use { it.readText() })
            o.keys().asSequence().associateWith { o.optInt(it) }
        }.getOrDefault(emptyMap()).also { onAt = it }
        return m[key] ?: 0
    }

    /** The still for a mod's card; decoded once and kept. */
    fun thumb(ctx: Context, key: String): ImageBitmap? {
        synchronized(thumbs) { thumbs[key]?.let { return it } }
        if ("$key.jpg" !in names(ctx)) return null
        val b = runCatching { ctx.assets.open("$DIR/$key.jpg").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull() ?: return null
        synchronized(thumbs) { thumbs[key] = b }
        return b
    }

    fun openPlayer(ctx: Context, key: String): MediaPlayer = MediaPlayer().apply {
        ctx.assets.openFd("$DIR/$key.mp4").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        isLooping = true
        setVolume(0f, 0f)
    }
}

/** The still for a mod, loaded off the main thread. */
@Composable
internal fun rememberModThumb(key: String): ImageBitmap? {
    val ctx = LocalContext.current
    val v by produceState<ImageBitmap?>(null, key) { value = withContext(Dispatchers.IO) { ModClips.thumb(ctx, key) } }
    return v
}

// ================================================================== coloured icons

/** Each mod's own colour: a top and bottom shade for its icon tile. */
private val TILE: Map<String, Pair<Long, Long>> = run {
    val red = 0xFFFF7B7B to 0xFFE03E52; val orange = 0xFFFFB067 to 0xFFF2700F; val amber = 0xFFFFD95A to 0xFFF0A000
    val green = 0xFF7BE08C to 0xFF2F9E44; val teal = 0xFF4FE0B5 to 0xFF0CA678; val cyan = 0xFF6FE0EE to 0xFF1098AD
    val blue = 0xFF80C8FF to 0xFF1C7ED6; val indigo = 0xFF9DB1FF to 0xFF4263EB; val violet = 0xFFBBA4FF to 0xFF7048E8
    val grape = 0xFFEBA6FA to 0xFFAE3EC9; val pink = 0xFFFFADC9 to 0xFFD6336C; val slate = 0xFFB9C2CC to 0xFF4D5661
    mapOf(
        "fps" to blue, "ping" to teal, "cps" to orange, "keystrokes" to indigo, "coords" to green, "direction" to red,
        "armor" to slate, "potions" to grape, "clock" to amber, "biome" to green, "speed" to cyan, "day" to amber,
        "session" to violet, "items" to orange, "lyrics" to pink,
        "fullbright" to amber, "crosshair" to red, "outline" to cyan, "motion_blur" to indigo, "low_fire" to orange,
        "no_hurt_cam" to pink, "cape" to blue, "gloves" to red, "kill_effect" to red,
        "sky_colors" to violet, "skybox" to indigo, "time_changer" to orange, "clear_weather" to cyan,
        "zoom" to teal, "freelook" to violet, "waypoints" to red, "badge" to blue, "emotes" to amber, "pause_menu" to slate,
        "toggle_sprint" to green, "chat_time" to blue, "hide_scoreboard" to slate, "own_name" to teal, "shulker_preview" to grape, "bigger_gui" to green,
        "boost" to amber, "dynamic_fps" to green, "steady_fps" to teal, "fps_cap" to blue, "particle_limit" to pink,
        "combo" to orange, "auto_gg" to green, "reach" to cyan, "hitbox" to slate, "wtap" to teal, "target_hud" to red,
        "trajectory" to indigo, "low_hp" to red, "pack_display" to violet, "hit_color" to pink, "item_physics" to amber,
        "sword_trail" to cyan, "hand_sway" to blue, "aura" to violet, "music_hud" to grape, "fight_replay" to indigo,
        "title_screen" to cyan, "arrival" to red,
    )
}

internal fun tileColors(key: String): Pair<Color, Color> = (TILE[key] ?: (0xFF8892A0 to 0xFF3A414B)).let { Color(it.first) to Color(it.second) }

/**
 * A mod's icon: its white line drawing on a tile in the mod's own colour. Off mods keep their
 * colour but quieter, so the list still reads at a glance.
 */
@Composable
internal fun ModTile(key: String, on: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val still = LocalCineStill.current
    val (top, bottom) = tileColors(key)
    val k by animateFloatAsState(if (on) 1f else 0.55f, tween(if (still) 0 else 260), label = "tile")
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.verticalGradient(listOf(top.copy(alpha = k), bottom.copy(alpha = k))))
            .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.24f), 0.6f to Color.Transparent)),
        contentAlignment = Alignment.Center,
    ) { ToolIcon(key, Color.White, Modifier.size(size * 0.6f)) }
}

// ================================================================== clip player

/**
 * Plays a mod's clip on a loop, without sound, with Off / On in the corner as the mod switches.
 * With reduce motion on it shows the still and plays only when tapped.
 */
@Composable
internal fun ClipPlayer(key: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val still = LocalCineStill.current
    if (!remember(key) { ModClips.hasClip(ctx, key) }) return
    val onAt = remember(key) { ModClips.onAt(ctx, key) }
    val thumb = rememberModThumb(key)
    var play by remember(key) { mutableStateOf(!still) }
    var shown by remember(key) { mutableStateOf(false) }
    var pos by remember(key) { mutableIntStateOf(0) }
    var dur by remember(key) { mutableIntStateOf(0) }
    val holder = remember(key) { arrayOfNulls<MediaPlayer>(1) }
    DisposableEffect(key) { onDispose { holder[0]?.release(); holder[0] = null } }
    LaunchedEffect(key, play) {
        while (play) {
            holder[0]?.let { p -> runCatching { if (p.isPlaying) { pos = p.currentPosition; dur = p.duration } } }
            delay(50)
        }
    }
    val (top, bottom) = tileColors(key)
    Box(
        modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(soft(12.dp))
            .background(Brush.linearGradient(listOf(top.copy(alpha = 0.5f), bottom.copy(alpha = 0.7f))))
            .semantics { contentDescription = "Clip of this mod in the game, off and then on" }
            .then(if (!play) Modifier.pressable { play = true } else Modifier),
    ) {
        if (play) AndroidView(
            factory = { c ->
                TextureView(c).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            val p = runCatching { ModClips.openPlayer(c, key) }.getOrNull() ?: return
                            holder[0]?.release(); holder[0] = p
                            p.setSurface(Surface(st))
                            p.setOnInfoListener { _, what, _ -> if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) shown = true; false }
                            p.setOnPreparedListener { it.start() }
                            p.prepareAsync()
                        }
                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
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
        // the still covers the player until its first frame is drawn
        val cover by animateFloatAsState(if (shown) 0f else 1f, tween(if (still) 0 else 220), label = "cover")
        if (thumb != null && cover > 0f) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = cover)
        if (!play) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(18.dp)) {
                    drawPath(androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * 0.18f, 0f); lineTo(size.width, size.height / 2); lineTo(size.width * 0.18f, size.height); close()
                    }, Color.White)
                }
            }
        }
        if (play) {
            val isOn = onAt > 0 && pos >= onAt
            val chip by animateColorAsState(if (isOn) Xc.Accent else Color.Black.copy(alpha = 0.6f), tween(if (still) 0 else 200), label = "chip")
            Row(
                Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50)).background(chip).padding(horizontal = 9.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (isOn) Color.White else Color.White.copy(alpha = 0.5f)))
                Spacer(Modifier.width(5.dp))
                BasicText(if (isOn) "On" else "Off", style = Type.Label.copy(fontSize = 11.sp, color = Color.White))
            }
            // how far through the loop
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.18f))) {
                if (dur > 0) {
                    Box(Modifier.fillMaxWidth(pos / dur.toFloat()).height(3.dp).background(Xc.Accent))
                }
            }
        }
    }
}
