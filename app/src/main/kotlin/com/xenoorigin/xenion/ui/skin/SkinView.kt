package com.xenoorigin.xenion.ui.skin

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.xenoorigin.xenion.ui.PlayerSilhouette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** A move asked for from outside (the Home pose buttons); a new [id] plays it again. */
data class PoseRequest(val action: Action, val id: Int)

/**
 * ผู้เล่น 3D: ลากนิ้วเพื่อหมุน แตะเพื่อโบกมือ (หรือท่าสุ่มเมื่อ [tapRandom]); ระหว่างโหลดสกินหรือโหลดไม่ได้ แสดงตัวเงาแทน
 * [request] = ท่าที่ผู้ใช้เลือก เล่นทันทีเมื่อเปลี่ยน
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun SkinView(
    modifier: Modifier = Modifier,
    skinHash: String? = null,
    still: Boolean = false,
    request: PoseRequest? = null,
    tapRandom: Boolean = false,
    fitMoves: Boolean = false,
    cape: android.graphics.Bitmap? = null,
    /** with [uuid]: an offline player's default skin is read from the game files here */
    gameDir: java.io.File? = null,
    uuid: String? = null,
    /** change this to load the skin again (e.g. after you picked a new one) */
    refresh: Any? = null,
    /** the stand to hold (index into Pose.STANDS); null = switch between them at random */
    stand: Int? = null,
    /** vampire gloves on the hands, and whether their red mist and bats show */
    gloves: Boolean = false,
    glovesAura: Boolean = true,
    /** the vampire wings from the Shop on the back, beating slowly */
    wings: Boolean = false,
    /** the wings' aura: mist dripping off them and bats circling */
    wingsAura: Boolean = true,
    /** an aura from the Shop round the player ("aura_petals"); null = none */
    shopAura: String? = null,
    /** a glowing outline in this colour (ARGB), like the Glowing effect in game; 0 = none */
    outline: Int = 0,
    /** called on a tap (instead of a move), e.g. to change the stand on Home */
    onTap: (() -> Unit)? = null,
    /** a renderer from outside (the lobby world keeps one); null = this view's own */
    renderer: SkinRenderer? = null,
    /** false: only draws (no touch, no screen reader node, no stand-in while loading); the page handles those */
    interactive: Boolean = true,
    /** draw at most once every this many ms (0 = every screen frame) */
    minFrameMs: Long = 0L,
    /** draw only as finely and as often as the phone manages (the lobby world); null = always at the view's own size */
    pace: FramePace? = null,
    /** called on the main thread after each new picture */
    onFrame: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val tap = androidx.compose.runtime.rememberUpdatedState(onTap)
    val own = remember { SkinRenderer() }
    val renderer = renderer ?: own
    val memoKey = listOf(skinHash, uuid, refresh, gameDir?.path)
    var loaded by remember { mutableStateOf(SkinMemo.skin(memoKey)?.also { renderer.setSkin(it.bitmap, it.slim) } != null) }
    LaunchedEffect(request) { request?.let { renderer.play(it.action) } }
    LaunchedEffect(cape) { renderer.setCape(cape) }
    LaunchedEffect(wings) {
        if (!wings) renderer.setWings(null, emptyList())
        else {
            val (bmp, pieces, bats) = SkinMemo.wings ?: withContext(Dispatchers.IO) { SkinMemo.wings(context) }
            renderer.setWings(bmp, pieces, bats)
        }
    }
    LaunchedEffect(shopAura) {
        renderer.setShopAura(shopAura?.removePrefix("aura_"), if (shopAura == null) null else SkinMemo.auras ?: withContext(Dispatchers.IO) { SkinMemo.auras(context) })
    }
    LaunchedEffect(gloves) {
        renderer.setGloves(if (!gloves) null else withContext(Dispatchers.IO) {
            android.graphics.BitmapFactory.decodeResource(context.resources, com.xenoorigin.xenion.R.drawable.gloves_vampire,
                android.graphics.BitmapFactory.Options().apply { inScaled = false })
        })
    }

    // ขยับตามสวิตช์ "Reduce motion" ของแอปเท่านั้น: หลายเครื่องปิดแอนิเมชันของระบบไว้เพื่อความเร็ว แล้ว Steve จะยืนนิ่งสนิท
    androidx.compose.runtime.SideEffect { renderer.reducedMotion = still; renderer.fitMoves = fitMoves; renderer.standPin = stand; renderer.aura = glovesAura; renderer.wingAura = wingsAura; renderer.outline = outline }
    LaunchedEffect(skinHash, uuid, refresh) {
        val skin = SkinMemo.skin(memoKey) ?: withContext(Dispatchers.IO) {
            if (gameDir != null) PlayerSkin.load(context, gameDir, skinHash, uuid)
            else (skinHash?.let { SkinRepository.load(context, it) } ?: SkinRepository.steve(context))?.let { PlayerSkin.Skin(it, false) }
        }
        if (skin != null) { SkinMemo.keep(memoKey, skin); renderer.setSkin(skin.bitmap, skin.slim); loaded = true }
    }

    Box(if (!interactive) modifier else modifier.semantics {
        contentDescription = when { onTap != null -> "Player model. Drag to turn, tap to change how you stand."; tapRandom -> "Player model. Drag to turn, tap for a move."; else -> "Player model. Drag to turn, tap to wave." }
        if (onTap != null) onClick(label = "Change stand") { onTap(); true }
    }) {
        if (!loaded && interactive) PlayerSilhouette(Modifier.fillMaxSize())
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        var view by remember { mutableStateOf<GLTextureView?>(null) }
        DisposableEffect(lifecycle, view) {
            val obs = LifecycleEventObserver { _, e ->
                when (e) { Lifecycle.Event.ON_PAUSE -> view?.onPause(); Lifecycle.Event.ON_RESUME -> view?.onResume(); else -> {} }
            }
            lifecycle.addObserver(obs)
            onDispose { lifecycle.removeObserver(obs) }
        }
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                // a TextureView, not a SurfaceView on top: it stays inside its box, under the UI around it
                GLTextureView(ctx, renderer).apply {
                    this.minFrameMs = minFrameMs; this.pace = pace
                    this.onFrame = onFrame
                    if (!interactive) { view = this; return@apply }
                    var lastX = 0f; var lastY = 0f; var moved = 0f
                    var lastT = 0L; var speed = 0f
                    setOnTouchListener { v, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                lastX = ev.x; lastY = ev.y; moved = 0f; lastT = ev.eventTime; speed = 0f
                                renderer.grab()
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = ev.x - lastX; val dy = ev.y - lastY
                                moved += abs(dx) + abs(dy)
                                renderer.yaw += dx * 0.5f
                                renderer.pitch = (renderer.pitch + dy * 0.3f).coerceIn(-25f, 35f)
                                val dtMs = (ev.eventTime - lastT).coerceAtLeast(1L)
                                // smoothed drag speed (degrees per second) for the flick
                                speed = speed * 0.4f + (dx * 0.5f * 1000f / dtMs) * 0.6f
                                lastX = ev.x; lastY = ev.y; lastT = ev.eventTime
                            }
                            MotionEvent.ACTION_UP -> {
                                // a finger that stopped before lifting doesn't flick
                                val flick = if (ev.eventTime - lastT > 80L) 0f else speed
                                renderer.letGo(if (moved < 12f) 0f else flick)
                                if (moved < 12f) { val t = tap.value; if (t != null) v.post { t() } else if (tapRandom) renderer.playRandom() else renderer.wave() }
                            }
                            MotionEvent.ACTION_CANCEL -> renderer.letGo(0f)
                        }
                        true
                    }
                    view = this
                }
            },
        )
    }
}

/** The last skins and the wing files, kept in memory so a page with the player opens without a wait. */
internal object SkinMemo {
    private val skins = object : LinkedHashMap<List<Any?>, PlayerSkin.Skin>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<List<Any?>, PlayerSkin.Skin>?) = size > 4
    }
    @Volatile var wings: Triple<android.graphics.Bitmap?, List<WingModel.Piece>, android.graphics.Bitmap?>? = null
    @Volatile var auras: android.graphics.Bitmap? = null
    private val raw get() = android.graphics.BitmapFactory.Options().apply { inScaled = false }
    /** The wings' picture and shape, and the gloves' picture their aura's bats are drawn from. Background thread. */
    fun wings(c: android.content.Context) = wings ?: Triple(
        android.graphics.BitmapFactory.decodeResource(c.resources, com.xenoorigin.xenion.R.drawable.wings_vampire, raw),
        WingModel.parse(c.resources.openRawResource(com.xenoorigin.xenion.R.raw.vampire_wings).bufferedReader().use { it.readText() }),
        android.graphics.BitmapFactory.decodeResource(c.resources, com.xenoorigin.xenion.R.drawable.gloves_vampire, raw),
    ).also { wings = it }
    /** The Shop auras' pictures. Background thread. */
    fun auras(c: android.content.Context): android.graphics.Bitmap = auras ?: android.graphics.BitmapFactory.decodeResource(c.resources, com.xenoorigin.xenion.R.drawable.auras, raw).also { auras = it }
    @Synchronized fun skin(key: List<Any?>): PlayerSkin.Skin? = skins[key]
    @Synchronized fun keep(key: List<Any?>, s: PlayerSkin.Skin) { skins[key] = s }
}
