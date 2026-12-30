package com.xenoorigin.xenion.ui

import android.app.ActivityManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xenoorigin.xenion.engine.BootStages
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.PixelSfx
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.skin.FramePace
import com.xenoorigin.xenion.ui.skin.GLTextureView
import com.xenoorigin.xenion.ui.world.LobbyStage
import com.xenoorigin.xenion.ui.world.Meteor
import com.xenoorigin.xenion.ui.world.PlanetKind
import com.xenoorigin.xenion.ui.world.WorldShop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The burning meteor on its own, over the game while it starts (the app shows the same one in its own
 * world, see [com.xenoorigin.xenion.ui.world.WorldRenderer.meteor]). It draws about 30 times a second
 * and no finer than needed: the phone is busy with the game.
 */
@Composable
internal fun MeteorView(heat: Float, leaving: Boolean, still: Boolean, modifier: Modifier) {
    val ctx = LocalContext.current
    val stage = remember { LobbyStage().also { it.player.hidePlayer = true; it.world.startAt(Meteor.SHOT) } }
    val dust = Xc.aBase
    SideEffect {
        stage.world.heat = heat; stage.world.leaving = leaving; stage.world.reducedMotion = still
        stage.world.tint = floatArrayOf(dust.red * 0.62f, dust.green * 0.62f, dust.blue * 0.62f)
    }
    LaunchedEffect(Unit) { stage.world.meteor = withContext(Dispatchers.Default) { WorldShop.planet(PlanetKind.METEOR, ctx.cacheDir) } }
    // out of the dark once the first picture is there
    val seen = remember { Animatable(0f) }
    var drawn by remember { mutableStateOf(false) }
    LaunchedEffect(drawn) { if (drawn) seen.animateTo(1f, tween(if (still) 0 else 600)) }
    var view by remember { mutableStateOf<GLTextureView?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, view) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) { Lifecycle.Event.ON_PAUSE -> view?.onPause(); Lifecycle.Event.ON_RESUME -> view?.onResume(); else -> {} }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    AndroidView(
        modifier = modifier.graphicsLayer { alpha = seen.value },
        factory = {
            GLTextureView(it, stage.player).apply {
                pace = FramePace(EASY).also { p -> p.easy = true }
                onFrame = { if (stage.world.meteor != null && !drawn) drawn = true }
                view = this
            }
        },
    )
}
private const val EASY = 2

private val OnDark = Color(0xFFF6EFF0)

/** What is loading, in a corner of the scene: its name, one line on what happens now, and how far it is ([part] 0..1; null = not known yet). */
@Composable
internal fun LoadingWords(title: String, line: String, part: Float?, still: Boolean, modifier: Modifier) {
    Column(modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        BasicText(title, style = Type.Title.copy(fontSize = 26.sp, color = OnDark), maxLines = 1, overflow = TextOverflow.Ellipsis)
        BasicText(line, style = Type.Body.copy(fontSize = 13.sp, color = OnDark.copy(alpha = 0.72f)), maxLines = 2, overflow = TextOverflow.Ellipsis)
        // it glides to where the loading is, then creeps on slowly, so it never looks stuck
        val at = remember { Animatable(part ?: 0f) }
        LaunchedEffect(part) {
            val to = part ?: return@LaunchedEffect
            if (still) { at.snapTo(to); return@LaunchedEffect }
            if (to > at.value) at.animateTo(to, tween(700))
            if (to < 1f) at.animateTo(minOf(at.value + CREEP, 0.985f), tween(14_000, easing = LinearOutSlowInEasing))
        }
        if (part != null) Box(Modifier.width(260.dp).height(11.dp)) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.16f))) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth().graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f); scaleX = at.value.coerceIn(0f, 1f)
                    }.background(Xc.Accent),
                )
            }
        }
    }
}
private const val CREEP = 0.07f

/**
 * From Launch until the game's own screen takes over: the camera is on its way to the meteor (Screens
 * sends it there), with what is being opened in the corner. If the game can't start it says why.
 */
@Composable
internal fun LaunchOverlay(vm: LauncherViewModel, haze: GlassBackdrop, still: Boolean) {
    val ctx = LocalContext.current
    AnimatedVisibility(
        vm.launching, Modifier.fillMaxSize(),
        enter = fadeIn(tween(if (still) 120 else 420, delayMillis = if (still) 0 else 800)), exit = fadeOut(tween(160)),
    ) {
        // the words stay as they were while they fade out
        val title = remember { vm.launchTitle }
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }) {
            val err = vm.launchError
            if (err != null) Column(
                Modifier.align(Alignment.Center).widthIn(max = 420.dp).glass(haze, 18.dp).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText("Couldn't start $title", style = Type.Label.copy(fontSize = 17.sp))
                BasicText(err, style = Type.Body.copy(color = Xc.Muted, lineHeight = 19.sp))
                XenionButton("Close", Modifier.align(Alignment.End), variant = ButtonVariant.SLATE, size = ButtonSize.SM, enableParticles = false) { vm.closeLaunch() }
            } else LoadingWords(
                title, vm.launchStatus?.trimEnd('…') ?: BootStages.LABELS[0], 0f, still,
                Modifier.align(Alignment.BottomStart).padding(start = 34.dp, bottom = 26.dp),
            )
        }
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner) {
            // the game has the screen now: the app is back at its own pages when you return
            val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP && vm.launchError == null) vm.closeLaunch() }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        LaunchedEffect(Unit) {
            PixelSfx.launchReady()
            val ram = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }.totalMem / 1_048_576
            (ctx as? android.app.Activity)?.let { vm.startGame(it, ram) }
        }
    }
}
