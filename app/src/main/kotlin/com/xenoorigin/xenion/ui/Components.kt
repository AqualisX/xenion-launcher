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

enum class Glyph { HOME, PROFILES, MODS, SKINS, SETTINGS, PLAY, UP, PLUS, FOLDER, ACCOUNTS, DOWNLOAD, RIGHT, IMAGE, CLOCK }

/** ไอคอนพิกเซล 12×12 ขอบคม (shape-rendering: crispEdges) วาดเป็นช่องสี่เหลี่ยม */
@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier) { drawGlyph(glyph, color) }
}

private val GLYPHS: Map<Glyph, List<String>> = mapOf(
    Glyph.HOME to listOf(
        ".....##.....", "....####....", "...######...", "..########..", ".##########.", "############",
        "..########..", "..###..###..", "..###..###..", "..###..###..", "..###..###..", "............"),
    Glyph.PROFILES to listOf(
        "............", ".####..####.", ".####..####.", ".####..####.", ".####..####.", "............",
        "............", ".####..####.", ".####..####.", ".####..####.", ".####..####.", "............"),
    Glyph.MODS to listOf(
        "............", ".####..####.", ".####..####.", ".####..####.", ".####..####.", "............",
        "............", ".####..####.", ".####..####.", ".####..####.", ".####..####.", "............"),
    Glyph.SKINS to listOf(
        "...##..##...", ".####..####.", "############", "############", "##.######.##", "...######...",
        "...######...", "...######...", "...######...", "...######...", "...######...", "............"),
    Glyph.SETTINGS to listOf(
        ".....##.....", ".##..##..##.", ".##########.", "..########..", ".####..####.", "#####..#####",
        "#####..#####", ".####..####.", "..########..", ".##########.", ".##..##..##.", ".....##....."),
    Glyph.PLAY to listOf(
        "..##........", "..####......", "..######....", "..########..", "..#########.", "..##########",
        "..##########", "..#########.", "..########..", "..######....", "..####......", "..##........"),
    Glyph.UP to listOf(
        "............", "............", ".....##.....", "....####....", "...######...", "..########..",
        ".##########.", "############", "............", "............", "............", "............"),
    Glyph.PLUS to listOf(
        "............", ".....##.....", ".....##.....", ".....##.....", ".....##.....", ".##########.",
        ".##########.", ".....##.....", ".....##.....", ".....##.....", ".....##.....", "............"),
    Glyph.FOLDER to listOf(
        "............", "#####.......", "######......", "############", "############", "##........##",
        "############", "############", "############", "############", "############", "............"),
    Glyph.ACCOUNTS to listOf(
        "....####....", "...######...", "...######...", "...######...", "....####....", "............",
        "..########..", ".##########.", "############", "############", "############", "............"),
    Glyph.DOWNLOAD to listOf(
        ".....##.....", ".....##.....", ".....##.....", ".....##.....", "..########..", "...######...",
        "....####....", ".....##.....", "............", "##........##", "############", "############"),
    Glyph.RIGHT to listOf(
        "............", "...##.......", "...####.....", "...######...", "...#######..", "...########.",
        "...########.", "...#######..", "...######...", "...####.....", "...##.......", "............"),
    Glyph.IMAGE to listOf(
        "............", "############", "#..........#", "#.##.......#", "#.##.......#", "#.......#..#",
        "#......###.#", "#..#..######", "#.###.######", "############", "............", "............"),
    Glyph.CLOCK to listOf(
        "....####....", "..##....##..", ".#........#.", ".#...#....#.", "#....#.....#", "#....#.....#",
        "#....####..#", "#..........#", ".#........#.", ".#........#.", "..##....##..", "....####...."),
)

/** ไอคอนหยุด (สี่เหลี่ยมทึบ) สำหรับปุ่ม STOP */
val STOP_GLYPH = List(12) { if (it in 2..9) "..########.." else "............" }

fun DrawScope.drawPixels(rows: List<String>, c: Color) {
    val n = rows.size
    val cell = kotlin.math.floor(size.minDimension / n).coerceAtLeast(1f)
    val ox = kotlin.math.floor((size.width - cell * n) / 2); val oy = kotlin.math.floor((size.height - cell * n) / 2)
    rows.forEachIndexed { y, row -> row.forEachIndexed { x, ch -> if (ch == '#') drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(cell, cell)) } }
}

private fun DrawScope.drawGlyph(g: Glyph, c: Color) = drawPixels(GLYPHS.getValue(g), c)
