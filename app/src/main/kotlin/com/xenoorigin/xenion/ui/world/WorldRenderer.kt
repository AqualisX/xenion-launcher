package com.xenoorigin.xenion.ui.world

import android.graphics.Bitmap
import android.opengl.GLES20
import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.Vec3
import kotlin.math.cos
import kotlin.math.sin

/** An island ready to draw: its triangles, its light at one time of day, and its block pictures. */
class Scene(
    val island: Island, val sky: Sky, val meshes: Islands.Meshes, val light: LightMap, val waterLight: LightMap, val pictures: List<Pixels>,
)

/** A planet ready to draw. */
class PlanetScene(val kind: PlanetKind, val mesh: Mesh, val light: LightMap)

/** Something shown floating in the gallery (a mod, a pack…): what shape it is and the picture on it. */
class GroundScene(val mesh: Mesh, val light: LightMap)

/** One hall of the gallery as it is now. The page sets it; the camera's place along it is the [glide]'s. */
class HallShow(val hall: Hall) {
    val glide = Glide()
    @Volatile var ground: GroundScene? = null
    @Volatile var exhibits: List<Exhibit> = emptyList()
    /** Goes up when the hall shows other things (not when their pictures come in): they pop up one after the other. */
    @Volatile var list = 0
    /** The one looked at. */
    @Volatile var chosen = 0
    /** The chosen one is being installed: it spins. */
    @Volatile var working = false
    /** Goes up when something was installed: sparks fly off the chosen one. */
    @Volatile var cheers = 0
}

/**
 * Draws everything behind the player (who is drawn by [SkinRenderer] in the same scene): the sky, the
 * island, the planets up in space and the gallery of things to install. The camera stays where [shot]
 * says until [target] changes, then flies there; nothing pans by itself.
 */
class WorldRenderer : SkinRenderer.Backdrop {
    /** Where the camera should be; it flies there (or cuts, with reduced motion). */
    @Volatile var target: LobbyCamera.Shot = LobbyCamera.HOME
    private var shot = LobbyCamera.HOME
    private var from = LobbyCamera.HOME
    private var flyStart = 0.0
    private var flyFor = LobbyCamera.FLY_SECONDS

    /** Puts the camera at [at] without flying (before the first frame, when the app opens). */
    fun startAt(at: LobbyCamera.Shot) { shot = at; from = at; target = at; hall = null; after = goal() }
    /** Whether the camera is flying right now (for drawing every frame while it moves). */
    @Volatile var flying = false
    @Volatile var reducedMotion = false
    /** Clouds, mirrors, drifting bits and lantern glow; off draws only the lit blocks (weak phones). */
    @Volatile var rich = true
    /** The app's colour, for the dust between the stars. */
    @Volatile var tint: FloatArray = floatArrayOf(0.5f, 0.06f, 0.07f)

    /** The island to show; a new one comes together block by block. */
    @Volatile var scene: Scene? = null
    /** The planets in space, by place; null = not built yet. */
    @Volatile var planets: List<PlanetScene?> = emptyList()
    /** Which planet is picked: it turns to face you and stands out. */
    @Volatile var picked = 0
    /** How much of each planet is there (1 = all of it): one being downloaded comes together block by block. */
    @Volatile var built: List<Float> = emptyList()
    private val builtNow = HashMap<Int, Float>()
    private var builtAt = 0.0
    /** Turning the picked planet with a finger (degrees). */
    @Volatile var planetTurn = 0f
    /** The gallery's halls. While [hall] is one of them the camera is there, wherever its glide says, moved over by [target]'s shift. */
    val halls = Hall.entries.map(::HallShow)
    @Volatile var hall: Hall? = null

    private class Drawn(val buffer: Int, val texture: Int, var count: Int)

    private var world: Program? = null; private var skyP: Program? = null; private var waterP: Program? = null; private var bits: Program? = null
    private var up: Scene? = null
    private var solid = Drawn(0, 0, 0); private var pond = Drawn(0, 0, 0)
    private var atlas = 0; private var noise = 0; private var quad = 0; private var white = 0
    private val planetsUp = HashMap<PlanetKind, Drawn>()
    private val planetAtlas = HashMap<Island, Int>()
    private val pictures = LinkedHashMap<String, Int>()
    private val uploaded = HashMap<String, Bitmap>()
    private var shapes: Map<Exhibit.Shape, Pair<Drawn, Drawn>> = emptyMap()
    private val grounds = HashMap<Hall, Drawn>()
    private var blank = 0
    /** How each hall looked in the last frame, so changes can be played. */
    private class Seen { var list = -1; var listAt = -10.0; var chosen = -1; var chosenAt = -10.0; var cheers = 0; var cheerAt = -10.0; var spin = 0f; var turn = 0f }
    private val seenHalls = Hall.entries.map { Seen() }
    private var aspect = 1f
    private var light = Sky.SUNSET.light
    private var lightFrom = light; private var lightTo = light; private var lightStart = -10.0
    private var growStart = -10.0
    private var time = 0f
    private var space = 0f
    /** Every light map's height, by texture: the shader needs it to stay inside one square. */
    private val highs = HashMap<Int, Float>()
    private fun lightHigh(t: Int) = highs[t] ?: 8f
    private fun light(t: Int, l: LightMap) { Gpu.light(t, l); highs[t] = l.h.toFloat() }
    private var lens = Mat4(); private var view = Mat4(); private var cam = Vec3(0f, 0f, 0f)

    override fun created() {
        world = Program(WorldShaders.WORLD_VERTEX, WorldShaders.WORLD_FRAGMENT)
        waterP = Program(WorldShaders.WORLD_VERTEX, WorldShaders.WATER_FRAGMENT)
        skyP = Program(WorldShaders.SKY_VERTEX, WorldShaders.SKY_FRAGMENT)
        bits = Program(WorldShaders.BIT_VERTEX, WorldShaders.BIT_FRAGMENT)
        quad = Gpu.buffer(); Gpu.fill(quad, floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f))
        noise = Gpu.texture(); Gpu.grey(noise, 256, cloudShapes)
        white = Gpu.texture(); Gpu.light(white, LightMap(2, 2, ByteArray(16) { if (it % 4 == 2) 0 else -1 }))
        atlas = Gpu.texture()
        solid = Drawn(Gpu.buffer(), Gpu.texture(), 0); pond = Drawn(Gpu.buffer(), Gpu.texture(), 0)
        up = null; planetsUp.clear(); planetAtlas.clear(); pictures.clear(); shapes = emptyMap(); grounds.clear()
    }

    /** What the camera is after: a page's place, or a hall. */
    private data class Goal(val shot: LobbyCamera.Shot?, val hall: Hall?, val shift: Float)
    private fun goal(): Goal { val h = hall; val a = target; return if (h != null) Goal(null, h, a.shift) else Goal(a, null, 0f) }
    private fun place(g: Goal) = g.shot ?: Gallery.shot(g.hall!!, halls[g.hall.ordinal].glide.at, g.shift)
    private var after = Goal(LobbyCamera.HOME, null, 0f)
    private var before = -1.0

    override fun busy() = flying || goal() != after || (hall?.let { halls[it.ordinal].let { h -> h.glide.moving || h.working } } == true)

    override fun sized(w: Int, h: Int) { aspect = w.toFloat() / h.coerceAtLeast(1) }

    override fun draw(t: Double): SkinRenderer.Stage {
        upload(t)
        val dt = if (before < 0) 0f else (t - before).toFloat().coerceIn(0f, 0.25f); before = t
        for (h in halls) if (reducedMotion) h.glide.put(h.glide.aim) else if (h.glide.moving) h.glide.step(dt)
        val aim = goal()
        if (aim != after) { from = shot; after = aim; flyStart = t; flyFor = LobbyCamera.seconds(from, place(aim)) }
        val p = if (reducedMotion) 1f else ((t - flyStart) / flyFor).toFloat()
        // the hall may still be gliding while the camera flies to it, so the end is worked out each time
        shot = if (p >= 1f) place(after) else LobbyCamera.between(from, place(after), LobbyCamera.ease(p))
        flying = p < 1f
        lens = LobbyCamera.lens(aspect, shot.shift); view = LobbyCamera.view(shot); cam = LobbyCamera.eye(shot)
        time = if (reducedMotion) 0f else (t % 3600.0).toFloat()
        space = ((cam.y - 700f) / 1100f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val k = if (reducedMotion) 1f else ((t - lightStart) / 1.4).toFloat().coerceIn(0f, 1f)
        light = Light.mix(Light.mix(lightFrom, lightTo, k), Sky.SPACE, space)
        GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDepthMask(true)
        drawSky()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val feet = Islands.FEET
        if (up != null && space < 1f) {
            val g = if (reducedMotion) 1f else ((t - growStart) / 1.5).toFloat().coerceIn(0f, 1f)
            begin(world!!, solid.texture, baked = true, grow = g)
            Gpu.bind(0, atlas)
            mesh(world!!, solid, Mat4())
        }
        drawGallery(t, dt)
        if (space > 0f) drawPlanets(t)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        return SkinRenderer.Stage(lens, view * Mat4.translate(feet[0], feet[1], feet[2]) * Mat4.rotY(LobbyCamera.facing(shot)), lit())
    }

    /** The light on the player, in the camera's directions. */
    private fun lit(): SkinRenderer.Lit {
        val m = view.m; val s = light.sun
        fun turn(x: Float, y: Float, z: Float) = floatArrayOf(m[0] * x + m[4] * y + m[8] * z, m[1] * x + m[5] * y + m[9] * z, m[2] * x + m[6] * y + m[10] * z)
        return SkinRenderer.Lit(turn(s[0], s[1], s[2]), turn(0f, 1f, 0f), light.sunColour, light.above, light.below)
    }

    override fun drawAfter(t: Double) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        if (up != null && space < 1f && pond.count > 0) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            val w = waterP!!
            val g = if (reducedMotion) 1f else ((t - growStart) / 1.5).toFloat().coerceIn(0f, 1f)
            begin(w, pond.texture, baked = true, grow = g)
            sky(w)
            w.set("uNoise", 2); Gpu.bind(2, noise)
            w.set("uCam", floatArrayOf(cam.x, cam.y, cam.z))
            val c = up!!.island.water
            w.set("uWater", floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f))
            mesh(w, pond, Mat4())
        }
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        bitCount = 0
        if (rich) {
            if (space < 1f) up?.let { drift(t, it) }
            if (space > 0f) for (i in seen().reversed()) planets[i]?.let { halo(i, it.kind) }
        }
        cheer(t)
        flushBits()
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun upload(t: Double) {
        val s = scene
        if (s != null && s !== up) {
            val old = up
            if (old?.meshes !== s.meshes) {
                Gpu.fill(solid.buffer, s.meshes.solid.data); solid.count = s.meshes.solid.count
                Gpu.fill(pond.buffer, s.meshes.water.data); pond.count = s.meshes.water.count
                growStart = t
            }
            light(solid.texture, s.light); light(pond.texture, s.waterLight)
            if (old?.pictures !== s.pictures) Gpu.blocks(atlas, s.pictures)
            lightFrom = if (old == null) s.sky.light else light; lightTo = s.sky.light; lightStart = if (old == null) -10.0 else t
            up = s
        }
        for (p in planets) if (p != null && p.kind !in planetsUp) {
            planetsUp[p.kind] = Drawn(Gpu.buffer(), Gpu.texture(), p.mesh.count).also { Gpu.fill(it.buffer, p.mesh.data); light(it.texture, p.light) }
            planetAtlas.getOrPut(p.kind.island) { Gpu.texture().also { Gpu.blocks(it, listOf(BlockPictures.atlas(emptyMap(), p.kind.island)).let { a -> a + BlockPictures.smaller(a[0]) }) } }
            return // one a frame, so nothing stutters
        }
        val h = halls[(hall ?: return).ordinal]
        h.ground?.let { g -> if (h.hall !in grounds) { grounds[h.hall] = Drawn(Gpu.buffer(), Gpu.texture(), g.mesh.count).also { Gpu.fill(it.buffer, g.mesh.data); light(it.texture, g.light) }; return } }
        // the pictures round the camera, nearest first
        val ex = h.exhibits; val at = h.glide.at
        val want = ex.indices.filter { it > at - 3f && it < at + 9f }.sortedBy { kotlin.math.abs(it - at) }.map { ex[it] }
        val e = want.firstOrNull { it.picture != null && uploaded[it.id] !== it.picture } ?: return
        if (pictures.size >= 32 && e.id !in pictures) pictures.keys.firstOrNull { k -> want.none { it.id == k } }?.let { k -> GLES20.glDeleteTextures(1, intArrayOf(pictures.remove(k)!!), 0); uploaded.remove(k) }
        pictures.getOrPut(e.id) { Gpu.texture() }.also { Gpu.picture(it, e.picture!!) }
        uploaded[e.id] = e.picture!!
    }

    private fun drawSky() {
        val s = skyP!!
        s.use(); sky(s)
        val tall = kotlin.math.tan(Math.toRadians(LobbyCamera.FOV / 2.0)).toFloat()
        s.matrix("uTurn", LobbyCamera.unturn(shot).m)
        s.set("uLens", floatArrayOf(tall * aspect, tall, shot.shift, 0f))
        s.set("uCam", floatArrayOf(cam.x, cam.y, cam.z)); s.set("uCloud", light.cloud); s.set("uCloudS", light.cloudShade); s.set("uTint", tint)
        s.set("uTime", time); s.set("uStars", light.stars); s.set("uSpace", space); s.set("uNoise", 0)
        Gpu.bind(0, noise)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad)
        val a = s.input("aP")
        GLES20.glVertexAttribPointer(a, 2, GLES20.GL_FLOAT, false, 8, 0); GLES20.glEnableVertexAttribArray(a)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDepthMask(true)
        GLES20.glDisableVertexAttribArray(a)
    }

    private fun sky(p: Program) { p.set("uZenith", light.zenith); p.set("uHorizon", light.horizon); p.set("uSun", light.sun); p.set("uSunC", light.sunColour) }

    private fun begin(p: Program, lightMap: Int, baked: Boolean, grow: Float = 1f) {
        p.use()
        p.set("uTiles", Atlas.COLS.toFloat()); p.size("uLightSize", Bake.WIDTH.toFloat(), lightHigh(lightMap))
        p.set("uTex", 0); p.set("uLightMap", 1); Gpu.bind(1, lightMap)
        p.matrix("uProj", lens.m); p.matrix("uView", view.m)
        p.set("uBall", NO_BALL); p.set("uTime", time); p.set("uGrow", grow); p.set("uBuilt", 1f); p.set("uBaked", if (baked) 1f else 0f); p.set("uGlow", 1f)
        p.set("uSun", light.sun); p.set("uSunC", light.sunColour); p.set("uAbove", light.above); p.set("uBelow", light.below); p.set("uLamps", light.lamps)
        // the haze starts behind what the camera looks at, however far that is
        p.set("uFogStart", if (space > 0.5f) 4000f else maxOf(330f, shot.dist * 1.05f)); p.set("uFogEnd", if (space > 0.5f) 9000f else maxOf(1100f, shot.dist * 3f))
        p.set("uFog", light.horizon)
        val f = Islands.FEET
        p.set("uPlayer", floatArrayOf(f[0], f[1], f[2], if (playerShown && baked) 1f else 0f))
    }

    override var playerShown = true

    private fun mesh(p: Program, d: Drawn, model: Mat4) {
        p.matrix("uModel", model.m)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, d.buffer)
        for ((name, size, off) in LAYOUT) {
            val l = p.input(name)
            if (l < 0) continue
            GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, Mesh.FLOATS * 4, off * 4)
            GLES20.glEnableVertexAttribArray(l)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, d.count)
        for ((name, _, _) in LAYOUT) { val l = p.input(name); if (l >= 0) GLES20.glDisableVertexAttribArray(l) }
    }

    // ------------------------------------------------------------------ space

    /** The planets near the camera: the one behind it (while flying), the picked one and the next few. */
    private fun seen(): IntRange { if (shot.dist > 600f) return 0..minOf(5, planets.size - 1); val n = Math.round(shot.tx / Planets.place(1)[0]); return (n - 1).coerceAtLeast(0)..(n + 4).coerceAtMost(planets.size - 1) }

    private fun drawPlanets(t: Double) {
        val p = world!!
        val dt = (t - builtAt).toFloat().coerceIn(0f, 0.1f); builtAt = t
        for (i in seen()) {
            val pl = planets[i]
            val d = planetsUp[pl?.kind ?: continue] ?: continue
            begin(p, d.texture, baked = false)
            Gpu.bind(0, planetAtlas.getValue(pl.kind.island))
            val at = Planets.place(i)
            p.set("uBall", floatArrayOf(at[0], at[1], at[2], 0.62f))
            val aim = built.getOrElse(i) { 1f }; val was = builtNow[i] ?: aim
            val now = if (reducedMotion || kotlin.math.abs(aim - was) < 0.002f) aim else was + (aim - was) * (1f - kotlin.math.exp(-dt * 1.8f))
            builtNow[i] = now; p.set("uBuilt", now)
            val spin = (time * 6f) % 360f + i * 70f + if (i == picked) planetTurn else 0f
            val c = 8f // blocks are centred on their middle, not their corner
            mesh(p, d, Mat4.translate(at[0], at[1], at[2]) * Mat4.rotZ(14f - 5f * (i % 3)) * Mat4.rotY(spin) * Mat4.scale(Planets.SCALE) * Mat4.translate(-c, -c, -c))
        }
    }

    private fun halo(i: Int, k: PlanetKind) {
        val at = Planets.place(i)
        val strong = (if (i == picked) 1.15f else 0.7f) * space
        bit(at[0], at[1], at[2], Planets.AIR, 0f, k.halo[0] * strong, k.halo[1] * strong, k.halo[2] * strong, 1f, 2f)
    }

    // ------------------------------------------------------------------ the gallery

    /** Each hall with something in it that can be seen from here. */
    private fun drawGallery(t: Double, dt: Float) {
        if (space > 0.5f || !Gallery.near(shot)) return
        if (shapes.isEmpty()) {
            fun up(b: MeshBuilder) = b.mesh().let { m -> Drawn(Gpu.buffer(), white, m.count).also { Gpu.fill(it.buffer, m.data) } }
            shapes = Exhibit.Shape.entries.associateWith { s -> Gallery.shape(s).let { (a, b) -> up(a) to up(b) } }
            blank = Gpu.texture(); Gpu.picture(blank, Bitmap.createBitmap(intArrayOf(0xFF3A2E31.toInt()), 1, 1, Bitmap.Config.ARGB_8888))
        }
        // the hall looked at, and on the way across the one just left
        for (h in halls) if (h.hall == hall || flying && h.hall in grounds) drawHall(h, t, dt)
    }

    private fun drawHall(h: HallShow, t: Double, dt: Float) {
        val ex = h.exhibits; val seen = seenHalls[h.hall.ordinal]
        if (h.list != seen.list) { seen.list = h.list; seen.listAt = t; seen.chosenAt = -10.0; seen.chosen = h.chosen }
        if (h.chosen != seen.chosen) { seen.chosen = h.chosen; seen.chosenAt = t; seen.turn = 0f; seen.spin = 0f }
        if (h.cheers != seen.cheers) { seen.cheers = h.cheers; seen.cheerAt = t }
        // installing: spins faster and faster, and rolls on to the front again when it is done
        seen.spin += ((if (h.working && !reducedMotion) 340f else 0f) - seen.spin) * (1f - kotlin.math.exp(-dt * 3f))
        if (h.working) seen.turn += seen.spin * dt
        else seen.turn += (kotlin.math.ceil(seen.turn / 360f - 0.02f) * 360f - seen.turn) * (1f - kotlin.math.exp(-dt * 3.5f))
        val p = world!!; val at = h.glide.at
        for (i in kotlin.math.ceil(at - 1.2f).toInt().coerceAtLeast(0)..(at + 8f).toInt().coerceAtMost(maxOf(ex.size, 1) - 1)) {
            val spot = Gallery.place(h.hall, i.toFloat())
            if (LobbyCamera.onScreen(shot, aspect, spot[0], spot[1], spot[2])?.let { it.first in -0.5f..1.5f } != true) continue
            grounds[h.hall]?.let { g ->
                begin(p, g.texture, baked = false)
                // the sun's colour, only not so strong: what is shown must keep its own colours
                p.set("uSunC", FloatArray(3) { 0.42f * (light.sunColour[0] + light.sunColour[1] + light.sunColour[2]) / 3f + 0.42f * light.sunColour[it] })
                Gpu.bind(0, atlas)
                mesh(p, g, Mat4.translate(spot[0], spot[1] - Gallery.HOVER - 16f, spot[2]) * Mat4.rotY(-Gallery.YAW + 11f * sin(i * 2.3f)) * Mat4.translate(-8f, 0f, -8f))
            }
            // (an empty hall still has its first bit of ground)
            val e = ex.getOrNull(i) ?: continue
            val (body, face) = shapes.getValue(e.shape ?: h.hall.shape)
            // new things come up one after the other from the camera on
            val since = (t - seen.listAt).toFloat() - 0.07f * (i - at).coerceAtLeast(0f)
            val grown = if (reducedMotion) 1f else popped(since / 0.5f)
            if (grown <= 0f) continue
            val whirl = if (i == seen.chosen && !reducedMotion) (1f - LobbyCamera.ease(((t - seen.chosenAt) / 1.3).toFloat().coerceIn(0f, 1f))) * -180f + seen.turn else 0f
            val sway = if (reducedMotion) 0f else 8f * sin(time * 0.7f + i)
            val m = Mat4.translate(spot[0], spot[1] + (if (reducedMotion) 0f else 1.5f * sin(time * 1.1f + i * 1.7f)), spot[2]) * Mat4.rotY(whirl + sway - Gallery.YAW - 14f) * Mat4.scale(grown)
            begin(p, white, baked = false)
            // shown like in a shop window: lit softly from beside the camera, whatever the time of day
            p.set("uSun", GALLERY_SUN); p.set("uSunC", FloatArray(3) { 1.15f + 0.12f * light.sunColour[it] })
            p.set("uAbove", FloatArray(3) { 0.45f + 0.35f * light.above[it] }); p.set("uBelow", FloatArray(3) { 0.30f + 0.3f * light.below[it] })
            Gpu.bind(0, atlas); mesh(p, body, m)
            p.set("uTiles", 1f); Gpu.bind(0, pictures[e.id] ?: blank); mesh(p, face, m)
        }
    }

    /** 0 to 1 with a little too far on the way, like something popping up. */
    private fun popped(p: Float): Float { val x = p.coerceIn(0f, 1f) - 1f; return if (p <= 0f) 0f else 1f + 2.4f * x * x * x + 1.4f * x * x }

    /** Sparks flying off what was just installed. */
    private fun cheer(t: Double) {
        val h = halls[(hall ?: return).ordinal]; val seen = seenHalls[h.hall.ordinal]
        val p = ((t - seen.cheerAt) / 1.1).toFloat()
        if (p <= 0f || p >= 1f || reducedMotion) return
        val c = Gallery.place(h.hall, h.glide.at); val far = 1f - (1f - p) * (1f - p) * (1f - p); val fade = (1f - p) * (1f - p)
        bit(c[0], c[1], c[2], 60f, 0f, 1f * fade * 0.5f, 0.6f * fade * 0.5f, 0.35f * fade * 0.5f, 1f, 1f)
        for (i in 0 until 34) {
            val a = i * 2.399963f; val up = 1f - 2f * (i + 0.5f) / 34f; val r = kotlin.math.sqrt(1f - up * up); val d = (22f + 20f * (i * 7 % 10) / 10f) * far
            bit(c[0] + cos(a) * r * d, c[1] + up * d - 14f * p * p, c[2] + sin(a) * r * d, 3.2f * (1f - p * 0.6f), 0f, 1f * fade, (0.62f + 0.3f * (i % 3) / 2f) * fade, 0.3f * fade, 1f, 1f)
        }
    }

    // ------------------------------------------------------------------ small bits

    private var bitData = FloatArray(0)
    private var bitBuffer = Gpu.floats(FloatArray(1))
    private var bitCount = 0
    private val drifting = FloatArray(Drifting.COUNT * Drifting.STEP)

    private fun bit(x: Float, y: Float, z: Float, size: Float, turn: Float, r: Float, g: Float, b: Float, a: Float, kind: Float, flat: Float = 1f) {
        val need = (bitCount + 1) * 6 * BIT
        if (bitData.size < need) bitData = bitData.copyOf(maxOf(need, bitData.size * 2, 64 * 6 * BIT))
        val ca = cos(turn); val sa = sin(turn)
        var o = bitCount++ * 6 * BIT
        for (c in CORNERS) {
            bitData[o] = x; bitData[o + 1] = y; bitData[o + 2] = z
            bitData[o + 3] = (c[0] * ca - c[1] * sa) * size; bitData[o + 4] = (c[0] * sa + c[1] * ca) * size * flat
            bitData[o + 5] = r; bitData[o + 6] = g; bitData[o + 7] = b; bitData[o + 8] = a
            bitData[o + 9] = c[0]; bitData[o + 10] = c[1]; bitData[o + 11] = kind
            o += BIT
        }
    }

    private fun drift(t: Double, s: Scene) {
        val fade = 1f - space
        val kind = s.island.drift
        val l = FloatArray(3) { light.sunColour[it] * 0.45f + light.above[it] * 0.8f }
        // glowing specks: lantern glow, and fireflies where it is dark
        for (p in s.meshes.world.lamps) bit(p[0] * 16f, p[1] * 16f, p[2] * 16f, 34f, 0f, 1f * light.lamps * 0.16f * fade, 0.5f * light.lamps * 0.16f * fade, 0.18f * light.lamps * 0.16f * fade, 1f, 1f)
        if (reducedMotion) return
        Drifting.at(kind, t, s.meshes.world.canopy, drifting)
        for (i in 0 until Drifting.COUNT) {
            val o = i * Drifting.STEP
            val a = drifting[o + 4] * fade; val size = drifting[o + 5]
            val x = drifting[o]; val y = drifting[o + 1]; val z = drifting[o + 2]; val turn = drifting[o + 3]
            when (kind) {
                Drift.PETALS -> bit(x, y, z, size, turn, 0.92f * l[0], 0.42f * l[1], 0.60f * l[2], a, 0f, 0.7f)
                Drift.LEAVES -> { val g = if (i % 3 == 0) 0.10f else if (i % 3 == 1) 0.26f else 0.45f; bit(x, y, z, size, turn, 0.80f * l[0], g * l[1], 0.05f * l[2], a, 0f, 0.6f) }
                Drift.SNOW -> bit(x, y, z, size * 0.8f, 0f, 0.95f * l[0], 0.97f * l[1], 1f * l[2], a * 0.9f, 0f)
                Drift.POLLEN -> if (light.lamps < 1f) bit(x, y, z, size * 2.4f, 0f, 0.5f * l[0], 0.45f * l[1], 0.25f * l[2], a * 0.5f, 1f)
                else { val blink = 0.5f + 0.5f * sin((t * 1.7 + i * 2.3).toFloat()); bit(x, y, z, size * 3.4f, 0f, 0.75f, 1f, 0.28f, a * blink * 0.9f, 1f) }
            }
        }
    }

    private fun flushBits() {
        if (bitCount == 0) return
        val n = bitCount * 6 * BIT
        if (bitBuffer.capacity() < n) bitBuffer = Gpu.floats(bitData)
        bitBuffer.position(0); bitBuffer.put(bitData, 0, n)
        val p = bits!!
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        p.use(); p.matrix("uProj", lens.m); p.matrix("uView", view.m); p.set("uSunV", lit().sun)
        var off = 0
        for ((name, size) in BITS) {
            val l = p.input(name)
            bitBuffer.position(off); off += size
            if (l < 0) continue
            GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, BIT * 4, bitBuffer)
            GLES20.glEnableVertexAttribArray(l)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, bitCount * 6)
        for ((name, _) in BITS) { val l = p.input(name); if (l >= 0) GLES20.glDisableVertexAttribArray(l) }
    }

    private companion object {
        val NO_BALL = FloatArray(4)
        /** From above and to the right of a camera turned [Gallery.YAW]. */
        val GALLERY_SUN = LobbyCamera.unturn(LobbyCamera.Shot(0f, 0f, 0f, Gallery.YAW, 0f, 1f)).transform(Vec3(0.42f, 0.62f, 0.66f)).copyOf(3)
        /** floats a bit vertex: x y z, corner x y, r g b a, place in the bit x y, kind */
        const val BIT = 12
        val BITS = listOf("aPos" to 3, "aCorner" to 2, "aColor" to 4, "aKind" to 3)
        val LAYOUT = listOf(Triple("aPos", 3, 0), Triple("aUv", 2, 3), Triple("aLight", 2, 5), Triple("aFace", 1, 7), Triple("aSway", 1, 8))
        val CORNERS = arrayOf(floatArrayOf(-1f, -1f), floatArrayOf(1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, 1f))
        val cloudShapes by lazy { BlockPictures.clouds() }
    }
}
