package com.xenoorigin.xenion.ui.skin

import kotlin.math.sin

/** The shop's wearables. [id] is the item key on the server (coin_items.item) and in the game's config. */
enum class Cosmetic(val id: String, val title: String) {
    AQUA_CROWN("aqua_crown", "Aqua Crown"),
    ANGEL_HALO("angel_halo", "Angel Halo"),
    DRAGON_WINGS("dragon_wings", "Dragon Wings");

    companion object {
        fun byId(id: String?): Cosmetic? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Boxes for the shop's wearables, in model pixels like [SkinModel] (y up, front +z, the player's
 * right = -x). All take their colours from cosmetics.png (128×64, eight 32×32 swatches, made by
 * tools/make-cosmetics-texture.py). The client mod builds the same boxes (Cosmetics.java).
 */
object CosmeticModel {
    const val TEX_W = 128f
    const val TEX_H = 64f

    /** One box and the swatch (0..7) it is coloured from. */
    data class Bit(val x: Float, val y: Float, val z: Float, val w: Float, val h: Float, val d: Float, val swatch: Int)

    enum class Motion { NONE, SPIN, FLAP_RIGHT, FLAP_LEFT }

    /** Boxes that move together: they follow [attach] and also move by [motion] round [pivot]. */
    data class Piece(val attach: PartName, val pivot: Vec3, val bits: List<Bit>, val motion: Motion)

    private const val CRYSTAL = 0; private const val SILVER = 1; private const val BLUE = 2; private const val GOLD = 3
    private const val SCALES = 4; private const val MEMBRANE = 5; private const val BONE = 6

    fun pieces(c: Cosmetic): List<Piece> = when (c) {
        Cosmetic.AQUA_CROWN -> listOf(Piece(PartName.HEAD, Vec3(0f, 24f, 0f), crown(), Motion.NONE))
        Cosmetic.ANGEL_HALO -> listOf(Piece(PartName.HEAD, Vec3(0f, 35.5f, 0f), halo(), Motion.SPIN))
        Cosmetic.DRAGON_WINGS -> {
            val right = wing()
            listOf(
                Piece(PartName.BODY, Vec3(-1.5f, 21f, -2.6f), right, Motion.FLAP_RIGHT),
                Piece(PartName.BODY, Vec3(1.5f, 21f, -2.6f), right.map(::mirror), Motion.FLAP_LEFT),
            )
        }
    }

    /** A band round the head just outside the hat layer, crystal spikes on it and a gem at the front. */
    private fun crown(): List<Bit> {
        val y = 31.6f; val h = 1.5f; val top = y + h
        val band = listOf(
            Bit(-4.9f, y, 4.4f, 9.8f, h, 0.5f, SILVER), Bit(-4.9f, y, -4.9f, 9.8f, h, 0.5f, SILVER),
            Bit(-4.9f, y, -4.4f, 0.5f, h, 8.8f, SILVER), Bit(4.4f, y, -4.4f, 0.5f, h, 8.8f, SILVER),
        )
        val spikes = listOf(
            Bit(-0.6f, top, 4.3f, 1.2f, 2.6f, 0.6f, CRYSTAL),                  // the tall one at the front
            Bit(-4.9f, top, 4.3f, 0.8f, 1.8f, 0.6f, CRYSTAL), Bit(4.1f, top, 4.3f, 0.8f, 1.8f, 0.6f, CRYSTAL),
            Bit(-4.9f, top, -4.9f, 0.8f, 1.8f, 0.6f, CRYSTAL), Bit(4.1f, top, -4.9f, 0.8f, 1.8f, 0.6f, CRYSTAL),
            Bit(-2.8f, top, 4.3f, 0.6f, 1.2f, 0.6f, CRYSTAL), Bit(2.2f, top, 4.3f, 0.6f, 1.2f, 0.6f, CRYSTAL),
            Bit(-4.9f, top, -0.4f, 0.6f, 1.4f, 0.8f, CRYSTAL), Bit(4.3f, top, -0.4f, 0.6f, 1.4f, 0.8f, CRYSTAL),
            Bit(-0.5f, top, -4.9f, 1f, 1.4f, 0.6f, CRYSTAL),
        )
        return band + spikes + Bit(-0.55f, y + 0.25f, 4.9f, 1.1f, 1f, 0.3f, BLUE)
    }

    /** A square gold ring floating above the head. */
    private fun halo(): List<Bit> {
        val y = 35.2f; val t = 0.6f; val r = 3.6f
        return listOf(
            Bit(-r, y, r - t, 2 * r, t, t, GOLD), Bit(-r, y, -r, 2 * r, t, t, GOLD),
            Bit(-r, y, -r + t, t, t, 2 * r - 2 * t, GOLD), Bit(r - t, y, -r + t, t, t, 2 * r - 2 * t, GOLD),
        )
    }

    /** The right wing (the left is its mirror): a scaled arm stepping out and up, a membrane below it, a claw at the tip. */
    private fun wing(): List<Bit> {
        val z = -3.2f
        val arm = listOf(
            Bit(-5f, 21f, z, 4f, 1f, 0.7f, SCALES), Bit(-9f, 22f, z, 4f, 1f, 0.7f, SCALES),
            Bit(-13f, 23f, z, 4f, 1f, 0.7f, SCALES), Bit(-16f, 24f, z, 3f, 1f, 0.7f, SCALES),
        )
        val m = z + 0.2f
        val membrane = listOf(
            Bit(-5f, 14f, m, 4f, 7f, 0.3f, MEMBRANE), Bit(-9f, 13f, m, 4f, 9f, 0.3f, MEMBRANE),
            Bit(-13f, 15f, m, 4f, 8f, 0.3f, MEMBRANE), Bit(-16f, 18f, m, 3f, 6f, 0.3f, MEMBRANE),
        )
        return arm + membrane + Bit(-17f, 24.3f, z, 1f, 1.8f, 0.7f, BONE)
    }

    fun mirror(b: Bit) = b.copy(x = -(b.x + b.w))

    /** Top-left of a swatch's box net (1 px inside the swatch). */
    fun uv(swatch: Int): Pair<Float, Float> = ((swatch % 4) * 32 + 1f) to ((swatch / 4) * 32 + 1f)

    /** The piece as a [Part] with the pivot of the body part it follows (for [partMatrix]). */
    fun part(p: Piece): Part {
        val pivot = SkinModel.classic().parts.first { it.name == p.attach }.pivot
        return Part(p.attach, pivot, p.bits.flatMap { SkinModel.box(it.x, it.y, it.z, it.w, it.h, it.d, uv(it.swatch), 0f) }, emptyList())
    }

    /** The piece's own movement round its pivot at [t] seconds; still when [reduced]. */
    fun motion(p: Piece, t: Double, reduced: Boolean): Mat4 {
        val angle = when (p.motion) {
            Motion.NONE -> return Mat4()
            Motion.SPIN -> if (reduced) 0f else (t * 40.0 % 360.0).toFloat()
            Motion.FLAP_RIGHT -> -(22f + if (reduced) 0f else 12f * sin(t * 2.2).toFloat())
            Motion.FLAP_LEFT -> 22f + if (reduced) 0f else 12f * sin(t * 2.2).toFloat()
        }
        val bob = if (p.motion == Motion.SPIN && !reduced) 0.35f * sin(t * 1.6).toFloat() else 0f
        val v = p.pivot
        return Mat4.translate(v.x, v.y + bob, v.z) * Mat4.rotY(angle) * Mat4.translate(-v.x, -v.y, -v.z)
    }
}
