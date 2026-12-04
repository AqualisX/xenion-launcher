package com.xenoorigin.xenion.ui.ascii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsciiEarthTest {
    private val frame = AsciiEarth.render(cols = 80, rows = 30, spin = 0.0)

    @Test fun everyRowHasTheRequestedWidth() {
        assertEquals(30, frame.rows.size)
        frame.rows.forEach { row -> assertEquals(80, row.length) }
    }

    @Test fun planetUsesTheBrightnessRampOnlyInsideTheDisc() {
        // จุดกึ่งกลางของโลกต้องเป็นตัวอักษรจาก ramp ไม่ใช่ช่องว่าง
        val (cx, cy) = frame.centerCol to frame.centerRow
        assertTrue(frame.rows[cy][cx] in AsciiEarth.RAMP.drop(1))
        // มุมซ้ายบนอยู่นอกโลก: ช่องว่างหรือดาวเท่านั้น
        assertTrue(frame.rows[0][0] in " .*+")
    }

    @Test fun spinningChangesThePlanetSurface() {
        val other = AsciiEarth.render(cols = 80, rows = 30, spin = 1.3)
        assertNotEquals(frame.rows, other.rows)
    }

    @Test fun sameInputsGiveTheSameFrame() {
        assertEquals(frame.rows, AsciiEarth.render(cols = 80, rows = 30, spin = 0.0).rows)
    }

    @Test fun tinyGridDoesNotCrash() {
        val f = AsciiEarth.render(cols = 1, rows = 1, spin = 0.5)
        assertEquals(listOf(1), f.rows.map { it.length })
    }

    @Test fun nightSideIsDarkerThanDaySide() {
        // แสงมาจากซ้าย: ครึ่งซ้ายของโลกต้องใช้ตัวอักษรที่ "สว่าง" กว่าครึ่งขวาโดยเฉลี่ย
        fun avg(range: IntRange) = frame.rows.flatMap { r -> range.map { AsciiEarth.RAMP.indexOf(r[it]).coerceAtLeast(0) } }.average()
        val left = (frame.centerCol - frame.radiusCols)..frame.centerCol
        val right = frame.centerCol..(frame.centerCol + frame.radiusCols).coerceAtMost(79)
        assertTrue(avg(left) > avg(right))
    }
}

/** เขียนตัวอย่างลง build/ascii-preview.txt ไว้ดูด้วยตา (ไม่ใช่การยืนยันผล) */
class AsciiEarthPreview {
    @Test fun writePreview() {
        java.io.File("build").mkdirs()
        java.io.File("build/ascii-preview.txt").writeText(AsciiEarth.render(110, 36, 0.7).rows.joinToString("\n"))
    }
}
