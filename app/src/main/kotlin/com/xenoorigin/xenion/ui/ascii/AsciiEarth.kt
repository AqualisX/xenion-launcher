package com.xenoorigin.xenion.ui.ascii

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * โลกที่วาดด้วยตัวอักษร ASCII (ทรงกลมมีแสงจากซ้าย, แผ่นดินจาก noise 3 มิติ, หมุนตาม spin เรเดียน)
 * เป็นฟังก์ชันล้วน ทดสอบได้บน JVM; ตัววาดบนจอเอาแถวข้อความไปวาดด้วยฟอนต์ monospace
 */
object AsciiEarth {
    const val RAMP = " .:-=+*#%@"

    class Frame(val rows: List<String>, val centerCol: Int, val centerRow: Int, val radiusCols: Int)

    fun render(cols: Int, rows: Int, spin: Double): Frame {
        val c = cols.coerceAtLeast(1); val r = rows.coerceAtLeast(1)
        val cy = r * 0.58; val cx = c * 0.33
        val rr = r * 0.42
        val rc = minOf(rr * 2.0, c * 0.45) // ตัวอักษรสูงราว 2 เท่าของความกว้าง
        val lx = -0.72; val ly = 0.32; val lz = 0.62
        val out = ArrayList<String>(r)
        for (row in 0 until r) {
            val sb = StringBuilder(c)
            for (col in 0 until c) {
                val dx = (col + 0.5 - cx) / rc
                val dy = (row + 0.5 - cy) / rr
                val d2 = dx * dx + dy * dy
                if (d2 <= 1.0) {
                    val nz = sqrt(1.0 - d2)
                    val nx = dx; val ny = -dy
                    val lat = asin(ny.coerceIn(-1.0, 1.0))
                    val lon = atan2(nx, nz) + spin
                    val px = cos(lat) * cos(lon); val py = sin(lat); val pz = cos(lat) * sin(lon)
                    val land = noise(px * 2.2, py * 2.2, pz * 2.2) > 0.53
                    val cloud = noise(px * 4.5 + 11, py * 6.0, pz * 4.5 - 7) > 0.68
                    val light = (nx * lx + ny * ly + nz * lz).coerceAtLeast(0.0)
                    val surface = when { cloud -> 1.0; land -> 0.85; else -> 0.5 }
                    val v = light * surface
                    val idx = (1 + floor(v * (RAMP.length - 1)).toInt()).coerceIn(1, RAMP.length - 1)
                    sb.append(RAMP[idx])
                } else {
                    val h = hash(col, row)
                    sb.append(
                        when {
                            d2 < 1.12 -> if (dx < 0.2) ':' else ' ' // ขอบบรรยากาศฝั่งกลางวัน
                            h > 0.996 -> '*'
                            h > 0.982 -> '.'
                            else -> ' '
                        },
                    )
                }
            }
            out += sb.toString()
        }
        return Frame(out, cx.toInt().coerceIn(0, c - 1), cy.toInt().coerceIn(0, r - 1), rc.toInt())
    }

    private fun hash(x: Int, y: Int): Double {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0x7fffffff) / 2147483647.0
    }

    private fun lattice(x: Int, y: Int, z: Int): Double = hash(x * 31 + z * 17, y * 57 - z * 13)

    /** value noise 3 มิติแบบนุ่ม (0..1) */
    private fun noise(x: Double, y: Double, z: Double): Double {
        val x0 = floor(x).toInt(); val y0 = floor(y).toInt(); val z0 = floor(z).toInt()
        fun s(t: Double) = t * t * (3 - 2 * t)
        val tx = s(x - x0); val ty = s(y - y0); val tz = s(z - z0)
        fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t
        val c00 = lerp(lattice(x0, y0, z0), lattice(x0 + 1, y0, z0), tx)
        val c10 = lerp(lattice(x0, y0 + 1, z0), lattice(x0 + 1, y0 + 1, z0), tx)
        val c01 = lerp(lattice(x0, y0, z0 + 1), lattice(x0 + 1, y0, z0 + 1), tx)
        val c11 = lerp(lattice(x0, y0 + 1, z0 + 1), lattice(x0 + 1, y0 + 1, z0 + 1), tx)
        return lerp(lerp(c00, c10, ty), lerp(c01, c11, ty), tz)
    }
}
