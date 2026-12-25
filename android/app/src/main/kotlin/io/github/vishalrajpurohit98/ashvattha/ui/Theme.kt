package io.github.vishalrajpurohit98.ashvattha.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.vishalrajpurohit98.ashvattha.R
import io.github.vishalrajpurohit98.ashvattha.ThemeMode

@Immutable
data class Tones(val bg: Color, val surface: Color, val ink: Color, val soft: Color, val line: Color, val accent: Color, val onAccent: Color, val dark: Boolean)

private val Light = Tones(Color(0xFFF6F5F8), Color.White, Color(0xFF17131F), Color(0xFF625C6E), Color(0xFFE3E0E8), Color(0xFFC92F4F), Color.White, false)
private val Dark = Tones(Color(0xFF121016), Color(0xFF1E1B25), Color(0xFFF3EFF7), Color(0xFFB3ACBF), Color(0xFF37323F), Color(0xFFFF8E9E), Color(0xFF3A0716), true)
val LocalTones = staticCompositionLocalOf { Light }
val tones @Composable get() = LocalTones.current

private val Mukta = FontFamily(Font(R.font.mukta_regular), Font(R.font.mukta_medium, FontWeight.Medium), Font(R.font.mukta_bold, FontWeight.Bold))
private val Anek = FontFamily(Font(R.font.anek_bold, FontWeight.Bold))
private val Tiro = FontFamily(Font(R.font.tiro))

object Type {
    val display = TextStyle(fontFamily = Anek, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.02).em)
    val title = display.copy(fontSize = 25.sp, lineHeight = 29.sp)
    val heading = display.copy(fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.01).em)
    val body = TextStyle(fontFamily = Mukta, fontSize = 17.sp, lineHeight = 26.sp)
    val strong = body.copy(fontWeight = FontWeight.Bold)
    val label = TextStyle(fontFamily = Mukta, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
    val small = TextStyle(fontFamily = Mukta, fontSize = 14.sp, lineHeight = 20.sp)
    val verse = TextStyle(fontFamily = Tiro, fontSize = 25.sp, lineHeight = 38.sp)
}

@Composable
fun isDark(mode: ThemeMode) = when (mode) { ThemeMode.LIGHT -> false; ThemeMode.DARK -> true; ThemeMode.AUTO -> isSystemInDarkTheme() }

@Composable
fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val t = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = t.accent, onPrimary = t.onAccent, secondaryContainer = t.ink, onSecondaryContainer = t.bg, background = t.bg, onBackground = t.ink,
        surface = t.bg, onSurface = t.ink, onSurfaceVariant = t.soft, surfaceVariant = t.surface, surfaceContainer = t.surface, surfaceContainerHigh = t.surface,
        surfaceContainerHighest = t.surface, outline = t.soft, outlineVariant = t.line, inverseSurface = t.ink, inverseOnSurface = t.bg, inversePrimary = if (dark) Light.accent else Dark.accent,
    )
    CompositionLocalProvider(LocalTones provides t) {
        MaterialTheme(scheme, typography = Typography(bodyLarge = Type.body, bodyMedium = Type.small, labelLarge = Type.label, labelMedium = Type.small, bodySmall = Type.small), content = content)
    }
}
