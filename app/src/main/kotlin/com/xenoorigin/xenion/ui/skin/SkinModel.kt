package com.xenoorigin.xenion.ui.skin

/**
 * โมเดลผู้เล่นแบบ Minecraft (แขนกว้าง 4 พิกเซล "classic") หน่วยเป็นพิกเซลของสกิน
 * ตัวละครหันหน้าไปทาง +z (เข้าหากล้อง) เท้าอยู่ที่ y = 0 ขวาของตัวละคร = -x
 */
data class Vec3(val x: Float, val y: Float, val z: Float)

enum class Side(val shade: Float) { FRONT(0.8f), BACK(0.8f), RIGHT(0.6f), LEFT(0.6f), TOP(1.0f), BOTTOM(0.5f) }

/** มุมเรียง ซ้ายบน, ขวาบน, ขวาล่าง, ซ้ายล่าง (มองจากนอกกล่อง); uv คู่ (u, v) ตามลำดับเดียวกัน */
data class Face(val side: Side, val corners: List<Vec3>, val uv: List<Pair<Float, Float>>)

enum class PartName { HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG }

data class Part(val name: PartName, val pivot: Vec3, val base: List<Face>, val overlay: List<Face>)

class SkinModel(val parts: List<Part>) {
    companion object {
        /**
         * The cape: 10×16×1 behind the back, hanging from the shoulders (pivot at the top edge), on a
         * 64×32 cape texture. A little behind the jacket layer so the two never fight. The side you see
         * from behind gets the outside of the cape (u 1, v 1), the side against the back the inside (u 12).
         */
        fun cape(): Part {
            val faces = box(-5f, 8f, CAPE_BACK - 1f, 10f, 16f, 1f, 0f to 0f, 0f)
            val front = faces.first { it.side == Side.FRONT }; val back = faces.first { it.side == Side.BACK }
            val swapped = faces.map {
                when (it.side) { Side.FRONT -> it.copy(uv = back.uv); Side.BACK -> it.copy(uv = front.uv); else -> it }
            }
            return Part(PartName.BODY, Vec3(0f, 24f, CAPE_BACK), swapped, emptyList())
        }

        /** Where the cape's inner side sits (just behind the body's 0.25 px jacket layer at z = -2.25). */
        const val CAPE_BACK = -2.35f

        /** [slim] = the 3-pixel arms of Alex-style skins. */
        fun classic(slim: Boolean = false): SkinModel = SkinModel(
            listOf(
                part(PartName.HEAD, Vec3(0f, 24f, 0f), -4f, 24f, -4f, 8f, 8f, 8f, 0f to 0f, 32f to 0f, 0.5f),
                part(PartName.BODY, Vec3(0f, 24f, 0f), -4f, 12f, -2f, 8f, 12f, 4f, 16f to 16f, 16f to 32f, 0.25f),
                part(PartName.RIGHT_ARM, Vec3(-5.5f, 22.5f, 0f), if (slim) -7f else -8f, 12f, -2f, if (slim) 3f else 4f, 12f, 4f, 40f to 16f, 40f to 32f, 0.25f),
                part(PartName.LEFT_ARM, Vec3(5.5f, 22.5f, 0f), 4f, 12f, -2f, if (slim) 3f else 4f, 12f, 4f, 32f to 48f, 48f to 48f, 0.25f),
                part(PartName.RIGHT_LEG, Vec3(-2f, 12f, 0f), -4f, 0f, -2f, 4f, 12f, 4f, 0f to 16f, 0f to 32f, 0.25f),
                part(PartName.LEFT_LEG, Vec3(2f, 12f, 0f), 0f, 0f, -2f, 4f, 12f, 4f, 16f to 48f, 0f to 48f, 0.25f),
            ),
        )

        /**
         * The glow outline: each body part as one box grown by [grow] px (the head a little more, to
         * clear the hat layer). Drawn in one flat colour behind the player, only its rim shows.
         */
        fun hull(slim: Boolean = false, grow: Float = 0.6f): SkinModel = SkinModel(
            classic(slim).parts.map { p ->
                val xs = p.base.flatMap { f -> f.corners.map { it.x } }; val ys = p.base.flatMap { f -> f.corners.map { it.y } }; val zs = p.base.flatMap { f -> f.corners.map { it.z } }
                val g = if (p.name == PartName.HEAD) grow + 0.35f else grow
                Part(p.name, p.pivot, box(xs.min(), ys.min(), zs.min(), xs.max() - xs.min(), ys.max() - ys.min(), zs.max() - zs.min(), 0f to 0f, g), emptyList())
            },
        )

        private fun part(
            name: PartName, pivot: Vec3,
            x: Float, y: Float, z: Float, w: Float, h: Float, d: Float,
            baseUv: Pair<Float, Float>, overlayUv: Pair<Float, Float>, inflate: Float,
        ) = Part(name, pivot, box(x, y, z, w, h, d, baseUv, 0f), box(x, y, z, w, h, d, overlayUv, inflate))

        /** กล่องหนึ่งกล่อง: UV ตามรูปแบบมาตรฐานของสกิน Minecraft (ขนาด UV ไม่เปลี่ยนตามการพองชั้นนอก) */
        fun box(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, uv: Pair<Float, Float>, inflate: Float, inflateY: Float = inflate): List<Face> {
            val (u, v) = uv
            val x0 = x - inflate; val x1 = x + w + inflate
            val y0 = y - inflateY; val y1 = y + h + inflateY
            val z0 = z - inflate; val z1 = z + d + inflate
            fun rect(ru: Float, rv: Float, rw: Float, rh: Float) =
                listOf(ru to rv, ru + rw to rv, ru + rw to rv + rh, ru to rv + rh)
            return listOf(
                Face(Side.FRONT, listOf(Vec3(x0, y1, z1), Vec3(x1, y1, z1), Vec3(x1, y0, z1), Vec3(x0, y0, z1)), rect(u + d, v + d, w, h)),
                Face(Side.BACK, listOf(Vec3(x1, y1, z0), Vec3(x0, y1, z0), Vec3(x0, y0, z0), Vec3(x1, y0, z0)), rect(u + d + w + d, v + d, w, h)),
                Face(Side.RIGHT, listOf(Vec3(x0, y1, z0), Vec3(x0, y1, z1), Vec3(x0, y0, z1), Vec3(x0, y0, z0)), rect(u, v + d, d, h)),
                Face(Side.LEFT, listOf(Vec3(x1, y1, z1), Vec3(x1, y1, z0), Vec3(x1, y0, z0), Vec3(x1, y0, z1)), rect(u + d + w, v + d, d, h)),
                Face(Side.TOP, listOf(Vec3(x0, y1, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1), Vec3(x0, y1, z1)), rect(u + d, v, w, d)),
                Face(Side.BOTTOM, listOf(Vec3(x0, y0, z1), Vec3(x1, y0, z1), Vec3(x1, y0, z0), Vec3(x0, y0, z0)), rect(u + d + w, v, w, d)),
            )
        }
    }
}
