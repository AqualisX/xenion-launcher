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
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.Color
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

/** The Fenix mark, traced by art/gen_fenix.py: steel on dark glass, ink on light. */
@Composable
fun XenionMark(size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(if (Xc.light) R.drawable.logo_mark_ink else R.drawable.logo_mark), null, modifier.size(size), contentScale = ContentScale.Fit)
}

/**
 * Opening the app: no loading picture. The world is already there, seen whole from high up; the name
 * shows for a moment while the camera comes down to you (see [com.xenoorigin.xenion.ui.world.LobbyCamera.OPENING]),
 * then the pages come in. A tap skips it. With Reduce motion the camera starts at you and the name just fades.
 */
@Composable
fun Opening(reduced: Boolean, onDone: () -> Unit) {
    val dark = remember { Animatable(1f) }
    val name = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced) { delay(500); launch { name.animateTo(0f, tween(200)) }; dark.animateTo(0f, tween(220)); onDone(); return@LaunchedEffect }
        launch { dark.animateTo(0f, tween(900, delayMillis = 120, easing = LinearOutSlowInEasing)) }
        name.animateTo(1f, tween(520, delayMillis = 160, easing = LinearOutSlowInEasing))
        delay(1100)
        name.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
        delay(260)
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .background(Xc.Ground.copy(alpha = dark.value))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Skip") { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.graphicsLayer { val v = name.value; alpha = v; translationY = (1f - v) * 10.dp.toPx() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            XenionMark(64.dp)
            BasicText(
                "Fenix Client",
                style = Type.Title.copy(
                    fontSize = 40.sp, fontWeight = FontWeight.Bold,
                    shadow = androidx.compose.ui.graphics.Shadow(if (Xc.light) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.65f), blurRadius = 18f),
                ),
            )
        }
    }
}
