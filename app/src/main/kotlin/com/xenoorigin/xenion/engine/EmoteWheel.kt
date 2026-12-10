package com.xenoorigin.xenion.engine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.ui.Type
import com.xenoorigin.xenion.ui.Xc
import com.xenoorigin.xenion.ui.glassPanel
import com.xenoorigin.xenion.ui.glassTile
import com.xenoorigin.xenion.ui.pressable
import kotlin.math.cos
import kotlin.math.sin

/** The emotes in wheel order: id to label. */
val EMOTE_LIST = listOf(
    "wave" to "Wave", "dance" to "Dance", "cheer" to "Cheer", "clap" to "Clap", "bow" to "Bow",
    "sit" to "Sit", "point" to "Point", "shrug" to "Shrug", "facepalm" to "Facepalm",
)

/** Emote wheel over the game: tap one to play it, tap outside to close. */
@Composable
fun EmoteWheel(close: () -> Unit, play: (String) -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xFF020A1A).copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(300.dp).glassPanel(150.dp, 0.82f), contentAlignment = Alignment.Center) {
            BasicText("Emotes", style = Type.Label.copy(fontSize = 13.sp, color = Xc.Accent))
            EMOTE_LIST.forEachIndexed { i, (id, label) ->
                val a = Math.toRadians(-90.0 + i * 360.0 / EMOTE_LIST.size)
                val r = 108f
                Column(
                    Modifier.offset((cos(a) * r).dp, (sin(a) * r).dp).size(66.dp).glassTile(33.dp)
                        .semantics { role = Role.Button; contentDescription = "Emote: $label" }
                        .pressable { play(id); close() }.padding(top = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    EmoteGlyph(id, Modifier.size(28.dp))
                    BasicText(label, style = Type.Body.copy(fontSize = 10.sp, color = Xc.Text, textAlign = TextAlign.Center))
                }
            }
        }
    }
}

/** A small stick figure doing the emote (24-unit grid, rounded strokes). */
@Composable
fun EmoteGlyph(id: String, modifier: Modifier = Modifier, color: Color = Xc.Text) {
    Canvas(modifier) { stick(id, color) }
}

private fun DrawScope.stick(id: String, c: Color) {
    val u = size.minDimension / 24f
    val st = Stroke(width = 1.9f * u, cap = StrokeCap.Round)
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun l(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, p(x1, y1), p(x2, y2), strokeWidth = st.width, cap = StrokeCap.Round)
    fun head(x: Float = 12f, y: Float = 5f) = drawCircle(c, 2.6f * u, p(x, y), style = st)
    when (id) {
        "sit" -> {
            head(9f, 7f); l(9f, 10f, 9f, 16f); l(9f, 16f, 15f, 16f); l(15f, 16f, 15f, 21f)
            l(9f, 12f, 13f, 14f)
        }
        "bow" -> {
            head(15f, 9f); l(13f, 10f, 8f, 13f); l(8f, 13f, 8f, 21f); l(8f, 13f, 12f, 21f); l(11f, 11.5f, 13f, 16f)
        }
        else -> {
            head()
            l(12f, 8f, 12f, 15f) // body
            l(12f, 15f, 9f, 21f); l(12f, 15f, 15f, 21f) // legs
            when (id) {
                "wave" -> { l(12f, 10f, 8f, 12.5f); l(12f, 10f, 17f, 7f); l(17f, 7f, 18f, 3f); l(19.5f, 2.5f, 21f, 4f) }
                "dance" -> { l(12f, 10f, 7f, 6f); l(12f, 10f, 17f, 13f); l(16f, 4f, 18f, 2.5f); l(18f, 2.5f, 18f, 6f) }
                "cheer" -> { l(12f, 10f, 7f, 4f); l(12f, 10f, 17f, 4f) }
                "clap" -> { l(12f, 10f, 15f, 12f); l(12f, 10f, 15f, 11f); l(17f, 9f, 18.5f, 8f); l(17f, 13f, 18.5f, 14f) }
                "point" -> { l(12f, 10f, 8f, 13f); l(12f, 10f, 20f, 9f) }
                "shrug" -> { l(12f, 10f, 8f, 9f); l(8f, 9f, 6f, 7f); l(12f, 10f, 16f, 9f); l(16f, 9f, 18f, 7f) }
                "facepalm" -> { l(12f, 10f, 8f, 13f); l(12f, 10f, 15f, 8f); l(15f, 8f, 13.5f, 5f) }
                else -> { l(12f, 10f, 8f, 13f); l(12f, 10f, 16f, 13f) }
            }
        }
    }
}
