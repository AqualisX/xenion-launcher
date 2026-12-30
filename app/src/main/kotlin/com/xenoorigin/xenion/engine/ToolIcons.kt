package com.xenoorigin.xenion.engine

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.graphics.Brush
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.glassPanel
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Glyph
import com.xenoorigin.xenion.ui.GlyphIcon
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.XSlider
import com.xenoorigin.xenion.ui.XSwitch
import com.xenoorigin.xenion.ui.XenionMark
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.Surf
import com.xenoorigin.xenion.ui.pixel.XenionButton
import com.xenoorigin.xenion.ui.pressable
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Line icon for each mod, drawn on the same 24-unit grid as the app's other icons. */
@Composable
internal fun ToolIcon(key: String, color: Color, modifier: Modifier, stroke: Float = 2f) {
    Canvas(modifier) { drawTool(key, color, stroke) }
}

/** [stroke] is the line width on a 24-unit grid; big icons look better a little thinner. */
private fun DrawScope.drawTool(key: String, c: Color, stroke: Float = 2f) {
    val u = size.minDimension / 24f
    val ox = (size.width - 24f * u) / 2; val oy = (size.height - 24f * u) / 2
    val st = Stroke(width = stroke * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
    fun line(vararg pts: Float) = drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(ox + pts[0] * u, oy + pts[1] * u)
        var i = 2
        while (i < pts.size) { lineTo(ox + pts[i] * u, oy + pts[i + 1] * u); i += 2 }
    }, c, style = st)
    fun shape(vararg pts: Float) = drawPath(androidx.compose.ui.graphics.Path().apply {
        moveTo(ox + pts[0] * u, oy + pts[1] * u)
        var i = 2
        while (i < pts.size) { lineTo(ox + pts[i] * u, oy + pts[i + 1] * u); i += 2 }
        close()
    }, c, style = st)
    fun ring(x: Float, y: Float, r: Float) = drawCircle(c, r * u, p(x, y), style = st)
    fun dot(x: Float, y: Float, r: Float = 1.3f) = drawCircle(c, r * u, p(x, y))
    fun rect(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(c, p(x, y), Size(w * u, h * u), androidx.compose.ui.geometry.CornerRadius(1.5f * u), style = st)
    fun arc(x: Float, y: Float, w: Float, h: Float, start: Float, sweep: Float) =
        drawArc(c, start, sweep, false, p(x, y), Size(w * u, h * u), style = st)

    when (key) {
        "fps", "fps_cap" -> {
            arc(3f, 5f, 18f, 18f, 180f, 180f); line(12f, 14f, 16.5f, 8.5f); dot(12f, 14f, 1.6f)
            if (key == "fps_cap") line(6f, 19.5f, 18f, 19.5f)
        }
        "ping" -> { line(5f, 19f, 5f, 16f); line(10f, 19f, 10f, 12f); line(15f, 19f, 15f, 8f); line(20f, 19f, 20f, 4.5f) }
        "cps" -> { rect(6.5f, 3.5f, 11f, 17f); line(12f, 3.5f, 12f, 10f); line(6.5f, 10f, 17.5f, 10f) }
        "keystrokes" -> { rect(9f, 3.5f, 6f, 6f); rect(2.5f, 12f, 6f, 6f); rect(9f, 12f, 6f, 6f); rect(15.5f, 12f, 6f, 6f) }
        "coords" -> { ring(12f, 10f, 3f); line(12f, 21f, 6.5f, 14f); line(12f, 21f, 17.5f, 14f); arc(5f, 3f, 14f, 14f, 140f, 260f) }
        "direction" -> { ring(12f, 12f, 9f); shape(12f, 6f, 14.5f, 12f, 12f, 18f, 9.5f, 12f); dot(12f, 12f, 1f) }
        "armor" -> shape(7f, 3.5f, 10f, 5f, 14f, 5f, 17f, 3.5f, 21f, 6f, 19f, 10f, 17f, 9.5f, 17f, 20.5f, 7f, 20.5f, 7f, 9.5f, 5f, 10f, 3f, 6f)
        "potions" -> { line(10f, 3.5f, 14f, 3.5f); line(10.5f, 3.5f, 10.5f, 9f); line(13.5f, 3.5f, 13.5f, 9f); arc(5f, 8f, 14f, 13f, -60f, 300f); line(6f, 15f, 18f, 15f) }
        "clock" -> { ring(12f, 12f, 9f); line(12f, 7f, 12f, 12f, 15.5f, 14f) }
        "biome" -> { shape(12f, 3f, 19f, 15f, 5f, 15f); line(12f, 15f, 12f, 21f) }
        "speed" -> { line(3f, 8f, 14f, 8f); line(6f, 12f, 19f, 12f); line(3f, 16f, 14f, 16f); line(16f, 5f, 21f, 12f, 16f, 19f) }
        "day" -> {
            ring(12f, 12f, 4f)
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0); val cs = Math.cos(a).toFloat(); val sn = Math.sin(a).toFloat()
                line(12f + cs * 7f, 12f + sn * 7f, 12f + cs * 9.5f, 12f + sn * 9.5f)
            }
        }
        "session" -> { line(6f, 3.5f, 18f, 3.5f); line(6f, 20.5f, 18f, 20.5f); line(7.5f, 3.5f, 7.5f, 7f, 16.5f, 17f, 16.5f, 20.5f); line(16.5f, 3.5f, 16.5f, 7f, 7.5f, 17f, 7.5f, 20.5f) }
        "items" -> { line(4f, 20f, 18f, 6f); line(13f, 5f, 19f, 5f, 19f, 11f); line(4f, 16f, 4f, 20f, 8f, 20f) }
        "fullbright" -> { arc(6f, 3f, 12f, 12f, 150f, 240f); line(7f, 12.5f, 9f, 16f, 15f, 16f, 17f, 12.5f); line(9.5f, 19f, 14.5f, 19f); line(10.5f, 21.5f, 13.5f, 21.5f) }
        "crosshair" -> { ring(12f, 12f, 6.5f); line(12f, 2.5f, 12f, 8f); line(12f, 16f, 12f, 21.5f); line(2.5f, 12f, 8f, 12f); line(16f, 12f, 21.5f, 12f) }
        "outline" -> { shape(12f, 3f, 20f, 7.5f, 12f, 12f, 4f, 7.5f); line(4f, 7.5f, 4f, 16.5f, 12f, 21f, 20f, 16.5f, 20f, 7.5f); line(12f, 12f, 12f, 21f) }
        "low_fire" -> { shape(12f, 3f, 16f, 9f, 18f, 14f, 15.5f, 19.5f, 12f, 21f, 8.5f, 19.5f, 6f, 14f, 8.5f, 10f, 10.5f, 12.5f); }
        "no_hurt_cam" -> shape(12f, 20f, 4f, 12f, 3.5f, 8f, 6f, 5f, 9.5f, 5f, 12f, 8f, 14.5f, 5f, 18f, 5f, 20.5f, 8f, 20f, 12f)
        "motion_blur" -> { ring(15f, 12f, 5f); line(3f, 9f, 8.5f, 9f); line(2f, 12f, 8f, 12f); line(3f, 15f, 8.5f, 15f) }
        "sky_colors" -> { arc(3f, 9f, 18f, 18f, 180f, 180f); arc(6.5f, 12.5f, 11f, 11f, 180f, 180f); line(2.5f, 18f, 21.5f, 18f); dot(17.5f, 4.5f, 1.1f); dot(6.5f, 5f, 0.9f) }
        "skybox" -> { shape(4f, 8f, 12f, 4f, 20f, 8f, 20f, 16f, 12f, 20f, 4f, 16f); line(4f, 8f, 12f, 12f, 20f, 8f); line(12f, 12f, 12f, 20f) }
        "time_changer" -> arc(4f, 4f, 16f, 16f, 60f, 260f).also { line(16f, 4.8f, 13f, 9f, 13.5f, 14f, 19.2f, 16.5f) }
        "kill_effect" -> { line(5f, 19f, 15f, 9f); line(13f, 7f, 17f, 11f); line(4f, 20f, 6f, 18f); line(18.5f, 3f, 18.5f, 7f); line(16.5f, 5f, 20.5f, 5f); dot(20.5f, 9.5f, 1f) }
        "music" -> { ring(6.5f, 17.5f, 2.6f); ring(16.5f, 15.5f, 2.6f); line(9.1f, 17.5f, 9.1f, 5.5f, 19.1f, 3.5f, 19.1f, 15.5f); line(9.1f, 9f, 19.1f, 7f) }
        "lyrics" -> { ring(8f, 17f, 2.8f); line(10.8f, 17f, 10.8f, 5f, 18f, 3.5f, 18f, 7f, 10.8f, 8.5f) }
        "emotes" -> { ring(12f, 12f, 9f); dot(9f, 10f); dot(15f, 10f); arc(7.5f, 9.5f, 9f, 7f, 20f, 140f) }
        "steady_fps" -> { arc(3f, 5f, 18f, 18f, 180f, 180f); line(12f, 14f, 16.5f, 8.5f); dot(12f, 14f, 1.6f); line(4f, 19.5f, 8f, 18f, 12f, 19.5f, 16f, 18f, 20f, 19.5f) }
        "cape" -> { shape(7f, 4f, 17f, 4f, 19f, 20f, 12f, 17.5f, 5f, 20f); line(9f, 4f, 9f, 8f); line(15f, 4f, 15f, 8f) }
        "gloves" -> { shape(7f, 21f, 7f, 10f, 9f, 6f, 11f, 9f, 12f, 4f, 13f, 9f, 15f, 6f, 17f, 10f, 17f, 21f); line(6f, 17f, 18f, 17f) }
        "badge" -> { shape(4f, 15f, 9f, 6f, 15f, 6f, 10f, 15f); shape(11f, 18f, 15f, 11f, 20f, 11f, 16f, 18f) }
        "clear_weather" -> { arc(3f, 9f, 9f, 9f, 90f, 180f); arc(7f, 5f, 11f, 11f, 180f, 180f); arc(13f, 9f, 8f, 9f, -90f, 180f); line(7.5f, 18f, 17.5f, 18f) }
        "zoom" -> { ring(10.5f, 10.5f, 6.5f); line(15.5f, 15.5f, 20f, 20f); line(10.5f, 7.5f, 10.5f, 13.5f); line(7.5f, 10.5f, 13.5f, 10.5f) }
        "freelook" -> { arc(2.5f, 5f, 19f, 14f, 200f, 140f); arc(2.5f, 5f, 19f, 14f, 20f, 140f); ring(12f, 12f, 3f) }
        "waypoints" -> { shape(12f, 21f, 6f, 12.5f, 6f, 8f, 9f, 4f, 15f, 4f, 18f, 8f, 18f, 12.5f); ring(12f, 9f, 2.2f) }
        // a menu: a title bar and three buttons
        "arrival" -> { ring(12f, 14f, 2.6f); arc(3f, 7f, 18f, 13f, 150f, 300f); line(3.2f, 10.2f, 4.6f, 14.4f); line(4.6f, 14.4f, 8.4f, 12.2f) }
        "title_screen" -> { line(8f, 4.5f, 16f, 4.5f); rect(6f, 8f, 12f, 3f); rect(6f, 13f, 12f, 3f); rect(6f, 18f, 12f, 3f) }
        "pause_menu" -> { shape(4f, 5f, 20f, 5f, 20f, 19f, 4f, 19f); line(9.5f, 9f, 9.5f, 15f); line(14.5f, 9f, 14.5f, 15f) }
        "toggle_sprint" -> { line(5f, 6f, 11f, 12f, 5f, 18f); line(12f, 6f, 18f, 12f, 12f, 18f) }
        "chat_time" -> { shape(4f, 5f, 20f, 5f, 20f, 16f, 11f, 16f, 7f, 20f, 7f, 16f, 4f, 16f); line(8f, 9f, 16f, 9f); line(8f, 12.5f, 13f, 12.5f) }
        "hide_scoreboard" -> { line(9f, 6f, 20f, 6f); line(9f, 12f, 20f, 12f); line(9f, 18f, 20f, 18f); dot(5f, 6f); dot(5f, 12f); dot(5f, 18f); line(3f, 21f, 21f, 3f) }
        "own_name" -> { shape(3f, 7f, 15f, 7f, 21f, 12f, 15f, 17f, 3f, 17f); dot(7f, 12f) }
        "boost" -> shape(13.5f, 2.5f, 5f, 13.5f, 11f, 13.5f, 10f, 21.5f, 19f, 10f, 13f, 10f)
        "dynamic_fps" -> { rect(3f, 7f, 16f, 10f); line(21f, 10.5f, 21f, 13.5f); line(6.5f, 10f, 6.5f, 14f); line(10f, 10f, 10f, 14f) }
        "bigger_gui" -> { rect(3f, 13f, 8f, 8f); line(3f, 9f, 3f, 3f, 9f, 3f); line(15f, 21f, 21f, 21f, 21f, 15f); line(13f, 11f, 20f, 4f); line(15f, 4f, 20f, 4f, 20f, 9f) }
        "shulker_preview" -> { shape(4f, 9f, 20f, 9f, 20f, 20f, 4f, 20f); shape(3f, 5f, 21f, 5f, 21f, 9f, 3f, 9f); line(10f, 13f, 14f, 13f) }
        "combo" -> { line(4f, 19f, 9f, 9f, 13f, 15f, 20f, 4f); line(15f, 4f, 20f, 4f, 20f, 9f) }
        "auto_gg" -> { shape(4f, 5f, 20f, 5f, 20f, 16f, 11f, 16f, 7f, 20f, 7f, 16f, 4f, 16f); line(8.5f, 11f, 11f, 13.5f, 16f, 8f) }
        "reach" -> { line(3f, 12f, 21f, 12f); line(6f, 9f, 3f, 12f, 6f, 15f); line(18f, 9f, 21f, 12f, 18f, 15f); line(12f, 9.5f, 12f, 14.5f) }
        "hitbox" -> { rect(6f, 3f, 12f, 18f); dot(12f, 7f, 1.6f); line(9f, 11f, 15f, 11f) }
        "wtap" -> { line(3f, 6f, 6f, 18f, 9f, 9f, 12f, 18f, 15f, 6f); line(15.5f, 13f, 18f, 16f, 21f, 9f) }
        "target_hud" -> { ring(12f, 12f, 8f); ring(12f, 12f, 3.5f); line(12f, 2f, 12f, 6f); line(12f, 18f, 12f, 22f); line(2f, 12f, 6f, 12f); line(18f, 12f, 22f, 12f) }
        "trajectory" -> { arc(3f, 5f, 18f, 26f, 200f, 120f); dot(4f, 19f, 1.4f); rect(16.5f, 15.5f, 4.5f, 4.5f) }
        "low_hp" -> { shape(12f, 20f, 4f, 12f, 4f, 7.5f, 7.5f, 4.5f, 12f, 8f, 16.5f, 4.5f, 20f, 7.5f, 20f, 12f); line(8f, 12f, 10.5f, 12f, 12f, 9f, 13.5f, 14f, 15f, 12f, 16.5f, 12f) }
        "pack_display" -> { rect(4f, 6f, 13f, 13f); line(7f, 3.5f, 19.5f, 3.5f, 19.5f, 16f) }
        "hit_color" -> { ring(12f, 12f, 3.5f); line(12f, 3f, 12f, 6f); line(12f, 18f, 12f, 21f); line(3f, 12f, 6f, 12f); line(18f, 12f, 21f, 12f); line(5.5f, 5.5f, 7.5f, 7.5f); line(16.5f, 16.5f, 18.5f, 18.5f) }
        "item_physics" -> { line(3f, 20f, 21f, 20f); shape(5f, 17.5f, 15f, 15f, 19f, 17.5f, 9f, 20f); line(12f, 4f, 12f, 11f); line(9.5f, 8.5f, 12f, 11f, 14.5f, 8.5f) }
        "sword_trail" -> { line(5f, 19f, 15f, 9f); line(13f, 7f, 17f, 11f); arc(4f, 2f, 18f, 18f, 200f, 110f) }
        "hand_sway" -> { shape(9f, 21f, 9f, 11f, 11f, 9.5f, 13f, 11f, 13f, 8f, 15f, 7f, 17f, 8.5f, 17f, 21f); arc(2f, 2f, 9f, 9f, 180f, 90f); arc(15f, 2f, 9f, 9f, 270f, 90f) }
        "aura" -> { ring(12f, 9f, 3.2f); line(8f, 21f, 8.5f, 15f, 15.5f, 15f, 16f, 21f); arc(3f, 15f, 18f, 7f, 0f, 360f) }
        "music_hud" -> { line(5f, 19f, 5f, 13f); line(9f, 19f, 9f, 7f); line(13f, 19f, 13f, 10f); line(17f, 19f, 17f, 4f); line(3f, 21f, 21f, 21f) }
        "fight_replay" -> { rect(3f, 6f, 13f, 12f); shape(16f, 10f, 21f, 7f, 21f, 17f, 16f, 14f); line(7.5f, 9.5f, 7.5f, 14.5f, 11.5f, 12f, 7.5f, 9.5f) }
        "particle_limit" -> { dot(6f, 7f, 1.6f); dot(15f, 5f, 1.2f); dot(18f, 12f, 1.6f); dot(9f, 14f, 1.2f); dot(14f, 18.5f, 1.6f); dot(5f, 19f, 1.1f) }
        else -> ring(12f, 12f, 8f)
    }
}
