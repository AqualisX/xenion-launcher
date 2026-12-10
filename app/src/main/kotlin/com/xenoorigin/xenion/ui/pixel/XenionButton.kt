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
 * ปุ่มของ Aqualis: ทรงมน ไล่สีจากบนลงล่าง มีแสงขาวบางๆ ด้านบน เงานุ่มใต้ปุ่ม
 * กดแล้วยุบลงแบบสปริง; SLATE = ปุ่มกระจกใส  (พารามิเตอร์เดิมคงไว้ให้ที่เรียกใช้ไม่ต้องแก้)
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
    val live = enabled && !isLoading
    val down = pressed && live
    val scale by animateFloatAsState(if (down) 0.97f else 1f, spring(0.8f, Spring.StiffnessMedium), label = "scale")

    // Flat and quiet: one fill, a thin line on the quiet ones, no glow or shine.
    val shape = RoundedCornerShape(10.dp)
    val quiet = variant.isGlass || variant == ButtonVariant.COPPER
    val fill = if (down) variant.hover else variant.base

    Box(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f; scaleX = scale; scaleY = scale }
            .defaultMinSize(minWidth = size.minWidth.dp)
            .drawBehind {
                if (focused && live) {
                    val o = 3.dp.toPx()
                    drawRoundRect(variant.rim, Offset(-o, -o), Size(this.size.width + 2 * o, this.size.height + 2 * o), CornerRadius(10.dp.toPx() + o), style = Stroke(2.dp.toPx()))
                }
            }
            .clip(shape)
            .background(fill)
            .then(if (quiet) Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), shape) else Modifier)
            .clickable(source, indication = null, enabled = live, role = Role.Button) {
                if (enableSfx) PixelSfx.click()
                onClick()
            }
            .padding(horizontal = size.padSide.dp, vertical = ((size.padTop + size.padBottom) / 2 - 1).dp),
        contentAlignment = Alignment.Center,
    ) {
        val textColor = variant.ink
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
            if (sublabel != null) BasicText(sublabel, style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Normal, fontSize = 11.sp, lineHeight = 12.sp, color = textColor.copy(alpha = 0.7f)))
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

/** A small label (not a button), e.g. FABRIC: a quiet outlined tag. */
@Composable
fun PixelBadge(label: String, variant: ButtonVariant, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    val accent = variant == ButtonVariant.MOSS || variant == ButtonVariant.PRISMARINE
    val c = if (accent) com.xenoorigin.xenion.ui.Xc.Accent else if (variant == ButtonVariant.REDSTONE) variant.base else Color(0xFFC9CCD3)
    Box(
        modifier.clip(shape).background(c.copy(alpha = 0.08f)).border(1.dp, c.copy(alpha = 0.28f), shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        BasicText(label, style = TextStyle(fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.6.sp, color = c))
    }
}

/** A small icon square on cards and menus: flat, a thin line. */
@Composable
fun MaterialTile(variant: ButtonVariant, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier.clip(shape).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.10f), shape),
        contentAlignment = Alignment.Center,
    ) { content() }
}
