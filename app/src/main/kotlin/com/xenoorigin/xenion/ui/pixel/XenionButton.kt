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
    val reduced = PixelFx.reducedMotion
    val live = enabled && !isLoading
    val down = pressed && live
    val scale by animateFloatAsState(if (down) 0.96f else 1f, spring(0.6f, Spring.StiffnessMedium), label = "scale")
    val density = LocalDensity.current.density
    val particles = LocalParticles.current
    var bounds by remember { mutableStateOf(Rect.Zero) }

    // แสงนุ่มที่ไหลผ่านปุ่มหลักเป็นระยะ (ปุ่ม PLAY)
    val glint = remember { Animatable(0f) }
    LaunchedEffect(enableHeroGlint, reduced, live) {
        if (enableHeroGlint && !reduced && live) glint.animateTo(1f, infiniteRepeatable(tween(3400, easing = LinearEasing)))
        else glint.snapTo(0f)
    }

    val radius = when (cornerStyle) { CornerStyle.EXTRA_ROUND -> 22.dp; else -> (12 + size.font / 2).dp }
    val shape = RoundedCornerShape(radius)
    val glass = variant.isGlass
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
            .then(if (glass || !enabled) Modifier else Modifier.shadow((if (down) 4 else 12).dp, shape, ambientColor = variant.lip, spotColor = variant.base))
            .clip(shape)
            .background(if (glass) Brush.verticalGradient(listOf(top, base)) else Brush.linearGradient(listOf(top, base), Offset.Zero, Offset(0f, Float.POSITIVE_INFINITY)))
            .drawWithContent {
                // แสงขาวบางๆ ครึ่งบน ให้ดูเป็นผิวกระจก
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = if (glass) 0.06f else 0.22f), 0.55f to Color.Transparent), size = Size(this.size.width, this.size.height))
                val g = glint.value
                if (g in 0.7f..0.95f && live) {
                    val x = (g - 0.7f) / 0.25f * (this.size.width * 1.6f) - this.size.width * 0.3f
                    // a wide soft shine with a thin bright line in the middle
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent), x - 60.dp.toPx(), x + 60.dp.toPx()))
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent), x - 8.dp.toPx(), x + 8.dp.toPx()))
                }
                drawContent()
            }
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (glass) 0.22f else 0.35f), Color.White.copy(alpha = 0.04f))), shape)
            .clickable(source, indication = null, enabled = live, role = Role.Button) {
                if (enableSfx) PixelSfx.click()
                if (enableParticles) particles.burst(bounds, variant.rim, density)
                onClick()
            }
            .padding(horizontal = size.padSide.dp, vertical = ((size.padTop + size.padBottom) / 2 - 1).dp),
        contentAlignment = Alignment.Center,
    ) {
        val textColor = Color.White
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
