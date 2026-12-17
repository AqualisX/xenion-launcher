package com.xenoorigin.xenion.ui.skin

/**
 * The vampire gloves: leather over each hand, a flared cuff with red trim, a blood gem on the back
 * of the hand, small claws and bat-wing tips on the cuff. Textured from gloves_vampire.png (64×32,
 * made by tools/make-gloves-texture.py). The client mod builds the same boxes (Gloves.java).
 *
 * Model pixels like [SkinModel]: y up, front +z, the player's right = -x. Each glove part turns
 * with its arm, so it has the arm's pivot.
 */
object GloveModel {
    /** One box: where it sits on the right arm (the left one is its mirror), its texture spot and how far it puffs out. */
    data class Bit(val x: Float, val y: Float, val z: Float, val w: Float, val h: Float, val d: Float,
                   val u: Float, val v: Float, val grow: Float = 0f, val growY: Float = grow)

    /** The boxes for the right arm; [aw] = arm width (4 classic, 3 slim). */
    fun bits(aw: Float): List<Bit> {
        val outer = -4f - aw                       // the outside of the right arm
        val claws = listOf(-1.55f, -0.25f, 1.05f).map { z -> Bit(outer + 1.2f, 11.0f, z, 0.6f, 1.1f, 0.5f, 24f, 0f) }
        val wings = listOf(-1.6f, 0.6f).flatMap { z ->
            listOf(Bit(outer - 1.15f, 17.2f, z, 0.45f, 1.4f, 1f, 28f, 0f), Bit(outer - 1.15f, 18.6f, z, 0.45f, 0.5f, 1f, 32f, 0f))
        }
        return listOf(
            Bit(outer, 12f, -2f, aw, 5f, 4f, 0f, 0f, grow = 0.45f, growY = 0.3f),   // the glove
            Bit(outer, 16.5f, -2f, aw, 2f, 4f, 0f, 10f, grow = 0.8f, growY = 0f),   // the cuff
            Bit(outer, 16.35f, -2f, aw, 0.3f, 4f, 36f, 0f, grow = 0.88f, growY = 0f), // crimson trim round its bottom
            Bit(outer, 18.3f, -2f, aw, 0.25f, 4f, 32f, 0f, grow = 0.88f, growY = 0f), // red trim round its top
            Bit(outer - 0.85f, 13.3f, -0.6f, 0.5f, 1.2f, 1.2f, 20f, 0f),            // the gem
        ) + claws + wings
    }

    /** The left arm's boxes: the right ones mirrored across x = 0. */
    fun mirror(b: Bit) = b.copy(x = -(b.x + b.w))

    /** Right and left glove as parts that turn with the arms (same pivots as [SkinModel.classic]). */
    fun parts(slim: Boolean): List<Part> {
        val arms = SkinModel.classic(slim).parts.filter { it.name == PartName.RIGHT_ARM || it.name == PartName.LEFT_ARM }
        val bits = bits(if (slim) 3f else 4f)
        return arms.map { arm ->
            val mine = if (arm.name == PartName.RIGHT_ARM) bits else bits.map(::mirror)
            Part(arm.name, arm.pivot, mine.flatMap { SkinModel.box(it.x, it.y, it.z, it.w, it.h, it.d, it.u to it.v, it.grow, it.growY) }, emptyList())
        }
    }

    /** Where the hand is on each arm (model pixels), for the aura: the middle of the glove, just outside. */
    fun hand(right: Boolean, aw: Float) = Vec3(if (right) -4f - aw / 2f else 4f + aw / 2f, 13.5f, 0f)
}
