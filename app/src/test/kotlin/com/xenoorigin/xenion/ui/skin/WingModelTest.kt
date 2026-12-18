package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class WingModelTest {
    private val text = File("src/main/res/raw/vampire_wings.txt").readText()
    private val pieces = WingModel.parse(text)

    private fun xs(p: WingModel.Piece) = p.part.base.flatMap { f -> f.corners.map { it.x } }

    @Test fun twoWingsOnTheBackOneEachSide() {
        assertEquals(listOf(WingModel.Motion.FLAP_RIGHT, WingModel.Motion.FLAP_LEFT), pieces.map { it.motion })
        val (right, left) = pieces
        assertTrue("right wing goes to -x", xs(right).max() < 3f && xs(right).min() < -18f)
        assertTrue("left wing goes to +x", xs(left).min() > -3f && xs(left).max() > 18f)
        for (p in pieces) {
            assertEquals(PartName.BODY, p.part.name)
            val zs = p.part.base.flatMap { f -> f.corners.map { it.z } }
            assertTrue("behind the back (z < -2)", zs.max() < -2f)
            assertTrue("not far behind", zs.min() > -5f)
            val ys = p.part.base.flatMap { f -> f.corners.map { it.y } }
            assertTrue("from about the waist to above the shoulders", ys.min() > 8f && ys.max() < 31f)
        }
    }

    @Test fun wingsAreMirrorImages() {
        val (right, left) = pieces
        assertEquals(right.part.base.size, left.part.base.size)
        assertEquals(-right.pivot.x, left.pivot.x, 1e-4f)
        assertEquals(-xs(right).min(), xs(left).max(), 0.05f)
    }

    @Test fun everyFaceSamplesInsideItsSwatch() {
        for (p in pieces) for (f in p.part.base) {
            val us = f.uv.map { it.first }; val vs = f.uv.map { it.second }
            val sw = ((us.min() / 32).toInt()) to ((vs.min() / 32).toInt())
            assertTrue("u ${us.max()} in swatch", us.max() <= sw.first * 32 + 32f)
            assertTrue("v ${vs.max()} in swatch", vs.max() <= sw.second * 32 + 32f)
            assertTrue(us.max() <= WingModel.TEX_W && vs.max() <= WingModel.TEX_H)
        }
    }

    @Test fun flapsSlowlyAndHoldsStillWithReducedMotion() {
        val r = WingModel.Motion.FLAP_RIGHT; val l = WingModel.Motion.FLAP_LEFT
        assertEquals(-22f, WingModel.angle(r, 1.7, true), 0f)
        assertEquals(22f, WingModel.angle(l, 9.3, true), 0f)
        val seen = (0..300).map { WingModel.angle(l, it / 50.0, false) }
        assertTrue(seen.min() >= 9.9f && seen.max() <= 34.1f)
        // a beat takes about 2.9 seconds
        assertTrue(abs(WingModel.angle(l, 0.0, false) - WingModel.angle(l, 2 * Math.PI / 2.2, false)) < 1e-3f)
        assertEquals(-WingModel.angle(l, 0.4, false), WingModel.angle(r, 0.4, false), 1e-5f)
    }

    @Test fun oddLinesAreSkipped() {
        val p = WingModel.parse("box 1 2 3 4 5 6 0\npiece other BODY FLAP_LEFT 0 0 0 0 0\nbox 0 0 0 1 1 1 0\n" +
            "piece vampire_wings BODY FLAP_LEFT 0 0 1 21 -3\nbone x 0 0 1 1 1 0 5\nbox 0 20 -4 1 1 1 4\n")
        assertEquals(1, p.size)
        assertEquals(6, p[0].part.base.size)
    }
}
