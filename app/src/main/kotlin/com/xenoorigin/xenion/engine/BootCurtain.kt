package com.xenoorigin.xenion.engine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.LoadingWords
import com.xenoorigin.xenion.ui.MeteorView
import com.xenoorigin.xenion.ui.soft
import kotlinx.coroutines.delay

/** After this long the loading scene offers Hide (the game may be stuck or showing an error). */
private const val HIDE_AFTER_MS = 20_000L

/**
 * Over the game from its first moment until you can play: a meteor of Minecraft blocks tumbling through
 * space, burning hotter the further the loading is (see [BootStages]). When the game is ready it rushes
 * past you and the game is there.
 */
@Composable
internal fun BootCurtain(stage: Int, still: Boolean, part: Float = 0f, title: String = "Minecraft", onHide: () -> Unit = {}) {
    val done = stage >= BootStages.DONE
    AnimatedVisibility(visible = !done, enter = fadeIn(tween(0)), exit = if (still) fadeOut(tween(250)) else fadeOut(tween(520, delayMillis = 430))) {
        val how = BootStages.mark(stage, part)
        // if the game is stuck or showed an error, the player can still get past this screen
        var offerHide by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(HIDE_AFTER_MS); offerHide = true }
        Box(
            Modifier.fillMaxSize().background(SPACE)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .semantics { contentDescription = "Minecraft is starting" },
        ) {
            MeteorView(heat = how, leaving = done, still = still, modifier = Modifier.fillMaxSize())
            // the words step out first, so only the meteor comes at you
            AnimatedVisibility(!done, Modifier.align(Alignment.BottomStart), enter = fadeIn(tween(0)), exit = fadeOut(tween(180))) {
                LoadingWords(title, BootStages.LABELS[stage.coerceIn(0, BootStages.LABELS.lastIndex)], how, still, Modifier.padding(start = 34.dp, bottom = 26.dp))
            }
            if (offerHide && !done) BasicText(
                "Hide", style = TextStyle(color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 14.dp).clip(soft(8.dp))
                    .clickable(onClick = onHide).padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics { contentDescription = "Hide the loading scene" },
            )
        }
    }
}

/** Space as the 3D scene draws it, for the moment before the first picture. */
private val SPACE = Color(0xFF07060B)
