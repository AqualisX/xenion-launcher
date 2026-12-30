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

    private fun item(name: String, yaw: Float, pitch: Float): java.awt.image.BufferedImage {
        val r = SkinRenderer(); r.itemOnly = name != "you"; r.reducedMotion = true; r.standPin = 0
        fun res(n: String) = android.graphics.BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$n.png", android.graphics.BitmapFactory.Options().apply { inScaled = false })
        r.setSkin(res("skin_fenix"))
        if (name == "wings") r.setWings(res("wings_vampire"), com.xenoorigin.xenion.ui.skin.WingModel.parse(File("src/main/res/raw/vampire_wings.txt").readText()), res("gloves_vampire")) else if (name == "gloves") r.setGloves(res("gloves_vampire"))
        r.yaw = yaw; r.pitch = pitch; r.dragging = true
        r.onSurfaceCreated(null, null); r.onSurfaceChanged(null, w, h)
        repeat(2) { r.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 900) }
        return PcGl.picture(clear = true)
    }

    @Test fun world() {
        assumeTrue(out != null)
        assumeTrue(PcGl.start(w, h))
        val world = WorldRenderer(); val player = SkinRenderer().also { it.backdrop = world; it.yaw = SkinSpin.REST_YAW }
        System.getenv("WORLD_SKIN")?.takeIf { File(it).isFile }?.let { player.setSkin(android.graphics.BitmapFactory.decodeFile(it, android.graphics.BitmapFactory.Options().apply { inScaled = false })) }
        player.onSurfaceCreated(null, null); player.onSurfaceChanged(null, w, h)
        fun draw(name: String) {
            // long enough for the island to have come together
            repeat(3) { player.onDrawFrame(null); android.os.SystemClock.setCurrentTimeMillis(android.os.SystemClock.uptimeMillis() + 5_000) }
            player.onDrawFrame(null)
            File(out).mkdirs(); ImageIO.write(PcGl.picture(), "png", File(out, "$name.png"))
        }
        val shots = mapOf("HOME" to LobbyCamera.HOME, "CLOSE" to LobbyCamera.CLOSE, "OPENING" to LobbyCamera.OPENING, "SHOP" to LobbyCamera.SHOP,
            "PROFILE" to LobbyCamera.PROFILE, "FRIENDS" to LobbyCamera.FRIENDS, "NEWS" to LobbyCamera.NEWS, "SETTINGS" to LobbyCamera.SETTINGS, "MODS" to LobbyCamera.MODS,
            // the small pictures of the islands in Appearance (res/drawable-nodpi/world_*.webp)
            "THUMB" to LobbyCamera.HOME.copy(ty = Islands.FEET_Y + 30f, yaw = -28f, pitch = 20f, dist = 540f))
        for (job in System.getenv("WORLD_SHOTS").orEmpty().split(',').filter { it.isNotBlank() }) {
            val p = job.split(':')
            // a thing from the Shop on its own (res/drawable-nodpi/item_*.webp): "item:<wings|gloves>:<turned>:<from above>",
            // or yourself in our own skin (look_you.webp): "item:you:25:6"
            if (p[0] == "item") { File(out).mkdirs(); ImageIO.write(item(p[1], p[2].toFloat(), p[3].toFloat()), "png", File(out, job.replace(':', '_') + ".png")); continue }
            when (p[0]) {
                "island" -> {
                    val t0 = System.nanoTime()
                    val s = WorldShop.scene(Island.of(p[1]), Sky.of(p[2]), false, null, null)
                    println("$job: ${s.meshes.solid.count / 3} triangles, light ${s.light.w}x${s.light.h}, ${(System.nanoTime() - t0) / 1_000_000} ms")
                    world.scene = s; world.startAt(shots.getValue(p[3])); world.reducedMotion = false; world.playerShown = true
                }
                // "menu:<island>:<sky>": the picture behind the game's title screen (assets/menu/*.webp), with nothing drifting
                // in it (the game adds that) and your shadow but not you
                "menu" -> { world.scene = WorldShop.scene(Island.of(p[1]), Sky.of(p[2]), false, null, null); world.reducedMotion = true; world.playerShown = true; world.startAt(LobbyCamera.menu(Island.of(p[1]))) }
                "planet" -> { val solo = p.getOrNull(3) == "solo"; world.planets = PlanetKind.entries.map { if (solo && it.ordinal != p[1].toInt()) null else WorldShop.planet(it) }; world.picked = p[1].toInt(); world.startAt(LobbyCamera.planet(p[1].toInt(), p.getOrNull(2)?.toFloat() ?: -0.42f)) }
                // your worlds round their sun: "worlds:<how many>[:<picked>]"
                "worlds" -> {
                    val n = p[1].toInt(); world.worlds = PlanetKind.PICKS.take(n).map { WorldShop.smallWorld(it) }; world.worldPicked = p.getOrNull(2)?.toInt() ?: 0
                    world.worldsRound++; world.playerShown = true; world.startAt(com.xenoorigin.xenion.ui.world.Orrery.shot(false)); repeat(9) { player.onDrawFrame(null) }
                }
                // some of the planets from far off: "fleet:<how many>"; one part built: "built:<i>:<0..100>"
                "fleet" -> { val n = p[1].toInt(); world.planets = PlanetKind.entries.take(n).map { WorldShop.planet(it) }; world.startAt(LobbyCamera.fleet(n)); repeat(9) { player.onDrawFrame(null) } }
                "built" -> { val i = p[1].toInt(); world.planets = PlanetKind.entries.map { WorldShop.planet(it) }; world.built = List(9) { if (it == i) p[2].toInt() / 100f else 1f }; world.picked = i; world.startAt(LobbyCamera.planet(i)); repeat(9) { player.onDrawFrame(null) } }
            }
            draw(job.replace(':', '_').replace(' ', '-'))
        }
    }
}
