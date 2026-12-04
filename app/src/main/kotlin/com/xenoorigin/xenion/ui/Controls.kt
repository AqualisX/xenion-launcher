package com.xenoorigin.xenion.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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

/** สวิตช์: ปุ่มกลมเลื่อนแบบสปริง พื้นที่แตะ 48 dp */
@Composable
fun XSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (checked) 24.dp else 2.dp, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), label = "thumb")
    val track by animateColorAsState(if (checked) Xc.Accent else Color.White.copy(alpha = 0.16f), tween(200), label = "track")
    Box(
        Modifier.size(60.dp, 48.dp)
            .semantics { toggleableState = ToggleableState(checked) }
            .pressable(role = Role.Switch) { onChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(15.dp)).background(track)) {
            Box(Modifier.offset(x = x, y = 3.dp).size(24.dp).clip(CircleShape).background(if (checked) Xc.Ground else Xc.Text))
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
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.14f)))
            Box(Modifier.fillMaxWidth(f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Xc.Accent))
            Box(Modifier.offset(x = maxWidth * f - 11.dp).size(22.dp).clip(CircleShape).background(Xc.Text))
        }
        StepButton("+", "Increase") { onChange((value + step).coerceIn(min, max)) }
        BasicText("$value$unit", style = Type.Mono.copy(fontSize = 14.sp), modifier = Modifier.width(78.dp))
    }
}

@Composable
private fun StepButton(label: String, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
            .semantics { this.stateDescription = desc }.pressable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { BasicText(label, style = Type.Mono.copy(fontSize = 18.sp)) }
}

/** ตัวเลือกแบบเม็ดยา (เลือกได้หนึ่งอัน) — ใช้ทั้งแท็บและค่าตัวเลือก */
@Composable
fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            val on = o == selected
            val bg by animateColorAsState(if (on) Xc.Text else Color.White.copy(alpha = 0.07f), tween(180), label = "chip")
            Box(
                Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(bg)
                    .semantics { stateDescription = if (on) "Selected" else "Not selected" }
                    .pressable(role = Role.Tab) { onSelect(o) }.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) { BasicText(o, style = Type.Body.copy(color = if (on) Xc.Ground else Xc.Text)) }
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
fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.07f)))

@Composable
fun VBar() = Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.07f)))
