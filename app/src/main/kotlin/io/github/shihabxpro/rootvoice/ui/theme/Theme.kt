package io.github.shihabxpro.rootvoice.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Terminal-adjacent palette: near-black paper, one green signal, amber for risk. */
object Ink {
    val Background = Color(0xFF0E1113)
    val Surface = Color(0xFF161A1D)
    val SurfaceHigh = Color(0xFF1E2427)
    val Line = Color(0xFF2A3236)
    val Signal = Color(0xFF7BD88F)
    val OnSignal = Color(0xFF06200E)
    val Amber = Color(0xFFE8B24A)
    val Danger = Color(0xFFE5636E)
    val Text = Color(0xFFE6EAE8)
    val Muted = Color(0xFF93A09B)
    val Code = Color(0xFFBFE6C9)
}

private val RootVoiceScheme = darkColorScheme(
    primary = Ink.Signal,
    onPrimary = Ink.OnSignal,
    secondary = Ink.Amber,
    onSecondary = Color(0xFF1F1503),
    background = Ink.Background,
    onBackground = Ink.Text,
    surface = Ink.Surface,
    onSurface = Ink.Text,
    surfaceVariant = Ink.SurfaceHigh,
    onSurfaceVariant = Ink.Muted,
    outline = Ink.Line,
    outlineVariant = Ink.Line,
    error = Ink.Danger,
    onError = Color(0xFF200305),
)

private val RootVoiceType = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.4.sp),
)

@Composable
fun RootVoiceTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RootVoiceScheme,
        typography = RootVoiceType,
        content = content,
    )
}
