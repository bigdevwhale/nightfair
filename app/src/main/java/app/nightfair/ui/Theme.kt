package app.nightfair.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.nightfair.R

/** Yeseva One: the bold serif of old fair posters, for names and numbers. */
val Display = FontFamily(Font(R.font.yeseva))

/** Kurale: a warm, slightly hand-cut book face for everything else. */
val Body = FontFamily(Font(R.font.kurale, FontWeight.Normal), Font(R.font.kurale, FontWeight.Medium), Font(R.font.kurale, FontWeight.Bold))

/** Caveat: guests' notes. */
val Hand = FontFamily(Font(R.font.caveat))

object C {
    val night = Color(0xFF141A2E)
    val night2 = Color(0xFF1E2640)
    val night3 = Color(0xFF2A3354)
    val paper = Color(0xFFF1E6CC)
    val paper2 = Color(0xFFE4D3AE)
    val ink = Color(0xFF2B2230)
    val ink2 = Color(0xFF5E5060)
    val ochre = Color(0xFFD4A256)
    val gold = Color(0xFFE8C27A)
    val brick = Color(0xFFA3412F)
    val teal = Color(0xFF5E8A86)
    val plum = Color(0xFF5A2E4E)
    val cream = Color(0xFFF4EAD6)
    val glow = Color(0xFFFFD98E)
    val dim = Color(0xE00B0F1C)
}

val title = TextStyle(fontFamily = Display, fontSize = 24.sp, color = C.cream)
val body = TextStyle(fontFamily = Body, fontSize = 16.sp, color = C.cream, lineHeight = 21.sp)
val small = TextStyle(fontFamily = Body, fontSize = 13.sp, color = C.cream.copy(alpha = 0.75f), lineHeight = 17.sp)
val label = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.4.sp, color = C.ochre)

@Composable
fun FairTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = C.ochre, background = C.night, surface = C.night2), content = content)
}
