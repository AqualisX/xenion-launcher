package com.xenoorigin.xenion.ui.world

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.xenoorigin.xenion.ui.skin.SkinRenderer
import com.xenoorigin.xenion.ui.skin.SkinSpin
import kotlinx.coroutines.Dispatchers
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

    fun grab() = player.grab()
    fun turn(dx: Float) { player.yaw += dx * 0.5f }
    fun letGo(degPerSec: Float) = player.letGo(degPerSec)
}

val LocalLobby = staticCompositionLocalOf<LobbyStage?> { null }

/** The island's triangles and the block pictures, made once and kept while the app runs. */
internal object GroveMemo {
    @Volatile var meshes: Grove.Meshes? = null
    @Volatile var pictures: Pair<Pixels, Pixels>? = null
    @Volatile var picturesFrom: String? = null

    fun meshes(): Grove.Meshes = meshes ?: Grove.meshes().also { meshes = it }

    /**
     * The block pictures from the newest game installed in [gameDir] (versions/<id>/<id>.jar);
     * ours for anything not found. Nothing from the game is kept on disk or sent anywhere.
     */
    fun pictures(gameDir: File?): Pair<Pixels, Pixels> {
        val jar = gameDir?.let { gameJar(it) }
        val key = jar?.let { it.path + ":" + it.lastModified() } ?: ""
        pictures?.let { if (picturesFrom == key) return it }
        val found = HashMap<String, Pixels>()
        if (jar != null) runCatching {
            ZipFile(jar).use { z ->
                for (name in GroveTextures.FILES) {
                    val e = z.getEntry(GroveTextures.path(name)) ?: continue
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
        return (GroveTextures.atlas(found) to GroveTextures.water(found)).also { pictures = it; picturesFrom = key }
    }

    /** The game jar of the newest version (by number) that has block pictures in it. */
    private fun gameJar(gameDir: File): File? {
        val jars = File(gameDir, "versions").listFiles()?.mapNotNull { d -> File(d, d.name + ".jar").takeIf { it.isFile } }
            ?.filter { j -> runCatching { ZipFile(j).use { it.getEntry(GroveTextures.path("dirt")) != null } }.getOrDefault(false) }
            .orEmpty()
        val best = GroveTextures.newest(jars.map { it.nameWithoutExtension }) ?: return null
        return jars.first { it.nameWithoutExtension == best }
    }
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
    night: Boolean,
    showPlayer: Boolean,
    gameDir: File?,
    refresh: Any?,
    skin: @Composable (SkinRenderer, Modifier) -> Unit,
) {
    SideEffect {
        stage.world.night = night
        stage.world.reducedMotion = still
        stage.player.hidePlayer = !showPlayer
        if (stage.player.yaw.isNaN()) stage.player.yaw = SkinSpin.REST_YAW
    }
    LaunchedEffect(Unit) { stage.world.setMeshes(withContext(Dispatchers.Default) { GroveMemo.meshes() }) }
    LaunchedEffect(gameDir?.path, refresh) {
        val (atlas, water) = withContext(Dispatchers.IO) { GroveMemo.pictures(gameDir) }
        stage.world.setPictures(atlas, water)
    }
    skin(stage.player, modifier)
}
