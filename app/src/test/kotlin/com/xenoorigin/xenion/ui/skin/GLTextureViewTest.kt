package com.xenoorigin.xenion.ui.skin

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLSurfaceView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.ShadowLooper
import java.time.Duration
import javax.microedition.khronos.opengles.GL10

/** The 3D view against a pretend graphics chip: a window's picture is as big as its texture says when it is shown. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [GLTextureViewTest.Chip::class, GLTextureViewTest.Texture::class])
class GLTextureViewTest {
    @Implements(SurfaceTexture::class)
    class Texture {
        @Volatile var w = 0; @Volatile var h = 0
        @Implementation fun setDefaultBufferSize(width: Int, height: Int) { w = width; h = height }
    }

    @Implements(EGL14::class)
    class Chip {
        companion object {
            @Volatile var w = 0; @Volatile var h = 0
            private var on: Texture? = null
            private fun <T> new(c: Class<T>): T = Shadow.newInstanceOf(c)
            private fun size() { on?.let { w = it.w; h = it.h } }
            @JvmStatic @Implementation fun eglGetDisplay(id: Int): EGLDisplay = new(EGLDisplay::class.java)
            @JvmStatic @Implementation fun eglInitialize(d: EGLDisplay?, a: IntArray?, i: Int, b: IntArray?, j: Int) = true
            @JvmStatic @Implementation fun eglChooseConfig(d: EGLDisplay?, a: IntArray?, i: Int, c: Array<EGLConfig?>, j: Int, n: Int, num: IntArray, k: Int): Boolean { c[0] = new(EGLConfig::class.java); num[0] = 1; return true }
            @JvmStatic @Implementation fun eglCreateContext(d: EGLDisplay?, c: EGLConfig?, s: EGLContext?, a: IntArray?, i: Int): EGLContext = new(EGLContext::class.java)
            @JvmStatic @Implementation fun eglCreateWindowSurface(d: EGLDisplay?, c: EGLConfig?, win: Any?, a: IntArray?, i: Int): EGLSurface { on = Shadow.extract(win); size(); return new(EGLSurface::class.java) }
            @JvmStatic @Implementation fun eglMakeCurrent(d: EGLDisplay?, a: EGLSurface?, b: EGLSurface?, c: EGLContext?) = true
            @JvmStatic @Implementation fun eglDestroySurface(d: EGLDisplay?, s: EGLSurface?) = true
            @JvmStatic @Implementation fun eglDestroyContext(d: EGLDisplay?, c: EGLContext?) = true
            @JvmStatic @Implementation fun eglTerminate(d: EGLDisplay?) = true
            /** The next picture has the size the texture has by now. */
            @JvmStatic @Implementation fun eglSwapBuffers(d: EGLDisplay?, s: EGLSurface?): Boolean { size(); return true }
            @JvmStatic @Implementation fun eglQuerySurface(d: EGLDisplay?, s: EGLSurface?, what: Int, v: IntArray, i: Int): Boolean { v[i] = if (what == EGL14.EGL_WIDTH) w else h; return true }
        }
    }

    /** Remembers how big it last drew, and into how big a picture. */
    private class Drawing : GLSurfaceView.Renderer {
        @Volatile var w = 0; @Volatile var h = 0; @Volatile var last = ""; @Volatile var n = 0
        override fun onSurfaceCreated(gl: GL10?, c: javax.microedition.khronos.egl.EGLConfig?) {}
        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { w = width; h = height }
        override fun onDrawFrame(gl: GL10?) { last = "${w}x$h in ${Chip.w}x${Chip.h}"; n++ }
    }

    private fun draw(d: Drawing, more: Int) {
        val to = d.n + more; val end = System.currentTimeMillis() + 10_000
        while (d.n < to) { check(System.currentTimeMillis() < end) { "it stopped drawing after ${d.n}" }; ShadowSystemClock.advanceBy(Duration.ofMillis(20)); ShadowLooper.idleMainLooper(); Thread.sleep(2) }
    }

    @Test fun theSmallerPictureStillFillsTheViewAfterTheScreenWasOff() {
        val d = Drawing(); val st = SurfaceTexture(0)
        val v = GLTextureView(RuntimeEnvironment.getApplication(), d).apply { pace = FramePace(FramePace.LEVELS.lastIndex) }
        v.onSurfaceTextureAvailable(st, 2000, 920); draw(d, 3)
        assertEquals("840x386 in 840x386", d.last)
        // the screen goes off and on: Android gives the texture a new layer, sets it to the view's own size, and says nothing
        v.onPause(); st.setDefaultBufferSize(2000, 920); v.onResume(); draw(d, 6)
        assertEquals("840x386 in 840x386", d.last)
        v.onSurfaceTextureDestroyed(st)
    }

    @Test fun theSizeIsRightWhenTheViewChanges() {
        val d = Drawing(); val st = SurfaceTexture(0)
        val v = GLTextureView(RuntimeEnvironment.getApplication(), d).apply { pace = FramePace(FramePace.LEVELS.lastIndex) }
        v.onSurfaceTextureAvailable(st, 2000, 920); draw(d, 3)
        st.setDefaultBufferSize(1000, 460); v.onSurfaceTextureSizeChanged(st, 1000, 460); draw(d, 6)
        assertEquals("420x193 in 420x193", d.last)
        v.onSurfaceTextureDestroyed(st)
    }
}
