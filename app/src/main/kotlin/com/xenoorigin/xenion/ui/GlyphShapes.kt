package com.xenoorigin.xenion.ui

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser

/**
 * The solid icons of the app's main places (the tabs, coins and Play), on a 24 unit grid: full, rounded
 * shapes with their details cut out, so they stay clear when small and over any background. Each is
 * made once, the first time it is drawn.
 */
internal object GlyphShapes {
    private val made = HashMap<Glyph, androidx.compose.ui.graphics.Path?>()

    /** The shape of [g], or null for the icons drawn with lines. */
    fun of(g: Glyph): androidx.compose.ui.graphics.Path? = synchronized(made) { made.getOrPut(g) { draw(g)?.asComposePath() } }

    private fun path(d: String): Path = PathParser().parsePathString(d).toPath().asAndroidPath()
    private fun round(l: Float, t: Float, r: Float, b: Float, c: Float) = Path().apply { addRoundRect(RectF(l, t, r, b), c, c, Path.Direction.CW) }
    private fun disc(x: Float, y: Float, r: Float) = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
    private fun egg(x: Float, y: Float, rx: Float, ry: Float) = Path().apply { addOval(RectF(x - rx, y - ry, x + rx, y + ry), Path.Direction.CW) }
    /** [d] as a line [wide] across with round ends, turned into a shape. */
    private fun line(d: String, wide: Float) = Path().also { out ->
        // worked out larger, or its curves come out as corners
        val big = path(d).apply { transform(Matrix().apply { setScale(32f, 32f) }) }
        Paint().apply { style = Paint.Style.STROKE; strokeWidth = wide * 32f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }.getFillPath(big, out)
        out.transform(Matrix().apply { setScale(1 / 32f, 1 / 32f) })
    }
    private infix fun Path.and(o: Path) = Path(this).apply { op(o, Path.Op.UNION) }
    private infix fun Path.cut(o: Path) = Path(this).apply { op(o, Path.Op.DIFFERENCE) }
    private infix fun Path.within(o: Path) = Path(this).apply { op(o, Path.Op.INTERSECT) }
    private fun Path.turned(deg: Float) = apply { transform(Matrix().apply { setRotate(deg, 12f, 12f) }) }

    private fun draw(g: Glyph): Path? = when (g) {
        Glyph.HOME -> path("M10.35 2.95 a2.6 2.6 0 0 1 3.3 0 l6.9 5.6 a2.7 2.7 0 0 1 1 2.1 V18.4 a2.8 2.8 0 0 1 -2.8 2.8 H5.25 a2.8 2.8 0 0 1 -2.8 -2.8 V10.65 a2.7 2.7 0 0 1 1 -2.1 Z") cut
            path("M9.1 22 V16.2 a1.9 1.9 0 0 1 1.9 -1.9 h2 a1.9 1.9 0 0 1 1.9 1.9 V22 Z")
        // a ball with its ring passing in front of it
        Glyph.PLANET -> {
            val ring = egg(12f, 12.2f, 11.9f, 4.1f) cut egg(12f, 11.7f, 9.5f, 2.2f)
            val front = round(0f, 12f, 24f, 24f, 0f); val ball = disc(12f, 12f, 7.6f)
            val gap = (egg(12f, 12.3f, 13f, 5.3f) cut egg(12f, 11.2f, 8.3f, 1.5f)) within front
            ((ball cut gap) and (ring cut (disc(12f, 12f, 8.9f) cut front))).turned(-24f)
        }
        Glyph.MODS -> path("M5.7 6.7 H7.75 A2.75 2.75 0 1 1 12.95 6.7 H15 A2.5 2.5 0 0 1 17.5 9.2 V11.25 A2.75 2.75 0 1 1 17.5 16.45 V18.5 A2.5 2.5 0 0 1 15 21 H5.7 A2.5 2.5 0 0 1 3.2 18.5 V16.2 A2.55 2.55 0 1 0 3.2 11.5 V9.2 A2.5 2.5 0 0 1 5.7 6.7 Z")
        Glyph.STORE -> ((path("M6.1 7.6 h11.8 a2.2 2.2 0 0 1 2.2 2 l.75 8.5 a2.8 2.8 0 0 1 -2.8 3.1 H5.95 a2.8 2.8 0 0 1 -2.8 -3.1 l.75 -8.5 a2.2 2.2 0 0 1 2.2 -2 Z")) and
            line("M8.3 8.6 V6.6 a3.7 3.7 0 0 1 7.4 0 V8.6", 2f)) cut line("M8.4 11.7 a3.6 3.6 0 0 0 7.2 0", 1.9f)
        Glyph.PEOPLE -> {
            val front = disc(8.9f, 7.9f, 3.9f) and path("M1.9 18.9 C1.9 15.5 4.9 13.3 8.9 13.3 S15.9 15.5 15.9 18.9 A2 2 0 0 1 13.9 20.9 H3.9 A2 2 0 0 1 1.9 18.9 Z")
            val back = (disc(16.7f, 8.4f, 3.2f) cut disc(8.9f, 7.9f, 5.3f)) and
                path("M16.9 13.4 C20 13.4 22.3 15.6 22.3 18.9 A2 2 0 0 1 20.3 20.9 H17.1 C17.3 20.3 17.4 19.6 17.4 18.9 C17.4 16.9 16.6 15.2 15.2 13.7 C15.8 13.5 16.3 13.4 16.9 13.4 Z")
            front and back
        }
        Glyph.NEWS -> ((round(2.4f, 3.6f, 17.2f, 20.6f, 2.6f) and path("M18.5 8.4 H19.4 A2.2 2.2 0 0 1 21.6 10.6 V18 A2.6 2.6 0 0 1 19 20.6 H17.6 C18.2 19.9 18.5 19 18.5 18 Z")) cut
            round(5.3f, 6.6f, 9.7f, 11f, 1f)) cut (line("M12 7.6 H14.2", 1.7f) and line("M12 10.2 H14.2", 1.7f) and line("M6.2 13.8 H14", 1.7f) and line("M6.2 17 H11", 1.7f))
        Glyph.SETTINGS -> {
            var gear = disc(12f, 12f, 7.9f)
            for (k in 0 until 4) gear = gear and round(9.9f, 1.7f, 14.1f, 22.3f, 1.5f).turned(k * 45f)
            gear cut disc(12f, 12f, 3.4f)
        }
        // the mark of the app on a coin
        Glyph.COIN -> disc(12f, 12f, 9.8f) cut path("M12 5.6 C12.55 9.9 14.1 11.45 18.4 12 C14.1 12.55 12.55 14.1 12 18.4 C11.45 14.1 9.9 12.55 5.6 12 C9.9 11.45 11.45 9.9 12 5.6 Z")
        Glyph.PLAY -> path("M6.6 5.1 A2.1 2.1 0 0 1 9.8 3.3 L20.2 10.2 A2.1 2.1 0 0 1 20.2 13.8 L9.8 20.7 A2.1 2.1 0 0 1 6.6 18.9 Z")
        else -> null
    }
}
