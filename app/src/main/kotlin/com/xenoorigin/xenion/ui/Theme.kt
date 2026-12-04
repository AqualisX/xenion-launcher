package com.xenoorigin.xenion.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.xenoorigin.xenion.R

object Xc {
    val Ground = Color(0xFF0E0D0C)
    val Rail = Color(0xFF141311)
    val RailLine = Color(0xFF22201D)
    val Card = Color(0xFF1B1A18)
    val CardLine = Color(0xFF2A2825)
    val Text = Color(0xFFF3EFE8)
    val Muted = Color(0xFFA8A29A)
    val Orange = Color(0xFFF28C28)
    val OrangeLip = Color(0xFFB45F12)
    val Ink = Color(0xFF1A1206)
    val Green = Color(0xFF3FA34D)
    val GreenLip = Color(0xFF2A7535)
    val Shade = Color(0xFF2B2B33)
}

val PixelFont = FontFamily(Font(R.font.pixelify_sans_bold, FontWeight.Bold))
val BodyFont = FontFamily(
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

object Type {
    val Title = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Color.White)
    val Label = TextStyle(fontFamily = PixelFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 0.6.sp, color = Xc.Text)
    val Body = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Xc.Text)
    val Small = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = Xc.Muted)
}
