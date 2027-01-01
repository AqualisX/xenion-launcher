package com.xenoorigin.xenion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Glyph { HOME, PROFILES, MODS, SKINS, SETTINGS, PLAY, UP, PLUS, FOLDER, ACCOUNTS, DOWNLOAD, RIGHT, IMAGE, CLOCK, INFO, CLOSE, CHECK, SEARCH, EXTERNAL, STORE, NEWS, PALETTE, GAMEPAD, DISPLAY, TOUCH, CHIP, SHIELD, COIN, PEOPLE, PLANET, PENCIL, LEFT, MIC, MIC_OFF, ENDLESS }

/** ไอคอนเส้นเรียบของ Fenix */
@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier) { drawGlyph(glyph, color) }
}

/** For a colour that changes over time: only the icon is drawn again, nothing is made again. */
@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier, color: () -> Color) {
    Canvas(modifier) { drawGlyph(glyph, color()) }
}

private const val PUZZLE = "M3.5 6.5 h4.5 a2.5 2.5 0 1 1 5 0 H17.5 v4.5 a2.5 2.5 0 1 1 0 5 V19.5 H3.5 Z"

/** ไอคอนเส้นเรียบ (วาดบนตาราง 24 หน่วย เส้นหนา 2 ปลายมน) */
private fun DrawScope.drawGlyph(g: Glyph, c: Color) {
    val u = size.minDimension / 24f
    val ox = (size.width - 24f * u) / 2; val oy = (size.height - 24f * u) / 2
    fun P(vararg pts: Float) = androidx.compose.ui.graphics.Path().apply {
        moveTo(ox + pts[0] * u, oy + pts[1] * u)
        var i = 2
        while (i < pts.size) { lineTo(ox + pts[i] * u, oy + pts[i + 1] * u); i += 2 }
    }
    val st = Stroke(width = 2.1f * u, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    fun line(vararg pts: Float) = drawPath(P(*pts), c, style = st)
    fun shape(vararg pts: Float) = drawPath(P(*pts).apply { close() }, c, style = st)
    fun ring(x: Float, y: Float, r: Float) = drawCircle(c, r * u, Offset(ox + x * u, oy + y * u), style = st)
    when (g) {
        Glyph.HOME -> { line(3f, 11f, 12f, 3.5f, 21f, 11f); line(5.5f, 9.5f, 5.5f, 20f, 18.5f, 20f, 18.5f, 9.5f); line(10f, 20f, 10f, 15f, 14f, 15f, 14f, 20f) }
        Glyph.PROFILES -> { shape(12f, 3.5f, 21f, 8f, 12f, 12.5f, 3f, 8f); line(3f, 12.5f, 12f, 17f, 21f, 12.5f); line(3f, 16.5f, 12f, 21f, 21f, 16.5f) }
        // ชิ้นจิ๊กซอว์ = ส่วนเสริม
        Glyph.MODS -> drawPath(
            androidx.compose.ui.graphics.vector.PathParser().parsePathString(PUZZLE).toPath().apply {
                transform(androidx.compose.ui.graphics.Matrix().apply { translate(ox, oy); scale(u, u) })
            },
            c, style = st,
        )
        Glyph.SKINS -> shape(8.5f, 3.5f, 3.5f, 7f, 5.5f, 11f, 8f, 10f, 8f, 20.5f, 16f, 20.5f, 16f, 10f, 18.5f, 11f, 20.5f, 7f, 15.5f, 3.5f, 12f, 5.5f)
        Glyph.SETTINGS -> {
            ring(12f, 12f, 3.2f); ring(12f, 12f, 7.2f)
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0); val cs = Math.cos(a).toFloat(); val sn = Math.sin(a).toFloat()
                line(12f + cs * 7.6f, 12f + sn * 7.6f, 12f + cs * 10f, 12f + sn * 10f)
            }
        }
        Glyph.PLAY -> drawPath(P(7.5f, 4.5f, 19.5f, 12f, 7.5f, 19.5f).apply { close() }, c)
        Glyph.UP -> line(5f, 15f, 12f, 8f, 19f, 15f)
        Glyph.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
        Glyph.FOLDER -> shape(3f, 5f, 9.5f, 5f, 11.5f, 7.5f, 21f, 7.5f, 21f, 19.5f, 3f, 19.5f)
        Glyph.ACCOUNTS -> {
            ring(12f, 8.5f, 3.8f)
            drawArc(c, 180f, 180f, false, Offset(ox + 5f * u, oy + 14.5f * u), Size(14f * u, 11f * u), style = st)
        }
        Glyph.PEOPLE -> {
            ring(9f, 8.5f, 3.3f)
            drawArc(c, 180f, 180f, false, Offset(ox + 3f * u, oy + 14.5f * u), Size(12f * u, 10f * u), style = st)
            line(15f, 5.6f, 15.6f, 5.4f); ring(16.5f, 8.8f, 2.7f)
            drawArc(c, 200f, 160f, false, Offset(ox + 13.5f * u, oy + 14.8f * u), Size(8.5f * u, 8f * u), style = st)
        }
        Glyph.DOWNLOAD -> { line(12f, 3.5f, 12f, 15f); line(7f, 10.5f, 12f, 15.5f, 17f, 10.5f); line(4.5f, 20f, 19.5f, 20f) }
        Glyph.MIC, Glyph.MIC_OFF -> {
            drawRoundRect(c, Offset(ox + 9f * u, oy + 3f * u), Size(6f * u, 11f * u), androidx.compose.ui.geometry.CornerRadius(3f * u), style = st)
            drawArc(c, 0f, 180f, false, Offset(ox + 5.5f * u, oy + 5f * u), Size(13f * u, 12.5f * u), style = st)
            line(12f, 17.5f, 12f, 21f); line(8.5f, 21f, 15.5f, 21f)
            if (g == Glyph.MIC_OFF) line(4f, 4f, 20f, 20f)
        }
        Glyph.LEFT -> line(15f, 5f, 8f, 12f, 15f, 19f)
        Glyph.PENCIL -> { shape(4f, 20f, 5f, 15.5f, 16.5f, 4f, 20f, 7.5f, 8.5f, 19f); line(13.8f, 6.7f, 17.3f, 10.2f) }
        Glyph.PLANET -> {
            ring(12f, 12f, 5.6f)
            drawPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M6.9 9.6 C3.6 12.6 1.9 15.4 2.7 16.5 C3.9 18.2 9.4 16.3 14.4 12.8 C19.4 9.3 22.4 5.5 21.2 3.9 C20.4 2.8 17.4 3.5 13.9 5.4").toPath()
                .apply { transform(androidx.compose.ui.graphics.Matrix().apply { translate(ox, oy); scale(u, u) }) }, c, style = st)
        }
        Glyph.RIGHT -> line(9f, 5f, 16f, 12f, 9f, 19f)
        Glyph.IMAGE -> { shape(3f, 4.5f, 21f, 4.5f, 21f, 19.5f, 3f, 19.5f); ring(8.5f, 9.5f, 1.6f); line(3.5f, 17f, 9f, 12f, 13f, 16f, 16f, 13.5f, 20.5f, 17.5f) }
        Glyph.CLOCK -> { ring(12f, 12f, 9f); line(12f, 7f, 12f, 12f, 15.5f, 14f) }
        Glyph.INFO -> { ring(12f, 12f, 9f); line(12f, 11f, 12f, 16.5f); drawCircle(c, 1.35f * u, Offset(ox + 12f * u, oy + 7.6f * u)) }
        Glyph.CLOSE -> { line(6.5f, 6.5f, 17.5f, 17.5f); line(17.5f, 6.5f, 6.5f, 17.5f) }
        Glyph.CHECK -> line(5f, 12.5f, 10f, 17.5f, 19f, 7f)
        Glyph.SEARCH -> { ring(10.5f, 10.5f, 6.5f); line(15.5f, 15.5f, 20f, 20f) }
        Glyph.EXTERNAL -> { line(14f, 4f, 20f, 4f, 20f, 10f); line(20f, 4f, 11f, 13f); line(18f, 14f, 18f, 20f, 4f, 20f, 4f, 6f, 10f, 6f) }
        Glyph.NEWS -> { shape(3.5f, 5f, 17f, 5f, 17f, 19.5f, 3.5f, 19.5f); line(17f, 9f, 20.5f, 9f, 20.5f, 19.5f, 17f, 19.5f); shape(6.5f, 8f, 10f, 8f, 10f, 11.5f, 6.5f, 11.5f); line(12.5f, 8.5f, 14f, 8.5f); line(12.5f, 11.5f, 14f, 11.5f); line(6.5f, 15.5f, 14f, 15.5f) }
        Glyph.PALETTE -> {
            drawPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M12 3.5 a8.5 8.5 0 1 0 0 17 c1.4 0 1.9 -1.1 1.4 -2.1 c-0.6 -1.2 0.2 -2.4 1.6 -2.4 H17 a3.5 3.5 0 0 0 3.5 -3.5 C20.5 7.3 16.7 3.5 12 3.5 Z").toPath()
                .apply { transform(androidx.compose.ui.graphics.Matrix().apply { translate(ox, oy); scale(u, u) }) }, c, style = st)
            for ((x, y) in listOf(7.5f to 11f, 10f to 7.3f, 14.5f to 7.3f)) drawCircle(c, 1.3f * u, Offset(ox + x * u, oy + y * u))
        }
        Glyph.GAMEPAD -> {
            drawRoundRect(c, Offset(ox + 2.5f * u, oy + 7f * u), Size(19f * u, 11f * u), androidx.compose.ui.geometry.CornerRadius(5f * u), style = st)
            line(7.5f, 10.5f, 7.5f, 14.5f); line(5.5f, 12.5f, 9.5f, 12.5f)
            drawCircle(c, 1.2f * u, Offset(ox + 15.5f * u, oy + 11.3f * u)); drawCircle(c, 1.2f * u, Offset(ox + 17.8f * u, oy + 13.7f * u))
        }
        Glyph.DISPLAY -> { shape(3f, 4.5f, 21f, 4.5f, 21f, 16f, 3f, 16f); line(12f, 16f, 12f, 20f); line(8f, 20f, 16f, 20f) }
        Glyph.TOUCH -> {
            ring(12f, 9f, 2.6f)
            drawArc(c, 200f, 140f, false, Offset(ox + 5.5f * u, oy + 2.5f * u), Size(13f * u, 13f * u), style = st)
            line(12f, 12f, 12f, 20.5f); line(9f, 17.5f, 12f, 20.5f, 15f, 17.5f)
        }
        Glyph.CHIP -> {
            shape(7f, 7f, 17f, 7f, 17f, 17f, 7f, 17f); shape(10f, 10f, 14f, 10f, 14f, 14f, 10f, 14f)
            for (k in listOf(9.5f, 14.5f)) { line(k, 3.5f, k, 7f); line(k, 17f, k, 20.5f); line(3.5f, k, 7f, k); line(17f, k, 20.5f, k) }
        }
        Glyph.SHIELD -> { shape(12f, 3f, 19.5f, 6f, 19.5f, 11.5f, 18f, 16f, 12f, 21f, 6f, 16f, 4.5f, 11.5f, 4.5f, 6f); line(8.8f, 12f, 11.2f, 14.4f, 15.4f, 9.8f) }
        Glyph.COIN -> { ring(12f, 12f, 8.5f); ring(12f, 12f, 4.5f) }
        Glyph.ENDLESS -> drawPath(androidx.compose.ui.graphics.vector.PathParser().parsePathString("M12 12 C10 8.6 8.4 7.5 6.6 7.5 A4.5 4.5 0 0 0 6.6 16.5 C8.4 16.5 10 15.4 12 12 C14 8.6 15.6 7.5 17.4 7.5 A4.5 4.5 0 0 1 17.4 16.5 C15.6 16.5 14 15.4 12 12 Z").toPath()
            .apply { transform(androidx.compose.ui.graphics.Matrix().apply { translate(ox, oy); scale(u, u) }) }, c, style = st)
        Glyph.STORE -> { shape(4.5f, 8f, 19.5f, 8f, 18.5f, 20.5f, 5.5f, 20.5f); line(8.5f, 10.5f, 8.5f, 6.5f, 10f, 4f, 14f, 4f, 15.5f, 6.5f, 15.5f, 10.5f) }
    }
}
