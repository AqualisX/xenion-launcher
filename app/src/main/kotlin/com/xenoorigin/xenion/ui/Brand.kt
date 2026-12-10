package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R
import com.xenoorigin.xenion.ui.pixel.ExpBar
import com.xenoorigin.xenion.ui.pixel.Surf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** โลโก้ Aqualis (สองแผ่นสีฟ้า) จาก drawable logo_mark ซึ่งสร้างโดย art/gen_icon.py */
@Composable
fun XenionMark(size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.logo_mark), null, modifier.size(size), contentScale = ContentScale.Fit)
}

/**
 * ฉากเปิดแอป (~1.8 วิ): แสงฟ้าค่อยๆ ขึ้น → โลโก้ลอยขึ้นพร้อมขยายเล็กน้อย → ชื่อ Aqualis จางเข้า → แถบโหลดเติม → ทั้งฉากจางออก
 * แตะเพื่อข้าม; ลดการเคลื่อนไหว = แสดงภาพนิ่งสั้นๆ แล้วจางออก
 */
@Composable
fun CinematicIntro(reduced: Boolean, onDone: () -> Unit) {
    val logo = remember { Animatable(if (reduced) 1f else 0f) }
    val word = remember { Animatable(if (reduced) 1f else 0f) }
    val bar = remember { Animatable(if (reduced) 1f else 0f) }
    val out = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            launch { logo.animateTo(1f, tween(700, easing = LinearOutSlowInEasing)) }
            delay(320)
            launch { word.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
            delay(200)
            bar.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        } else delay(450)
        out.animateTo(1f, tween(if (reduced) 200 else 420, easing = FastOutSlowInEasing))
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - out.value }
            .background(Surf.App)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Skip intro") { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        GlowField(Xc.theme.glow, still = true, Modifier.fillMaxSize().graphicsLayer { alpha = logo.value })
        Column(
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.graphicsLayer { scaleX = 1f + 0.04f * out.value; scaleY = scaleX },
        ) {
            XenionMark(
                120.dp,
                Modifier.graphicsLayer {
                    val v = logo.value
                    alpha = v; translationY = (1f - v) * 24.dp.toPx()
                    scaleX = 0.86f + 0.14f * v; scaleY = scaleX
                },
            )
            BasicText(
                "Aqualis",
                Modifier.graphicsLayer { alpha = word.value; translationY = (1f - word.value) * 10.dp.toPx() },
                style = Type.Title.copy(fontSize = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp, color = Surf.Text),
            )
            Box(Modifier.width(180.dp).graphicsLayer { alpha = word.value }) { ExpBar(bar.value) }
        }
    }
}
