package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R

val Silkscreen = FontFamily(
    Font(R.font.silkscreen_regular, FontWeight.Normal),
    Font(R.font.silkscreen_bold, FontWeight.Bold),
)

/** สีของปุ่มพิกเซล: พื้น, เส้นสว่างด้านบน, เงาด้านล่าง (ตาม .xenion-btn) */
data class PixelColors(val face: Color, val top: Color, val bottom: Color, val outline: Color = Color(0xFF0E1012)) {
    companion object {
        val Green = PixelColors(Color(0xFF3E9C35), Color(0xFF63C754), Color(0xFF25641F))
        val Stone = PixelColors(Color(0xFF5B5F66), Color(0xFF80858D), Color(0xFF3A3D42))
    }
}

/**
 * ปุ่มพิกเซลขอบมน (แปลงจาก .xenion-btn ใน CSS):
 * พื้นมีลายตารางหมากรุก 4px, ขอบเข้ม 2dp มุม 7dp, เส้นสว่างบน 3dp + เงาล่าง 3dp,
 * ตัวอักษร Silkscreen มีเงาตกลง 2px; กดแล้วปุ่มยุบลง 3dp และแถบแสงเฉียงกวาดผ่าน
 * (บนจอสัมผัสไม่มี hover จึงใช้จังหวะกดแทน)
 */
@Composable
fun PixelButton(
    label: String,
    modifier: Modifier = Modifier,
    colors: PixelColors = PixelColors.Green,
    enabled: Boolean = true,
    fontSize: Int = 16,
    leading: (@Composable RowScope.() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down = pressed && enabled
    val shift by animateDpAsState(if (down) 3.dp else 0.dp, tween(90), label = "shift")
    val sheen = remember { Animatable(-0.65f) }
    LaunchedEffect(down) {
        if (down) { sheen.snapTo(-0.65f); sheen.animateTo(1.35f, tween(450, easing = CubicBezierEasing(0.22f, 0.85f, 0.36f, 1f))) }
    }
    val radius = 7.dp
    Box(
        modifier
            .offset(y = shift)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(radius))
            .drawWithContent {
                val r = CornerRadius(radius.toPx())
                val bw = 2.dp.toPx()
                val face = if (enabled) colors.face else Color(0xFF3A3D42)
                drawRoundRect(face, cornerRadius = r)
                // ลายหมากรุก 8px (ช่องละ 4px): ขาว 4.5% / ดำ 4.5%
                val cell = 4.dp.toPx()
                var y = 0f; var row = 0
                while (y < size.height) {
                    var x = 0f; var col = 0
                    while (x < size.width) {
                        drawRect(if ((row + col) % 2 == 0) Color.Black.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.045f), Offset(x, y), Size(cell, cell))
                        x += cell; col++
                    }
                    y += cell; row++
                }
                // เส้นในด้านบน / ล่าง (inset box-shadow)
                val topH = (if (down) 2.dp else 3.dp).toPx()
                drawRect(if (down) Color.Black.copy(alpha = 0.22f) else if (enabled) colors.top else Color(0xFF55585E), Offset(0f, bw), Size(size.width, topH))
                val botH = (if (down) 2.dp else 3.dp).toPx()
                drawRect(if (enabled) colors.bottom else Color(0xFF26282C), Offset(0f, size.height - bw - botH), Size(size.width, botH))
                // แถบแสงเฉียง skewX(-22deg) กว้าง 42%
                val s = sheen.value
                if (s > -0.6f && s < 1.3f) {
                    val w = size.width * 0.42f
                    val left = size.width * s
                    val skew = size.height * 1.2f * 0.404f // tan(22°)
                    val p = Path().apply {
                        moveTo(left + skew, -size.height * 0.1f); lineTo(left + w + skew, -size.height * 0.1f)
                        lineTo(left + w, size.height * 1.1f); lineTo(left, size.height * 1.1f); close()
                    }
                    drawPath(p, Color.White.copy(alpha = 0.22f))
                }
                drawContent()
                drawRoundRect(colors.outline, topLeft = Offset(bw / 2, bw / 2), size = Size(size.width - bw, size.height - bw), cornerRadius = CornerRadius(radius.toPx() - bw / 2), style = Stroke(bw))
            }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 26.dp, end = 26.dp, top = if (down) 15.dp else 13.dp, bottom = if (down) 13.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            leading?.invoke(this)
            BasicText(
                label,
                style = TextStyle(
                    fontFamily = Silkscreen, fontWeight = FontWeight.Bold, fontSize = fontSize.sp,
                    color = if (enabled) Color.White else Color(0xFF9A9DA3),
                    shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f * androidx.compose.ui.platform.LocalDensity.current.density), 0f),
                ),
            )
        }
    }
}
