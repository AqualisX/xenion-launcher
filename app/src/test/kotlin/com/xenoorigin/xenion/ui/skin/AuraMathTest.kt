package com.xenoorigin.xenion.ui.skin

import com.xenoorigin.xenion.engine.Wear
import com.xenoorigin.xenion.shared.AuraMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The Shop's auras: every one we sell can be drawn, stays round the player, and moves without jumps. */
class AuraMathTest {
    private val out = FloatArray(AuraMath.MOST * AuraMath.STRIDE)

    @Test fun everyAuraInTheShopIsKnown() {
        assertEquals(AuraMath.KINDS.toList().sorted(), Wear.AURA.items.map(Wear.AURA::value).sorted())
        assertEquals(0, AuraMath.fill("none", 1.0, out)); assertEquals(0, AuraMath.fill(null, 1.0, out))
    }

    @Test fun staysRoundThePlayer() {
        for (k in AuraMath.KINDS) for (step in 0..400) {
            val n = AuraMath.fill(k, step * 0.37, out)
            assertTrue(k, n in 1..AuraMath.MOST)
            for (b in 0 until n) {
                val o = b * AuraMath.STRIDE
                assertTrue("$k side", abs(out[o + 1]) < 17f && abs(out[o + 3]) < 17f)
                assertTrue("$k height ${out[o + 2]}", out[o + 2] in -1.5f..40f)
                for (c in 7..10) assertTrue(out[o + c] in 0f..1f)
                assertTrue(out[o].toInt() in AuraMath.GLOW..AuraMath.FLY)
            }
        }
    }

    @Test fun movesSmoothly() {
        val next = FloatArray(out.size); val dt = 1 / 60.0
        for (k in AuraMath.KINDS) for (step in 0..2000) {
            val t = 50_000 + step * dt
            val n = AuraMath.fill(k, t, out); assertEquals(n, AuraMath.fill(k, t + dt, next))
            for (b in 0 until n) {
                val o = b * AuraMath.STRIDE
                val hop = (1..3).maxOf { abs(out[o + it] - next[o + it]) }
                // a thing may only jump (back to the start of its way) while it can't be seen
                assertTrue("$k thing $b jumped $hop at $t", hop < 1f || (out[o + 10] < 0.12f && next[o + 10] < 0.12f))
            }
        }
    }

    @Test fun eachPictureIsInItsOwnPlace() {
        val seen = HashSet<List<Float>>()
        for (s in AuraMath.GLOW..AuraMath.FLY) { val uv = AuraMath.uv(s); assertTrue(uv.all { it in 0f..1f }); assertTrue(seen.add(uv.toList())) }
    }
}
