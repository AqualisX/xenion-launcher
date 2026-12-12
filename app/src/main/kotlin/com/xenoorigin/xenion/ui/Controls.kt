package com.xenoorigin.xenion.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** สวิตช์แบบเม็ดยา: เปิด = ไล่สีฟ้า ปุ่มกลมเลื่อนแบบสปริง */
@Composable
fun XSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    // the knob springs across with a little overshoot and stretches while it travels, like a drop of liquid
    val p by androidx.compose.animation.core.animateFloatAsState(if (checked) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.58f, stiffness = 420f), label = "thumb")
    val stretch = (1f - kotlin.math.abs(2f * p.coerceIn(0f, 1f) - 1f)) * 8f
    val knobW = (22f + stretch).dp
    val x = (14f + 22f * p).dp - knobW / 2
    val v = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD
    val on by androidx.compose.animation.core.animateFloatAsState(if (checked) 1f else 0f, tween(200), label = "on")
    Box(
        Modifier.size(60.dp, 48.dp)
            .semantics { toggleableState = ToggleableState(checked) }
            .pressable(role = Role.Switch) { com.xenoorigin.xenion.ui.pixel.PixelSfx.click(); onChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(50.dp, 28.dp).clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.12f * (1f - on)))
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(v.base.copy(alpha = on), v.top.copy(alpha = on))))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
        ) {
            Box(Modifier.offset(x = x, y = 3.dp).size(knobW, 22.dp).clip(RoundedCornerShape(11.dp)).background(Color.White))
        }
    }
}

/** แถบเลื่อน + ปุ่ม −/+ + ค่าตัวเลข; ลากหรือแตะบนแถบได้ ค่าปัดตาม step */
@Composable
fun XSlider(value: Int, min: Int, max: Int, step: Int, unit: String, onChange: (Int) -> Unit) {
    fun snap(v: Float) = (((v - min) / step).roundToInt() * step + min).coerceIn(min, max)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StepButton("−", "Decrease") { onChange((value - step).coerceIn(min, max)) }
        BoxWithConstraints(
            Modifier.width(170.dp).height(48.dp)
                .semantics {
                    stateDescription = "$value $unit"
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), min.toFloat()..max.toFloat(), (max - min) / step - 1)
                    setProgress { t -> onChange(snap(t)); true }
                }
                .pointerInput(min, max, step) {
                    detectTapGestures { p -> onChange(snap(min + (max - min) * (p.x / size.width))) }
                }
                .pointerInput(min, max, step) {
                    detectDragGestures { change, _ -> onChange(snap(min + (max - min) * (change.position.x / size.width).coerceIn(0f, 1f))) }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val f = (value - min).toFloat() / (max - min).coerceAtLeast(1)
            val v = com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.12f)))
            Box(Modifier.fillMaxWidth(f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(v.base, v.top))))
            Box(Modifier.offset(x = maxWidth * f - 10.dp).size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color.White))
        }
        StepButton("+", "Increase") { onChange((value + step).coerceIn(min, max)) }
        BasicText("$value$unit", style = Type.Mono.copy(fontSize = 14.sp), modifier = Modifier.width(78.dp))
    }
}

@Composable
private fun StepButton(label: String, desc: String, onClick: () -> Unit) =
    com.xenoorigin.xenion.ui.pixel.XenionButton(
        if (label == "+") "+" else "-", Modifier.semantics { this.stateDescription = desc },
        variant = com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE, size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM,
        enableParticles = false, onClick = onClick,
    )

/** ตัวเลือก/แท็บ: ปุ่มเล็ก; อันที่เลือกเป็นสีฟ้า ที่เหลือเป็นกระจก */
@Composable
fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o == selected
            com.xenoorigin.xenion.ui.pixel.XenionButton(
                o, Modifier.semantics { stateDescription = if (on) "Selected" else "Not selected" },
                variant = if (on) com.xenoorigin.xenion.ui.pixel.ButtonVariant.EMERALD else com.xenoorigin.xenion.ui.pixel.ButtonVariant.SLATE,
                size = com.xenoorigin.xenion.ui.pixel.ButtonSize.SM, enableParticles = false,
            ) { onSelect(o) }
        }
    }
}

/** ป้ายเล็ก: ค่านี้บันทึกแล้ว แต่จะมีผลเมื่อมีเครื่องยนต์เกม */
@Composable
fun PendingBadge() {
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        BasicText("applies with the game engine", style = Type.Mono.copy(fontSize = 12.sp, color = Xc.Muted))
    }
}

@Composable
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(com.xenoorigin.xenion.ui.pixel.Surf.Border))

@Composable
fun VBar() = Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.07f)))
