package com.xenoorigin.xenion.ui.pixel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R

private val Press = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private val SheenEase = CubicBezierEasing(0.22f, 0.85f, 0.36f, 1f)
val JetMono = FontFamily(androidx.compose.ui.text.font.Font(R.font.jetbrains_mono_medium, FontWeight.Medium))

/** มุมขั้นบันได 4px (§3.1 stepped) */
private fun stepped(px: Float): Shape = GenericShape { size, _ ->
    val w = size.width; val h = size.height; val s = px
    moveTo(s, 0f); lineTo(w - s, 0f); lineTo(w - s, s); lineTo(w, s); lineTo(w, h - s); lineTo(w - s, h - s)
    lineTo(w - s, h); lineTo(s, h); lineTo(s, h - s); lineTo(0f, h - s); lineTo(0f, s); lineTo(s, s); close()
}

/** ลดความสด 55% (เหมือน filter: saturate(0.45)) */
internal fun desat(c: Color): Color {
    val g = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return lerp(Color(g, g, g, c.alpha), c, 0.45f)
}

/** ลายเม็ดหมากรุก 8px (ช่อง 4px) ขาว/ดำ 4.5% */
internal fun DrawScope.pixelGrain(cell: Float) {
    var y = 0f; var row = 0
    val light = Color.White.copy(alpha = 0.045f); val dark = Color.Black.copy(alpha = 0.045f)
    while (y < size.height) {
        var x = 0f; var col = 0
        while (x < size.width) { drawRect(if ((row + col) % 2 == 0) dark else light, Offset(x, y), Size(cell, cell)); x += cell; col++ }
        y += cell; row++
    }
}

/**
 * ปุ่มพิกเซลของ Xenion (Xenion_Rounded_Pixel_Button_Spec.md)
 * บนจอสัมผัสไม่มี hover: แสงเฉียงจะกวาดตอนกดแทน; hover/lift ยังทำงานกับเมาส์ (DeX, Chromebook)
 */
@Composable
fun XenionButton(
    label: String,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.EMERALD,
    size: ButtonSize = ButtonSize.MD,
    cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    sublabel: String? = null,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    enableSheen: Boolean = true,
    enableHeroGlint: Boolean = false,
    enableParticles: Boolean = true,
    enableLift: Boolean = true,
    enableGrain: Boolean = true,
    enableSfx: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    val reduced = PixelFx.reducedMotion
    val live = enabled && !isLoading
    val down = pressed && live
    val hover = hovered && live && !down
    val lift = hover && enableLift && !reduced
    val dy by animateDpAsState(if (down) 3.dp else if (lift) (-2).dp else 0.dp, tween(90, easing = Press), label = "dy")
    val density = LocalDensity.current.density
    val particles = LocalParticles.current
    var bounds by remember { mutableStateOf(Rect.Zero) }

    // แสงเฉียง: x ซ้ายสุดของแถบเป็นสัดส่วนของความกว้าง (-0.65 → 1.35)
    val sweep = remember { Animatable(-0.65f) }
    LaunchedEffect(down, hover) {
        if (enableSheen && !reduced && (down || hover)) { sweep.snapTo(-0.65f); sweep.animateTo(1.35f, tween(480, easing = SheenEase)) }
    }
    val glint = remember { Animatable(0f) }
    LaunchedEffect(enableHeroGlint, reduced, live) {
        if (enableHeroGlint && !reduced && live) glint.animateTo(1f, infiniteRepeatable(tween(3800, easing = LinearEasing)))
        else glint.snapTo(0f)
    }

    val radius = when (cornerStyle) { CornerStyle.ROUNDED -> 10.dp; CornerStyle.EXTRA_ROUND -> 16.dp; CornerStyle.STEPPED -> 0.dp }
    val shape: Shape = if (cornerStyle == CornerStyle.STEPPED) stepped(4 * density) else RoundedCornerShape(radius)
    val base = when { !enabled -> desat(variant.base); hover -> variant.hover; else -> variant.base }
    val top = if (enabled) variant.top else desat(variant.top)
    val lip = if (enabled) variant.lip else desat(variant.lip)
    val lipDepth = size.lip.dp + if (lift) 1.dp else 0.dp

    Box(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
            .offset(y = dy)
            .defaultMinSize(minWidth = size.minWidth.dp)
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            // กรอบ rim (hover / โฟกัสคีย์บอร์ด) วาดนอกตัวปุ่ม
            .drawBehind {
                val showRim = (hover || (focused && live))
                if (showRim) {
                    val off = (if (focused && !hover) 2.dp else 1.dp).toPx(); val w = 2.dp.toPx()
                    val o = off + w / 2
                    drawRoundRect(variant.rim, Offset(-o, -o), Size(this.size.width + 2 * o, this.size.height + 2 * o), CornerRadius(radius.toPx() + o), style = Stroke(w))
                }
            }
            .clip(shape)
            .drawWithContent {
                drawRect(base)
                if (enableGrain) pixelGrain(4.dp.toPx())
                val bw = 2.dp.toPx()
                // เส้นในด้านบน: ตอนกดกลายเป็นเงาดำ 2px
                if (down) drawRect(Color.Black.copy(alpha = 0.22f), Offset(0f, bw), Size(this.size.width, 2.dp.toPx()))
                else drawRect(top, Offset(0f, bw), Size(this.size.width, 3.dp.toPx()))
                val lipPx = (if (down) 2.dp else lipDepth).toPx()
                drawRect(lip, Offset(0f, this.size.height - bw - lipPx), Size(this.size.width, lipPx))
                // แสงเฉียงสองแถบ ขอบคม
                val g = glint.value
                val gx = when { g < 0.76f -> null; g < 0.78f -> -0.65f; g < 0.94f -> -0.65f + (g - 0.78f) / 0.16f * 2f; else -> null }
                val sx = sweep.value.takeIf { it > -0.64f && it < 1.34f } ?: gx
                if (sx != null && live) drawSheen(sx)
                drawContent()
                // จุดแสงมุม 3×3 สองจุด
                val gl = 3.dp.toPx(); val gt = 5.dp.toPx(); val gs = 8.dp.toPx()
                val glintColor = Color.White.copy(alpha = 0.55f)
                drawRect(glintColor, Offset(gs, gt), Size(gl, gl))
                drawRect(glintColor, Offset(this.size.width - gs - gl, gt), Size(gl, gl))
                // ขอบนอก obsidian 2px
                if (cornerStyle == CornerStyle.STEPPED) drawPath(
                    stepped(4 * density).createOutline(this.size, layoutDirection, this).let { (it as androidx.compose.ui.graphics.Outline.Generic).path },
                    Surf.Outline, style = Stroke(bw * 2),
                ) else drawRoundRect(Surf.Outline, Offset(bw / 2, bw / 2), Size(this.size.width - bw, this.size.height - bw), CornerRadius(radius.toPx() - bw / 2), style = Stroke(bw))
            }
            .clickable(source, indication = null, enabled = live, role = Role.Button) {
                if (enableSfx) PixelSfx.click()
                if (enableParticles) particles.burst(bounds, variant.rim, density)
                onClick()
            }
            .padding(
                start = size.padSide.dp, end = size.padSide.dp,
                top = (if (down) size.pressTop else size.padTop).dp,
                bottom = (if (down) size.pressBottom else size.padBottom).dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val textColor = if (enabled) Color.White else desat(Color.White)
        val shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f * density), 0f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(contentAlignment = Alignment.Center) {
                // ป้าย "กำลังเปิด" ซ้อนทับป้ายเดิมที่โปร่งใส ความกว้างปุ่มจึงไม่เปลี่ยน
                Row(
                    Modifier.graphicsLayer { alpha = if (isLoading) 0f else 1f },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    icon?.invoke()
                    if (label.isNotEmpty()) BasicText(label, style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = size.font.sp, letterSpacing = 0.03.em, lineHeight = size.font.sp, color = textColor, shadow = shadow))
                }
                if (isLoading) LoadingDots(size.font, textColor, shadow)
            }
            if (sublabel != null) BasicText(sublabel, style = TextStyle(fontFamily = JetMono, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 10.sp, color = textColor.copy(alpha = 0.85f)))
        }
    }
}

/** แถบแสง skewX(-22°) กว้าง 42%: แถบหลัก 65% ขาว 24% + ช่องว่าง 4px + แถบรอง 22% ขาว 14% */
private fun DrawScope.drawSheen(left: Float) {
    val w = size.width; val h = size.height
    val bandW = w * 0.42f
    val x0 = w * left
    val top = -h * 0.1f; val bottom = h * 1.1f
    val skew = (bottom - top) * 0.404f // tan 22°
    fun band(x: Float, width: Float, a: Float) {
        val p = Path().apply {
            moveTo(x + skew / 2, top); lineTo(x + width + skew / 2, top)
            lineTo(x + width - skew / 2, bottom); lineTo(x - skew / 2, bottom); close()
        }
        drawPath(p, Color.White.copy(alpha = a))
    }
    band(x0, bandW * 0.65f, 0.24f)
    band(x0 + bandW * 0.65f + 4.dp.toPx(), bandW * 0.22f, 0.14f)
}

@Composable
private fun LoadingDots(font: Int, color: Color, shadow: Shadow) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(4f, infiniteRepeatable(tween(1200, easing = LinearEasing))) }
    val n = t.value.toInt().coerceIn(0, 3)
    BasicText("LAUNCHING" + ".".repeat(n) + " ".repeat(3 - n), style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = (font * 0.8f).sp, color = color, shadow = shadow))
}

/** ป้ายพิกเซลเล็ก (ไม่กดได้) เช่น FABRIC: หน้าตาเดียวกับปุ่ม sm */
@Composable
fun PixelBadge(label: String, variant: ButtonVariant, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    Box(
        modifier.clip(RoundedCornerShape(7.dp)).drawWithContent {
            drawRect(variant.base); pixelGrain(4.dp.toPx())
            val bw = 2.dp.toPx()
            drawRect(variant.top, Offset(0f, bw), Size(size.width, 2.dp.toPx()))
            drawRect(variant.lip, Offset(0f, size.height - bw - 3.dp.toPx()), Size(size.width, 3.dp.toPx()))
            drawContent()
            drawRoundRect(Surf.Outline, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(7.dp.toPx() - bw / 2), style = Stroke(bw))
        }.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 8.dp),
    ) {
        BasicText(label, style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 11.sp, color = Color.White, shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f * density), 0f)))
    }
}

/** ช่องวัสดุสี่เหลี่ยมเล็ก (ไอคอนบนการ์ด/เมนู): พื้นวัสดุ + เส้นบน + ขอบล่าง 3D + ขอบ obsidian */
@Composable
fun MaterialTile(variant: ButtonVariant, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(7.dp)).drawWithContent {
            drawRect(variant.base); pixelGrain(4.dp.toPx())
            val bw = 2.dp.toPx()
            drawRect(variant.top, Offset(0f, bw), Size(size.width, 2.dp.toPx()))
            drawRect(variant.lip, Offset(0f, size.height - bw - 3.dp.toPx()), Size(size.width, 3.dp.toPx()))
            drawContent()
            drawRoundRect(Surf.Outline, Offset(bw / 2, bw / 2), Size(size.width - bw, size.height - bw), CornerRadius(7.dp.toPx() - bw / 2), style = Stroke(bw))
        }.padding(bottom = 2.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}
