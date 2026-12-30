package com.xenoorigin.xenion.ui.skin

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.view.Choreographer
import android.view.TextureView
import kotlin.math.roundToInt

/**
 * A see-through GL view that is a normal part of the screen: unlike a GLSurfaceView on top, it is
 * clipped, scrolled and covered by the views around it like any other, and it follows size changes.
 * It draws [renderer] on its own thread once per screen frame, from when it is shown until it is gone
 * (or [onPause]). With a [pace] it draws no finer and no more often than the phone manages.
 */
class GLTextureView(context: Context, private val renderer: GLSurfaceView.Renderer) : TextureView(context), TextureView.SurfaceTextureListener {
    private var thread: HandlerThread? = null
    @Volatile private var handler: Handler? = null
    private var display: EGLDisplay? = null
    private var eglContext: EGLContext? = null
    private var surface: EGLSurface? = null
    private var config: EGLConfig? = null
    private var texture: SurfaceTexture? = null
    @Volatile private var running = false
    private var width = 0
    private var height = 0
    private var sizeDirty = false
    /** Draw at most once every this many ms (0 = every screen frame); e.g. 33 for about 30 a second. */
    @Volatile var minFrameMs = 0L
    /** Chooses the size of the picture and how often it is drawn; null = the view's own size, every [minFrameMs]. */
    @Volatile var pace: FramePace? = null
    private var scale = 1f
    private var drawn = 0
    private val power by lazy { context.getSystemService(PowerManager::class.java) }
    private var lastDrawNanos = 0L
    /** Called on the main thread after each new picture (the glass over it draws itself again). */
    @Volatile var onFrame: (() -> Unit)? = null
    private val tellFrame = Runnable { onFrame?.invoke() }

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    private val frame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running || surface == null) return
            val player = renderer as? SkinRenderer
            val busy = player?.busy() == true
            val p = pace
            val gap = (p?.gap(busy) ?: if (busy) 0L else minFrameMs) * 1_000_000L
            if (gap > 0 && frameTimeNanos - lastDrawNanos < gap - 6_000_000L) { Choreographer.getInstance().postFrameCallback(this); return }
            lastDrawNanos = frameTimeNanos
            if (p != null && !busy && p.scale() != scale) fit()
            keepSize()
            if (surface == null) return
            if (sizeDirty) { sizeDirty = false; renderer.onSurfaceChanged(null, dots(width), dots(height)) }
            // things move by the screen's own clock, not by when this thread happened to wake up
            player?.frameNanos = frameTimeNanos
            val look = p != null && !busy && ++drawn % LOOK == 0
            val from = if (look) System.nanoTime() else 0L
            renderer.onDrawFrame(null)
            if (look) {
                GLES20.glFinish()
                p!!.took((System.nanoTime() - from) / 1e6f)
                p.saving = power?.isPowerSaveMode == true
            }
            EGL14.eglSwapBuffers(display ?: return, surface ?: return)
            if (onFrame != null) post(tellFrame)
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        val t = HandlerThread("skin-gl", Process.THREAD_PRIORITY_DISPLAY).also { it.start() }
        thread = t
        val h0 = Handler(t.looper).also { handler = it }
        h0.post {
            width = w; height = h; sizeDirty = true
            texture = st; scale = pace?.scale() ?: 1f
            if (scale != 1f) st.setDefaultBufferSize(dots(w), dots(h))
            if (!startGl(st)) return@post
            renderer.onSurfaceCreated(null, null)
            running = true
            Choreographer.getInstance().postFrameCallback(frame)
        }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
        handler?.post { width = w; height = h; sizeDirty = true; if (scale != 1f && surface != null) fit() }
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        val h = handler
        val t = thread
        handler = null; thread = null
        if (h != null && t != null) {
            // finish GL on its own thread before the texture goes away
            val done = java.util.concurrent.CountDownLatch(1)
            h.post {
                running = false
                Choreographer.getInstance().removeFrameCallback(frame)
                stopGl()
                done.countDown()
            }
            done.await(500, java.util.concurrent.TimeUnit.MILLISECONDS)
            t.quitSafely()
        }
        return true
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    /** Stops drawing while the app is in the background. */
    fun onPause() { handler?.post { running = false; Choreographer.getInstance().removeFrameCallback(frame) } }

    fun onResume() {
        handler?.post {
            if (!running && surface != null) { running = true; Choreographer.getInstance().postFrameCallback(frame) }
        }
    }

    private fun dots(size: Int) = (size * scale).roundToInt().coerceAtLeast(1)

    /** Makes the picture the size the [pace] asks for; the view stretches it over its whole place. */
    private fun fit() {
        val st = texture ?: return; val d = display ?: return
        scale = pace?.scale() ?: 1f
        st.setDefaultBufferSize(dots(width), dots(height))
        // the new size only counts for a new surface
        EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        surface?.let { EGL14.eglDestroySurface(d, it) }
        surface = EGL14.eglCreateWindowSurface(d, config, st, intArrayOf(EGL14.EGL_NONE), 0)?.takeIf { it != EGL14.EGL_NO_SURFACE }
        EGL14.eglMakeCurrent(d, surface ?: return, surface, eglContext)
        sizeDirty = true
    }

    /**
     * After the screen was off, Android sets the picture back to the view's own size without a word
     * (TextureView.getTextureLayer), and a smaller drawing would sit in its corner: make it fit again.
     * A chip that won't take the size asked for gets a drawing as big as what it has.
     */
    private fun keepSize() {
        if (scale == 1f || sizeDirty) return
        val d = display ?: return; val s = surface ?: return
        if (!EGL14.eglQuerySurface(d, s, EGL14.EGL_WIDTH, real, 0) || !EGL14.eglQuerySurface(d, s, EGL14.EGL_HEIGHT, real, 1)) return
        if (real[0] <= 0 || real[1] <= 0) return
        if (real[0] == dots(width) && real[1] == dots(height)) { refits = 0; return }
        if (refits < 3) { refits++; fit() } else renderer.onSurfaceChanged(null, real[0], real[1])
    }
    private val real = IntArray(2)
    private var refits = 0

    /** Back on the screen: once the new layer is there, set the size again, also where the chip doesn't tell its real one. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE || !isHardwareAccelerated) return
        viewTreeObserver.registerFrameCommitCallback { handler?.post { if (surface != null && scale != 1f) { refits = 0; fit() } } }
    }

    private fun startGl(st: SurfaceTexture): Boolean {
        val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY) ?: return false
        display = d
        val v = IntArray(2)
        if (!EGL14.eglInitialize(d, v, 0, v, 1)) return false
        // smooth edges and a fine depth where the phone has them; a plain picture where it doesn't
        val config = config(d, depth = 24, samples = 4) ?: config(d, depth = 16, samples = 4) ?: config(d, depth = 24, samples = 0) ?: config(d, depth = 16, samples = 0) ?: return false
        this.config = config
        eglContext = EGL14.eglCreateContext(d, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        if (eglContext == null || eglContext == EGL14.EGL_NO_CONTEXT) { eglContext = null; return false }
        surface = EGL14.eglCreateWindowSurface(d, config, st, intArrayOf(EGL14.EGL_NONE), 0)
        if (surface == null || surface == EGL14.EGL_NO_SURFACE) { surface = null; return false }
        return EGL14.eglMakeCurrent(d, surface, surface, eglContext)
    }

    private fun config(d: EGLDisplay, depth: Int, samples: Int): EGLConfig? {
        val attrs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, depth,
            EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE,
        )
        val found = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
        return if (EGL14.eglChooseConfig(d, attrs, 0, found, 0, 1, n, 0) && n[0] > 0) found[0] else null
    }

    private fun stopGl() {
        val d = display ?: return
        EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        surface?.let { EGL14.eglDestroySurface(d, it) }
        eglContext?.let { EGL14.eglDestroyContext(d, it) }
        EGL14.eglTerminate(d)
        surface = null; eglContext = null; display = null; texture = null
    }

    private companion object {
        /** How many pictures apart the pace is told what one costs. */
        const val LOOK = 20
    }
}
