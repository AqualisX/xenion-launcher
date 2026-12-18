package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class WingModelTest {
    // the wings are drawn at three quarters of their first size
    private val text = File("src/main/res/raw/vampire_wings.txt").readText()
    private val pieces = WingModel.parse(text)

    private fun col(a: FloatArray, k: Int) = (k until a.size step WingModel.FLOATS).map { a[it] }

    @Test fun twoWingsOnTheBackOneEachSide() {
        assertEquals(listOf(WingModel.Motion.FLAP_RIGHT, WingModel.Motion.FLAP_LEFT), pieces.map { it.motion })
        val (right, left) = pieces
        assertTrue("right wing goes to -x", col(right.solid, 0).max() < 3f && col(right.solid, 0).min() < -16f && col(right.solid, 0).min() > -20f)
        assertTrue("left wing goes to +x", col(left.solid, 0).min() > -3f && col(left.solid, 0).max() > 16f && col(left.solid, 0).max() < 20f)
        for (p in pieces) {
            assertTrue("a curved skin made of many quads", p.solidCount > 6 * 300)
            val zs = col(p.solid, 2)
            assertTrue("behind the back (z < -1.5)", zs.max() < -1.5f)
            assertTrue("curving back, but not far", zs.min() > -14f && zs.min() < -5f)
            val ys = col(p.solid, 1)
            assertTrue("from the waist to above the head", ys.min() > 5f && ys.max() < 32f)
        }
    }

    @Test fun wingsAreMirrorImages() {
        val (right, left) = pieces
        assertEquals(right.solidCount, left.solidCount)
        assertEquals(right.glowCount, left.glowCount)
        assertEquals(right.edges.size, left.edges.size)
        assertEquals(-right.pivot.x, left.pivot.x, 1e-4f)
        assertEquals(-col(right.solid, 0).min(), col(left.solid, 0).max(), 0.05f)
    }

    @Test fun picturesAndShadesAreInRange() {
        for (p in pieces) {
            for (a in listOf(p.solid, p.glow)) {
                assertTrue(col(a, 3).all { it in 0f..1f } && col(a, 4).all { it in 0f..1f })
                assertTrue(col(a, 5).all { it in 0.45f..1f })
            }
            assertTrue("the glow copy sits in the right half of the picture", col(p.glow, 3).all { it >= 0.5f })
            assertTrue("smooth shading, not one flat shade", col(p.solid, 5).toSet().size > 50)
        }
    }

    @Test fun mistDripsFromTheSkinsEdge() {
        for (p in pieces) {
            assertTrue(p.edges.size >= 20)
            assertTrue(p.edges.all { it.z < -1.5f && abs(it.x) > 1f })
        }
        val bits = WingAura.at(3.0, pieces, false) { WingModel.motion(it, 22f, 0f) }
        assertEquals(WingAura.BATS + 2 * WingAura.MIST, bits.size)
        assertTrue("bats first", bits.take(WingAura.BATS).all { it.kind == GloveAura.Kind.BAT })
        assertTrue(bits.drop(WingAura.BATS).all { it.kind == GloveAura.Kind.MIST && it.arm == PartName.BODY })
        assertTrue("bats circle behind and round the wings", bits.take(WingAura.BATS).all { it.at.y in 20f..32f && abs(it.at.x) < 26f })
        // still with reduced motion
        val a = WingAura.at(1.0, pieces, true) { WingModel.motion(it, 22f, 0f) }.map { it.at }
        val b = WingAura.at(7.0, pieces, true) { WingModel.motion(it, 22f, 0f) }.map { it.at }
        assertEquals(a, b)
    }

    @Test fun wingsTurnRoundTheirPivotMirrored() {
        val (right, left) = pieces
        // a tip point of each wing, swept back 30 and raised 20: both go back and up the same
        val tipL = Vec3(15f, 24f, -4f); val tipR = Vec3(-15f, 24f, -4f)
        val l = WingModel.motion(left, 30f, 20f).transform(tipL)
        val r = WingModel.motion(right, 30f, 20f).transform(tipR)
        assertEquals(-l[0], r[0], 1e-3f); assertEquals(l[1], r[1], 1e-3f); assertEquals(l[2], r[2], 1e-3f)
        assertTrue("swept back", l[2] < -4f)
        assertTrue("raised", l[1] > 24f)
        // the pivot itself stays put
        val p = WingModel.motion(left, 50f, -30f).transform(left.pivot)
        assertEquals(left.pivot.x, p[0], 1e-3f); assertEquals(left.pivot.y, p[1], 1e-3f); assertEquals(left.pivot.z, p[2], 1e-3f)
    }

    @Test fun oddLinesAreSkipped() {
        val q = "0 0 -3 1 0 -3 1 1 -3 0 1 -3 0 0 16 0 16 16 0 16"
        val p = WingModel.parse("quad $q\npiece other BODY FLAP_LEFT 0 0 0 0 0\nquad $q\n" +
            "piece vampire_wings BODY FLAP_LEFT 0 0 1 21 -3\nquad x $q\nquad $q\nglow $q\nedge 1 2\nedge 1 2 -3\nbox 0 20 -4 1 1 1 4\n")
        assertEquals(1, p.size)
        assertEquals(6, p[0].solidCount)
        assertEquals(6, p[0].glowCount)
        assertEquals(listOf(Vec3(1f, 2f, -3f)), p[0].edges)
    }

    /** Seen in a narrow box (Home, Shop, Cosmetics), the wings must not be cut off by its edges. */
    @Test fun wingsFitInsideTheView() {
        val poses = listOf(WingMotion.still(true), 0f to 0f, 4f to 10f, 12f to 36f, 22f to -10f)
        for (aspect in listOf(0.62f, 0.7f, 1f, 1.4f)) {
            val d = wingsDistance(aspect)
            for (yaw in -60..60 step 10) {
                val view = projection(aspect) * cameraMatrix(25f + yaw, 8f, d)
                for (p in pieces) for ((sw, li) in poses) {
                    val at = view * WingModel.motion(p, sw, li)
                    for (k in 0 until p.solidCount) {
                        val o = k * WingModel.FLOATS
                        val c = at.transform(Vec3(p.solid[o], p.solid[o + 1], p.solid[o + 2]))
                        assertTrue("aspect $aspect yaw $yaw: x inside", abs(c[0] / c[3]) <= 0.97f)
                        assertTrue("aspect $aspect yaw $yaw: y inside", abs(c[1] / c[3]) <= 0.97f)
                    }
                }
            }
        }
        assertEquals("a wide box keeps the usual size", 80f, wingsDistance(1.4f))
    }
}
