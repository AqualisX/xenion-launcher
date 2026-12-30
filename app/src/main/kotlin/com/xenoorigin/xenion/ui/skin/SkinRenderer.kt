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
    /** A scene the player stands in (the lobby world): drawn first, and it says where the player stands. */
    interface Backdrop {
        fun created()
        fun sized(w: Int, h: Int)
        /** Draws what is behind and round the player; returns the lens and the player's place, facing them as they should face. */
        fun draw(t: Double): Stage
        /** Draws what goes over the player (water, falling petals). */
        fun drawAfter(t: Double)
        /** True while something moves fast (the camera flying) and wants every screen frame. */
        fun busy(): Boolean = false
        /** Told before drawing whether the player is there (they cast a shadow). */
        var playerShown: Boolean
    }
    fun busy(): Boolean = backdrop?.busy() == true
    /** [here]: false when the player is somewhere the camera can't see. [glow]: how much of the glow outline shows; none up close, where it would be a thick band. */
    class Stage(val lens: Mat4, val base: Mat4, val lit: Lit? = null, val here: Boolean = true, val glow: Float = 1f)
    /**
     * The light where the player stands: which way the sun and the sky are (as the camera sees them)
     * and how much light each gives. Without one, sides have the game's fixed shades.
     */
    class Lit(val sun: FloatArray, val up: FloatArray, val sunColour: FloatArray, val above: FloatArray, val below: FloatArray)

    @Volatile var backdrop: Backdrop? = null
    /** With a [backdrop]: draw only the world, not the player (e.g. while a sheet covers them). */
    @Volatile var hidePlayer = false
    /** Draw only what's worn, not the player: for the Shop's pictures of the things themselves. */
    @Volatile var itemOnly = false

    @Volatile var yaw = 25f
    @Volatile var pitch = 8f
    @Volatile var reducedMotion = false
    /** Step the camera back in narrow views so big moves stay inside. */
    @Volatile var fitMoves = false
    /** Something beside the player to look at: -1 on the left of the picture, 1 on the right, 0 nothing. */
    @Volatile var glance = 0f
    private var glanced = 0f
    /** The way the player faces when nobody holds them. */
    @Volatile var rest = SkinSpin.REST_YAW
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
    /** The stand picked in Cosmetics (index into Pose.STANDS), or null to switch at random. */
    @Volatile var standPin: Int? = null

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
    /** Vampire gloves: the texture (null = off), whether the aura shows, and the glove boxes for the current arm width. */
    private class GloveSet(val bmp: Bitmap?)
    @Volatile private var pendingGloves: GloveSet? = null
    /**
     * Vampire wings: their picture, shape and the bats' picture for their aura (the gloves texture)
     * (null = off), kept so they come back with a new GL surface.
     */
    private class WingSet(val bmp: Bitmap, val pieces: List<WingModel.Piece>, val bats: Bitmap?)
    @Volatile private var wingSet: WingSet? = null
    @Volatile private var wingsDirty = false
    private var wingTexture = 0
    private var wingBatTexture = 0
    private var hasWingBats = false
    private class WingBuffers(val piece: WingModel.Piece, val solid: Pair<FloatBuffer, Int>, val glow: Pair<FloatBuffer, Int>)
    private var wingBuffers: List<WingBuffers> = emptyList()
    /** Whether the wings' mist and bats show. */
    @Volatile var wingAura = true
    private var glowProgram = 0
    /** How the wings move with the player's moves and turns (WingMotion). */
    private val wingMotion = WingMotion.State()
    private var lastLift = 0f
    @Volatile private var glovesBitmap: Bitmap? = null
    @Volatile var aura = true
    /** The glow outline round the player, as ARGB (0 = none); it breathes softly unless motion is reduced. */
    @Volatile var outline = 0
    private var outlineProgram = 0
    private var hullParts: List<Part> = SkinModel.hull(false).parts
    private val hullBuffers = HashMap<PartName, Pair<FloatBuffer, Int>>()
    private var gloveTexture = 0
    private var hasGloves = false
    private var slim = false
    private var gloveParts: List<Part> = GloveModel.parts(false)
    private val gloveBuffers = HashMap<PartName, Pair<FloatBuffer, Int>>()
    private var auraProgram = 0
    private var auraData = FloatArray(0)
    private var auraBuffer: FloatBuffer? = null
    private val start = SystemClock.uptimeMillis()
    private var program = 0
    private var texture = 0
    private var hasSkin = false
    private var aspect = 1f
    private val buffers = HashMap<PartName, Pair<FloatBuffer, Int>>()

    fun setSkin(bitmap: Bitmap, slim: Boolean = false) { skinBitmap = bitmap; pendingSlim = slim; pendingSkin = bitmap }
    /** Kept so the skin comes back when the GL surface is made again. */
    @Volatile private var skinBitmap: Bitmap? = null
    /** Shows this cape texture (2:1, cape layout) on the player's back; null takes it off. */
    fun setCape(bitmap: Bitmap?) { capeBitmap = bitmap; pendingCape = CapeSet(bitmap) }
    /** Shows the vampire gloves with this texture (gloves_vampire.png); null takes them off. */
    fun setGloves(bitmap: Bitmap?) { glovesBitmap = bitmap; pendingGloves = GloveSet(bitmap) }
    /** Shows the vampire wings (wings_vampire.png and the pieces from vampire_wings.txt); null takes them off. */
    fun setWings(bitmap: Bitmap?, pieces: List<WingModel.Piece>, bats: Bitmap? = null) { wingSet = bitmap?.let { WingSet(it, pieces, bats) }; wingsDirty = true }
    fun wave() = play(Action.WAVE)
    fun play(a: Action) { action = a; actionStart = now(); last = a }
    /** A move other than the last one. */
    fun playRandom() = play(Pose.next(random, last))
    private fun now() = (SystemClock.uptimeMillis() - start) / 1000.0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = link(VERTEX, FRAGMENT)
        auraProgram = link(AURA_VERTEX, AURA_FRAGMENT)
        outlineProgram = link(VERTEX, OUTLINE_FRAGMENT)
        glowProgram = link(VERTEX, GLOW_FRAGMENT)
        hullParts.forEach { hullBuffers[it.name] = build(it) }
        val ids = IntArray(5); GLES20.glGenTextures(5, ids, 0); texture = ids[0]; capeTexture = ids[1]; gloveTexture = ids[2]; wingTexture = ids[3]; wingBatTexture = ids[4]
        wingBuffers = emptyList(); wingsDirty = true
        model.parts.forEach { buffers[it.name] = build(it) }
        gloveParts.forEach { gloveBuffers[it.name] = build(it, 64f, 32f) }
        hasGloves = false
        glovesBitmap?.let { pendingGloves = GloveSet(it) }
        capeBuffer = build(capePart, 64f, 32f)
        hasCape = false
        capeBitmap?.let { pendingCape = CapeSet(it) }
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        hasSkin = false
        skinBitmap?.let { pendingSkin = it }
        backdrop?.created()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1)
        backdrop?.sized(width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        pendingSlim?.let { sl ->
            pendingSlim = null; slim = sl; model = SkinModel.classic(sl); model.parts.forEach { buffers[it.name] = build(it) }
            gloveParts = GloveModel.parts(sl); gloveParts.forEach { gloveBuffers[it.name] = build(it, 64f, 32f) }
            hullParts = SkinModel.hull(sl).parts; hullParts.forEach { hullBuffers[it.name] = build(it) }
        }
        pendingGloves?.let { g -> pendingGloves = null; hasGloves = g.bmp != null; g.bmp?.let { upload(it, gloveTexture) } }
        pendingSkin?.let { upload(it); pendingSkin = null; hasSkin = true }
        pendingCape?.let { c -> pendingCape = null; hasCape = c.bmp != null; c.bmp?.let { upload(it, capeTexture) } }
        if (wingsDirty) {
            wingsDirty = false
            val w = wingSet
            wingBuffers = w?.pieces?.map { WingBuffers(it, buffer(it.solid, it.solidCount), buffer(it.glow, it.glowCount)) } ?: emptyList()
            w?.let { upload(it.bmp, wingTexture, smooth = true) }
            hasWingBats = w?.bats != null
            w?.bats?.let { upload(it, wingBatTexture) }
        }
        val t = now()
        val bd = backdrop
        bd?.playerShown = !hidePlayer && hasSkin
        val stage = bd?.draw(t)
        if (!hasSkin || (bd != null && hidePlayer) || stage?.here == false) { bd?.drawAfter(t); return }
        val a = action; val st = actionStart
        val dt = (t - lastFrame).toFloat().coerceIn(0f, 0.1f); lastFrame = t
        if (!dragging) {
            val n = SkinSpin.step(SkinSpin.State(yaw, pitch, spin), dt, (t - releasedAt).toFloat(), t, reducedMotion, rest)
            yaw = n.yaw; pitch = n.pitch; spin = n.spin
        }
        val busy = a != null && st != null && t - st <= a.seconds
        val stand = stands.at(t, busy, reducedMotion, standPin)
        val alive = if (reducedMotion) 0f else Idle.amount(t, action, actionStart)
        glanced += ((if (reducedMotion) 0f else glance) - glanced) * (1f - kotlin.math.exp(-dt * 7f))
        val pose = Idle.over(Pose.at(t, action, actionStart, reducedMotion, stand), t, alive).let { p ->
            if (kotlin.math.abs(glanced) < 0.01f) p else p + (PartName.HEAD to p.getValue(PartName.HEAD).let { it.copy(x = it.x + 4f * kotlin.math.abs(glanced), y = it.y * (1f - 0.7f * kotlin.math.abs(glanced)) + GLANCE * glanced) })
        }
        val idle = Idle.root(t, alive)
        val root = Pose.root(t, action, actionStart, stand).let { it.copy(yaw = it.yaw + idle.yaw, side = idle.side) }
        val lens = stage?.lens ?: projection(aspect)
        val far = maxOf(if (fitMoves) fitDistance(aspect) else 80f, if (wingBuffers.isNotEmpty()) wingsDistance(aspect) else 80f)
        // in a world the finger turns the player where they stand, a little to the side when at rest
        val place = stage?.base?.let { it * Mat4.rotY(yaw - SkinSpin.REST_YAW + 18f) } ?: cameraMatrix(yaw, pitch, far)
        val camera = place * Mat4.translate(0f, root.lift, 0f) * Mat4.rotY(root.yaw) * Mat4.translate(root.side, 0f, 0f)
        val global = lens * camera

        val glow = outline
        val most = stage?.glow ?: 1f
        if (glow != 0 && most > 0f) drawOutline(glow, most, t, global, pose)

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0)
        val uMvp = GLES20.glGetUniformLocation(program, "uMvp")
        val aPos = GLES20.glGetAttribLocation(program, "aPos")
        val aUv = GLES20.glGetAttribLocation(program, "aUv")
        val aShade = GLES20.glGetAttribLocation(program, "aShade")
        turnBy = GLES20.glGetUniformLocation(program, "uTurn")
        lightUp(stage?.lit)
        if (!itemOnly) for (part in model.parts) {
            val (buf, count) = buffers.getValue(part.name)
            GLES20.glUniformMatrix4fv(turnBy, 1, false, partMatrix(camera, part, pose.getValue(part.name)).m, 0)
            GLES20.glUniformMatrix4fv(uMvp, 1, false, partMatrix(global, part, pose.getValue(part.name)).m, 0)
            buf.position(0); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aPos)
            buf.position(3); GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aUv)
            buf.position(5); GLES20.glVertexAttribPointer(aShade, 1, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aShade)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
        }
        val cb = capeBuffer
        if (hasCape && cb != null) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, capeTexture)
            val swing = Pose.cape(t, action, actionStart, reducedMotion)
            GLES20.glUniformMatrix4fv(turnBy, 1, false, partMatrix(camera, capePart, swing).m, 0)
            draw(cb, partMatrix(global, capePart, swing), uMvp, aPos, aUv, aShade)
        }
        val wings = wingBuffers
        if (wings.isNotEmpty()) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, wingTexture)
            val body = model.parts.first { it.name == PartName.BODY }
            val bodyAt = partMatrix(global, body, pose.getValue(PartName.BODY))
            if (!reducedMotion) WingMotion.step(wingMotion, WingMotion.launcherMove(t, a, st, root.lift, lastLift, dt, yaw + root.yaw), dt)
            lastLift = root.lift
            val swing = wings.associate { w ->
                val left = w.piece.motion == WingModel.Motion.FLAP_LEFT
                val (sw, li) = if (reducedMotion) WingMotion.still(left) else WingMotion.pose(wingMotion, left)
                w.piece to WingModel.motion(w.piece, sw, li)
            }
            for (w in wings) draw(w.solid, bodyAt * swing.getValue(w.piece), uMvp, aPos, aUv, aShade)
            drawWingGlow(wings, t, bodyAt, swing)
            GLES20.glUseProgram(program)
            if (wingAura && hasWingBats) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, wingBatTexture)
                val bits = WingAura.at(t, wings.map { it.piece }, reducedMotion) { swing.getValue(it) }
                drawBits(bits, lens, mapOf(PartName.BODY to partMatrix(camera, body, pose.getValue(PartName.BODY))), camera)
                GLES20.glUseProgram(program)
            }
        }
        if (hasGloves) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gloveTexture)
            for (g in gloveParts) gloveBuffers[g.name]?.let { GLES20.glUniformMatrix4fv(turnBy, 1, false, partMatrix(camera, g, pose.getValue(g.name)).m, 0); draw(it, partMatrix(global, g, pose.getValue(g.name)), uMvp, aPos, aUv, aShade) }
            if (aura) drawAura(t, lens, camera, pose)
        }
        bd?.drawAfter(t)
    }

    private var turnBy = 0

    /** Hands the scene's light to the player's shader (none = the game's fixed shades). */
    private fun lightUp(l: Lit?) {
        fun at(n: String) = GLES20.glGetUniformLocation(program, n)
        GLES20.glUniform1f(at("uLit"), if (l != null) 1f else 0f)
        if (l == null) return
        GLES20.glUniform3fv(at("uSun"), 1, l.sun, 0); GLES20.glUniform3fv(at("uUp"), 1, l.up, 0)
        GLES20.glUniform3fv(at("uSunC"), 1, l.sunColour, 0); GLES20.glUniform3fv(at("uAbove"), 1, l.above, 0); GLES20.glUniform3fv(at("uBelow"), 1, l.below, 0)
    }

    /**
     * The gloves' aura ([GloveAura]): each bit is a little square that always faces the camera,
     * worked out here in the camera's space and handed to the GPU ready to draw. Bats are solid;
     * mist and sparks are see-through and glow (premultiplied, so they add light over the picture).
     */
    private fun drawAura(t: Double, lens: Mat4, camera: Mat4, pose: Map<PartName, Rot>) {
        val bits = GloveAura.at(t, if (slim) 3f else 4f, reducedMotion)
        val arms = gloveParts.associate { it.name to partMatrix(camera, it, pose.getValue(it.name)) }
        drawBits(bits, lens, arms, camera)
    }

    /**
     * The wings' glowing rim: the glow copy of the skin added as light, breathing with the beat
     * (steady with reduced motion).
     */
    private fun drawWingGlow(wings: List<WingBuffers>, t: Double, bodyAt: Mat4, swing: Map<WingModel.Piece, Mat4>) {
        val strength = if (reducedMotion) 0.7f else 0.55f + 0.25f * kotlin.math.sin(t * 4.4).toFloat()
        GLES20.glUseProgram(glowProgram)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(glowProgram, "uTex"), 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(glowProgram, "uStrength"), strength)
        val uMvp = GLES20.glGetUniformLocation(glowProgram, "uMvp")
        val aPos = GLES20.glGetAttribLocation(glowProgram, "aPos")
        val aUv = GLES20.glGetAttribLocation(glowProgram, "aUv")
        val aShade = GLES20.glGetAttribLocation(glowProgram, "aShade")
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
        GLES20.glDepthMask(false)
        for (w in wings) draw(w.glow, bodyAt * swing.getValue(w.piece), uMvp, aPos, aUv, aShade)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    /** Draws aura bits (bats solid, then mist and sparks as light) with the texture that is bound. */
    private fun drawBits(bits: List<GloveAura.Bit>, lens: Mat4, arms: Map<PartName, Mat4>, camera: Mat4) {
        val need = bits.size * 6 * GloveAura.FLOATS
        if (auraData.size < need) {
            auraData = FloatArray(need)
            auraBuffer = ByteBuffer.allocateDirect(need * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        val i = GloveAura.vertices(bits, lens, camera, arms, auraData)
        val bats = bits.count { it.kind == GloveAura.Kind.BAT }
        val buf = auraBuffer ?: return
        buf.position(0); buf.put(auraData, 0, i)
        GLES20.glUseProgram(auraProgram)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(auraProgram, "uTex"), 0)
        val names = listOf("aClip" to 4, "aUv" to 2, "aColor" to 4, "aKind" to 1)
        var off = 0
        for ((n, size) in names) {
            val loc = GLES20.glGetAttribLocation(auraProgram, n)
            buf.position(off); GLES20.glVertexAttribPointer(loc, size, GLES20.GL_FLOAT, false, GloveAura.FLOATS * 4, buf); GLES20.glEnableVertexAttribArray(loc)
            off += size
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, bats * 6)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, bats * 6, (bits.size - bats) * 6)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    /**
     * Like the Glowing effect in game: the player's shape a little larger in one flat colour, drawn
     * first and without depth, so the player covers all of it but a thin bright rim.
     */
    private fun drawOutline(argb: Int, most: Float, t: Double, global: Mat4, pose: Map<PartName, Rot>) {
        val breathe = if (reducedMotion) 1f else 0.78f + 0.22f * kotlin.math.sin(t * 2.2).toFloat()
        val a = ((argb ushr 24) and 0xFF) / 255f * breathe * most
        val r = ((argb shr 16) and 0xFF) / 255f; val g = ((argb shr 8) and 0xFF) / 255f; val b = (argb and 0xFF) / 255f
        GLES20.glUseProgram(outlineProgram)
        GLES20.glUniform4f(GLES20.glGetUniformLocation(outlineProgram, "uColor"), r * a, g * a, b * a, a)
        val uMvp = GLES20.glGetUniformLocation(outlineProgram, "uMvp")
        val aPos = GLES20.glGetAttribLocation(outlineProgram, "aPos")
        val aUv = GLES20.glGetAttribLocation(outlineProgram, "aUv")
        val aShade = GLES20.glGetAttribLocation(outlineProgram, "aShade")
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        for (h in hullParts) hullBuffers[h.name]?.let { draw(it, partMatrix(global, h, pose.getValue(h.name)), uMvp, aPos, aUv, aShade) }
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun draw(b: Pair<FloatBuffer, Int>, mvp: Mat4, uMvp: Int, aPos: Int, aUv: Int, aShade: Int) {
        val (buf, count) = b
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp.m, 0)
        buf.position(0); GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aPos)
        buf.position(3); GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aUv)
        buf.position(5); GLES20.glVertexAttribPointer(aShade, 1, GLES20.GL_FLOAT, false, STRIDE, buf); GLES20.glEnableVertexAttribArray(aShade)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
    }

    /** [smooth]: a painted, high-resolution picture (the wings), filtered instead of kept pixel-sharp. */
    private fun upload(bmp: Bitmap, into: Int = texture, smooth: Boolean = false) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, into)
        val filter = if (smooth) GLES20.GL_LINEAR else GLES20.GL_NEAREST
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, filter)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, filter)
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
                // the side is kept with its shade (+10 a side), so the shader knows which way it faces
                data[i++] = iu / texW; data[i++] = iv / texH; data[i++] = f.side.shade + 10f * (f.side.ordinal + 1)
            }
        }
        val fb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data).position(0)
        return fb to faces.size * 6
    }

    /** A ready-made vertex array (x y z u v shade) for the GPU. */
    private fun buffer(data: FloatArray, count: Int): Pair<FloatBuffer, Int> {
        val fb = ByteBuffer.allocateDirect(maxOf(1, data.size) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(data).position(0)
        return fb to count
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
        const val AURA_VERTEX = """
            attribute vec4 aClip; attribute vec2 aUv; attribute vec4 aColor; attribute float aKind;
            varying vec2 vUv; varying vec4 vColor; varying float vKind;
            void main() { vUv = aUv; vColor = aColor; vKind = aKind; gl_Position = aClip; }
        """
        // 0 = soft round mist, 1 = a square spark, 2 = a bat from the gloves texture. Out: premultiplied.
        const val AURA_FRAGMENT = """
            precision mediump float;
            uniform sampler2D uTex;
            varying vec2 vUv; varying vec4 vColor; varying float vKind;
            void main() {
                if (vKind > 1.5) {
                    vec4 c = texture2D(uTex, vUv);
                    if (c.a < 0.5) discard;
                    gl_FragColor = vec4(c.rgb, 1.0);
                } else if (vKind > 0.5) {
                    gl_FragColor = vec4(vColor.rgb * vColor.a, vColor.a * 0.6);
                } else {
                    float r = length(vUv - vec2(0.5)) * 2.0;
                    float a = vColor.a * pow(max(0.0, 1.0 - r), 2.0);
                    gl_FragColor = vec4(vColor.rgb * a * 1.6, a * 0.7);
                }
            }
        """
        /** how far the head turns to look at something (degrees) */
        const val GLANCE = 38f
        /** one flat colour (premultiplied), for the glow outline */
        const val OUTLINE_FRAGMENT = """
            precision mediump float;
            uniform vec4 uColor;
            varying vec2 vUv; varying float vShade;
            void main() { gl_FragColor = uColor; }
        """
        const val VERTEX = """
            uniform mat4 uMvp;
            attribute vec3 aPos; attribute vec2 aUv; attribute float aShade;
            varying vec2 vUv; varying float vShade; varying vec3 vNormal; uniform mat4 uTurn;
            void main() {
                vUv = aUv;
                float side = floor(aShade / 10.0); vShade = aShade - side * 10.0;
                vec3 n = side < 0.5 ? vec3(0.0) : side < 1.5 ? vec3(0.0, 0.0, 1.0) : side < 2.5 ? vec3(0.0, 0.0, -1.0) : side < 3.5 ? vec3(-1.0, 0.0, 0.0) : side < 4.5 ? vec3(1.0, 0.0, 0.0) : side < 5.5 ? vec3(0.0, 1.0, 0.0) : vec3(0.0, -1.0, 0.0);
                vNormal = (uTurn * vec4(n, 0.0)).xyz;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """
        // the wings' glowing rim: the picture's colour times its alpha, added as light
        const val GLOW_FRAGMENT = """
            precision mediump float;
            uniform sampler2D uTex; uniform float uStrength;
            varying vec2 vUv; varying float vShade;
            void main() {
                vec4 c = texture2D(uTex, vUv);
                gl_FragColor = vec4(c.rgb * c.a * uStrength, 0.0);
            }
        """
        const val FRAGMENT = """
            precision highp float;
            uniform sampler2D uTex; uniform float uLit; uniform vec3 uSun; uniform vec3 uUp; uniform vec3 uSunC; uniform vec3 uAbove; uniform vec3 uBelow;
            varying vec2 vUv; varying float vShade; varying vec3 vNormal;
            void main() {
                vec4 c = texture2D(uTex, vUv);
                if (c.a < 0.1) discard;
                if (uLit < 0.5) { gl_FragColor = vec4(c.rgb * vShade, 1.0); return; }
                vec3 base = c.rgb * c.rgb * (0.35 + 0.65 * c.rgb);
                float has = dot(vNormal, vNormal);
                vec3 n = has > 0.01 ? normalize(vNormal) : vec3(0.0);
                float sun = has > 0.01 ? max(dot(n, uSun), 0.0) : 0.45 * vShade;
                float up = has > 0.01 ? dot(n, uUp) : 0.2;
                // a soft light from the camera's side so a face is never lost in shade, and a thin edge of sky light
                float edge = has > 0.01 ? pow(1.0 - clamp(n.z, 0.0, 1.0), 3.0) : 0.0;
                vec3 light = uSunC * sun + mix(uBelow, uAbove, 0.5 + 0.5 * up) * 1.15 + (uSunC * 0.16 + uAbove * 0.5) * max(n.z, 0.0) + uAbove * edge * 0.35;
                vec3 col = base * light * 0.8;
                col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
                gl_FragColor = vec4(pow(clamp(col, 0.0, 1.0), vec3(0.4545)), 1.0);
            }
        """
    }
}
