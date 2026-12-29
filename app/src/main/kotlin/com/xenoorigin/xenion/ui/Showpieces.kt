package com.xenoorigin.xenion.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.world.Exhibit
import com.xenoorigin.xenion.ui.world.Hall

/** The pictures things in the gallery carry: square for mods and packs, wide for textures and shaders. Made once, off the main thread. */
internal object Showpieces {
    private const val SIDE = 128
    private const val WIDE = 512
    /** The wide shapes' own proportions; the picture is cut to them, then stored at a size graphics chips like. */
    private const val ASPECT = 44f / 24.5f
    private val made = LruCache<String, Bitmap>(48)

    fun wide(h: Hall) = h == Hall.TEXTURES || h == Hall.SHADERS
    private fun key(h: Hall, p: Piece) = "${wide(h)} ${p.id} ${p.picture} ${p.icon}"
    fun cached(h: Hall, p: Piece): Bitmap? = made.get(key(h, p))
    /** A bundle is a crate of things, among the single cubes. */
    fun shape(p: Piece): Exhibit.Shape? = if (p.bundle != null) Exhibit.Shape.CRATE else null

    fun make(h: Hall, p: Piece, ctx: Context): Bitmap {
        cached(h, p)?.let { return it }
        val shot = if (wide(h)) p.picture?.let { ModIcons.load(it, ctx.cacheDir, WIDE) } else null
        val icon = if (shot == null) p.icon?.let { ModIcons.load(it, ctx.cacheDir) } else null
        val b = when {
            p.bundle != null -> bundle(p.bundle)
            p.own?.builtIn == true -> square(BitmapFactory.decodeResource(ctx.resources, R.drawable.logo_mark), 0xFF17090B.toInt(), 0.14f)
            wide(h) -> wide(shot, icon, p)
            icon != null -> square(icon, ground(p), 0f)
            else -> letter(Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888), p)
        }
        // without its picture (no internet yet) it is tried again next time
        if ((shot ?: icon) != null || p.bundle != null || p.own?.builtIn == true || p.icon == null && p.picture == null) made.put(key(h, p), b)
        return b
    }

    /** The project's colour, quiet enough to stand behind its icon. */
    private fun ground(p: Piece): Int {
        val hsv = FloatArray(3); Color.colorToHSV(p.colour ?: 0xFF6E5A5E.toInt(), hsv)
        return Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.7f).coerceAtMost(0.55f), 0.34f))
    }
    private val smooth get() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun square(icon: Bitmap, colour: Int, margin: Float): Bitmap {
        val b = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.drawColor(colour)
        val m = SIDE * margin; val room = SIDE - 2 * m; val k = room / maxOf(icon.width, icon.height)
        val w = icon.width * k; val h = icon.height * k
        c.drawBitmap(icon, null, RectF((SIDE - w) / 2, (SIDE - h) / 2, (SIDE + w) / 2, (SIDE + h) / 2), smooth)
        return b
    }

    private fun wide(shot: Bitmap?, icon: Bitmap?, p: Piece): Bitmap {
        val b = Bitmap.createBitmap(WIDE, WIDE / 2, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        if (shot != null) {
            val w = minOf(shot.width.toFloat(), shot.height * ASPECT); val h = w / ASPECT
            val x = ((shot.width - w) / 2).toInt(); val y = ((shot.height - h) / 2).toInt()
            c.drawBitmap(shot, Rect(x, y, x + w.toInt(), y + h.toInt()), Rect(0, 0, WIDE, WIDE / 2), smooth)
            return b
        }
        if (icon == null) return letter(b, p)
        c.drawColor(ground(p))
        // as wide as it will look high once the picture is on its shape
        val h = 176f; val w = h * (WIDE / (WIDE / 2f)) / ASPECT
        c.drawBitmap(icon, null, RectF((WIDE - w) / 2, (WIDE / 2 - h) / 2, (WIDE + w) / 2, (WIDE / 2 + h) / 2), smooth)
        return b
    }

    private fun letter(b: Bitmap, p: Piece): Bitmap {
        val c = Canvas(b); c.drawColor(ground(p))
        val t = smooth.apply { color = 0xFFE9DEE0.toInt(); textSize = b.height * 0.56f; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        c.drawText(p.title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?", b.width / 2f, b.height / 2f - (t.ascent() + t.descent()) / 2, t)
        return b
    }

    private fun bundle(x: Bundle): Bitmap {
        val b = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888); val c = Canvas(b); val s = SIDE / 24f
        val red = x == Bundle.FPS
        c.drawRect(0f, 0f, SIDE.toFloat(), SIDE.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, SIDE.toFloat(), if (red) 0xFFD8262C.toInt() else 0xFF5B6570.toInt(), if (red) 0xFF7E0E14.toInt() else 0xFF2B3138.toInt(), Shader.TileMode.CLAMP) })
        val shape = Path().apply {
            if (red) { moveTo(13.6f, 3f); lineTo(6f, 13.4f); lineTo(11.2f, 13.4f); lineTo(9.8f, 21f); lineTo(18f, 10.2f); lineTo(12.7f, 10.2f); close() }
            else for (i in 0..9) { val a = Math.toRadians(-90.0 + i * 36); val r = if (i % 2 == 0) 9.2 else 4.1; val px = (12 + r * Math.cos(a)).toFloat(); val py = (12.6 + r * Math.sin(a)).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py); if (i == 9) close() }
        }
        c.scale(s, s); c.drawPath(shape, smooth.apply { color = 0xFFFFF3EE.toInt() })
        return b
    }
}
