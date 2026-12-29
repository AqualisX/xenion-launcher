package com.xenoorigin.xenion.ui.world

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the lobby's cherry grove behind the player (who is drawn by [SkinRenderer] in the same
 * scene): the sky, the island, the player's shadow, and after the player the pond and the petals.
 * The camera stays where [shot] says; nothing pans by itself.
 */
class WorldRenderer : SkinRenderer.Backdrop {
    /** Where the camera should be; it flies there (or cuts, with reduced motion). */
    @Volatile var target: LobbyCamera.Shot = LobbyCamera.HOME
    private var shot = LobbyCamera.HOME
    private var from = LobbyCamera.HOME
    private var going = LobbyCamera.HOME
    private var flyStart = 0.0
    private var flyFor = LobbyCamera.FLY_SECONDS

    /** Puts the camera at [at] without flying (before the first frame, when the app opens). */
    fun startAt(at: LobbyCamera.Shot) { shot = at; from = at; going = at; target = at }
    /** Whether the camera is flying right now (for drawing every frame while it moves). */
    @Volatile var flying = false
    /** Dark mode: the grove at dusk. */
    @Volatile var night = false
    @Volatile var reducedMotion = false

    @Volatile private var meshes: Grove.Meshes? = null
    private var meshesUp: Grove.Meshes? = null
    @Volatile private var pics: Pair<Pixels, Pixels>? = null
    @Volatile private var picsDirty = true

    private var world = 0; private var sky = 0; private var water = 0; private var bits = 0
    private var solidVbo = 0; private var waterVbo = 0; private var quadVbo = 0
    private var atlasTex = 0; private var waterTex = 0
    private var aspect = 1f
    private var bitData = FloatArray(0)
    private var bitBuffer: FloatBuffer? = null

    /** The island, once built (off the GL thread). */
    fun setMeshes(m: Grove.Meshes) { meshes = m }
    /** The block pictures: the atlas and the water strip. */
    fun setPictures(atlas: Pixels, water: Pixels) { pics = atlas to water; picsDirty = true }

    override fun created() {
        world = link(WORLD_VERTEX, WORLD_FRAGMENT)
        water = link(WORLD_VERTEX, WATER_FRAGMENT)
        sky = link(SKY_VERTEX, SKY_FRAGMENT)
        bits = link(BIT_VERTEX, BIT_FRAGMENT)
        val b = IntArray(3); GLES20.glGenBuffers(3, b, 0); solidVbo = b[0]; waterVbo = b[1]; quadVbo = b[2]
        val t = IntArray(2); GLES20.glGenTextures(2, t, 0); atlasTex = t[0]; waterTex = t[1]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        val q = floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, q.size * 4, floats(q), GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        meshesUp = null; picsDirty = true
        if (pics == null) pics = GroveTextures.atlas(emptyMap()) to GroveTextures.water(emptyMap())
    }

    override fun busy() = flying || target != going

    override fun sized(w: Int, h: Int) { aspect = w.toFloat() / h.coerceAtLeast(1) }

    override fun draw(t: Double): SkinRenderer.Stage {
        upload()
        val aim = target
        if (aim != going) { from = shot; going = aim; flyStart = t; flyFor = LobbyCamera.seconds(from, aim) }
        val p = if (reducedMotion) 1f else ((t - flyStart) / flyFor).toFloat()
        shot = if (p >= 1f) going else LobbyCamera.between(from, going, LobbyCamera.ease(p))
        flying = p < 1f
        val lens = LobbyCamera.lens(aspect, shot.shift)
        val view = LobbyCamera.view(shot)
        val time = if (reducedMotion) 0f else (t % 3600.0).toFloat()
        drawSky()
        val m = meshesUp
        if (m != null) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            drawMesh(world, solidVbo, m.solid.count, atlasTex, lens, view, time)
            drawShadow(lens, view)
        }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        val feet = Grove.FEET
        return SkinRenderer.Stage(lens, view * Mat4.translate(feet[0], feet[1], feet[2]) * Mat4.rotY(LobbyCamera.facing(shot)))
    }

    override fun drawAfter(t: Double) {
        val m = meshesUp ?: return
        val lens = LobbyCamera.lens(aspect, shot.shift)
        val view = LobbyCamera.view(shot)
        val time = if (reducedMotion) 0f else (t % 3600.0).toFloat()
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        if (m.water.count > 0) {
            GLES20.glUseProgram(water)
            val frame = ((time * 6f).toInt() % GroveTextures.WATER_FRAMES).toFloat()
            GLES20.glUniform1f(GLES20.glGetUniformLocation(water, "uFrame"), frame)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(water, "uFrames"), GroveTextures.WATER_FRAMES.toFloat())
            drawMesh(water, waterVbo, m.water.count, waterTex, lens, view, time)
        }
        if (!reducedMotion) drawPetals(t, m.canopy, lens, view)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun upload() {
        val m = meshes
        if (m != null && m !== meshesUp) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, solidVbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, m.solid.data.size * 4, floats(m.solid.data), GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, waterVbo)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, maxOf(1, m.water.data.size) * 4, floats(m.water.data.copyOf(maxOf(1, m.water.data.size))), GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            meshesUp = m
        }
        val p = pics
        if (picsDirty && p != null) {
            picsDirty = false
            texture(atlasTex, p.first)
            // the water's see-through is set when it is drawn, so keep its picture solid
            texture(waterTex, Pixels(p.second.w, p.second.h, IntArray(p.second.argb.size) { p.second.argb[it] or 0xFF000000.toInt() }))
        }
    }

    private fun texture(id: Int, p: Pixels) {
        val bmp = Bitmap.createBitmap(p.argb, p.w, p.h, Bitmap.Config.ARGB_8888)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
    }

    private fun colours(): Triple<FloatArray, FloatArray, FloatArray> =
        if (night) Triple(floatArrayOf(0.10f, 0.11f, 0.24f), floatArrayOf(0.74f, 0.47f, 0.60f), floatArrayOf(0.70f, 0.62f, 0.76f))
        else Triple(floatArrayOf(0.50f, 0.71f, 0.94f), floatArrayOf(0.98f, 0.86f, 0.91f), floatArrayOf(1f, 1f, 1f))

    private fun drawSky() {
        val (top, low, _) = colours()
        GLES20.glUseProgram(sky)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(sky, "uTop"), 1, top, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(sky, "uLow"), 1, low, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quadVbo)
        val a = GLES20.glGetAttribLocation(sky, "aP")
        GLES20.glVertexAttribPointer(a, 2, GLES20.GL_FLOAT, false, 8, 0); GLES20.glEnableVertexAttribArray(a)
        GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDepthMask(true)
        GLES20.glDisableVertexAttribArray(a)
    }

    private fun drawMesh(program: Int, vbo: Int, count: Int, tex: Int, lens: Mat4, view: Mat4, time: Float) {
        val (_, low, light) = colours()
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uProj"), 1, false, lens.m, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uView"), 1, false, view.m, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), time)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFogStart"), maxOf(300f, shot.dist * 0.91f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFogEnd"), maxOf(900f, shot.dist * 2.7f))
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(program, "uLight"), 1, light, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(program, "uFog"), 1, low, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        val locs = ArrayList<Int>()
        for ((name, size, off) in listOf(Triple("aPos", 3, 0), Triple("aUv", 2, 3), Triple("aShade", 1, 5), Triple("aSway", 1, 6))) {
            val l = GLES20.glGetAttribLocation(program, name)
            if (l < 0) continue
            GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, Mesh.FLOATS * 4, off * 4)
            GLES20.glEnableVertexAttribArray(l); locs.add(l)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        locs.forEach { GLES20.glDisableVertexAttribArray(it) }
    }

    /** A soft round shadow on the grass under the player. */
    private fun drawShadow(lens: Mat4, view: Mat4) {
        val f = Grove.FEET
        val r = 11f; val y = f[1] + 0.3f
        val d = FloatArray(6 * BIT)
        val corners = arrayOf(floatArrayOf(-1f, -1f), floatArrayOf(1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, 1f))
        for ((i, c) in corners.withIndex()) {
            val o = i * BIT
            d[o] = f[0] + c[0] * r; d[o + 1] = y; d[o + 2] = f[2] + c[1] * r
            d[o + 3] = c[0]; d[o + 4] = c[1]; d[o + 5] = 0f; d[o + 6] = 0f; d[o + 7] = 0f; d[o + 8] = 0.4f; d[o + 9] = 1f
        }
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        drawBits(d, 6, lens, view, billboard = false)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    /** Petals falling from the crowns: small pink squares turning as they fall. */
    private fun drawPetals(t: Double, canopy: List<FloatArray>, lens: Mat4, view: Mat4) {
        if (canopy.isEmpty()) return
        val p = Petals.at(t, canopy)
        val d = FloatArray(Petals.COUNT * 6 * BIT)
        val corners = arrayOf(floatArrayOf(-1f, -1f), floatArrayOf(1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, 1f))
        val (_, _, light) = colours()
        for (i in 0 until Petals.COUNT) {
            val a = p[i * 5 + 3]; val ca = cos(a); val sa = sin(a); val size = 1.3f
            for ((k, c) in corners.withIndex()) {
                val o = (i * 6 + k) * BIT
                d[o] = p[i * 5]; d[o + 1] = p[i * 5 + 1]; d[o + 2] = p[i * 5 + 2]
                d[o + 3] = (c[0] * ca - c[1] * sa) * size; d[o + 4] = (c[0] * sa + c[1] * ca) * size * 0.7f
                d[o + 5] = 0.98f * light[0]; d[o + 6] = 0.74f * light[1]; d[o + 7] = 0.84f * light[2]; d[o + 8] = p[i * 5 + 4]; d[o + 9] = 0f
            }
        }
        drawBits(d, Petals.COUNT * 6, lens, view, billboard = true)
    }

    private fun drawBits(d: FloatArray, count: Int, lens: Mat4, view: Mat4, billboard: Boolean) {
        if (bitData.size < d.size) {
            bitData = FloatArray(d.size)
            bitBuffer = ByteBuffer.allocateDirect(d.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val buf = bitBuffer ?: return
        buf.position(0); buf.put(d, 0, count * BIT)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glUseProgram(bits)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(bits, "uProj"), 1, false, lens.m, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(bits, "uView"), 1, false, view.m, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(bits, "uBillboard"), if (billboard) 1f else 0f)
        val locs = ArrayList<Int>()
        var off = 0
        for ((name, size) in listOf("aPos" to 3, "aCorner" to 2, "aColor" to 4, "aRound" to 1)) {
            val l = GLES20.glGetAttribLocation(bits, name)
            buf.position(off); off += size
            if (l < 0) continue
            GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, BIT * 4, buf)
            GLES20.glEnableVertexAttribArray(l); locs.add(l)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        locs.forEach { GLES20.glDisableVertexAttribArray(it) }
    }

    private fun floats(d: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(d.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().also { it.put(d).position(0) }

    private fun compile(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
    private fun link(vs: String, fs: String) = GLES20.glCreateProgram().also {
        GLES20.glAttachShader(it, compile(GLES20.GL_VERTEX_SHADER, vs)); GLES20.glAttachShader(it, compile(GLES20.GL_FRAGMENT_SHADER, fs)); GLES20.glLinkProgram(it)
    }

    private companion object {
        /** floats a bit vertex: x y z, corner x y, r g b a, round */
        const val BIT = 10
        const val WORLD_VERTEX = """
            uniform mat4 uProj; uniform mat4 uView; uniform float uTime; uniform float uFogStart; uniform float uFogEnd;
            attribute vec3 aPos; attribute vec2 aUv; attribute float aShade; attribute float aSway;
            varying vec2 vUv; varying float vShade; varying float vFog;
            void main() {
                vec3 p = aPos;
                if (aSway > 0.0) {
                    float w = sin(uTime * 1.7 + p.x * 0.045 + p.z * 0.06) + 0.5 * sin(uTime * 2.9 + p.z * 0.11);
                    p.x += w * aSway; p.z += w * aSway * 0.6;
                }
                vec4 e = uView * vec4(p, 1.0);
                vFog = clamp((-e.z - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
                vUv = aUv; vShade = aShade;
                gl_Position = uProj * e;
            }
        """
        const val WORLD_FRAGMENT = """
            precision mediump float;
            uniform sampler2D uTex; uniform vec3 uLight; uniform vec3 uFog;
            varying vec2 vUv; varying float vShade; varying float vFog;
            void main() {
                vec4 c = texture2D(uTex, vUv);
                if (c.a < 0.5) discard;
                gl_FragColor = vec4(mix(c.rgb * vShade * uLight, uFog, vFog * 0.75), 1.0);
            }
        """
        const val WATER_FRAGMENT = """
            precision mediump float;
            uniform sampler2D uTex; uniform vec3 uLight; uniform vec3 uFog; uniform float uFrame; uniform float uFrames;
            varying vec2 vUv; varying float vShade; varying float vFog;
            void main() {
                vec4 c = texture2D(uTex, vec2(vUv.x, (uFrame + clamp(vUv.y, 0.01, 0.99)) / uFrames));
                gl_FragColor = vec4(mix(c.rgb * uLight, uFog, vFog * 0.75), 0.8);
            }
        """
        const val SKY_VERTEX = """
            attribute vec2 aP; varying float vY;
            void main() { vY = aP.y * 0.5 + 0.5; gl_Position = vec4(aP, 0.999, 1.0); }
        """
        const val SKY_FRAGMENT = """
            precision mediump float;
            uniform vec3 uTop; uniform vec3 uLow; varying float vY;
            void main() { gl_FragColor = vec4(mix(uLow, uTop, smoothstep(0.15, 1.0, vY)), 1.0); }
        """
        // a petal (a flat square facing you) or the shadow (a soft disc lying on the ground)
        const val BIT_VERTEX = """
            uniform mat4 uProj; uniform mat4 uView; uniform float uBillboard;
            attribute vec3 aPos; attribute vec2 aCorner; attribute vec4 aColor; attribute float aRound;
            varying vec4 vColor; varying vec2 vCorner; varying float vRound;
            void main() {
                vec4 e = uView * vec4(aPos, 1.0);
                if (uBillboard > 0.5) e.xy += aCorner;
                vColor = aColor; vCorner = aCorner; vRound = aRound;
                gl_Position = uProj * e;
            }
        """
        const val BIT_FRAGMENT = """
            precision mediump float;
            varying vec4 vColor; varying vec2 vCorner; varying float vRound;
            void main() {
                float a = vColor.a;
                if (vRound > 0.5) a *= pow(max(0.0, 1.0 - length(vCorner)), 1.5);
                gl_FragColor = vec4(vColor.rgb, a);
            }
        """
    }
}
