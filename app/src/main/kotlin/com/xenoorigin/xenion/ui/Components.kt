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

/** ปุ่มหนาแบบปุ่มเกม: มีขอบล่างเข้ม กดแล้วยุบลง */
@Composable
fun ChunkyButton(
    face: Color,
    lip: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lipDepth: Dp = 5.dp,
    outline: Color? = null,
    description: String? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth = if (pressed && enabled) 1.dp else lipDepth
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier
            .then(if (outline != null) Modifier.border(3.dp, outline, RoundedCornerShape(9.dp)).padding(3.dp) else Modifier)
            .clip(shape)
            .background(if (enabled) lip else Xc.CardLine)
            .semantics { if (description != null) contentDescription = description }
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier
                .offset(y = lipDepth - depth)
                .padding(bottom = depth)
                .clip(shape)
                .background(if (enabled) face else Xc.Card)
                .fillMaxWidth()
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
fun XCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Xc.Card)
            .border(2.dp, Xc.CardLine, RoundedCornerShape(10.dp)),
    ) { content() }
}

/** แถบความคืบหน้าแบบช่องพิกเซล; fraction = null = วิ่งไม่รู้จบ (แสดงเป็นช่องสลับ) */
@Composable
fun PixelProgress(fraction: Float?, modifier: Modifier = Modifier, segments: Int = 20) {
    Canvas(modifier.height(8.dp)) {
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (segments - 1)) / segments
        val filled = fraction?.let { (it * segments).toInt() }
        for (i in 0 until segments) {
            val on = filled?.let { i < it } ?: (i % 3 == 0)
            drawRect(if (on) Xc.Orange else Xc.CardLine, Offset(i * (w + gap), 0f), Size(w, size.height))
        }
    }
}

enum class Glyph { HOME, PROFILES, MODS, SKINS, SETTINGS, PLAY, UP, PLUS, FOLDER, ACCOUNTS, DOWNLOAD, RIGHT }

/** ไอคอนลายเส้นหนา วาดด้วย Canvas (ไม่ใช้ชุดไอคอนภายนอก) */
@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier) { drawGlyph(glyph, color) }
}

private fun DrawScope.drawGlyph(g: Glyph, c: Color) {
    val u = size.width / 24f
    val st = Stroke(width = 2.2f * u, cap = StrokeCap.Square)
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, p(x1, y1), p(x2, y2), st.width, StrokeCap.Square)
    fun box(x: Float, y: Float, w: Float, h: Float) = drawRect(c, p(x, y), Size(w * u, h * u), style = st)
    when (g) {
        Glyph.HOME -> { line(3f, 11f, 12f, 4f); line(12f, 4f, 21f, 11f); box(5f, 11f, 14f, 9f) }
        Glyph.PROFILES -> { box(4f, 4f, 7f, 7f); box(13f, 4f, 7f, 7f); box(4f, 13f, 7f, 7f); box(13f, 13f, 7f, 7f) }
        Glyph.MODS -> { box(5f, 5f, 14f, 14f); line(5f, 12f, 19f, 12f); line(12f, 5f, 12f, 19f) }
        Glyph.SKINS -> { line(8f, 4f, 16f, 4f); line(8f, 4f, 3f, 8f); line(16f, 4f, 21f, 8f); line(3f, 8f, 6f, 11f); line(21f, 8f, 18f, 11f); box(7f, 9f, 10f, 11f) }
        Glyph.SETTINGS -> {
            drawCircle(c, 3.2f * u, p(12f, 12f), style = st)
            line(12f, 2f, 12f, 6f); line(12f, 18f, 12f, 22f); line(2f, 12f, 6f, 12f); line(18f, 12f, 22f, 12f)
            line(5f, 5f, 8f, 8f); line(16f, 16f, 19f, 19f); line(5f, 19f, 8f, 16f); line(16f, 8f, 19f, 5f)
        }
        Glyph.PLAY -> {
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(7f * u, 4.5f * u); lineTo(19f * u, 12f * u); lineTo(7f * u, 19.5f * u); close() }
            drawPath(path, c)
        }
        Glyph.UP -> {
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(5f * u, 15f * u); lineTo(12f * u, 8f * u); lineTo(19f * u, 15f * u); close() }
            drawPath(path, c)
        }
        Glyph.PLUS -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
        Glyph.FOLDER -> {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(3f * u, 6f * u); lineTo(10f * u, 6f * u); lineTo(12f * u, 8f * u); lineTo(21f * u, 8f * u)
                lineTo(21f * u, 19f * u); lineTo(3f * u, 19f * u); close()
            }
            drawPath(path, c)
        }
        Glyph.ACCOUNTS -> {
            drawCircle(c, 3.6f * u, p(9f, 8f)); drawCircle(c, 3f * u, p(16.5f, 8.5f))
            drawRect(c, p(3f, 14f), Size(12f * u, 5.5f * u)); drawRect(c, p(14f, 14.5f), Size(7f * u, 5f * u))
        }
        Glyph.DOWNLOAD -> { line(12f, 3f, 12f, 14f); line(7f, 10f, 12f, 15f); line(17f, 10f, 12f, 15f); line(5f, 20f, 19f, 20f) }
        Glyph.RIGHT -> {
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(9f * u, 6f * u); lineTo(16f * u, 12f * u); lineTo(9f * u, 18f * u); close() }
            drawPath(path, c)
        }
    }
}

@Composable
fun RailButton(glyph: Glyph, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .background(Color.Transparent)
            .semantics { contentDescription = label }
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.align(Alignment.CenterStart).offset(x = (-10).dp).size(3.dp, 24.dp).background(Xc.theme.bar))
        GlyphIcon(glyph, if (selected) Xc.Text else Xc.theme.idle)
    }
}
