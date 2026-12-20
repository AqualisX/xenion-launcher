package com.xenoorigin.xenion.ui.world

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile
import javax.imageio.ImageIO

/** Writes the lobby world out for a browser preview (only when GROVE_DUMP names a folder). */
class GroveDump {
    @Test fun dump() {
        val dir = System.getenv("GROVE_DUMP")?.let(::File)
        assumeTrue(dir != null)
        dir!!.mkdirs()
        val found = HashMap<String, Pixels>()
        System.getenv("GROVE_JAR")?.let { jar ->
            ZipFile(jar).use { z ->
                for (n in GroveTextures.FILES) {
                    val e = z.getEntry(GroveTextures.path(n)) ?: continue
                    val img = z.getInputStream(e).use { ImageIO.read(it) }
                    found[n] = Pixels(img.width, img.height, img.getRGB(0, 0, img.width, img.height, null, 0, img.width))
                }
            }
        }
        fun save(p: Pixels, name: String) {
            val img = java.awt.image.BufferedImage(p.w, p.h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            img.setRGB(0, 0, p.w, p.h, p.argb, 0, p.w); ImageIO.write(img, "png", File(dir, name))
        }
        save(GroveTextures.atlas(found), "atlas.png"); save(GroveTextures.water(found), "water.png")
        val m = Grove.meshes()
        fun arr(d: FloatArray) = d.joinToString(",", "[", "]") { "%.3f".format(it) }
        val s = LobbyCamera.HOME; val c = LobbyCamera.CLOSE
        File(dir, "mesh.js").writeText(
            "var SOLID=${arr(m.solid.data)};var WATER=${arr(m.water.data)};var CANOPY=${arr(m.canopy.flatMap { it.toList() }.toFloatArray())};" +
                "var SHOT={tx:${s.tx},ty:${s.ty},tz:${s.tz},yaw:${s.yaw},pitch:${s.pitch},dist:${s.dist}};var CLOSE={tx:${c.tx},ty:${c.ty},tz:${c.tz},yaw:${c.yaw},pitch:${c.pitch},dist:${c.dist},shift:${c.shift}};var FOV=${LobbyCamera.FOV};",
        )
    }
}
