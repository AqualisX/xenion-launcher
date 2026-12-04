package com.xenoorigin.xenion.ui.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SkinModelTest {
    private val model = SkinModel.classic()
    private fun part(n: PartName) = model.parts.first { it.name == n }

    /** มุมซ้ายบนและขวาล่างของ UV (หน่วยพิกเซลบนสกิน 64×64) ของด้านหน้า */
    private fun frontUv(faces: List<Face>) = faces.first { it.side == Side.FRONT }.uv.let { listOf(it[0], it[2]) }

    @Test fun headFrontUsesFaceRegionOfSkin() {
        assertEquals(listOf(8f to 8f, 16f to 16f), frontUv(part(PartName.HEAD).base))
    }

    @Test fun limbFrontsUseMinecraftSkinLayout() {
        assertEquals(listOf(44f to 20f, 48f to 32f), frontUv(part(PartName.RIGHT_ARM).base))
        assertEquals(listOf(36f to 52f, 40f to 64f), frontUv(part(PartName.LEFT_ARM).base))
        assertEquals(listOf(4f to 20f, 8f to 32f), frontUv(part(PartName.RIGHT_LEG).base))
        assertEquals(listOf(20f to 52f, 24f to 64f), frontUv(part(PartName.LEFT_LEG).base))
        assertEquals(listOf(20f to 20f, 28f to 32f), frontUv(part(PartName.BODY).base))
    }

    @Test fun overlaysUseSecondLayerRegions() {
        assertEquals(listOf(40f to 8f, 48f to 16f), frontUv(part(PartName.HEAD).overlay))
        assertEquals(listOf(44f to 36f, 48f to 48f), frontUv(part(PartName.RIGHT_ARM).overlay))
        assertEquals(listOf(52f to 52f, 56f to 64f), frontUv(part(PartName.LEFT_ARM).overlay))
    }

    @Test fun hatIsInflatedHalfAPixelAroundTheHead() {
        val xs = part(PartName.HEAD).overlay.flatMap { f -> f.corners.map { it.x } }
        assertEquals(-4.5f, xs.min(), 1e-4f)
        assertEquals(4.5f, xs.max(), 1e-4f)
    }

    @Test fun characterRightArmIsOnNegativeXFacingTheCamera() {
        val xs = part(PartName.RIGHT_ARM).base.flatMap { f -> f.corners.map { it.x } }
        assertTrue(xs.max() <= -4f)
    }

    @Test fun frontFaceTopLeftCornerIsCharacterRightSideTop() {
        val front = part(PartName.HEAD).base.first { it.side == Side.FRONT }
        assertEquals(Vec3(-4f, 32f, 4f), front.corners[0])
    }

    @Test fun everyPartHasSixBaseAndSixOverlayFaces() {
        assertEquals(6, model.parts.size)
        model.parts.forEach { assertEquals(6, it.base.size); assertEquals(6, it.overlay.size) }
    }
}
