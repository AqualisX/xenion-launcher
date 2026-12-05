package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * โลโก้ Xenion: ตัว X จากแท่งแก้วสองแท่งไขว้กัน (น้ำเงิน→ม่วง และ ฟ้า→น้ำเงิน) พร้อมแสงสะท้อน
 * รูปทรงเดียวกับไอคอนแอป (res/drawable/ic_launcher_foreground.xml)
 */
@Composable
fun XenionMark(size: Dp, modifier: Modifier = Modifier, glow: Float = 0f) {
    Canvas(modifier.size(size)) { drawMark(glow) }
}

fun DrawScope.drawMark(glow: Float = 0f) {
    val s = size.minDimension
    val c = Offset(size.width / 2, size.height / 2)
    if (glow > 0f) drawCircle(
        Brush.radialGradient(listOf(Aurora.Violet.copy(alpha = 0.55f * glow), Color.Transparent), c, s * 0.75f), s * 0.75f, c,
    )
    val len = s * 0.86f; val thick = s * 0.22f
    val r = CornerRadius(thick / 2, thick / 2)
    fun bar(angle: Float, from: Color, to: Color) = rotate(angle, c) {
        val tl = Offset(c.x - len / 2, c.y - thick / 2)
        drawRoundRect(Brush.linearGradient(listOf(from, to), tl, Offset(tl.x + len, tl.y)), tl, Size(len, thick), r)
        // แสงสะท้อนบนผิวแก้ว
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), tl.y, tl.y + thick * 0.6f),
            Offset(tl.x + thick * 0.3f, tl.y + thick * 0.12f), Size(len - thick * 0.6f, thick * 0.34f), CornerRadius(thick / 4, thick / 4),
        )
    }
    bar(45f, Aurora.Cyan, Aurora.Blue)
    bar(-45f, Aurora.Blue, Aurora.Violet)
}

private fun seg(p: Float, from: Float, to: Float): Float {
    val x = ((p - from) / (to - from)).coerceIn(0f, 1f)
    return 1f - (1f - x) * (1f - x) * (1f - x) // ease-out cubic
}

/**
 * ฉากเปิดแอป (~2.6 วิ): แสงออโรร่าค่อยๆ ขึ้น → โลโก้ขยายพร้อมวงแสง → ชื่อ XENION คลายตัวอักษรเข้าหากัน
 * มีแสงกวาดผ่าน → ซูมทะลุเข้าหน้าแอป แตะเพื่อข้ามได้; ลดการเคลื่อนไหว = จางหายเร็วๆ
 */
@Composable
fun CinematicIntro(reduced: Boolean, onDone: () -> Unit) {
    val p = remember { Animatable(0f) }
    val out = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!reduced) p.animateTo(1f, tween(2100, easing = LinearEasing)) else p.snapTo(1f)
        out.animateTo(1f, tween(if (reduced) 250 else 520))
        onDone()
    }
    val t = p.value; val o = out.value
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - o; scaleX = 1f + o * 0.12f; scaleY = 1f + o * 0.12f }
            .background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Skip intro") { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        AuroraBackground(Modifier.fillMaxSize().graphicsLayer { alpha = seg(t, 0f, 0.35f) }, still = reduced, intensity = 0.8f + 0.4f * seg(t, 0.5f, 1f))
        // วงแสงขยายออกจากโลโก้
        Canvas(Modifier.fillMaxSize()) {
            val ring = seg(t, 0.12f, 0.6f)
            if (ring in 0.001f..0.999f) drawCircle(
                Aurora.Cyan.copy(alpha = (1f - ring) * 0.6f), size.minDimension * (0.08f + ring * 0.7f),
                Offset(size.width / 2, size.height * 0.42f), style = Stroke(width = 2.dp.toPx() * (1f + 3f * (1f - ring))),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val m = seg(t, 0.08f, 0.45f)
            XenionMark(
                96.dp,
                Modifier.graphicsLayer { alpha = m; scaleX = 0.55f + 0.45f * m; scaleY = 0.55f + 0.45f * m; rotationZ = -30f * (1f - m) },
                glow = m,
            )
            val w = seg(t, 0.32f, 0.78f)
            BasicText(
                "XENION",
                style = Type.Body.copy(fontSize = 34.sp, letterSpacing = (4f + 22f * (1f - w)).sp, color = Color.White),
                modifier = Modifier
                    .graphicsLayer { alpha = w; compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        // แสงกวาดผ่านตัวอักษร
                        val sweep = seg(t, 0.55f, 0.95f)
                        val x = -size.width * 0.4f + sweep * size.width * 1.8f
                        drawRect(
                            Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.9f), Color.Transparent), Offset(x - 60f, 0f), Offset(x + 60f, size.height)),
                            blendMode = BlendMode.SrcAtop,
                        )
                    },
            )
            BasicText(
                "MINECRAFT · JAVA EDITION LAUNCHER",
                style = Type.Mono.copy(fontSize = 11.sp, letterSpacing = 3.sp, color = Color.White.copy(alpha = 0.6f * seg(t, 0.7f, 1f))),
            )
        }
    }
}
