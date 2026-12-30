package com.xenoorigin.xenion.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import com.xenoorigin.xenion.R
import java.io.File

/**
 * The player's cape picture for Fenix Client. Whatever they pick is turned into a cape texture
 * (64×32 layout, or a 2:1 multiple) and saved as config/aqualis-cape.png in the game folder.
 * It stays on the phone: the game reads it from there and only draws it on your own player.
 */
object CapeArt {
    /** [art] = the outside, for the picker; [texture] = the full cape texture (the same one the game draws). */
    data class Preset(val id: String, val name: String, val art: Int, val texture: Int)

    val PRESETS = listOf(
        Preset("mark", "Fenix", R.drawable.cape_mark, R.drawable.cape_tex_mark),
    )
    /** The capes from the Shop, by item. */
    val SHOP = listOf(
        Preset("cape_ember", "Ember", R.drawable.cape_ember, R.drawable.cape_tex_ember),
        Preset("cape_night", "Night", R.drawable.cape_night, R.drawable.cape_tex_night),
        Preset("cape_forest", "Forest", R.drawable.cape_forest, R.drawable.cape_tex_forest),
        Preset("cape_blossom", "Blossom", R.drawable.cape_blossom, R.drawable.cape_tex_blossom),
    )
    fun of(id: String?): Preset? = (PRESETS + SHOP).firstOrNull { it.id == id }

    /** Designs from before there was one Fenix cape: shown as the Fenix cape. */
    val OLD = setOf("tide", "aurora", "frost", "abyss", "coral")

    /** The design id for a saved style: old designs become the Fenix cape. */
    fun style(saved: String?): String = when (saved) { null, in OLD -> "mark"; else -> saved }

    /**
     * Which cape the player wears, from the game settings: a preset id, a Shop cape, "custom", or null for none.
     * Same rule as the picker and the game: off unless "cape" is "1"; an unknown style means none.
     */
    fun chosen(values: Map<String, String>): String? {
        if (values["cape"] != "1") return null
        com.xenoorigin.xenion.engine.Wear.CAPE.worn(values)?.let { return it }
        val style = style(values["cape_style"])
        return if (style == "custom" || PRESETS.any { it.id == style }) style else null
    }

    /** The full cape texture to show on the 3D player in the app, or null for no cape; [trying]: a cape being tried on. */
    fun texture(context: Context, gameDir: File, trying: String? = null): Bitmap? = runCatching {
        when (val id = of(trying)?.id ?: chosen(com.xenoorigin.xenion.engine.ClientTools.read(gameDir))) {
            null -> null
            "custom" -> file(gameDir).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }?.takeIf { it.width == it.height * 2 }
            else -> of(id)!!.let { p ->
                BitmapFactory.decodeResource(context.resources, p.texture, BitmapFactory.Options().apply { inScaled = false })
            }
        }
    }.getOrNull()

    /** FULL: already a cape texture. LEGACY: the old 22×17 cape layout. PICTURE: any other picture, put on the outside. */
    enum class Kind { FULL, LEGACY, PICTURE, TOO_SMALL }

    private fun pow2(n: Int) = n > 0 && (n and (n - 1)) == 0

    fun kind(w: Int, h: Int): Kind = when {
        w == h * 2 && w in 64..2048 && pow2(w) -> Kind.FULL
        w * 17 == h * 22 && w % 22 == 0 && w / 22 in 1..16 -> Kind.LEGACY
        w < 10 || h < 16 -> Kind.TOO_SMALL
        else -> Kind.PICTURE
    }

    /** Largest power of two not above n (at least 1). */
    fun floorPow2(n: Int): Int { var p = 1; while (p * 2 <= n) p *= 2; return p }

    /** The centred part of a w×h picture with the cape's 10:16 shape. */
    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int)

    fun crop(w: Int, h: Int): Box =
        if (w * 16 > h * 10) { val cw = h * 10 / 16; Box((w - cw) / 2, 0, (w - cw) / 2 + cw, h) }
        else { val ch = w * 16 / 10; Box(0, (h - ch) / 2, w, (h - ch) / 2 + ch) }

    fun file(gameDir: File) = File(gameDir, "config/aqualis-cape.png")

    /** Reads the picture, makes it a cape and saves it. False if it can't be read. */
    fun save(context: Context, uri: Uri, gameDir: File): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth; val h = bounds.outHeight
        if (w <= 0 || h <= 0 || w > 8192 || h > 8192) return false
        val k = kind(w, h)
        if (k == Kind.TOO_SMALL) return false
        // big photos are read smaller; cape textures are read as they are
        val sample = if (k == Kind.PICTURE) floorPow2(maxOf(1, minOf(w / 320, h / 512))) else 1
        val src = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
        } ?: return false
        val out = when (k) {
            Kind.FULL -> src.copy(Bitmap.Config.ARGB_8888, false)
            Kind.LEGACY -> {
                val m = minOf(8, floorPow2(src.width / 22))
                Bitmap.createBitmap(64 * m, 32 * m, Bitmap.Config.ARGB_8888).also { b ->
                    Canvas(b).drawBitmap(src, null, Rect(0, 0, 22 * m, 17 * m), Paint())
                }
            }
            else -> fromPicture(src)
        }
        val f = file(gameDir)
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".part")
        tmp.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        true
    }.getOrDefault(false)

    /** A picture on the outside (80×128 at 8× scale, sharp up close), the rest in a darker shade of its colours. */
    private fun fromPicture(src: Bitmap): Bitmap {
        val s = 8
        val b = Bitmap.createBitmap(64 * s, 32 * s, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val avg = Bitmap.createScaledBitmap(src, 1, 1, true).getPixel(0, 0)
        val dark = Color.rgb(Color.red(avg) * 6 / 10, Color.green(avg) * 6 / 10, Color.blue(avg) * 6 / 10)
        val fill = Paint().apply { color = dark }
        c.drawRect(Rect(12 * s, 1 * s, 22 * s, 17 * s), fill) // inside
        c.drawRect(Rect(0, 1 * s, 1 * s, 17 * s), fill); c.drawRect(Rect(11 * s, 1 * s, 12 * s, 17 * s), fill) // sides
        c.drawRect(Rect(1 * s, 0, 21 * s, 1 * s), fill) // top and bottom
        val k = crop(src.width, src.height)
        // shrink big photos in halves first so the result stays sharp instead of grainy
        var part = Bitmap.createBitmap(src, k.left, k.top, k.right - k.left, k.bottom - k.top)
        while (part.width >= 20 * s * 2) {
            part = Bitmap.createScaledBitmap(part, part.width / 2, part.height / 2, true)
        }
        c.drawBitmap(part, null, Rect(1 * s, 1 * s, 11 * s, 17 * s), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return b
    }

    /** The outside of the saved own cape, for the picker. */
    fun preview(gameDir: File): Bitmap? = runCatching {
        val f = file(gameDir)
        if (!f.isFile) return null
        val b = BitmapFactory.decodeFile(f.path) ?: return null
        val u = b.width / 64f
        Bitmap.createBitmap(b, (1 * u).toInt(), (1 * u).toInt(), (10 * u).toInt().coerceAtLeast(1), (16 * u).toInt().coerceAtLeast(1))
    }.getOrNull()
}
