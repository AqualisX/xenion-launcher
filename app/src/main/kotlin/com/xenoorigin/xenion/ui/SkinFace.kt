package com.xenoorigin.xenion.ui

import android.graphics.Bitmap

/** A skin's face as a small picture: the 8×8 face with the hat layer on top, scaled up without blur. */
object SkinFace {
    /** Face (8, 8) and hat (40, 8) of a 64-wide skin, drawn at [scale]× so it stays sharp. */
    fun face(skin: Bitmap, scale: Int = 8): Bitmap {
        val out = Bitmap.createBitmap(8 * scale, 8 * scale, Bitmap.Config.ARGB_8888)
        val k = skin.width / 64
        if (k < 1) return out
        for (y in 0 until 8) for (x in 0 until 8) {
            val base = skin.getPixel((8 + x) * k, (8 + y) * k) or 0xFF000000.toInt()
            val hat = skin.getPixel((40 + x) * k, (8 + y) * k)
            val c = over(hat, base)
            for (dy in 0 until scale) for (dx in 0 until scale) out.setPixel(x * scale + dx, y * scale + dy, c)
        }
        return out
    }

    /** [top] over the opaque [base], by top's alpha. */
    internal fun over(top: Int, base: Int): Int {
        val a = (top ushr 24) and 0xFF
        if (a == 0) return base
        if (a == 255) return top
        fun ch(s: Int) = (((top shr s) and 0xFF) * a + ((base shr s) and 0xFF) * (255 - a)) / 255
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
