package com.xenoorigin.xenion.ui.world

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.SkinSpin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

/**
 * The lobby: one world and one player for the whole app, so pages that show the player look at
 * the same scene. Pages reach it through [LocalLobby] to turn the player or know if it is there.
 */
class LobbyStage {
    val world = WorldRenderer()
    val player = SkinRenderer().also { it.backdrop = world }

    /** The island you are about to play on, while you choose where to go; null = the one from Appearance. */
    var visit by mutableStateOf<WorldLook?>(null)
    /** A picture of it from the very place the camera stands, shown while the real one is made. */
    internal val cover = Cover()

    fun grab() = player.grab()
    fun turn(dx: Float) { player.yaw += dx * 0.5f }
    fun letGo(degPerSec: Float) = player.letGo(degPerSec)
    /** A few sparks round you: you put something on, or got it ([much]). */
    fun cheer(much: Boolean = false) { world.cheer += if (much) 3 else 1 }
    /** Turns the player round to show what is on their back, or to face you again. */
    fun turnBack(on: Boolean) { player.rest = com.xenoorigin.xenion.ui.skin.SkinSpin.REST_YAW + if (on) 158f else 0f }
}

val LocalLobby = staticCompositionLocalOf<LobbyStage?> { null }

/** Islands, planets and block pictures, made once (off the main thread) and kept while the app runs. */
internal object WorldShop {
    private val meshes = HashMap<Island, Islands.Meshes>()
    private val planets = java.util.concurrent.ConcurrentHashMap<PlanetKind, PlanetScene>()
    private var pictures: List<Pixels>? = null
    private var picturesFor: String? = null
    private var last: Pair<String, Scene>? = null

    private val threads get() = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, 4)

    /** Everything to draw [island] at [sky]. [game]: use the block pictures of the game in [gameDir] where there are any. */
    @Synchronized fun scene(island: Island, sky: Sky, game: Boolean, gameDir: File?, cacheDir: File?): Scene {
        val pics = pictures(island, if (game) gameDir else null)
        val id = "$island $sky"
        last?.let { (k, s) -> if (k == id && s.pictures === pics) return s }
        val m = meshes.getOrPut(island) { Islands.meshes(Islands.build(island)) }
        val space by lazy { Bake.Space(m.world.blocks, m.world.lamps) }
        val solid = kept(cacheDir, "$island-$sky", m.solidLit.size) { Bake.light(space, m.solidLit, sky.light.sun, threads) }
        val water = kept(cacheDir, "$island-$sky-water", m.waterLit.size) { Bake.light(space, m.waterLit, sky.light.sun, threads) }
        return Scene(island, sky, m, solid, water, pics).also { last = id to it }
    }

    /** The square planet of a game. */
    fun planet(kind: PlanetKind): PlanetScene = planets.getOrPut(kind) { PlanetScene(kind, Planets.map(kind)) }
    /** [kind] if it has been made already. */
    fun readyPlanet(kind: PlanetKind): PlanetScene? = planets[kind]

    private var rock: RockScene? = null
    @Synchronized fun meteor(cacheDir: File? = null): RockScene = rock ?: Meteor.rock().let { b ->
        RockScene(b.mesh, kept(cacheDir, "meteor", b.lit.size) { Bake.light(Bake.Space(b.blocks), b.lit, null, threads) })
    }.also { rock = it }

    /** A light map from the cache, or made now and kept there: following the rays takes a moment on a phone. */
    private fun kept(dir: File?, name: String, slots: Int, make: () -> LightMap): LightMap {
        val h = Bake.height(slots); val size = Bake.WIDTH * h * 4
        val f = dir?.let { File(it, "light-$VERSION-${name.lowercase()}.bin") } ?: return make()
        runCatching {
            if (f.isFile) java.util.zip.InflaterInputStream(f.inputStream().buffered()).use { i ->
                val b = com.xenoorigin.xenion.core.Streams.readUpTo(i, size + 1)
                if (b.size == size) return LightMap(Bake.WIDTH, h, b)
            }
        }
        val l = make()
        runCatching {
            dir.listFiles()?.forEach { if (it.name.startsWith("light-") && !it.name.startsWith("light-$VERSION-")) it.delete() }
            val tmp = File(dir, f.name + ".part")
            java.util.zip.DeflaterOutputStream(tmp.outputStream().buffered(), java.util.zip.Deflater(1)).use { it.write(l.rgba) }
            tmp.renameTo(f)
        }
        return l
    }

    /**
     * The block pictures and their smaller copies: ours, or those of the newest game installed in
     * [gameDir] (versions/<id>/<id>.jar). Nothing from the game is kept on disk or sent anywhere.
     */
    private fun pictures(island: Island, gameDir: File?): List<Pixels> {
        val jar = gameDir?.let { gameJar(it) }
        val id = "$island " + (jar?.let { it.path + ":" + it.lastModified() } ?: "")
        pictures?.let { if (picturesFor == id) return it }
        val found = HashMap<String, Pixels>()
        if (jar != null) runCatching {
            ZipFile(jar).use { z ->
                for (name in BlockPictures.FILES) {
                    val e = z.getEntry(BlockPictures.path(name)) ?: continue
                    val opts = BitmapFactory.Options().apply { inScaled = false; inPremultiplied = false }
                    val bmp = z.getInputStream(e).use { BitmapFactory.decodeStream(it, null, opts) } ?: continue
                    if (bmp.width == 16 && bmp.height in 16..1024) {
                        val px = IntArray(bmp.width * bmp.height)
                        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                        found[name] = Pixels(bmp.width, bmp.height, px)
                    }
                    bmp.recycle()
                }
            }
        }
        val a = BlockPictures.atlas(found, island)
        return (listOf(a) + BlockPictures.smaller(a)).also { pictures = it; picturesFor = id }
    }

    /** The game jar of the newest version (by number) that has block pictures in it. */
    private fun gameJar(gameDir: File): File? {
        val jars = File(gameDir, "versions").listFiles()?.mapNotNull { d -> File(d, d.name + ".jar").takeIf { it.isFile } }
            ?.filter { j -> runCatching { ZipFile(j).use { it.getEntry(BlockPictures.path("dirt")) != null } }.getOrDefault(false) }
            .orEmpty()
        val best = BlockPictures.newest(jars.map { it.nameWithoutExtension }) ?: return null
        return jars.first { it.nameWithoutExtension == best }
    }

    /** Goes up when the islands or their light change, so old light maps aren't used with new blocks. */
    const val VERSION = 3
}

/**
 * The lobby world filling the screen, with the player in it wearing everything they picked.
 * It only draws; the page on top handles touches (see [LobbyStage]).
 */
@Composable
fun LobbyWorld(
    stage: LobbyStage,
    modifier: Modifier,
    still: Boolean,
    island: Island,
    sky: Sky,
    gameBlocks: Boolean,
    rich: Boolean,
    showPlayer: Boolean,
    gameDir: File?,
    refresh: Any?,
    skin: @Composable (SkinRenderer, Modifier) -> Unit,
) {
    val cache = androidx.compose.ui.platform.LocalContext.current.cacheDir
    SideEffect {
        stage.world.reducedMotion = still
        stage.world.rich = rich
        stage.player.hidePlayer = !showPlayer
        if (stage.player.yaw.isNaN()) stage.player.yaw = SkinSpin.REST_YAW
    }
    val assets = androidx.compose.ui.platform.LocalContext.current.assets
    LaunchedEffect(island, sky, gameBlocks, gameDir?.path, refresh) {
        val world = stage.world; val look = WorldLook(island, sky)
        val covered = stage.visit == look && world.standsAt(LobbyCamera.CHOOSE) && stage.cover.show(assets, look, still)
        coroutineScope {
            val made = async(Dispatchers.Default) { WorldShop.scene(island, sky, gameBlocks, gameDir, cache) }
            // on the way down to it nothing of the island shows yet; still not made when the camera is there, the picture comes after all
            var late = covered
            if (stage.visit == look) while (!made.isCompleted && !late) { delay(40); if (world.standsAt(LobbyCamera.CHOOSE)) late = stage.cover.show(assets, look, still) }
            val scene = made.await()
            world.appear = late
            world.scene = scene
            // the picture goes once the real one has been drawn under it
            if (late) { var n = 0; while (world.shown !== scene && n++ < 60) delay(25); delay(60) }
        }
        stage.cover.hide(still)
    }
    skin(stage.player, modifier)
}
