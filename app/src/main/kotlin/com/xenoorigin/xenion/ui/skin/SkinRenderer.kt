package com.xenoorigin.xenion.ui.skin

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** ตัววาดผู้เล่น 3D ด้วย OpenGL ES 2.0: พิกเซลคม (NEAREST), แสงตามด้านแบบในเกม, ชั้นนอกโปร่งใสได้ */
class SkinRenderer : GLSurfaceView.Renderer {
    @Volatile var yaw = 25f
    @Volatile var pitch = 8f
    @Volatile var reducedMotion = false
    /** Step the camera back in narrow views so big moves stay inside. */
    @Volatile var fitMoves = false
    /** Finger on the model: no spin, no settling. */
    @Volatile var dragging = false
    /** Degrees per second left over from a flick. */
    @Volatile var spin = 0f
    @Volatile private var releasedAt = 0.0
    private var lastFrame = 0.0

    fun grab() { dragging = true; spin = 0f }
    fun letGo(degPerSec: Float) { spin = SkinSpin.release(degPerSec); releasedAt = now(); dragging = false }
    @Volatile private var pendingSkin: Bitmap? = null
    @Volatile private var action: Action? = null
    @Volatile private var actionStart: Double? = null
    private val random = kotlin.random.Random(SystemClock.uptimeMillis())
    private var last: Action? = null
    private val stands = StandCycle(random)

    @Volatile private var model = SkinModel.classic()
    @Volatile private var pendingSlim: Boolean? = null
    private val capePart = SkinModel.cape()
    /** A cape change waiting for the GL thread (null inside = take the cape off). */
    private class CapeSet(val bmp: Bitmap?)
    @Volatile private var pendingCape: CapeSet? = null
    /** Kept so the cape comes back when the GL surface is made again. */
    @Volatile private var capeBitmap: Bitmap? = null
    private var capeTexture = 0
    private var hasCape = false
    private var capeBuffer: Pair<FloatBuffer, Int>? = null
    private val start = SystemClock.uptimeMillis()
    private var program = 0
    private var texture = 0
    private var hasSkin = false
    private var aspect = 1f
    private var lastAuto = 0.0
    private val buffers = HashMap<PartName, Pair<FloatBuffer, Int>>()

    fun setSkin(bitmap: Bitmap, slim: Boolean = false) { pendingSlim = slim; pendingSkin = bitmap }
    /** Shows this cape texture (2:1, cape layout) on the player's back; null takes it off. */
    fun setCape(bitmap: Bitmap?) { capeBitmap = bitmap; pendingCape = CapeSet(bitmap) }
    fun wave() = play(Action.WAVE)
    fun play(a: Action) { action = a; actionStart = now(); last = a }
    /** A move other than the last one. */
    fun playRandom() = play(Pose.next(random, last))
    private fun now() = (SystemClock.uptimeMillis() - start) / 1000.0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = link(VERTEX, FRAGMENT)
        val ids = IntArray(2); GLES20.glGenTextures(2, ids, 0); texture = ids[0]; capeTexture = ids[1]
        model.parts.forEach { buffers[it.name] = build(it) }
        capeBuffer = build(capePart, 64f, 32f)
        hasCape = false
        capeBitmap?.let { pendingCape = CapeSet(it) }
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        hasSkin = false
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        pendingSlim?.let { sl -> pendingSlim = null; model = SkinModel.classic(sl); model.parts.forEach { buffers[it.name] = build(it) } }
        pendingSkin?.let { upload(it); pendingSkin = null; hasSkin = true; if (MotionPolicy.autoWaveAllowed(reducedMotion)) wave(); lastAuto = now() }
        pendingCape?.let { c -> pendingCape = null; hasCape = c.bmp != null; c.bmp?.let { upload(it, capeTexture) } }
        if (!hasSkin) return
        val t = now()
        val a = action; val st = actionStart
        // ท่าที่ผู้ใช้สั่งหรือท่าก่อนหน้ายังเล่นอยู่: นับเวลารอบถัดไปหลังท่านั้นจบ
        if (a != null && st != null && t - st <= a.seconds) lastAuto = maxOf(lastAuto, st + a.seconds)
        if (MotionPolicy.autoWaveAllowed(reducedMotion) && t - lastAuto > Pose.AUTO_EVERY) {
            playRandom(); lastAuto = t
        }
        val dt = (t - lastFrame).toFloat().coerceIn(0f, 0.1f); lastFrame = t
        if (!dragging) {
            val n = SkinSpin.step(SkinSpin.State(yaw, pitch, spin), dt, (t - releasedAt).toFloat(), t, reducedMotion)
            yaw = n.yaw; pitch = n.pitch; spin = n.spin
        }
        val busy = a != null && st != null && t - st <= a.seconds
        val stand = stands.at(t, busy, reducedMotion)
        val pose = Pose.at(t, action, actionStart, reducedMotion, stand)
        val root = Pose.root(t, action, actionStart, stand)
        val global = viewMatrix(aspect, yaw, pitch, if (fitMoves) fitDistance(aspect) else 80f) * Mat4.translate(0f, root.lift, 0f) * Mat4.rotY(root.yaw)

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0)
        val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        val aPos = GLES20.glGetAttribLocation(program, "aPos")
        val aUv = GLES20.glGetAttribLocation(program, "aUv")
        val aShade = GLES20.glGetAttribLocation(program, "aShade")
        for (part in model.parts) {
            val (buf, count) = buffers.getValue(part.name)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, partMatrix(global, part, pose.getValue(part.name)).m, 0)
            buf.position(0); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aPos)
            buf.position(3); GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aUv)
            buf.position(5); GLES20.glVertexAttribPointer(aShade, 1, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aShade)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        }
        val cb = capeBuffer
        if (hasCape && cb != null) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, capeTexture)
            draw(cb, partMatrix(global, capePart, Pose.cape(t, action, actionStart, reducedMotion)), uMvp, aPos, aUv, aShade)
        }
    }

    private fun draw(b: Pair<FloatBuffer, Int>, mvp: Mat4, uMvp: Int, aPos: Int, aUv: Int, aShade: Int) {
        val (buf, count) = b
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp.m, 0)
        buf.position(0); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aPos)
        buf.position(3); GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aUv)
        buf.position(5); GLES20.glVertexAttribPointer(aShade, 1, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aShade)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }

    private fun upload(bmp: Bitmap, into: Int = texture) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, into)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
    }

    /** สามเหลี่ยมของทุกด้าน (ฐานก่อน ชั้นนอกทีหลัง) เลื่อน UV เข้าด้านในเล็กน้อยกันสีขอบเพื่อนบ้านซึม */
    private fun build(part: Part, texW: Float = 64f, texH: Float = 64f): Pair<FloatBuffer, Int> {
        val faces = part.base + part.overlay
        val data = FloatArray(faces.size * 6 * FLOATS)
        var i = 0
        for (f in faces) {
            val cu = f.uv.map { it.first }.average().toFloat(); val cv = f.uv.map { it.second }.average().toFloat()
            for (k in intArrayOf(0, 1, 2, 0, 2, 3)) {
                val c = f.corners[k]; val (u, v) = f.uv[k]
                val iu = u + (cu - u).coerceIn(-1f, 1f) * INSET; val iv = v + (cv - v).coerceIn(-1f, 1f) * INSET
                data[i++] = c.x; data[i++] = c.y; data[i++] = c.z
                data[i++] = iu / texW; data[i++] = iv / texH; data[i++] = f.side.shade
            }
        }
        val fb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data).position(0)
        return fb to faces.size * 6
    }

    private fun compile(type: Int, src: String) = GLES20.glCreateShader(type).also {
        GLES20.glShaderSource(it, src); GLES20.glCompileShader(it)
    }

    private fun link(vs: String, fs: String) = GLES20.glCreateProgram().also {
        GLES20.glAttachShader(it, compile(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(it, compile(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(it)
    }

    private companion object {
        const val FLOATS = 6
        const val STRIDE = FLOATS * 4
        const val INSET = 0.01f
        const val VERTEX = """
            uniform mat4 uMvp;
            attribute vec3 aPos; attribute vec2 aUv; attribute float aShade;
            varying vec2 vUv; varying float vShade;
            void main() { vUv = aUv; vShade = aShade; gl_Position = uMvp * vec4(aPos, 1.0); }
        """
        const val FRAGMENT = """
            precision mediump float;
            uniform sampler2D uTex;
            varying vec2 vUv; varying float vShade;
            void main() {
                vec4 c = texture2D(uTex, vUv);
                if (c.a < 0.1) discard;
                gl_FragColor = vec4(c.rgb * vShade, 1.0);
            }
        """
    }
}
