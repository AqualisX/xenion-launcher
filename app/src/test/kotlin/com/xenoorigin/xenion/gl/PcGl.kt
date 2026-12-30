package com.xenoorigin.xenion.gl

import android.graphics.Bitmap
import android.opengl.GLUtils
import org.lwjgl.BufferUtils
import org.lwjgl.egl.EGL14
import org.lwjgl.opengles.GLES
import org.lwjgl.opengles.GLES20
import org.lwjgl.opengles.GLES30
import org.lwjgl.system.MemoryStack
import org.lwjgl.system.MemoryUtil
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.nio.Buffer
import java.nio.ByteBuffer

/**
 * Real OpenGL ES for tests: Android's GLES20 calls go to the PC's own library, drawing off screen.
 * With it the app's real 3D code makes real pictures. Needs Mesa (libEGL, libGLESv2).
 */
object PcGl {
    private var ready = false
    private var colour = 0
    private var w = 0; private var h = 0

    /** Starts (once) and makes a [width] × [height] picture to draw into; false when this PC can't. */
    fun start(width: Int, height: Int): Boolean {
        if (!ready) {
            // the off-screen display has no window behind it (0), which the library's own checks refuse
            org.lwjgl.system.Configuration.DISABLE_CHECKS.set(true)
            val ok = runCatching {
                val dpy = org.lwjgl.egl.EGL15.eglGetPlatformDisplay(0x31DD /* surfaceless */, 0L, null as org.lwjgl.PointerBuffer?)
                MemoryStack.stackPush().use { s ->
                    check(EGL14.eglInitialize(dpy, s.mallocInt(1), s.mallocInt(1)))
                    EGL14.eglBindAPI(EGL14.EGL_OPENGL_ES_API)
                    val cfg = s.mallocPointer(1); val n = s.mallocInt(1)
                    check(EGL14.eglChooseConfig(dpy, s.ints(EGL14.EGL_SURFACE_TYPE, 0, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE), cfg, n) && n[0] > 0)
                    val ctx = EGL14.eglCreateContext(dpy, cfg[0], 0L, s.ints(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE))
                    check(ctx != 0L && EGL14.eglMakeCurrent(dpy, 0L, 0L, ctx))
                }
                GLES.createCapabilities()
            }
            if (ok.isFailure) { println("no OpenGL ES on this PC: ${ok.exceptionOrNull()?.stackTraceToString()?.take(900)}"); return false }
            ready = true
        }
        w = width; h = height
        val multi = GLES20.glGenFramebuffers(); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, multi)
        fun store(format: Int, at: Int) {
            val r = GLES20.glGenRenderbuffers(); GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, r)
            GLES30.glRenderbufferStorageMultisample(GLES20.GL_RENDERBUFFER, 4, format, width, height)
            GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, at, GLES20.GL_RENDERBUFFER, r)
        }
        store(GLES30.GL_RGBA8, GLES20.GL_COLOR_ATTACHMENT0); store(GLES30.GL_DEPTH_COMPONENT24, GLES20.GL_DEPTH_ATTACHMENT)
        check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE)
        colour = multi
        return true
    }

    /** What has been drawn, as a picture; [clear] keeps what is see-through (light counts as solid as it is bright). */
    fun picture(clear: Boolean = false): java.awt.image.BufferedImage {
        val flat = GLES20.glGenFramebuffers(); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, flat)
        val r = GLES20.glGenRenderbuffers(); GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, r)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES30.GL_RGBA8, w, h)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_RENDERBUFFER, r)
        GLES20.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, colour); GLES20.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, flat)
        GLES30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GLES20.GL_COLOR_BUFFER_BIT, GLES20.GL_NEAREST)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, flat)
        val b = BufferUtils.createByteBuffer(w * h * 4)
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b)
        val e = GLES20.glGetError(); if (e != 0) println("GL error $e")
        val img = java.awt.image.BufferedImage(w, h, if (clear) java.awt.image.BufferedImage.TYPE_INT_ARGB else java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) {
            val i = ((h - 1 - y) * w + x) * 4
            if (clear) {
                val c = IntArray(4) { b[i + it].toInt() and 255 }; val a = c.max()
                img.setRGB(x, y, if (a == 0) 0 else (a shl 24) or (c[0] * 255 / a shl 16) or (c[1] * 255 / a shl 8) or (c[2] * 255 / a)); continue
            }
            img.setRGB(x, y, ((b[i].toInt() and 255) shl 16) or ((b[i + 1].toInt() and 255) shl 8) or (b[i + 2].toInt() and 255))
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, colour); GLES20.glDeleteFramebuffers(flat); GLES20.glDeleteRenderbuffers(r)
        return img
    }
}

@Suppress("unused", "TooManyFunctions")
@Implements(android.opengl.GLES20::class)
class PcGles20 {
    companion object {
        private fun at(b: Buffer?): Long = when (b) { null -> 0L; is ByteBuffer -> MemoryUtil.memAddress(b); is java.nio.FloatBuffer -> MemoryUtil.memAddress(b); else -> error("buffer") }
        @Implementation @JvmStatic fun glActiveTexture(a: Int) = GLES20.glActiveTexture(a)
        @Implementation @JvmStatic fun glAttachShader(a: Int, b: Int) = GLES20.glAttachShader(a, b)
        @Implementation @JvmStatic fun glBindBuffer(a: Int, b: Int) = GLES20.glBindBuffer(a, b)
        @Implementation @JvmStatic fun glBindTexture(a: Int, b: Int) = GLES20.glBindTexture(a, b)
        @Implementation @JvmStatic fun glBlendFunc(a: Int, b: Int) = GLES20.glBlendFunc(a, b)
        @Implementation @JvmStatic fun glBufferData(t: Int, size: Int, d: Buffer?, use: Int) = GLES20.nglBufferData(t, size.toLong(), at(d), use)
        @Implementation @JvmStatic fun glClear(a: Int) = GLES20.glClear(a)
        @Implementation @JvmStatic fun glClearColor(r: Float, g: Float, b: Float, a: Float) = GLES20.glClearColor(r, g, b, a)
        @Implementation @JvmStatic fun glCompileShader(a: Int) = GLES20.glCompileShader(a)
        @Implementation @JvmStatic fun glCreateProgram(): Int = GLES20.glCreateProgram()
        @Implementation @JvmStatic fun glCreateShader(a: Int): Int = GLES20.glCreateShader(a)
        @Implementation @JvmStatic fun glDeleteTextures(n: Int, a: IntArray, o: Int) = GLES20.glDeleteTextures(a[o])
        @Implementation @JvmStatic fun glCullFace(a: Int) = GLES20.glCullFace(a)
        @Implementation @JvmStatic fun glFrontFace(a: Int) = GLES20.glFrontFace(a)
        @Implementation @JvmStatic fun glDepthFunc(a: Int) = GLES20.glDepthFunc(a)
        @Implementation @JvmStatic fun glDepthMask(a: Boolean) = GLES20.glDepthMask(a)
        @Implementation @JvmStatic fun glDisable(a: Int) = GLES20.glDisable(a)
        @Implementation @JvmStatic fun glDisableVertexAttribArray(a: Int) = GLES20.glDisableVertexAttribArray(a)
        @Implementation @JvmStatic fun glDrawArrays(a: Int, b: Int, c: Int) = GLES20.glDrawArrays(a, b, c)
        @Implementation @JvmStatic fun glEnable(a: Int) = GLES20.glEnable(a)
        @Implementation @JvmStatic fun glEnableVertexAttribArray(a: Int) = GLES20.glEnableVertexAttribArray(a)
        @Implementation @JvmStatic fun glGenBuffers(n: Int, a: IntArray, o: Int) { for (i in 0 until n) a[o + i] = GLES20.glGenBuffers() }
        @Implementation @JvmStatic fun glGenTextures(n: Int, a: IntArray, o: Int) { for (i in 0 until n) a[o + i] = GLES20.glGenTextures() }
        @Implementation @JvmStatic fun glGenerateMipmap(a: Int) = GLES20.glGenerateMipmap(a)
        @Implementation @JvmStatic fun glGetAttribLocation(p: Int, n: String): Int = GLES20.glGetAttribLocation(p, n)
        @Implementation @JvmStatic fun glGetUniformLocation(p: Int, n: String): Int = GLES20.glGetUniformLocation(p, n)
        @Implementation @JvmStatic fun glGetShaderInfoLog(a: Int): String = GLES20.glGetShaderInfoLog(a)
        @Implementation @JvmStatic fun glGetShaderiv(s: Int, n: Int, a: IntArray, o: Int) { a[o] = GLES20.glGetShaderi(s, n); if (n == GLES20.GL_COMPILE_STATUS && a[o] == 0) println("SHADER " + GLES20.glGetShaderInfoLog(s)) }
        @Implementation @JvmStatic fun glLinkProgram(a: Int) { GLES20.glLinkProgram(a); if (GLES20.glGetProgrami(a, GLES20.GL_LINK_STATUS) == 0) println("PROGRAM " + GLES20.glGetProgramInfoLog(a)) }
        @Implementation @JvmStatic fun glPixelStorei(a: Int, b: Int) = GLES20.glPixelStorei(a, b)
        @Implementation @JvmStatic fun glShaderSource(a: Int, s: String) = GLES20.glShaderSource(a, s)
        @Implementation @JvmStatic fun glTexImage2D(t: Int, l: Int, f: Int, w: Int, h: Int, b: Int, f2: Int, ty: Int, d: Buffer?) = GLES20.nglTexImage2D(t, l, f, w, h, b, f2, ty, at(d))
        @Implementation @JvmStatic fun glTexParameteri(a: Int, b: Int, c: Int) = GLES20.glTexParameteri(a, b, c)
        @Implementation @JvmStatic fun glUniform1f(a: Int, b: Float) = GLES20.glUniform1f(a, b)
        @Implementation @JvmStatic fun glUniform1i(a: Int, b: Int) = GLES20.glUniform1i(a, b)
        @Implementation @JvmStatic fun glUniform2f(a: Int, b: Float, c: Float) = GLES20.glUniform2f(a, b, c)
        @Implementation @JvmStatic fun glUniform4f(a: Int, b: Float, c: Float, d: Float, e: Float) = GLES20.glUniform4f(a, b, c, d, e)
        @Implementation @JvmStatic fun glUniform3fv(a: Int, n: Int, v: FloatArray, o: Int) = GLES20.glUniform3fv(a, v.copyOfRange(o, o + 3 * n))
        @Implementation @JvmStatic fun glUniform4fv(a: Int, n: Int, v: FloatArray, o: Int) = GLES20.glUniform4fv(a, v.copyOfRange(o, o + 4 * n))
        @Implementation @JvmStatic fun glUniformMatrix4fv(a: Int, n: Int, t: Boolean, v: FloatArray, o: Int) = GLES20.glUniformMatrix4fv(a, t, v)
        @Implementation @JvmStatic fun glUseProgram(a: Int) = GLES20.glUseProgram(a)
        @Implementation @JvmStatic fun glVertexAttribPointer(i: Int, s: Int, t: Int, n: Boolean, st: Int, b: Buffer) = GLES20.nglVertexAttribPointer(i, s, t, n, st, at(b))
        @Implementation @JvmStatic fun glVertexAttribPointer(i: Int, s: Int, t: Int, n: Boolean, st: Int, off: Int) = GLES20.glVertexAttribPointer(i, s, t, n, st, off.toLong())
        @Implementation @JvmStatic fun glViewport(a: Int, b: Int, c: Int, d: Int) = GLES20.glViewport(a, b, c, d)
    }
}

@Implements(GLUtils::class)
class PcGlUtils {
    companion object {
        @Implementation @JvmStatic fun texImage2D(t: Int, level: Int, bmp: Bitmap, border: Int) {
            val px = IntArray(bmp.width * bmp.height); bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            val b = BufferUtils.createByteBuffer(px.size * 4)
            for (c in px) { b.put((c shr 16).toByte()); b.put((c shr 8).toByte()); b.put(c.toByte()); b.put((c ushr 24).toByte()) }
            b.flip()
            GLES20.glTexImage2D(t, level, GLES20.GL_RGBA, bmp.width, bmp.height, border, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b)
        }
    }
}
