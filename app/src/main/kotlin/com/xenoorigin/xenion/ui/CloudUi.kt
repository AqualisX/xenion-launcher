package com.xenoorigin.xenion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The account screens' button: filled with the accent for the main action, glass for the rest. */
@Composable
internal fun AqButton(label: String, filled: Boolean, enabled: Boolean = true, said: String = label, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    Box(
        modifier.height(42.dp).clip(RoundedCornerShape(11.dp))
            .then(if (filled && enabled) Modifier.background(Xc.Accent) else Modifier.glassChip(11.dp, false))
            .pressable(enabled = enabled, onClick = onClick).semantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label, style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (filled && enabled) Color(0xFF06121F) else if (enabled) Xc.Text else Xc.Muted),
        )
    }
}

/** A text box with its label shown inside until you type. */
@Composable
internal fun AqField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth(),
    password: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, max: Int = 120,
) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(11.dp)).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) BasicText(label, style = Type.Body.copy(fontSize = 14.sp, color = Xc.Muted))
        BasicTextField(
            value, { onChange(it.take(max)) }, singleLine = true,
            textStyle = Type.Body.copy(fontSize = 14.sp), cursorBrush = SolidColor(Xc.Accent),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/** A short line of help or an error; read out when it changes. */
@Composable
internal fun AqNote(text: String, modifier: Modifier = Modifier, color: Color = Xc.Muted) {
    BasicText(text, style = Type.Small.copy(color = color), modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
