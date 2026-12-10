package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CapeModelTest {
    private val cape = SkinModel.cape()

    @Test fun capeHangsFromTheShouldersBehindTheJacket() {
        assertEquals(Vec3(0f, 24f, SkinModel.CAPE_BACK), cape.pivot)
        val zs = cape.base.flatMap { it.corners }.map { it.z }
        assertTrue(zs.max() <= -2.25f - 0.05f)
        val ys = cape.base.flatMap { it.corners }.map { it.y }
        assertEquals(8f, ys.min()); assertEquals(24f, ys.max())
    }

    @Test fun outsideOfTheCapeFacesAwayFromThePlayer() {
        // seen from behind (the BACK side, -z) you get the outside at u 1, v 1, 10×16, left edge at +x
        val back = cape.base.first { it.side == Side.BACK }
        assertEquals(listOf(1f to 1f, 11f to 1f, 11f to 17f, 1f to 17f), back.uv)
        assertTrue(back.corners[0].x > back.corners[1].x)
        val front = cape.base.first { it.side == Side.FRONT }
        assertEquals(12f to 1f, front.uv[0])
    }

    @Test fun capeHangsOutAtRestAndLiftsOnAHop() {
        val rest = Pose.cape(3.0, null, null, reduced = true)
        assertEquals(Pose.CAPE_REST.toFloat(), rest.x, 0.001f)
        val hop = Pose.cape(10.3, Action.HOP, 10.0, reduced = true)
        assertTrue(hop.x > rest.x + 10)
        val sit = Pose.cape(12.5, Action.SIT, 10.0, reduced = true)
        assertTrue(sit.x > 25)
        for (t in 0..40) assertTrue(Pose.cape(t * 0.37, null, null).x in 0f..15f)
    }
}
