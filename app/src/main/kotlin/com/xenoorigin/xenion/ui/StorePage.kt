package com.xenoorigin.xenion.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.engine.ClientTools
import com.xenoorigin.xenion.ui.pixel.ButtonSize
import com.xenoorigin.xenion.ui.pixel.ButtonVariant
import com.xenoorigin.xenion.ui.pixel.PixelFx
import com.xenoorigin.xenion.ui.pixel.XenionButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

/** How an effect's preview moves. */
enum class FxMotion { BURST, RISE, FALL, RING, BOLT, SPIRAL }

/** A kill effect: [priceThb] 0 = free. Ids match the mod (KillFx). */
data class KillEffect(val id: String, val name: String, val blurb: String, val priceThb: Int, val colors: List<Long>, val motion: FxMotion) {
    val free get() = priceThb == 0
}

object Store {
    val EFFECTS = listOf(
        KillEffect("splash", "Splash", "A burst of water and popping bubbles.", 0, listOf(0xFF7FD4FF, 0xFFFFFFFF), FxMotion.BURST),
        KillEffect("sparkle", "Sparkle", "White sparks fly out in every direction.", 0, listOf(0xFFFFFFFF, 0xFFBFE6FF), FxMotion.BURST),
        KillEffect("hearts", "Hearts", "Hearts float up with a soft chime.", 0, listOf(0xFFFF5C8A, 0xFFFF9EB8), FxMotion.RISE),
        KillEffect("lightning", "Lightning", "A crackling bolt and a far-off thunder.", 39, listOf(0xFFBFE8FF, 0xFF7FB8FF), FxMotion.BOLT),
        KillEffect("tide", "Tide", "A ring of water spreads out like a wave.", 39, listOf(0xFF3FA9F5, 0xFFA8E4FF), FxMotion.RING),
        KillEffect("aurora", "Aurora", "Northern-light ribbons spiral up.", 49, listOf(0xFF5AE0C8, 0xFF6FA8FF, 0xFFB07CFF, 0xFF52F2A0), FxMotion.SPIRAL),
        KillEffect("frost", "Frost", "Snowflakes and the crack of ice.", 29, listOf(0xFFE6F6FF, 0xFF9AD8FF), FxMotion.BURST),
        KillEffect("ember", "Ember", "Flames and popping lava sparks.", 29, listOf(0xFFFF8A3D, 0xFFFFD25C), FxMotion.RISE),
        KillEffect("starfall", "Starfall", "Stars rain down from above.", 49, listOf(0xFFFFE08A, 0xFFFFFFFF, 0xFFB9D7FF), FxMotion.FALL),
    )
    val FREE = EFFECTS.filter { it.free }
    val PAID = EFFECTS.filterNot { it.free }

    /** Every paid effect together. */
    const val PACK_NAME = "Aqualis FX Pack"
    const val PACK_THB = 99
    val packSaves get() = PAID.sumOf { it.priceThb } - PACK_THB

    /** Buying isn't open yet: paid effects show their price and "Soon". */
    const val SELLING = false

    fun thb(v: Int) = "฿$v"
}

@Composable
fun StorePage(vm: LauncherViewModel) {
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    val values by produceState(emptyMap<String, String>(), rev) {
        value = withContext(Dispatchers.IO) { ClientTools.read(vm.gameDir) }
    }
    val on = values["kill_effect"] == "1"
    val current = values["kill_effect_style"] ?: "splash"
    fun use(id: String?) {
        scope.launch {
            withContext(Dispatchers.IO) {
                ClientTools.save(vm.gameDir, "kill_effect", id != null)
                if (id != null) ClientTools.save(vm.gameDir, "kill_effect_style", id)
            }
            rev++
        }
    }

    LazyVerticalGrid(
        GridCells.Adaptive(190.dp), Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText("Kill effects", style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                BasicText(
                    "Particles and a sound where something you hit dies. Only you see them, on any server." +
                        if (!Store.SELLING) " Paid effects go on sale soon." else "",
                    style = Type.Small,
                )
            }
        }
        items(Store.EFFECTS, key = { it.id }) { fx ->
            val inUse = on && fx.free && fx.id == current
            EffectCard(fx, inUse) { if (inUse) use(null) else use(fx.id) }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { PackCard() }
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(6.dp)) }
    }
}

@Composable
private fun EffectCard(fx: KillEffect, inUse: Boolean, toggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().glassTile(16.dp, selected = inUse).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FxPreview(fx, Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(12.dp)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BasicText(fx.name, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                BasicText(fx.blurb, style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(if (fx.free) "Free" else Store.thb(fx.priceThb), style = Type.Body.copy(fontSize = 14.sp, color = if (fx.free) Xc.Accent else Xc.Text), modifier = Modifier.weight(1f))
            when {
                fx.free -> XenionButton(if (inUse) "In use" else "Use", variant = if (inUse) ButtonVariant.EMERALD else ButtonVariant.SLATE, size = ButtonSize.SM, onClick = toggle)
                else -> XenionButton("Soon", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enabled = Store.SELLING) { }
            }
        }
    }
}

@Composable
private fun PackCard() {
    Row(
        Modifier.fillMaxWidth().glassTile(16.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(64.dp).height(64.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Color(0xFF3FA9F5), Color(0xFFB07CFF))))) {
            FxPreview(Store.EFFECTS.first { it.id == "aurora" }, Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            BasicText(Store.PACK_NAME, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
            BasicText(
                "All ${Store.PAID.size} paid effects: ${Store.PAID.joinToString { it.name }}. Save ${Store.thb(Store.packSaves)}.",
                style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        BasicText(Store.thb(Store.PACK_THB), style = Type.Body.copy(fontSize = 15.sp))
        XenionButton("Soon", variant = ButtonVariant.SLATE, size = ButtonSize.SM, enabled = Store.SELLING) { }
    }
}

/** A looping drawing of the effect (still when Reduce motion is on). */
@Composable
fun FxPreview(fx: KillEffect, modifier: Modifier = Modifier) {
    val still = PixelFx.reducedMotion
    val t by if (still) remember { androidx.compose.runtime.mutableFloatStateOf(0.45f) } else
        rememberInfiniteTransition(label = "fx").animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val seeds = remember(fx.id) { val r = java.util.Random(fx.id.hashCode().toLong()); List(28) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    Canvas(modifier.background(Brush.verticalGradient(listOf(Color(0xFF0B1B36), Color(0xFF07122A))))) {
        val cx = size.width / 2; val cy = size.height * 0.62f
        val unit = size.minDimension
        // the mob, as a soft shape
        drawRoundRect(Color.White.copy(alpha = 0.07f), Offset(cx - unit * 0.08f, cy - unit * 0.32f), androidx.compose.ui.geometry.Size(unit * 0.16f, unit * 0.36f), androidx.compose.ui.geometry.CornerRadius(unit * 0.04f))
        seeds.forEachIndexed { i, s ->
            val c = Color(fx.colors[i % fx.colors.size])
            val k = (t + s[2]) % 1f
            val fade = (1f - k).coerceIn(0f, 1f)
            val p: Offset = when (fx.motion) {
                FxMotion.BURST -> { val a = s[0] * 6.283f; Offset(cx + cos(a) * k * unit * 0.45f, cy - unit * 0.12f + sin(a) * k * unit * 0.35f) }
                FxMotion.RISE -> Offset(cx + (s[0] - 0.5f) * unit * 0.5f, cy - k * unit * 0.55f)
                FxMotion.FALL -> Offset(cx + (s[0] - 0.5f) * unit * 1.1f, -unit * 0.05f + k * unit * 0.75f)
                FxMotion.RING -> { val a = s[0] * 6.283f; Offset(cx + cos(a) * k * unit * 0.6f, cy + sin(a) * k * unit * 0.12f) }
                FxMotion.BOLT -> Offset(cx + (s[0] - 0.5f) * unit * 0.12f * (1 + k), cy - s[1] * unit * 0.62f)
                FxMotion.SPIRAL -> { val a = k * 9f + s[0] * 6.283f; Offset(cx + cos(a) * unit * 0.22f, cy - k * unit * 0.6f) }
            }
            val r = unit * (0.012f + s[1] * 0.018f)
            val alpha = if (fx.motion == FxMotion.BOLT) (if ((t * 6).toInt() % 2 == 0) 0.95f else 0.35f) else fade
            drawCircle(c.copy(alpha = alpha * 0.35f), r * 2.4f, p)
            drawCircle(c.copy(alpha = alpha), r, p)
        }
    }
}
