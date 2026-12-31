package com.xenoorigin.xenion.ui.world

import android.graphics.Bitmap
import android.opengl.GLES20
import com.xenoorigin.xenion.ui.skin.Mat4
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** An island ready to draw: its triangles, its light at one time of day, and its block pictures. */
class Scene(
    val island: Island, val sky: Sky, val meshes: Islands.Meshes, val light: LightMap, val waterLight: LightMap, val pictures: List<Pixels>,
)

/** A square planet ready to draw. */
class PlanetScene(val kind: PlanetKind, val map: Pixels)
/** The meteor ready to draw. */
class RockScene(val mesh: Mesh, val light: LightMap)

/**
 * Draws everything behind the player (who is drawn by [SkinRenderer] in the same scene): the sky, the
 * island, the planets up in space and your worlds round their sun. The camera stays where [shot]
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
    fun startAt(at: LobbyCamera.Shot) { shot = at; from = at; target = at; after = at; flyer.settle(at) }
    /** You, when the camera leaves the island. */
    private val flyer = Flyer()
    /** Which of the worlds you are about to go to (you shoot into it when the game starts), or -1. */
    @Volatile var goingTo = -1
    /** What you are shooting into, and its place. */
    private var into: FloatArray? = null
    private var intoHalo = PlanetKind.GREEN.halo
    /** When you went into it, for the flash. */
    private var hitAt = -10.0
    private var hit = FloatArray(3)
    /** Whether the camera is flying right now (for drawing every frame while it moves). */
    @Volatile var flying = false
    @Volatile var reducedMotion = false
    /** Clouds, mirrors, drifting bits and lantern glow; off draws only the lit blocks (weak phones). */
    @Volatile var rich = true
    /** The app's colour, for the dust between the stars. */
    @Volatile var tint: FloatArray = floatArrayOf(0.07f, 0.16f, 0.5f)

    /** The island to show; a new one comes together piece by piece. */
    @Volatile var scene: Scene? = null
    /** The planets in space, by place; null = not built yet. */
    @Volatile var planets: List<PlanetScene?> = emptyList()
    /** Which planet is picked: it turns to face you and stands out. */
    @Volatile var picked = 0
    /** How much of each planet is there (1 = all of it): one being downloaded comes together piece by piece. */
    @Volatile var built: List<Float> = emptyList()
    private val builtNow = HashMap<Int, Float>()
    private var builtAt = 0.0
    /** Turning the picked planet with a finger (degrees). */
    @Volatile var planetTurn = 0f
    /** The worlds (or servers) to choose from, round their sun; null = not built yet. */
    @Volatile var worlds: List<PlanetScene?> = emptyList()
    /** Goes up when other worlds are shown: they fly out from the sun one after the other. */
    @Volatile var worldsRound = 0
    @Volatile var worldPicked = -1
    /** You stand on the left of them instead of the right. */
    @Volatile var worldsLeft = false
    /** The burning rock you watch while the game loads (see [Meteor]); null = not built yet. */
    @Volatile var meteor: RockScene? = null
    /** How far the loading is (0..1): the further, the hotter it burns and the longer its tail. */
    @Volatile var heat = 0f
    private var heatNow = 0f
    /** The game is ready: the meteor rushes past the camera. */
    @Volatile var leaving = false
    private var leftAt = -1.0

    private class Drawn(val buffer: Int, val texture: Int, var count: Int, var whole: Int)

    /** For sides without holes, and for those with. */
    private var whole: Program? = null; private var world: Program? = null; private var skyP: Program? = null; private var waterP: Program? = null; private var bits: Program? = null; private var boxes: Program? = null
    private var up: Scene? = null
    private var solid = Drawn(0, 0, 0, 0); private var pond = Drawn(0, 0, 0, 0)
    private var atlas = 0; private var noise = 0; private var quad = 0; private var white = 0
    /** The one cube all planets and the sun are, and each one's map. */
    private var cube = 0; private var sunMap = 0
    private val maps = HashMap<PlanetKind, Int>()
    private val planetAtlas = HashMap<Island, Int>()
    private var rockUp: Drawn? = null
    private var roundSeen = 0; private var roundAt = -10.0
    private val worldSize = FloatArray(Orrery.SLOTS) { 1f }
    private var aspect = 1f; private var tall = 1080f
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
        whole = Program(WorldShaders.WORLD_VERTEX, WorldShaders.WHOLE_FRAGMENT)
        waterP = Program(WorldShaders.WORLD_VERTEX, WorldShaders.WATER_FRAGMENT)
        skyP = Program(WorldShaders.SKY_VERTEX, WorldShaders.SKY_FRAGMENT)
        bits = Program(WorldShaders.BIT_VERTEX, WorldShaders.BIT_FRAGMENT)
        boxes = Program(WorldShaders.BOX_VERTEX, WorldShaders.BOX_FRAGMENT)
        cube = Gpu.buffer(); Gpu.fill(cube, Planets.box()); sunMap = Gpu.texture(); Gpu.map(sunMap, Planets.sun())
        quad = Gpu.buffer(); Gpu.fill(quad, floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f))
        noise = Gpu.texture(); Gpu.grey(noise, 256, cloudShapes)
        white = Gpu.texture(); Gpu.light(white, LightMap(2, 2, ByteArray(16) { if (it % 4 == 2) 0 else -1 }))
        atlas = Gpu.texture()
        solid = Drawn(Gpu.buffer(), Gpu.texture(), 0, 0); pond = Drawn(Gpu.buffer(), Gpu.texture(), 0, 0)
        up = null; maps.clear(); planetAtlas.clear(); rockUp = null
    }

    /** The place the camera is on its way to, or at. */
    private var after = LobbyCamera.HOME
    private var before = -1.0

    override fun busy() = flying || target != after || worldsRound != roundSeen || before - roundAt < 1.6

    override fun sized(w: Int, h: Int) { aspect = w.toFloat() / h.coerceAtLeast(1); tall = h.toFloat() }

    override fun draw(t: Double): SkinRenderer.Stage {
        upload(t)
        val dt = if (before < 0) 0f else (t - before).toFloat().coerceIn(0f, 0.25f); before = t; frame = dt
        val aim = target
        if (aim != after) {
            from = shot; into = ahead(aim); after = aim; flyFor = LobbyCamera.seconds(from, aim)
            flyStart = t + flyer.leave(t, from, aim, into != null, reducedMotion)
        }
        val p = if (reducedMotion) 1f else ((t - flyStart) / flyFor).toFloat()
        shot = if (p >= 1f) after else LobbyCamera.between(from, after, LobbyCamera.ease(p))
        flying = p < 1f || t - flyStart - flyFor < 0.4
        val here = flyer.now?.here
        you = flyer.at(t, p, shot, after, aspect, worldsLeft, into, reducedMotion)
        if (flyer.dashing && here == true && !you.here) into?.let { hitAt = t; hit = it }
        lens = LobbyCamera.lens(aspect, shot.shift); view = LobbyCamera.view(shot); cam = LobbyCamera.eye(shot)
        time = if (reducedMotion) 0f else (t % 3600.0).toFloat()
        space = ((cam.y - 700f) / 1100f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        val k = if (reducedMotion) 1f else ((t - lightStart) / 1.4).toFloat().coerceIn(0f, 1f)
        light = Light.mix(Light.mix(lightFrom, lightTo, k), Sky.SPACE, space)
        GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        if (up != null && space < 1f) {
            val g = if (reducedMotion) 1f else ((t - growStart) / 1.5).toFloat().coerceIn(0f, 1f)
            blocks(solid, solid.texture, atlas, Mat4(), baked = true, grow = g)
        }
        val out = Orrery.near(shot)
        if (Meteor.near(shot)) drawMeteor(t, dt)
        if (out) drawWorlds(t, dt) else if (space > 0f && !Meteor.alone(shot)) drawPlanets(t)
        // last, so only what you really see of it is worked out
        drawSky()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        val sunny = ((shot.tx / Orrery.SUN[0] - 0.25f) / 0.6f).coerceIn(0f, 1f)
        val on = if (sunny <= 0f) lit() else if (sunny >= 1f) rim() else mix(lit(), rim(), sunny)
        return SkinRenderer.Stage(lens, Mat4.translate(you.x, you.y, you.z) * Mat4.rotX(you.pitch) * Mat4.rotY(you.yaw), on, here = you.here, glow = ((-you.z - 105f) / 60f).coerceIn(0f, 1f), air = you.air)
    }
    private var you = Flyer.ground(shot, 1f)

    /** What you shoot into when the camera leaves for [aim]: the game's planet, or the world you chose. */
    private fun ahead(aim: LobbyCamera.Shot): FloatArray? = when (Flyer.where(after)) {
        Flyer.Where.GAMES -> if (Flyer.where(aim).let { it == Flyer.Where.WORLDS || it == Flyer.Where.AWAY }) planets.getOrNull(picked)?.let { intoHalo = it.kind.halo; Planets.place(picked) } else null
        Flyer.Where.WORLDS -> worlds.getOrNull(goingTo)?.takeIf { goingTo < Orrery.SLOTS && Flyer.where(aim) == Flyer.Where.AWAY }?.let { intoHalo = it.kind.halo; Orrery.place(goingTo, aspect, worldsLeft) }
        else -> null
    }

    private fun mix(a: SkinRenderer.Lit, b: SkinRenderer.Lit, k: Float): SkinRenderer.Lit {
        fun m(x: FloatArray, y: FloatArray) = FloatArray(3) { x[it] + (y[it] - x[it]) * k }
        return SkinRenderer.Lit(m(a.sun, b.sun), m(a.up, b.up), m(a.sunColour, b.sunColour), m(a.above, b.above), m(a.below, b.below))
    }

    /** What you leave behind: dust where you jump off, a trail while you rush, and light where you went in. */
    private fun wake(t: Double, dt: Float) {
        if (reducedMotion) return
        val a = you.air
        if (you.here && a.rush > 0.3f && a.air > 0.9f) {
            trail += dt * 70f * a.rush
            while (trail >= 1f) { trail -= 1f; spark(t, you.x + rand(5f), you.y + rand(6f), you.z + rand(5f), rand(6f), rand(6f), rand(6f), 0.55f) }
        }
        if (you.here && a.lift > 0f && wasUp <= 0f && you.z < -40f) for (i in 0 until 14) {
            val r = i * 0.449f; val x = cos(r); val z = sin(r)
            spark(t, you.x + x * 5f, you.y - 17f, you.z + z * 5f, x * 26f, 7f + 5f * (i % 3), z * 26f, 0.6f)
        }
        wasUp = a.lift
        val back = LobbyCamera.unturn(shot)
        for (i in 0 until SPARKS) {
            val o = i * 8; val age = (t - sparkAt[i]).toFloat(); val life = sparks[o + 7]
            if (life <= 0f || age > life) continue
            val q = 1f - age / life; val slow = age * (1f - 0.5f * age / life)
            val v = back.transform(Vec3(sparks[o] + sparks[o + 3] * slow, sparks[o + 1] + sparks[o + 4] * slow, sparks[o + 2] + sparks[o + 5] * slow))
            bit(cam.x + v[0], cam.y + v[1], cam.z + v[2], (0.5f + 0.5f * (i % 3)) * (0.4f + 0.6f * q), 0f, 0.75f + 0.5f * tint[0], 0.85f + 0.5f * tint[1], 0.95f + 0.5f * tint[2], q, 0f)
        }
        val since = (t - hitAt).toFloat()
        if (since in 0f..0.7f) {
            val q = 1f - since / 0.7f; val big = if (Orrery.near(shot)) Orrery.HALF else Planets.HALF
            bit(hit[0], hit[1], hit[2], big * (2.2f + 2.4f * (1f - q)), 0f, (0.6f + intoHalo[0]) * q * q, (0.6f + intoHalo[1]) * q * q, (0.6f + intoHalo[2]) * q * q, 1f, 1f)
            for (i in 0 until 22) {
                val r = i * 0.2856f; val far = big * (1.3f + 1.9f * (1f - q * q)) * (0.85f + 0.3f * (i * 37 % 10) / 10f)
                val v = back.transform(Vec3(cos(r) * far, sin(r) * far, big))
                bit(hit[0] + v[0], hit[1] + v[1], hit[2] + v[2], big * 0.035f * (1 + i % 3) * q, 0f, 0.4f + intoHalo[0], 0.4f + intoHalo[1], 0.4f + intoHalo[2], q, 0f)
            }
        }
    }
    private val sparks = FloatArray(SPARKS * 8); private val sparkAt = DoubleArray(SPARKS)
    private var nextSpark = 0; private var trail = 0f; private var wasUp = 0f; private var frame = 0f
    private val luck = kotlin.random.Random(9)
    private fun rand(k: Float) = (luck.nextFloat() * 2f - 1f) * k
    private fun spark(t: Double, x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, life: Float) {
        val o = nextSpark * 8; nextSpark = (nextSpark + 1) % SPARKS
        sparks[o] = x; sparks[o + 1] = y; sparks[o + 2] = z; sparks[o + 3] = vx; sparks[o + 4] = vy; sparks[o + 5] = vz; sparkAt[o / 8] = t; sparks[o + 7] = life * (0.6f + 0.4f * luck.nextFloat())
    }

    /** The light on the player, in the camera's directions. */
    private fun lit(): SkinRenderer.Lit {
        val m = view.m; val s = light.sun
        fun turn(x: Float, y: Float, z: Float) = floatArrayOf(m[0] * x + m[4] * y + m[8] * z, m[1] * x + m[5] * y + m[9] * z, m[2] * x + m[6] * y + m[10] * z)
        return SkinRenderer.Lit(turn(s[0], s[1], s[2]), turn(0f, 1f, 0f), light.sunColour, light.above, light.below)
    }

    /** Beside your worlds: their sun lights the side of you that looks at it. */
    private fun rim(): SkinRenderer.Lit {
        val x = if (worldsLeft) 0.74f else -0.74f
        return SkinRenderer.Lit(floatArrayOf(x, 0.38f, 0.55f), floatArrayOf(0f, 1f, 0f), SUNLIGHT, floatArrayOf(0.34f, 0.25f, 0.30f), floatArrayOf(0.20f, 0.08f, 0.08f))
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
            if (Meteor.near(shot)) burning(t)
            if (Orrery.near(shot)) sunshine(t) else if (space > 0f && !Meteor.alone(shot)) for (i in seen().reversed()) planets[i]?.let { halo(i, it.kind) }
        }
        if (rich) wake(t, frame)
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
                Gpu.fill(solid.buffer, s.meshes.solid.data); solid.count = s.meshes.solid.count; solid.whole = s.meshes.solid.whole
                Gpu.fill(pond.buffer, s.meshes.water.data); pond.count = s.meshes.water.count
                growStart = t
            }
            light(solid.texture, s.light); light(pond.texture, s.waterLight)
            if (old?.pictures !== s.pictures) Gpu.blocks(atlas, s.pictures)
            lightFrom = if (old == null) s.sky.light else light; lightTo = s.sky.light; lightStart = if (old == null) -10.0 else t
            up = s
        }
        meteor?.let { p ->
            if (rockUp == null) {
                rockUp = Drawn(Gpu.buffer(), Gpu.texture(), p.mesh.count, p.mesh.whole).also { Gpu.fill(it.buffer, p.mesh.data); light(it.texture, p.light) }
                blocksOf(Meteor.LOOK)
            }
        }
        for (p in planets) if (up(p)) return // one a frame, so nothing stutters
        for (p in worlds) if (up(p)) return
    }

    private fun up(p: PlanetScene?): Boolean {
        if (p == null || p.kind in maps) return false
        maps[p.kind] = Gpu.texture().also { Gpu.map(it, p.map) }
        return true
    }

    /** Our own block pictures in [i]'s colours. */
    private fun blocksOf(i: Island): Int = planetAtlas.getOrPut(i) { Gpu.texture().also { Gpu.blocks(it, listOf(BlockPictures.atlas(emptyMap(), i)).let { a -> a + BlockPictures.smaller(a[0]) }) } }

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
        GLES20.glDepthFunc(GLES20.GL_LEQUAL); GLES20.glDepthMask(false)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDepthFunc(GLES20.GL_LESS); GLES20.glDepthMask(true)
        GLES20.glDisableVertexAttribArray(a)
    }

    private fun sky(p: Program) { p.set("uZenith", light.zenith); p.set("uHorizon", light.horizon); p.set("uSun", light.sun); p.set("uSunC", light.sunColour) }

    private fun begin(p: Program, lightMap: Int, baked: Boolean, grow: Float = 1f) {
        p.use()
        p.set("uTiles", Atlas.COLS.toFloat()); p.size("uLightSize", Bake.WIDTH.toFloat(), lightHigh(lightMap))
        p.set("uTex", 0); p.set("uLightMap", 1); Gpu.bind(1, lightMap)
        p.matrix("uProj", lens.m); p.matrix("uView", view.m)
        p.set("uBall", NO_BALL); p.set("uEmit", NO_LIGHT); p.set("uTime", time); p.set("uGrow", grow); p.set("uBaked", if (baked) 1f else 0f); p.set("uGlow", 1f)
        p.set("uSun", light.sun); p.set("uSunC", light.sunColour); p.set("uAbove", light.above); p.set("uBelow", light.below); p.set("uLamps", light.lamps)
        // the haze starts behind what the camera looks at, however far that is
        p.set("uFogStart", if (space > 0.5f) 4000f else maxOf(330f, shot.dist * 1.05f)); p.set("uFogEnd", if (space > 0.5f) 9000f else maxOf(1100f, shot.dist * 3f))
        p.set("uFog", light.horizon)
        val f = Islands.FEET
        p.set("uPlayer", floatArrayOf(f[0], f[1], f[2], if (playerShown && baked) 1f - you.air.air else 0f))
        if (baked) p.each("uFriends", friendSpots)
    }

    override var playerShown = true

    // ---- friends beside you ----
    /** Where each stands (x y z) and how dark their shadow is: none while they are still in the air. */
    private val friendSpots = FloatArray(12)
    override fun friendHere(i: Int, on: Boolean) { if (!on) friendSpots[i * 4 + 3] = 0f }
    override fun friend(i: Int, above: Float): Mat4? {
        if (i >= LobbyCamera.SPOTS.size || space > 0.02f) return null
        val s = LobbyCamera.SPOTS[i]
        friendSpots[i * 4] = s.x; friendSpots[i * 4 + 1] = Islands.FEET_Y; friendSpots[i * 4 + 2] = s.z; friendSpots[i * 4 + 3] = if (above < 4f) 1f else 0f
        return view * Mat4.translate(s.x, Islands.FEET_Y + above, s.z) * Mat4.rotY(s.turn)
    }

    /**
     * Blocks with their light map and pictures: first the sides without holes, only those that face the
     * camera, then leaves and plants. [more]: what this thing needs besides the usual.
     */
    private inline fun blocks(d: Drawn, light: Int, pictures: Int, model: Mat4, baked: Boolean, grow: Float = 1f, all: Boolean = grow >= 1f, more: (Program) -> Unit = {}) {
        if (d.whole > 0) {
            val p = whole!!
            begin(p, light, baked, grow); more(p); Gpu.bind(0, pictures)
            // while things still come together you can see between them, to the backs of the far ones
            if (all) { GLES20.glEnable(GLES20.GL_CULL_FACE); GLES20.glCullFace(GLES20.GL_BACK); GLES20.glFrontFace(GLES20.GL_CW) }
            mesh(p, d, model, 0, d.whole)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
        }
        if (d.count > d.whole) {
            val p = world!!
            begin(p, light, baked, grow); more(p); Gpu.bind(0, pictures)
            mesh(p, d, model, d.whole, d.count - d.whole)
        }
    }

    private fun mesh(p: Program, d: Drawn, model: Mat4, first: Int = 0, count: Int = d.count) {
        p.matrix("uModel", model.m)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, d.buffer)
        for ((name, size, off) in LAYOUT) {
            val l = p.input(name)
            if (l < 0) continue
            GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, Mesh.FLOATS * 4, off * 4)
            GLES20.glEnableVertexAttribArray(l)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, first, count)
        for ((name, _, _) in LAYOUT) { val l = p.input(name); if (l >= 0) GLES20.glDisableVertexAttribArray(l) }
    }

    // ------------------------------------------------------------------ space

    /** The planets near the camera: the one behind it (while flying), the picked one and the next few. */
    private fun seen(): IntRange { if (shot.dist > 600f) return 0..minOf(5, planets.size - 1); val n = Math.round(shot.tx / Planets.place(1)[0]); return (n - 1).coerceAtLeast(0)..(n + 4).coerceAtMost(planets.size - 1) }

    /** Everything that is the same for all of them; then [box] for each. */
    private fun boxes(): Program {
        val p = boxes!!
        p.use(); p.matrix("uProj", lens.m); p.matrix("uView", view.m); p.set("uTex", 0); p.set("uSquares", Planets.SIDE.toFloat())
        p.set("uCam", floatArrayOf(cam.x, cam.y, cam.z)); p.set("uSun", light.sun); p.set("uSunC", light.sunColour); p.set("uAbove", light.above); p.set("uBelow", light.below)
        p.set("uBuilt", 1f); p.set("uRound", 0.16f); p.set("uGlow", 2.4f); p.set("uDim", 1f); p.set("uAir", NO_LIGHT)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, cube)
        for ((name, size, off) in BOX) {
            val l = p.input(name); if (l < 0) continue
            GLES20.glVertexAttribPointer(l, size, GLES20.GL_FLOAT, false, Planets.BOX * 4, off * 4); GLES20.glEnableVertexAttribArray(l)
        }
        GLES20.glCullFace(GLES20.GL_BACK); GLES20.glFrontFace(GLES20.GL_CW)
        return p
    }

    /** One cube, [half] from its middle at [at] to its sides, turned by [turn]. [all]: nothing missing, so its inside can't be seen. */
    private fun box(p: Program, map: Int, at: FloatArray, lift: Float, turn: Mat4, half: Float, all: Boolean = true) {
        val x = at[0] - cam.x; val y = at[1] + lift - cam.y; val z = at[2] - cam.z
        // how many dots of the screen a square of its map covers here
        val dots = tall * half / Planets.SIDE / (kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1f) * LENS)
        p.set("uSharp", dots.coerceAtLeast(1f))
        p.matrix("uModel", (Mat4.translate(at[0], at[1] + lift, at[2]) * turn * Mat4.scale(half)).m)
        Gpu.bind(0, map)
        if (all) GLES20.glEnable(GLES20.GL_CULL_FACE) else GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6 * Planets.PIECES * Planets.PIECES * 6)
    }

    private fun boxesDone(p: Program) { GLES20.glDisable(GLES20.GL_CULL_FACE); for ((name, _, _) in BOX) { val l = p.input(name); if (l >= 0) GLES20.glDisableVertexAttribArray(l) } }

    private fun drawPlanets(t: Double) {
        val dt = (t - builtAt).toFloat().coerceIn(0f, 0.1f); builtAt = t
        if (planets.isEmpty()) return
        val p = boxes()
        for (i in seen()) {
            val kind = planets[i]?.kind ?: continue; val map = maps[kind] ?: continue
            val aim = built.getOrElse(i) { 1f }; val was = builtNow[i] ?: aim
            val now = if (reducedMotion || kotlin.math.abs(aim - was) < 0.002f) aim else was + (aim - was) * (1f - kotlin.math.exp(-dt * 1.8f))
            builtNow[i] = now
            val spin = (time * 5f) % 360f + 32f + i * 70f + if (i == picked) planetTurn else 0f; val lean = LEANS[i % LEANS.size]
            p.set("uBuilt", now); p.set("uAir", FloatArray(3) { kind.halo[it] * 0.10f })
            box(p, map, Planets.place(i), 0f, Mat4.rotX(lean[0]) * Mat4.rotZ(lean[1]) * Mat4.rotY(spin), Planets.HALF * if (i == picked && !Orrery.near(shot)) given(t) else 1f, all = now >= 1f)
        }
        boxesDone(p)
    }

    /** A planet you shot into gives a little, and springs back. */
    private fun given(t: Double): Float { val x = (t - hitAt).toFloat(); return if (reducedMotion || x !in 0f..0.8f) 1f else 1f - 0.09f * sin(x * 17f) * kotlin.math.exp(-x * 5f) }

    /** The light of a planet on the dust behind it. */
    private fun halo(i: Int, k: PlanetKind) {
        val at = Planets.place(i)
        val strong = (if (i == picked) 0.34f else 0.18f) * space
        bit(at[0], at[1], at[2], Planets.HALF * 2.9f, 0f, k.halo[0] * strong, k.halo[1] * strong, k.halo[2] * strong, 1f, 1f)
    }

    // ------------------------------------------------------------------ your worlds round their sun

    /** How far world [i] has flown out (0 at the sun, 1 in its place, a little more on the way). */
    private fun out(i: Int, t: Double): Float = if (reducedMotion) 1f else popped(((t - roundAt).toFloat() - 0.08f * i) / 0.85f)

    private fun drawWorlds(t: Double, dt: Float) {
        if (worldsRound != roundSeen) { roundSeen = worldsRound; roundAt = t }
        val sun = Orrery.SUN
        val p = boxes()
        p.set("uGlow", 2.3f); p.set("uDim", 0f); p.set("uAir", SUN_AIR)
        box(p, sunMap, sun, 0f, Mat4.rotX(16f) * Mat4.rotZ(12f) * Mat4.rotY((time * 7f) % 360f + 30f), Orrery.SUN_HALF * (1f + 0.02f * sin(time * 1.3f)))
        p.set("uGlow", 2.4f); p.set("uDim", 1f); p.set("uSunC", SUNLIGHT); p.set("uAir", NO_LIGHT); p.set("uAbove", WORLDS_ABOVE); p.set("uBelow", WORLDS_BELOW)
        for ((i, w) in worlds.withIndex()) {
            if (i >= Orrery.SLOTS) break
            val aim = if (i == worldPicked) Orrery.PICKED else 1f
            worldSize[i] += (aim - worldSize[i]) * if (reducedMotion) 1f else 1f - kotlin.math.exp(-dt * 9f)
            val map = maps[w?.kind ?: continue] ?: continue
            val o = out(i, t); if (o <= 0f) continue
            val at = Orrery.place(i, aspect, worldsLeft, o)
            // lit from its sun, and a little from beside the camera so its face is never black
            val x = sun[0] - at[0]; val y = sun[1] - at[1]; val z = sun[2] - at[2]; val far = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1f)
            val v = FloatArray(3) { floatArrayOf(x, y, z)[it] / far * 0.62f + WORLDS_SUN[it] * 0.75f }; val n = kotlin.math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
            p.set("uSun", FloatArray(3) { v[it] / n })
            val lean = LEANS[(i + 2) % LEANS.size]; val turn = (time * 8f) % 360f + 25f + i * 47f
            box(p, map, at, if (reducedMotion) 0f else 2.2f * sin(time * 0.8f + i * 1.9f), Mat4.rotX(lean[0]) * Mat4.rotZ(lean[1]) * Mat4.rotY(turn), Orrery.size(i) * worldSize[i] * o.coerceAtMost(1f))
        }
        boxesDone(p)
    }

    /** The sun's light in big squares, the glow rising from below, and dust going round. */
    private fun sunshine(t: Double) {
        val s = Orrery.SUN; val on = space
        val a = LobbyCamera.unturn(shot)
        val low = a.transform(Vec3(0f, -330f, -260f))
        bit(s[0] + low[0], s[1] + low[1], s[2] + low[2], 620f, 0f, (0.10f + 0.30f * tint[0]) * on, (0.02f + 0.30f * tint[1]) * on, (0.02f + 0.30f * tint[2]) * on, 1f, 3f)
        val b = 1f + 0.05f * sin(time * 1.3f)
        bit(s[0], s[1], s[2], 165f * b, 0f, 0.62f * on, 0.22f * on, 0.06f * on, 1f, 3f)
        bit(s[0], s[1], s[2], 100f * b, 0f, 1.1f * on, 0.52f * on, 0.16f * on, 1f, 1f)
        if (worldPicked in worlds.indices && worldPicked < Orrery.SLOTS) {
            val at = Orrery.place(worldPicked, aspect, worldsLeft, out(worldPicked, t))
            bit(at[0], at[1], at[2], 78f, 0f, 0.9f * on, 0.22f * on, 0.14f * on, 1f, 1f)
        }
        for (i in 0 until 46) {
            val r = 92f + (i * 37 % 100) * 1.5f; val g = i * 2.399963f + time * (0.10f - 0.0004f * r)
            val x = cos(g) * r; val z = sin(g) * r; val v = 0.35f + 0.4f * (i % 5) / 5f
            bit(s[0] + x, s[1] + z * 0.32f + (i % 7 - 3) * 2.2f, s[2] + z, 1.0f + 0.5f * (i % 3), i * 0.7f + time * 0.5f, 0.9f * v * on, 0.55f * v * on, 0.38f * v * on, on, 0f)
        }
    }

    /** 0 to 1 with a little too far on the way, like something popping up. */
    private fun popped(p: Float): Float { val x = p.coerceIn(0f, 1f) - 1f; return if (p <= 0f) 0f else 1f + 2.4f * x * x * x + 1.4f * x * x }

    // ------------------------------------------------------------------ the meteor

    /** How far it has rushed towards the camera since the game got ready (0..1). */
    private fun rush(t: Double): Float {
        if (!leaving) { leftAt = -1.0; return 0f }
        if (leftAt < 0) leftAt = t
        val x = ((t - leftAt).toFloat() / Meteor.LEAVE_SECONDS).coerceIn(0f, 1f)
        return x * x * x
    }

    private fun drawMeteor(t: Double, dt: Float) {
        heatNow += (heat - heatNow) * if (reducedMotion) 1f else 1f - kotlin.math.exp(-dt * 1.6f)
        val d = rockUp ?: return
        val at = Meteor.PLACE; val go = rush(t); val c = 8f
        val fire = 0.8f + 0.5f * heatNow
        val sun = floatArrayOf(2.9f * fire, 1.35f * fire, 0.66f * fire)
        val below = floatArrayOf(0.62f * fire, 0.15f * fire, 0.06f * fire)
        val hot = 1.1f + 1.7f * heatNow + if (reducedMotion) 0f else 0.25f * sin(time * 5.3f) * sin(time * 2.1f)
        val pictures = blocksOf(Meteor.LOOK)
        fun rock(x: Float, y: Float, z: Float, size: Float, model: Mat4) = blocks(d, d.texture, pictures, Mat4.translate(x, y, z) * model * Mat4.scale(Meteor.SCALE * size) * Mat4.translate(-c, -c, -c), baked = false) {
            it.set("uSun", Meteor.FIRE); it.set("uSunC", sun); it.set("uBelow", below); it.set("uAbove", STARLIGHT); it.set("uGlow", hot)
            it.set("uBall", floatArrayOf(x, y, z, 0.55f))
        }
        val bob = if (reducedMotion) 0f else sin(time * 0.9f)
        rock(at[0] + (cam.x - at[0]) * go * 0.97f, at[1] + 5f * bob + (cam.y - at[1]) * go * 0.97f, at[2] + (cam.z - at[2]) * go * 0.97f, 1f,
            Mat4.rotZ(24f + 4f * bob) * Mat4.rotX((time * 31f) % 360f + 20f) * Mat4.rotY((time * 17f) % 360f + 40f))
        // pieces that broke off, tumbling along behind it
        for ((i, p) in PIECES.withIndex()) {
            Meteor.behind(p[0] + 26f * sin(time * 0.6f + i * 2.1f) - 900f * go, p[1] + 6f * sin(time * 0.8f + i), p[2] + 0.02f * sin(time * 0.35f + i * 1.7f), spot)
            rock(spot[0], spot[1], spot[2], p[3], Mat4.rotX((time * (50f + 17f * i)) % 360f) * Mat4.rotZ((time * (34f + 11f * i)) % 360f + i * 50f))
        }
    }
    private val spot = FloatArray(3)

    /** Its fire: light round the rock, a tail of glow, embers in squares, and dust rushing by. */
    private fun burning(t: Double) {
        if (rockUp == null) return
        val go = rush(t); val on = space * (1f - go * 0.6f); val hot = 0.55f + 0.6f * heatNow
        val at = Meteor.PLACE; val w = Meteor.WAY; val e = Meteor.EDGE
        val flicker = if (reducedMotion) 1f else 1f + 0.05f * sin(time * 9.1f) + 0.04f * sin(time * 14.7f + 1f)
        // the tail, dimmer and redder the further back
        val long = 0.7f + 0.5f * heatNow
        for (k in 13 downTo 0) {
            val f = k / 13f; val back = (20f + 760f * f) * long - 700f * go
            val b = (1f - f) * (1f - f) * hot * flicker * on
            bit(at[0] - w[0] * back, at[1] - w[1] * back, at[2] - w[2] * back, e * (1.75f - 0.95f * f), 0f, (0.62f + 0.20f * (1 - f)) * b, (0.10f + 0.24f * (1 - f)) * b, 0.05f * b, 1f, if (k % 2 == 0) 3f else 1f)
        }
        // the hot front, pressing against nothing
        val f = 0.62f * e + 0.9f * go * Meteor.SHOT.dist
        bit(at[0] + w[0] * f, at[1] + w[1] * f, at[2] + w[2] * f, e * (1.5f + 6f * go) * flicker, 0f, 0.62f * hot * on, 0.24f * hot * on, 0.08f * hot * on, 1f, 1f)
        val n = 60 + (70 * heatNow).toInt()
        for (i in 0 until n) {
            val a = i * 0.618034f; val v = 0.32f + 0.38f * ((i * 53) % 97) / 97f
            val p = ((time * v + i * 0.7548f) % 1f + 1f) % 1f
            val r = e * (0.30f + 0.75f * ((i * 29) % 41) / 41f) * (1f - 0.35f * p) + 26f * p * ((i % 5) - 2)
            Meteor.behind(-e * 0.25f + (e + 720f * long) * p - 800f * go, r, a + 0.06f * p, spot)
            val q = 1f - p; val s = (2.4f + (i % 4) * 1.5f) * (0.35f + 0.65f * q)
            val b = q * hot * on
            // white hot at first, then orange, then dull red as they cool
            bit(spot[0], spot[1], spot[2], s, i + time * (1f + i % 3), 2.6f * b, 1.5f * b * q * q + 0.10f * b, 0.55f * b * q * q * q, minOf(1f, q * 2.2f) * on, 0f)
        }
        if (reducedMotion) return
        for (i in 0 until 44) {
            val p = ((time * (0.55f + 0.3f * ((i * 37) % 11) / 11f) + i * 0.618034f) % 1f)
            Meteor.behind(-1500f + 3000f * p, 190f + (i * 61 % 100) * 5.2f, i * 0.7548f, spot)
            val fade = sin(PI.toFloat() * p) * on * 0.55f
            streak(spot[0], spot[1], spot[2], 26f + 30f * (i % 3) + 150f * go, 0.9f, w, 0.75f, 0.52f, 0.50f, fade)
        }
    }

    /** A thin line of light along [way]. */
    private fun streak(x: Float, y: Float, z: Float, long: Float, wide: Float, way: FloatArray, r: Float, g: Float, b: Float, a: Float) {
        val m = view.m
        val vx = m[0] * way[0] + m[4] * way[1] + m[8] * way[2]; val vy = m[1] * way[0] + m[5] * way[1] + m[9] * way[2]
        val n = kotlin.math.sqrt(vx * vx + vy * vy).coerceAtLeast(0.01f)
        put(x, y, z, vx * long, vy * long, -vy / n * wide, vx / n * wide, r, g, b, a, 0f)
    }

    // ------------------------------------------------------------------ small bits

    private var bitData = FloatArray(0)
    private var bitBuffer = Gpu.floats(FloatArray(1))
    private var bitCount = 0
    private val drifting = FloatArray(Drifting.COUNT * Drifting.STEP)

    private fun bit(x: Float, y: Float, z: Float, size: Float, turn: Float, r: Float, g: Float, b: Float, a: Float, kind: Float, flat: Float = 1f) {
        val ca = cos(turn) * size; val sa = sin(turn) * size
        put(x, y, z, ca, sa * flat, -sa, ca * flat, r, g, b, a, kind)
    }

    /** One flat piece at x y z: (ax, ay) is half of it along, (bx, by) half of it across, both as the camera sees them. */
    private fun put(x: Float, y: Float, z: Float, ax: Float, ay: Float, bx: Float, by: Float, r: Float, g: Float, b: Float, a: Float, kind: Float) {
        val need = (bitCount + 1) * 6 * BIT
        if (bitData.size < need) bitData = bitData.copyOf(maxOf(need, bitData.size * 2, 64 * 6 * BIT))
        var o = bitCount++ * 6 * BIT
        for (c in CORNERS) {
            bitData[o] = x; bitData[o + 1] = y; bitData[o + 2] = z
            bitData[o + 3] = c[0] * ax + c[1] * bx; bitData[o + 4] = c[0] * ay + c[1] * by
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
        /** Specks behind you at once. */
        const val SPARKS = 72
        val NO_LIGHT = FloatArray(3)
        /** The cold side of the meteor. */
        val STARLIGHT = floatArrayOf(0.20f, 0.19f, 0.30f)
        /** Its pieces: how far behind, how far from the middle, where round it, and how big. */
        val PIECES = listOf(floatArrayOf(205f, 74f, 0.08f, 0.15f), floatArrayOf(290f, 118f, 0.52f, 0.10f), floatArrayOf(150f, 128f, 0.30f, 0.075f), floatArrayOf(380f, 50f, 0.78f, 0.12f), floatArrayOf(110f, 140f, 0.70f, 0.06f))
        val SUN_AIR = floatArrayOf(0.9f, 0.42f, 0.14f)
        val WORLDS_ABOVE = floatArrayOf(0.62f, 0.50f, 0.56f); val WORLDS_BELOW = floatArrayOf(0.40f, 0.24f, 0.28f)
        /** How each planet is tipped over: towards you and to the side. */
        val LEANS = arrayOf(floatArrayOf(24f, 14f), floatArrayOf(-20f, 24f), floatArrayOf(30f, -18f), floatArrayOf(14f, -30f), floatArrayOf(-26f, -12f), floatArrayOf(20f, 34f))
        /** Half of what the camera sees at distance 1, top to middle. */
        val LENS = kotlin.math.tan(Math.toRadians(LobbyCamera.FOV / 2.0)).toFloat()
        val BOX = listOf(Triple("aPos", 3, 0), Triple("aOn", 2, 3), Triple("aSide", 2, 5), Triple("aFace", 3, 7), Triple("aTurn", 1, 10))
        val SUNLIGHT = floatArrayOf(2.5f, 1.75f, 1.35f)
        /** From above and beside the camera that looks at your worlds. */
        val WORLDS_SUN = LobbyCamera.unturn(Orrery.shot(false)).transform(Vec3(-0.35f, 0.55f, 0.76f)).copyOf(3)
        /** floats a bit vertex: x y z, corner x y, r g b a, place in the bit x y, kind */
        const val BIT = 12
        val BITS = listOf("aPos" to 3, "aCorner" to 2, "aColor" to 4, "aKind" to 3)
        val LAYOUT = listOf(Triple("aPos", 3, 0), Triple("aUv", 2, 3), Triple("aLight", 2, 5), Triple("aFace", 1, 7), Triple("aSway", 1, 8))
        val CORNERS = arrayOf(floatArrayOf(-1f, -1f), floatArrayOf(1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, 1f))
        val cloudShapes by lazy { BlockPictures.clouds() }
    }
}
