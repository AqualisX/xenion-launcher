package com.xenoorigin.xenion.ui.skin

import android.annotation.SuppressLint
import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.xenoorigin.xenion.ui.PlayerSilhouette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** ผู้เล่น 3D: ลากนิ้วเพื่อหมุน แตะเพื่อโบกมือ; ระหว่างโหลดสกินหรือโหลดไม่ได้ แสดงตัวเงาแทน */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun SkinView(modifier: Modifier = Modifier, skinHash: String? = null, still: Boolean = false) {
    val context = LocalContext.current
    val renderer = remember { SkinRenderer() }
    var loaded by remember { mutableStateOf(false) }

    // ขยับตามสวิตช์ "Reduce motion" ของแอปเท่านั้น: หลายเครื่องปิดแอนิเมชันของระบบไว้เพื่อความเร็ว แล้ว Steve จะยืนนิ่งสนิท
    androidx.compose.runtime.SideEffect { renderer.reducedMotion = still }
    LaunchedEffect(skinHash) {
        val bmp = withContext(Dispatchers.IO) { skinHash?.let { SkinRepository.load(context, it) } ?: SkinRepository.steve(context) }
        if (bmp != null) { renderer.setSkin(bmp); loaded = true }
    }

    Box(modifier.semantics { contentDescription = "Player model. Drag to turn, tap to wave." }) {
        if (!loaded) PlayerSilhouette(Modifier.fillMaxSize())
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        var view by remember { mutableStateOf<GLSurfaceView?>(null) }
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
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    holder.setFormat(PixelFormat.TRANSLUCENT)
                    setZOrderOnTop(true)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    var lastX = 0f; var lastY = 0f; var moved = 0f
                    setOnTouchListener { _, ev ->
                        when (ev.actionMasked) {
                            MotionEvent.ACTION_DOWN -> { lastX = ev.x; lastY = ev.y; moved = 0f }
                            MotionEvent.ACTION_MOVE -> {
                                val dx = ev.x - lastX; val dy = ev.y - lastY
                                moved += abs(dx) + abs(dy)
                                renderer.yaw += dx * 0.5f
                                renderer.pitch = (renderer.pitch + dy * 0.3f).coerceIn(-25f, 35f)
                                lastX = ev.x; lastY = ev.y
                            }
                            MotionEvent.ACTION_UP -> if (moved < 12f) renderer.wave()
                        }
                        true
                    }
                    view = this
                }
            },
        )
    }
}
