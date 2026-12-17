package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

class CosmeticModelTest {
    @Test fun everyBoxNetStaysInsideItsSwatch() {
        for (c in Cosmetic.entries) for (p in CosmeticModel.pieces(c)) {
            val faces = CosmeticModel.part(p).base
            assertEquals(p.bits.size * 6, faces.size)
            p.bits.forEachIndexed { i, b ->
                val sx = (b.swatch % 4) * 32f; val sy = (b.swatch / 4) * 32f
                for (f in faces.subList(i * 6, i * 6 + 6)) for ((u, v) in f.uv) {
                    assertTrue("$c bit $i u=$u", u >= sx && u <= sx + 32f)
                    assertTrue("$c bit $i v=$v", v >= sy && v <= sy + 32f)
                }
            }
        }
    }

    @Test fun leftWingMirrorsTheRight() {
        val (r, l) = CosmeticModel.pieces(Cosmetic.DRAGON_WINGS)
        assertEquals(r.bits.map(CosmeticModel::mirror), l.bits)
        assertEquals(-r.pivot.x, l.pivot.x, 0f)
        assertTrue(r.bits.all { it.x + it.w <= 0f })
    }

    @Test fun piecesFollowTheirBodyPart() {
        val pivots = SkinModel.classic().parts.associate { it.name to it.pivot }
        for (c in Cosmetic.entries) for (p in CosmeticModel.pieces(c))
            assertEquals(pivots.getValue(p.attach), CosmeticModel.part(p).pivot)
        assertEquals(Cosmetic.ANGEL_HALO, Cosmetic.byId("angel_halo"))
        assertEquals(null, Cosmetic.byId("nope"))
    }

    @Test fun reducedMotionHoldsStill() {
        for (c in Cosmetic.entries) for (p in CosmeticModel.pieces(c)) {
            val a = CosmeticModel.motion(p, 0.3, true).m.toList()
            val b = CosmeticModel.motion(p, 7.9, true).m.toList()
            assertEquals(a, b)
        }
    }

    @Test fun textureIsTheExpectedSize() {
        val f = listOf(File("src/main/res/drawable-nodpi/cosmetics.png"), File("app/src/main/res/drawable-nodpi/cosmetics.png")).first { it.exists() }
        val img = ImageIO.read(f)
        assertEquals(128, img.width); assertEquals(64, img.height)
    }
}
