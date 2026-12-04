package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * เครื่องมือดูภาพ: ฉายโมเดลด้วยคณิตศาสตร์ชุดเดียวกับ OpenGL แล้วเขียนรายการสี่เหลี่ยม (หนึ่งต่อหนึ่ง texel)
 * ลงไฟล์ .txt ในโฟลเดอร์ build/skin-preview ให้ tools/skin_preview.py วาดเป็น PNG พร้อมสกินจริง (ไม่เก็บสกินของ Mojang ใน repo)
 */
class SkinPreviewTest {
    @Test fun writesProjectedTexelQuads() {
        val out = File("build/skin-preview").apply { mkdirs() }
        write(File(out, "front-rest.txt"), yaw = 25f, t = 0.0, wave = null)
        write(File(out, "front-wave.txt"), yaw = 25f, t = 1.0, wave = 0.0)
        write(File(out, "back.txt"), yaw = 200f, t = 0.0, wave = null)
        assertTrue(File(out, "front-rest.txt").length() > 0)
    }

    private fun write(file: File, yaw: Float, t: Double, wave: Double?) {
        val w = 400; val h = 500
        val pose = Pose.at(t, wave)
        val global = viewMatrix(w.toFloat() / h, yaw, 8f)
        file.bufferedWriter().use { out ->
            for (part in SkinModel.classic().parts) {
                val mvp = partMatrix(global, part, pose.getValue(part.name))
                for (f in part.base + part.overlay) {
                    val tl = f.corners[0]; val tr = f.corners[1]; val bl = f.corners[3]
                    val u0 = f.uv[0].first; val v0 = f.uv[0].second
                    val du = (f.uv[1].first - u0).toInt(); val dv = (f.uv[3].second - v0).toInt()
                    for (i in 0 until du) for (j in 0 until dv) {
                        fun at(s: Float, q: Float) = mvp.transform(Vec3(
                            tl.x + (tr.x - tl.x) * s + (bl.x - tl.x) * q,
                            tl.y + (tr.y - tl.y) * s + (bl.y - tl.y) * q,
                            tl.z + (tr.z - tl.z) * s + (bl.z - tl.z) * q))
                        val s0 = i / du.toFloat(); val s1 = (i + 1) / du.toFloat()
                        val q0 = j / dv.toFloat(); val q1 = (j + 1) / dv.toFloat()
                        val pts = listOf(at(s0, q0), at(s1, q0), at(s1, q1), at(s0, q1))
                        val depth = pts.map { it[3] }.average()
                        val xy = pts.joinToString(" ") { "${(it[0] / it[3] + 1) / 2 * w} ${(1 - it[1] / it[3]) / 2 * h}" }
                        out.write("$depth ${(u0 + i).toInt()} ${(v0 + j).toInt()} ${f.side.shade} $xy\n")
                    }
                }
            }
        }
    }
}
