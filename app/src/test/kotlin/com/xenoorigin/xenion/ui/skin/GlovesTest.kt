package com.xenoorigin.xenion.ui.skin

import com.xenoorigin.xenion.engine.ClientTools
import com.xenoorigin.xenion.ui.GlovesLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

class GlovesTest {
    @Test fun gloveSitsOverTheHandAndTurnsWithTheArm() {
        for (slim in listOf(false, true)) {
            val arms = SkinModel.classic(slim).parts.associateBy { it.name }
            val gloves = GloveModel.parts(slim)
            assertEquals(listOf(PartName.RIGHT_ARM, PartName.LEFT_ARM), gloves.map { it.name })
            for (g in gloves) {
                assertEquals(arms.getValue(g.name).pivot, g.pivot)
                val ys = g.base.flatMap { f -> f.corners.map { it.y } }
                assertTrue("covers the fingertips", ys.min() < 12f)
                assertTrue("stays on the lower arm", ys.max() < 19.5f)
                val xs = g.base.flatMap { f -> f.corners.map { it.x } }
                val armXs = arms.getValue(g.name).base.flatMap { f -> f.corners.map { it.x } }
                // a little bigger than the arm, never far from it
                assertTrue(xs.min() < armXs.min() && xs.max() > armXs.max())
                assertTrue(xs.min() > armXs.min() - 1.5f && xs.max() < armXs.max() + 1.5f)
            }
        }
    }

    @Test fun leftGloveIsTheRightOneMirrored() {
        val (r, l) = GloveModel.parts(false)
        val right = r.base.flatMap { f -> f.corners.map { Triple(-it.x, it.y, it.z) } }.toSet()
        val left = l.base.flatMap { f -> f.corners.map { Triple(it.x, it.y, it.z) } }.toSet()
        assertEquals(right, left)
    }

    @Test fun everyBitUsesItsOwnSpotOnTheTexture() {
        // texture is 64×32; each box's net must stay inside it
        for (b in GloveModel.bits(4f)) {
            val w = 2 * (b.w + b.d); val h = b.d + b.h
            assertTrue("$b", b.u >= 0 && b.u + w <= 64f && b.v >= 0 && b.v + h <= 32f)
        }
    }

    @Test fun auraHasMistSparksAndBats() {
        val bits = GloveAura.at(1.7, 4f, reduced = false)
        assertEquals(GloveAura.BATS, bits.count { it.kind == GloveAura.Kind.BAT })
        assertEquals(2 * GloveAura.MIST, bits.count { it.kind == GloveAura.Kind.MIST })
        assertEquals(2 * GloveAura.SPARKS, bits.count { it.kind == GloveAura.Kind.SPARK })
        // bats come first so the renderer can draw them solid before the see-through mist
        assertTrue(bits.take(GloveAura.BATS).all { it.kind == GloveAura.Kind.BAT })
        for (b in bits) assertTrue(b.a in 0f..1f)
    }

    @Test fun mistCurlsRoundTheHandsAndBatsRoundThePlayer() {
        for (t in listOf(0.0, 3.3, 41.0)) {
            for (b in GloveAura.at(t, 4f, false)) {
                when (b.kind) {
                    GloveAura.Kind.BAT -> {
                        val r = hypot(b.at.x, b.at.z)
                        assertTrue("bat at $r", r in 10f..16f); assertTrue(b.at.y in 12f..26f)
                    }
                    else -> {
                        val hand = GloveModel.hand(b.arm == PartName.RIGHT_ARM, 4f)
                        assertTrue(hypot(b.at.x - hand.x, b.at.z - hand.z) < 5f)
                        assertTrue(b.at.y in 10.5f..18.5f)
                    }
                }
            }
        }
    }

    @Test fun reducedMotionHoldsStill() {
        val a = GloveAura.at(2.0, 3f, reduced = true); val b = GloveAura.at(9.5, 3f, reduced = true)
        assertEquals(a.map { Triple(it.at, it.a, it.frame) }, b.map { Triple(it.at, it.a, it.frame) })
        val m1 = GloveAura.at(2.0, 3f, false); val m2 = GloveAura.at(2.5, 3f, false)
        assertFalse(m1.map { it.at } == m2.map { it.at })
    }

    @Test fun auraMovesSmoothly() {
        // between frames at 60 FPS nothing jumps, except mist wrapping from the top back to the bottom (faded out there)
        for (k in 0 until 600) {
            val t = k / 60.0
            val a = GloveAura.at(t, 4f, false); val b = GloveAura.at(t + 1 / 60.0, 4f, false)
            for (i in a.indices) {
                val d = hypot(hypot(a[i].at.x - b[i].at.x, a[i].at.y - b[i].at.y), a[i].at.z - b[i].at.z)
                if (d > 0.6f) assertTrue("jump of $d with alpha ${a[i].a}", a[i].a < 0.05f && b[i].a < 0.05f)
            }
        }
    }

    @Test fun billboardsFaceTheCamera() {
        val bits = GloveAura.at(1.0, 4f, false)
        val cam = cameraMatrix(25f, 8f)
        val arms = GloveModel.parts(false).associate { it.name to partMatrix(cam, it, Rot()) }
        val out = FloatArray(bits.size * 6 * GloveAura.FLOATS)
        assertEquals(out.size, GloveAura.vertices(bits, projection(0.8f), cam, arms, out))
        // the four corners of each quad share one depth (w), so it is flat to the screen
        for (q in bits.indices) {
            val w0 = out[q * 6 * GloveAura.FLOATS + 3]
            for (v in 1 until 6) assertTrue(abs(out[(q * 6 + v) * GloveAura.FLOATS + 3] - w0) < 1e-3f)
        }
    }

    @Test fun glovesAreSavedForTheGame() {
        assertTrue(ClientTools.valid("gloves", "1"))
        assertTrue(ClientTools.valid("gloves_aura", "off"))
        assertFalse(ClientTools.valid("gloves_aura", "maybe"))
        assertEquals(GlovesLook(false, true), GlovesLook.of(emptyMap()))
        assertEquals(GlovesLook(true, false), GlovesLook.of(mapOf("gloves" to "1", "gloves_aura" to "off")))
    }

    /** With AQUALIS_SHOTS set: the triangles the renderer would draw, for a WebGL check of the look. */
    @Test fun dumpScene() {
        val dir = System.getenv("AQUALIS_SHOTS") ?: return
        val slim = true; val t = 2.3
        val sb = StringBuilder("{\"views\":[")
        for ((n, yaw) in listOf(25f, -40f, 160f).withIndex()) {
            val lens = projection(0.8f); val cam = cameraMatrix(yaw, 8f, 62f) * Mat4.translate(0f, 2f, 0f)
            val pose = Pose.at(t, null, null, false, Pose.STAND)
            fun tris(parts: List<Part>, texH: Float): String = parts.joinToString(",") { p ->
                val m = lens * partMatrix(cam, p, pose.getValue(p.name))
                (p.base + p.overlay).joinToString(",") { f ->
                    intArrayOf(0, 1, 2, 0, 2, 3).joinToString(",") { k ->
                        val c = m.transform(f.corners[k]); val (u, v) = f.uv[k]
                        "${c[0]},${c[1]},${c[2]},${c[3]},${u / 64f},${v / texH},${f.side.shade}"
                    }
                }
            }
            val bits = GloveAura.at(t, 3f, false)
            val arms = GloveModel.parts(slim).associate { it.name to partMatrix(cam, it, pose.getValue(it.name)) }
            val out = FloatArray(bits.size * 6 * GloveAura.FLOATS)
            GloveAura.vertices(bits, lens, cam, arms, out)
            if (n > 0) sb.append(',')
            sb.append("{\"skin\":[${tris(SkinModel.classic(slim).parts, 64f)}],\"gloves\":[${tris(GloveModel.parts(slim), 32f)}],")
            sb.append("\"aura\":[${out.joinToString(",")}],\"bats\":${GloveAura.BATS}}")
        }
        File(dir, "gloves-scene.json").writeText(sb.append("]}").toString())
    }
}
