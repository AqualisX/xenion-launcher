package com.xenoorigin.xenion.shots

import com.xenoorigin.xenion.ui.world.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream

/**
 * The app's own 3D world as small files for the website (xe-launcher, website/world): the island with its light at
 * each time of day, a planet for each game and the meteor, with our own block pictures only. Runs with
 * AQUALIS_WEB=<folder>. A file is gzip over: the length of a list (4 bytes), the list (JSON), then the data it lists.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WebWorld {
    private val out = System.getenv("AQUALIS_WEB")

    private class Pack {
        private val data = ByteArrayOutputStream(); private val list = ArrayList<String>()
        fun add(name: String, bytes: ByteArray, more: String = "") {
            while (data.size() % 4 != 0) data.write(0)
            list += "\"$name\":{\"at\":${data.size()},\"n\":${bytes.size}$more}"; data.write(bytes)
        }
        fun save(f: File) {
            var head = "{${list.joinToString(",")}}"; while (head.length % 4 != 0) head += " "
            val raw = ByteArrayOutputStream()
            raw.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(head.length).array()); raw.write(head.toByteArray()); raw.write(data.toByteArray())
            f.parentFile.mkdirs()
            object : GZIPOutputStream(f.outputStream().buffered()) { init { def.setLevel(Deflater.BEST_COMPRESSION) } }.use { it.write(raw.toByteArray()) }
            println("${f.name}: ${raw.size() / 1024} KB, ${f.length() / 1024} KB packed")
        }
    }

    /** 16 bytes a corner, four corners a side: place ×32 (3 shorts), picture and light places (4 shorts), way it faces, wind ×32. */
    private fun mesh(p: Pack, name: String, m: Mesh) {
        val s = Mesh.FLOATS; val sides = m.count / 6
        val b = ByteBuffer.allocate(sides * 4 * 16).order(ByteOrder.LITTLE_ENDIAN)
        for (q in 0 until sides) for (k in intArrayOf(0, 1, 2, 5)) {
            val o = (q * 6 + k) * s; val d = m.data
            for (i in 0..2) { val v = Math.round(d[o + i] * 32f); check(v in -32768..32767) { "too far out: ${d[o + i]}" }; b.putShort(v.toShort()) }
            for (i in 3..6) b.putShort(Math.round(d[o + i].coerceIn(0f, 1f) * 65535f).toShort())
            b.put(d[o + 7].toInt().toByte()); b.put(Math.round(d[o + 8] * 32f).coerceIn(0, 255).toByte())
        }
        p.add(name, b.array(), ",\"sides\":$sides,\"whole\":${m.whole / 6}")
        println("$name: $sides sides")
    }

    private fun light(p: Pack, name: String, l: LightMap) {
        // without the fourth byte, which says nothing
        val rgb = ByteArray(l.w * l.h * 3) { l.rgba[it / 3 * 4 + it % 3] }
        p.add(name, rgb, ",\"w\":${l.w},\"h\":${l.h}")
    }

    private fun pictures(p: Pack, name: String, i: Island) {
        val a = BlockPictures.atlas(emptyMap(), i)
        for ((k, l) in (listOf(a) + BlockPictures.smaller(a)).withIndex()) {
            val b = ByteArray(l.w * l.h * 4); for ((n, c) in l.argb.withIndex()) { b[n * 4] = (c shr 16).toByte(); b[n * 4 + 1] = (c shr 8).toByte(); b[n * 4 + 2] = c.toByte(); b[n * 4 + 3] = (c ushr 24).toByte() }
            p.add("$name$k", b, ",\"w\":${l.w},\"h\":${l.h}")
        }
    }

    @Test fun save() {
        assumeTrue(out != null)
        val dir = File(out); val island = Island.of(System.getenv("WEB_ISLAND") ?: "Autumn woods")
        val skies = listOf(Sky.SUNSET, Sky.NIGHT, Sky.DAY, Sky.MORNING)
        for (sky in skies) {
            val s = WorldShop.scene(island, sky, false, null, null)
            val p = Pack()
            light(p, "light", s.light); light(p, "water", s.waterLight)
            if (sky == skies[0]) {
                mesh(p, "island", s.meshes.solid); mesh(p, "pond", s.meshes.water); pictures(p, "blocks", island)
                p.add("noise", BlockPictures.clouds(), ",\"w\":256,\"h\":256")
                fun list(a: List<FloatArray>) = a.joinToString(",", "[", "]") { it.joinToString(",", "[", "]") }
                File(dir, "world.json").writeText("""{"feet":[${Islands.FEET.joinToString(",")}],"feetY":${Islands.FEET_Y},"water":${island.water},"lamps":${list(s.meshes.world.lamps)},"canopy":${list(s.meshes.world.canopy)}}""")
            }
            p.save(File(dir, "${sky.name.lowercase()}.bin"))
        }
        val p = Pack()
        fun map(name: String, m: Pixels) { val b = ByteArray(m.argb.size * 4); for ((n, c) in m.argb.withIndex()) { b[n * 4] = (c shr 16).toByte(); b[n * 4 + 1] = (c shr 8).toByte(); b[n * 4 + 2] = c.toByte(); b[n * 4 + 3] = (c ushr 24).toByte() }; p.add(name, b, ",\"w\":${m.w},\"h\":${m.h}") }
        for (k in PlanetKind.entries) map(k.name.lowercase(), Planets.map(k))
        map("sun", Planets.sun())
        val rock = WorldShop.meteor(); mesh(p, "meteor", rock.mesh); light(p, "meteor-light", rock.light); if (Meteor.LOOK != island) pictures(p, "meteor-blocks", Meteor.LOOK)
        p.save(File(dir, "space.bin"))
    }
}
