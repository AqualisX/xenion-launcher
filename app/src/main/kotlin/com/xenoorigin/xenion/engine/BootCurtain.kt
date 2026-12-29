package com.xenoorigin.xenion.engine

import com.xenoorigin.xenion.ui.soft
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.XenionMark

/** After this long the boot screen offers Hide (the game may be stuck or showing an error). */
private const val HIDE_AFTER_MS = 20_000L

/** How far the thin line goes in each start-up stage (it eases towards the next mark). */
private val MARKS = listOf(0.18f, 0.45f, 0.7f, 0.92f, 1f)

/**
 * The boot screen over the black wait after Play: black, a small Fenix mark that breathes, a thin line
 * and one word for the stage the game is in (see [BootStages]). It fades away when the Mojang loading
 * screen takes over. Kept plain on purpose: the phone is busy starting the game.
 */
@Composable
internal fun BootCurtain(stage: Int, still: Boolean, onHide: () -> Unit = {}) {
    AnimatedVisibility(visible = stage < BootStages.DONE, enter = fadeIn(tween(0)), exit = fadeOut(tween(400))) {
        val p by animateFloatAsState(MARKS[stage.coerceIn(0, MARKS.lastIndex)], tween(if (still) 0 else 1600), label = "boot-line")
        val a = if (still) 1f else {
            val breathe = rememberInfiniteTransition(label = "boot-mark")
            breathe.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse), label = "boot-alpha").value
        }
        // if the game is stuck or showed an error, the player can still get past this screen
        var offerHide by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(HIDE_AFTER_MS); offerHide = true }
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .semantics { contentDescription = "Minecraft is starting" },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                XenionMark(44.dp, Modifier.alpha(a))
                Box(Modifier.width(150.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(Color.White.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(p).background(Color.White.copy(alpha = 0.85f)))
                }
                AnimatedContent(
                    stage.coerceIn(0, BootStages.LABELS.lastIndex),
                    transitionSpec = { fadeIn(tween(if (still) 0 else 300)) togetherWith fadeOut(tween(if (still) 0 else 200)) },
                    label = "boot-word",
                ) { s ->
                    BasicText(BootStages.LABELS[s], style = TextStyle(color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp, letterSpacing = 0.6.sp))
                }
            }
            if (offerHide) BasicText(
                "Hide", style = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(soft(8.dp))
                    .clickable(onClick = onHide).padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics { contentDescription = "Hide the boot screen" },
            )
        }
    }
}
