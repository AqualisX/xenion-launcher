package com.xenoorigin.xenion.ui.world

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** A linked shader pair that remembers where its inputs are (looking them up by name every frame is slow). */
internal class Program(vertex: String, fragment: String) {
    val id: Int = GLES20.glCreateProgram()
    private val places = HashMap<String, Int>()
    private val inputs = HashMap<String, Int>()

    init {
        for ((type, src) in listOf(GLES20.GL_VERTEX_SHADER to vertex, GLES20.GL_FRAGMENT_SHADER to fragment)) {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src); GLES20.glCompileShader(s)
            val ok = IntArray(1); GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) android.util.Log.e("Fenix", "shader: " + GLES20.glGetShaderInfoLog(s))
            GLES20.glAttachShader(id, s)
        }
        GLES20.glLinkProgram(id)
    }

    fun use() = GLES20.glUseProgram(id)
    private fun at(n: String) = places.getOrPut(n) { GLES20.glGetUniformLocation(id, n) }
    fun input(n: String) = inputs.getOrPut(n) { GLES20.glGetAttribLocation(id, n) }
    fun set(n: String, v: Float) = GLES20.glUniform1f(at(n), v)
    fun set(n: String, v: Int) = GLES20.glUniform1i(at(n), v)
    fun set(n: String, v: FloatArray) { if (v.size == 3) GLES20.glUniform3fv(at(n), 1, v, 0) else GLES20.glUniform4fv(at(n), 1, v, 0) }
    /** An array of vec4. */
    fun each(n: String, v: FloatArray) { val a = at(n); if (a >= 0) GLES20.glUniform4fv(a, v.size / 4, v, 0) }
    fun size(n: String, x: Float, y: Float) = GLES20.glUniform2f(at(n), x, y)
    fun matrix(n: String, m: FloatArray) = GLES20.glUniformMatrix4fv(at(n), 1, false, m, 0)
}

internal object Gpu {
    fun floats(d: FloatArray, n: Int = d.size): FloatBuffer =
        ByteBuffer.allocateDirect(maxOf(1, n) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().also { it.put(d, 0, n).position(0) }

    fun buffer(): Int = IntArray(1).also { GLES20.glGenBuffers(1, it, 0) }[0]
    fun texture(): Int = IntArray(1).also { GLES20.glGenTextures(1, it, 0) }[0]

    fun fill(buffer: Int, d: FloatArray) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, maxOf(1, d.size) * 4, floats(d), GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun options(min: Int, mag: Int, wrap: Int) {
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, min)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, mag)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
    }

    /** Block pictures: sharp up close, with their smaller copies for far away. */
    fun blocks(id: Int, levels: List<Pixels>) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        options(GLES20.GL_NEAREST_MIPMAP_LINEAR, GLES20.GL_NEAREST, GLES20.GL_CLAMP_TO_EDGE)
        for ((n, p) in levels.withIndex()) {
            val b = Bitmap.createBitmap(p.argb, p.w, p.h, Bitmap.Config.ARGB_8888)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, n, b, 0)
            b.recycle()
        }
    }

    /** A planet's map: every number as it is, since how see-through a colour is means something else here. */
    fun map(id: Int, p: Pixels) {
        val b = ByteArray(p.argb.size * 4)
        for ((i, c) in p.argb.withIndex()) { b[i * 4] = (c shr 16).toByte(); b[i * 4 + 1] = (c shr 8).toByte(); b[i * 4 + 2] = c.toByte(); b[i * 4 + 3] = (c ushr 24).toByte() }
        light(id, LightMap(p.w, p.h, b))
        // smaller copies too, so a side seen from almost edge on doesn't flicker as it turns
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    }

    fun light(id: Int, l: LightMap) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        options(GLES20.GL_LINEAR, GLES20.GL_LINEAR, GLES20.GL_CLAMP_TO_EDGE)
        val b = ByteBuffer.allocateDirect(l.rgba.size).order(ByteOrder.nativeOrder()); b.put(l.rgba).position(0)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, l.w, l.h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b)
    }

    /** One grey value a pixel, repeating (cloud shapes). */
    fun grey(id: Int, size: Int, d: ByteArray) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        options(GLES20.GL_LINEAR_MIPMAP_LINEAR, GLES20.GL_LINEAR, GLES20.GL_REPEAT)
        val b = ByteBuffer.allocateDirect(d.size).order(ByteOrder.nativeOrder()); b.put(d).position(0)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, size, size, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, b)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
    }

    fun bind(unit: Int, id: Int) { GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id) }
}
