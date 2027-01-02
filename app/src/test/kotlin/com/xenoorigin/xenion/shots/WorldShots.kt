package com.xenoorigin.xenion.shots

import com.xenoorigin.xenion.gl.PcGl
import com.xenoorigin.xenion.gl.PcGles20
import com.xenoorigin.xenion.gl.PcGlUtils
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.SkinSpin
import com.xenoorigin.xenion.ui.world.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import javax.imageio.ImageIO

/**
 * Real pictures of the 3D world, drawn by the app's own renderer. Only with AQUALIS_SHOTS=folder.
 * WORLD_SHOTS picks what: "island:Cherry grove:Sunset:HOME", "planet:0", "worlds:6", comma separated.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], shadows = [PcGles20::class, PcGlUtils::class])
class WorldShots {
    private val out = System.getenv("AQUALIS_SHOTS")
    /** WORLD_SIZE=3200x1520 draws them larger. */
    private val size = (System.getenv("WORLD_SIZE") ?: "1600x760").split('x').map { it.toInt() }
    private val w = size[0]; private val h = size[1]

    private fun slim(b: android.graphics.Bitmap) = com.xenoorigin.xenion.ui.skin.OfflineSkin.isSlim(IntArray(64 * 64).also { b.getPixels(it, 0, 64, 0, 0, 64, 64) })

    private fun item(name: String, yaw: Float, pitch: Float): java.awt.image.BufferedImage {
        val r = SkinRenderer(); r.itemOnly = name != "you"; r.reducedMotion = true; r.standPin = 0
        fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", android.graphics.BitmapFactory.Options().apply { inScaled = false })
        res("skin_fenix").let { r.setSkin(it, slim(it)) }
        if (name == "wings") r.setWings(res("wings_vampire"), com.xenoorigin.xenion.ui.skin.WingModel.parse(File("src/main/res/raw/vampire_wings.txt").readText()), res("gloves_vampire")) else if (name == "gloves") r.setGloves(res("gloves_vampire"))
        else if (name.startsWith("aura_")) r.setShopAura(name.removePrefix("aura_"), res("auras")) else if (name.startsWith("cape_")) r.setCape(res("cape_tex_" + name.removePrefix("cape_")))
        r.yaw = yaw; r.pitch = pitch; r.dragging = true
        r.onSurfaceCreated(null, null); r.onSurfaceChanged(null, w, h)
        repeat(2) { r.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 900) }
        return PcGl.picture(clear = true)
    }

    /**
     * Yourself in our own skin, cut out for promo pictures, lit by a low red sun:
     * "hero:<turned>:<from above>:<a move>@<seconds into it, x100>, or a stand 0-3>[:<w = wings, g = gloves>[:<a skin in HERO_SKINS>]]".
     */
    private fun hero(yaw: Float, pitch: Float, move: String, wear: String, file: String?): java.awt.image.BufferedImage {
        val r = SkinRenderer(); r.reducedMotion = true; r.dragging = true; r.yaw = SkinSpin.REST_YAW - 18f
        r.standPin = move.toIntOrNull() ?: 0
        fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", android.graphics.BitmapFactory.Options().apply { inScaled = false })
        val skin = file?.let { f -> android.graphics.BitmapFactory.decodeFile(File(System.getenv("HERO_SKINS"), "$f.png").path, android.graphics.BitmapFactory.Options().apply { inScaled = false }) } ?: res("skin_fenix")
        r.setSkin(skin, slim(skin))
        if ('w' in wear) r.setWings(res("wings_vampire"), com.xenoorigin.xenion.ui.skin.WingModel.parse(File("src/main/res/raw/vampire_wings.txt").readText()), null)
        if ('g' in wear) { r.aura = false; r.setGloves(res("gloves_vampire")) }
        r.wingAura = false
        fun n(x: Float, y: Float, z: Float): FloatArray { val l = kotlin.math.sqrt(x * x + y * y + z * z); return floatArrayOf(x / l, y / l, z / l) }
        r.backdrop = object : SkinRenderer.Backdrop {
            override fun created() {}
            override fun sized(w: Int, h: Int) {}
            override fun drawAfter(t: Double) {}
            override var playerShown = true
            override fun draw(t: Double) = SkinRenderer.Stage(
                com.xenoorigin.xenion.ui.skin.Mat4.perspective(34f, w.toFloat() / h, 10f, 400f),
                com.xenoorigin.xenion.ui.skin.Mat4.let { it.translate(0f, 0f, -86f) * it.rotX(pitch) * it.rotY(yaw) * it.translate(0f, -17f, 0f) },
                // HERO_LIGHT=day: a white sun and a blue sky, so that things keep the colours they have in the game
                if (System.getenv("HERO_LIGHT") == "day") SkinRenderer.Lit(n(-0.5f, 0.66f, 0.56f), n(0f, 1f, 0.12f), floatArrayOf(1.0f, 0.97f, 0.92f), floatArrayOf(0.50f, 0.54f, 0.60f), floatArrayOf(0.26f, 0.29f, 0.35f))
                else SkinRenderer.Lit(n(-0.55f, 0.62f, 0.56f), n(0f, 1f, 0.12f), floatArrayOf(2.6f, 1.75f, 1.55f), floatArrayOf(0.95f, 0.62f, 0.66f), floatArrayOf(0.62f, 0.16f, 0.18f)),
            )
        }
        r.onSurfaceCreated(null, null); r.onSurfaceChanged(null, w, h); r.onDrawFrame(null)
        if ('@' in move) {
            r.play(com.xenoorigin.xenion.ui.skin.Action.valueOf(move.substringBefore('@')))
            android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + move.substringAfter('@').toLong() * 10)
        }
        repeat(1) { r.onDrawFrame(null) }
        return PcGl.picture(clear = true)
    }

    @Test fun world() {
        assumeTrue(out != null)
        assumeTrue(PcGl.start(w, h))
        val world = WorldRenderer(); val player = SkinRenderer().also { it.backdrop = world; it.yaw = SkinSpin.REST_YAW }
        System.getenv("WORLD_SKIN")?.takeIf { File(it).isFile }?.let { player.setSkin(android.graphics.BitmapFactory.decodeFile(it, android.graphics.BitmapFactory.Options().apply { inScaled = false })) }
        // WORLD_STAND=0-3: hold one way of standing, no moves
        System.getenv("WORLD_STAND")?.toIntOrNull()?.let { player.standPin = it; player.reducedMotion = true }
        player.onSurfaceCreated(null, null); player.onSurfaceChanged(null, w, h)
        fun draw(name: String) {
            // long enough for the island to have come together
            repeat(3) { player.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 5_000) }
            player.onDrawFrame(null)
            File(out).mkdirs(); ImageIO.write(PcGl.picture(), "png", File(out, "$name.png"))
        }
        val shots = mapOf("HOME" to LobbyCamera.HOME, "PARTY" to LobbyCamera.PARTY, "CLOSE" to LobbyCamera.CLOSE, "OPENING" to LobbyCamera.OPENING, "SHOP" to LobbyCamera.SHOP,
            "PROFILE" to LobbyCamera.PROFILE, "FRIENDS" to LobbyCamera.FRIENDS, "NEWS" to LobbyCamera.NEWS, "SETTINGS" to LobbyCamera.SETTINGS, "MODS" to LobbyCamera.MODS,
            // the small pictures of the islands in Appearance (res/drawable-nodpi/world_*.webp)
            "THUMB" to LobbyCamera.HOME.copy(ty = Islands.FEET_Y + 30f, yaw = -28f, pitch = 20f, dist = 540f))
        // a camera of your own: "<turned>~<from above>~<distance>~<shift>~<height over the feet>"
        fun camera(n: String) = shots[n] ?: n.split('~').map { it.toFloat() }.let { LobbyCamera.HOME.copy(yaw = it[0], pitch = it[1], dist = it[2], shift = it[3], ty = Islands.FEET_Y + it[4]) }
        for (job in System.getenv("WORLD_SHOTS").orEmpty().split(',').filter { it.isNotBlank() }) {
            val p = job.split(':')
            // a thing from the Shop on its own (res/drawable-nodpi/item_*.webp): "item:<wings|gloves>:<turned>:<from above>",
            // or yourself in our own skin (look_you.webp): "item:you:25:6"
            if (p[0] == "item") { File(out).mkdirs(); ImageIO.write(item(p[1], p[2].toFloat(), p[3].toFloat()), "png", File(out, job.replace(':', '_') + ".png")); continue }
            if (p[0] == "hero") { File(out).mkdirs(); ImageIO.write(hero(p[1].toFloat(), p[2].toFloat(), p[3], p.getOrElse(4) { "" }, p.getOrNull(5)), "png", File(out, job.replace(':', '_') + ".png")); continue }
            // the maps of all square planets as they are painted, for art/planet_pictures.py: "maps"
            if (p[0] == "maps") {
                File(out).mkdirs()
                for (k in PlanetKind.entries) { val m = com.xenoorigin.xenion.ui.world.Planets.map(k); val im = java.awt.image.BufferedImage(m.w, m.h, java.awt.image.BufferedImage.TYPE_INT_ARGB); im.setRGB(0, 0, m.w, m.h, m.argb, 0, m.w); ImageIO.write(im, "png", File(out, "map_${k.name.lowercase()}.png")) }
                continue
            }
            // a flight in one strip: "fly:<up|cross|dash|down|go|near>:<first ms>:<step ms>:<how many>"
            if (p[0] == "fly") {
                fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", android.graphics.BitmapFactory.Options().apply { inScaled = false })
                fun pass(ms: Long) { var left = ms; while (left > 0) { val s = minOf(left, 16L); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + s); player.onDrawFrame(null); left -= s } }
                val orrery = com.xenoorigin.xenion.ui.world.Orrery.shot(false)
                player.setCape(res("cape_tex_ember")); player.standPin = 0
                if (System.getenv("WORLD_SKIN") == null) player.setSkin(res("skin_fenix"), slim(res("skin_fenix")))
                world.scene = WorldShop.scene(Island.CHERRY, Sky.SUNSET, false, null, null); world.playerShown = true; world.reducedMotion = false
                world.planets = PlanetKind.entries.map { WorldShop.planet(it) }; world.picked = 0; world.meteor = WorldShop.meteor()
                world.worlds = PlanetKind.entries.take(5).map { WorldShop.planet(it) }; world.worldPicked = 1; world.worldsRound++; world.goingTo = 1
                val a = LobbyCamera.planet(0, -0.395f)
                val (from, to) = when (p[1]) { "up" -> LobbyCamera.HOME to a; "down" -> a to LobbyCamera.HOME; "dash" -> a to orrery; "go" -> orrery to com.xenoorigin.xenion.ui.world.Meteor.SHOT; else -> a to LobbyCamera.planet(1, -0.395f) }
                world.startAt(from); pass(4_000)
                if (p[1] != "near") { if (p[1] == "cross") world.picked = 1; world.target = to; player.onDrawFrame(null) }
                val n = p[4].toInt(); val cols = 3; val strip = java.awt.image.BufferedImage(w * cols, h * ((n + cols - 1) / cols), java.awt.image.BufferedImage.TYPE_INT_RGB)
                for (i in 0 until n) { pass(if (i == 0) p[2].toLong() else p[3].toLong()); strip.graphics.drawImage(PcGl.picture(), w * (i % cols), h * (i / cols), null) }
                File(out).mkdirs(); ImageIO.write(strip, "png", File(out, job.replace(':', '_') + ".png")); continue
            }
            when (p[0]) {
                "island" -> {
                    val t0 = System.nanoTime()
                    val s = WorldShop.scene(Island.of(p[1]), Sky.of(p[2]), false, null, null)
                    println("$job: ${s.meshes.solid.count / 3} triangles, light ${s.light.w}x${s.light.h}, ${(System.nanoTime() - t0) / 1_000_000} ms")
                    world.scene = s; world.startAt(camera(p[3])); world.reducedMotion = false; world.playerShown = true
                }
                // you, wearing things from the Shop: "you:aura_petals+cape_ember:<turned>:<camera>"
                "you" -> {
                    fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", android.graphics.BitmapFactory.Options().apply { inScaled = false })
                    val on = p[1].split('+')
                    player.setShopAura(on.firstOrNull { it.startsWith("aura_") }?.removePrefix("aura_"), res("auras")); player.setCape(on.firstOrNull { it.startsWith("cape_") }?.let { res("cape_tex_" + it.removePrefix("cape_")) })
                    player.dragging = true; player.yaw = SkinSpin.REST_YAW + p[2].toFloat(); player.standPin = 0
                    if ("wings" in on) player.setWings(res("wings_vampire"), com.xenoorigin.xenion.ui.skin.WingModel.parse(File("src/main/res/raw/vampire_wings.txt").readText()), res("gloves_vampire"))
                    world.scene = WorldShop.scene(Island.CHERRY, Sky.of(System.getenv("PARTY_SKY") ?: "Sunset"), false, null, null); world.playerShown = true; world.startAt(camera(p[3]))
                }
                // friends in your lobby: "party:<how many>:<camera>[:<island>[:<s since the last came, x100>]]"
                "party" -> {
                    fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", android.graphics.BitmapFactory.Options().apply { inScaled = false })
                    val skins = System.getenv("PARTY_SKINS")?.let { File(it).listFiles()?.sorted() }.orEmpty()
                    player.friends = List(p[1].toInt()) { i -> SkinRenderer().apply {
                        val b = skins.getOrNull(i)?.let { android.graphics.BitmapFactory.decodeFile(it.path, android.graphics.BitmapFactory.Options().apply { inScaled = false }) } ?: res("skin_fenix")
                        phase = 7.3 * (i + 1); setSkin(b, slim(b))
                        System.getenv("WORLD_STAND")?.let { standPin = (i + 1) % 3; reducedMotion = true }
                        if (i == 0) { setCape(res("cape_tex_ember")); setShopAura("petals", res("auras")) }
                        if (i == 1) setWings(res("wings_vampire"), com.xenoorigin.xenion.ui.skin.WingModel.parse(File("src/main/res/raw/vampire_wings.txt").readText()), res("gloves_vampire"))
                    } }
                    world.scene = WorldShop.scene(Island.of(p.getOrElse(3) { "Cherry grove" }), Sky.of(System.getenv("PARTY_SKY") ?: "Day"), false, null, null); world.playerShown = true; world.startAt(camera(p[2])); world.reducedMotion = false
                    p.getOrNull(4)?.let { ms ->
                        player.friends = player.friends.also { player.friends = emptyList(); repeat(4) { player.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 5_000) } }
                        player.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + ms.toLong() * 10); player.onDrawFrame(null)
                        File(out).mkdirs(); ImageIO.write(PcGl.picture(), "png", File(out, job.replace(':', '_').replace(' ', '-') + ".png")); player.friends = emptyList(); continue
                    }
                }
                // "menu:<island>:<sky>": the picture behind the game's title screen (assets/menu/*.webp), with nothing drifting
                // in it (the game adds that) and your shadow but not you
                "menu" -> { world.scene = WorldShop.scene(Island.of(p[1]), Sky.of(p[2]), false, null, null); world.reducedMotion = true; world.playerShown = true; world.startAt(LobbyCamera.menu(Island.of(p[1]))) }
                "planet" -> { val solo = p.getOrNull(3) == "solo"; world.planets = PlanetKind.entries.map { if (solo && it.ordinal != p[1].toInt()) null else WorldShop.planet(it) }; world.picked = p[1].toInt(); world.startAt(LobbyCamera.planet(p[1].toInt(), p.getOrNull(2)?.toFloat() ?: -0.42f)) }
                // your worlds round their sun: "worlds:<how many>[:<picked>]"
                "worlds" -> {
                    val n = p[1].toInt(); world.worlds = PlanetKind.entries.take(n).map { WorldShop.planet(it) }; world.worldPicked = p.getOrNull(2)?.toInt() ?: 0
                    world.worldsRound++; world.playerShown = true; world.startAt(com.xenoorigin.xenion.ui.world.Orrery.shot(false)); repeat(9) { player.onDrawFrame(null) }
                }
                // the meteor while the game loads: "meteor:<how far, 0..100>[:<ms since the game got ready>]"
                "meteor" -> {
                    world.meteor = WorldShop.meteor(); world.heat = p[1].toInt() / 100f; world.leaving = false; world.startAt(com.xenoorigin.xenion.ui.world.Meteor.SHOT)
                    repeat(6) { player.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 1_370) }
                    p.getOrNull(2)?.let { world.leaving = true; player.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + it.toLong()) }
                    player.onDrawFrame(null)
                    File(out).mkdirs(); ImageIO.write(PcGl.picture(), "png", File(out, job.replace(':', '_') + ".png")); continue
                }
                // some of the planets from far off: "fleet:<how many>"; one part built: "built:<i>:<0..100>"
                "fleet" -> { val n = p[1].toInt(); world.planets = PlanetKind.entries.take(n).map { WorldShop.planet(it) }; world.startAt(LobbyCamera.fleet(n)); repeat(9) { player.onDrawFrame(null) } }
                "built" -> { val i = p[1].toInt(); world.planets = PlanetKind.entries.map { WorldShop.planet(it) }; world.built = List(9) { if (it == i) p[2].toInt() / 100f else 1f }; world.picked = i; world.startAt(LobbyCamera.planet(i)); repeat(9) { player.onDrawFrame(null) } }
            }
            draw(job.replace(':', '_').replace(' ', '-'))
        }
    }
}
