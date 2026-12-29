package com.xenoorigin.xenion.ui.pixel

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R

val JetMono = FontFamily(androidx.compose.ui.text.font.Font(R.font.jetbrains_mono_medium, FontWeight.Medium))

/** ลดความสดของสี (ปุ่มที่กดไม่ได้) */
internal fun desat(c: Color): Color {
    val g = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return lerp(Color(g, g, g, c.alpha), c, 0.45f)
}

/** สีพื้นของปุ่มแบบกระจก (SLATE) ต่างจากแบบสีทึบ */
private val ButtonVariant.isGlass get() = this == ButtonVariant.SLATE

/**
 * ปุ่มของ Fenix: สีเดียวเต็ม มีเส้นแสงบางๆ จากด้านบน กดแล้วยุบแบบสปริง; SLATE = ปุ่มกระจกใส
 * มุม ฟอนต์ และแบบปุ่ม (เต็ม / กระจก / เส้นขอบ) ตามที่ผู้เล่นเลือกใน Appearance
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
    val focused by source.collectIsFocusedAsState()
    val reduced = PixelFx.reducedMotion
    val live = enabled && !isLoading
    val down = pressed && live
    val scale by animateFloatAsState(if (down) 0.96f else 1f, spring(0.6f, Spring.StiffnessMedium), label = "scale")
    val density = LocalDensity.current.density
    val particles = LocalParticles.current
    var bounds by remember { mutableStateOf(Rect.Zero) }


    // a ring of light that spreads from where your finger touched
    var pressAt by remember { mutableStateOf(Offset.Unspecified) }
    val ripple = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(source, reduced) {
        source.interactions.collect { i ->
            if (i is androidx.compose.foundation.interaction.PressInteraction.Press && !reduced) {
                pressAt = i.pressPosition
                launch { ripple.snapTo(0f); ripple.animateTo(1f, androidx.compose.animation.core.tween(560, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
            }
        }
    }

    val x = com.xenoorigin.xenion.ui.Xc
    val radius = 12.dp * x.corners.times
    val shape = RoundedCornerShape(radius)
    val glass = variant.isGlass
    // filled, tinted glass or just an outline: the player's choice for every coloured button
    val look = if (glass) com.xenoorigin.xenion.ui.ButtonKind.GLASS else x.buttons
    val top = if (enabled) variant.top else desat(variant.top)
    val base = if (enabled) (if (down) variant.hover else variant.base) else desat(variant.base)

    Box(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f; scaleX = scale; scaleY = scale }
            .defaultMinSize(minWidth = size.minWidth.dp)
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .drawBehind {
                if (focused && live) {
                    val o = 3.dp.toPx()
                    drawRoundRect(variant.rim, Offset(-o, -o), Size(this.size.width + 2 * o, this.size.height + 2 * o), CornerRadius(radius.toPx() + o), style = Stroke(2.dp.toPx()))
                }
            }
            .clip(shape)
            .background(
                when {
                    glass -> x.faint(if (down) 0.13f else 0.07f)
                    look == com.xenoorigin.xenion.ui.ButtonKind.GLASS -> base.copy(alpha = if (down) 0.46f else 0.34f)
                    look == com.xenoorigin.xenion.ui.ButtonKind.OUTLINE -> base.copy(alpha = if (down) 0.22f else 0.05f)
                    else -> base
                },
            )
            .drawWithContent {
                drawContent()
                val r = ripple.value
                if (r < 1f && pressAt != Offset.Unspecified) {
                    drawCircle(Color.White.copy(alpha = 0.24f * (1f - r)), radius = this.size.maxDimension * (0.12f + 0.95f * r), center = pressAt)
                }
            }
            .border(
                1.dp,
                when {
                    look == com.xenoorigin.xenion.ui.ButtonKind.OUTLINE -> androidx.compose.ui.graphics.SolidColor(top.copy(alpha = 0.9f))
                    // a light from above along the edge, like the panels
                    else -> Brush.verticalGradient(listOf(x.faint(if (glass) 0.18f else 0.30f), x.faint(if (glass) 0.06f else 0.04f)))
                },
                shape,
            )
            .clickable(source, indication = null, enabled = live, role = Role.Button) {
                if (enableSfx) PixelSfx.click()
                if (enableParticles) particles.burst(bounds, variant.rim, density)
                onClick()
            }
            .padding(horizontal = size.padSide.dp, vertical = ((size.padTop + size.padBottom) / 2 - 1).dp),
        contentAlignment = Alignment.Center,
    ) {
        val textColor = if (glass || look != com.xenoorigin.xenion.ui.ButtonKind.FILLED) x.Text else variant.ink
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Row(
                    Modifier.graphicsLayer { alpha = if (isLoading) 0f else 1f },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    icon?.invoke()
                    if (label.isNotEmpty()) BasicText(label, style = buttonText(size.font, textColor))
                }
                if (isLoading) LoadingDots(size.font, textColor)
            }
            if (sublabel != null) BasicText(sublabel, style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 12.sp, color = textColor.copy(alpha = 0.8f)))
        }
    }
}

private fun buttonText(font: Int, color: Color) =
    TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = (font + 1).sp, lineHeight = (font + 3).sp, letterSpacing = 0.2.sp, color = color)

@Composable
private fun LoadingDots(font: Int, color: Color) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(4f, infiniteRepeatable(tween(1200, easing = LinearEasing))) }
    val n = t.value.toInt().coerceIn(0, 3)
    BasicText("Launching" + ".".repeat(n) + " ".repeat(3 - n), style = buttonText((font * 0.85f).toInt(), color))
}

/** ป้ายเล็ก (ไม่กดได้) เช่น FABRIC: เม็ดยาสีโปร่ง ตัวหนังสือสีของป้าย */
@Composable
fun PixelBadge(label: String, variant: ButtonVariant, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier.clip(shape).background(variant.top.copy(alpha = 0.16f)).border(1.dp, variant.top.copy(alpha = 0.4f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        BasicText(label, style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 0.4.sp, color = lerp(variant.top, Color.White, 0.35f)))
    }
}

/** ช่องไอคอนเล็กบนการ์ด/เมนู: สี่เหลี่ยมมนไล่สี + แสงบน */
@Composable
fun MaterialTile(variant: ButtonVariant, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(30)
    Box(
        modifier.clip(shape).background(Brush.verticalGradient(listOf(variant.top, variant.base)))
            .drawWithContent {
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.25f), 0.5f to Color.Transparent))
                drawContent()
            }
            .border(1.dp, Color.White.copy(alpha = 0.2f), shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}
