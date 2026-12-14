package io.github.shihabxpro.rootvoice.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Material You: the phone's wallpaper palette on Android 12+, a calm green
 * fallback elsewhere. No custom fonts — Bengali needs the system's own glyph
 * coverage, and a wrong font is worse than the default one.
 */
private val FallbackLight = lightColorScheme(
    primary = Color(0xFF2E6B5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F0DC),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF4A635C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE8E0),
    onSecondaryContainer = Color(0xFF06201A),
    tertiary = Color(0xFF7C5635),
    onTertiary = Color.White,
    background = Color(0xFFF6FBF7),
    onBackground = Color(0xFF171D1A),
    surface = Color(0xFFF6FBF7),
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurfaceVariant = Color(0xFF3F4944),
    outline = Color(0xFF6F7973),
)

private val FallbackDark = darkColorScheme(
    primary = Color(0xFF96D4C0),
    onPrimary = Color(0xFF00382C),
    primaryContainer = Color(0xFF14503F),
    onPrimaryContainer = Color(0xFFB2F0DC),
    secondary = Color(0xFFB1CCC3),
    onSecondary = Color(0xFF1C3530),
    secondaryContainer = Color(0xFF334B45),
    onSecondaryContainer = Color(0xFFCDE8E0),
    tertiary = Color(0xFFEDBD92),
    onTertiary = Color(0xFF49290C),
    background = Color(0xFF0F1512),
    onBackground = Color(0xFFDEE4DF),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDEE4DF),
    surfaceVariant = Color(0xFF3F4944),
    onSurfaceVariant = Color(0xFFBFC9C3),
    outline = Color(0xFF89938D),
)

private val Base = Typography()

/** Bengali matras need more leading than the Latin defaults give them. */
private val VoiceType = Base.copy(
    displaySmall = Base.displaySmall.copy(
        fontSize = 30.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Medium,
    ),
    headlineSmall = Base.headlineSmall.copy(
        fontSize = 24.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Medium,
    ),
    titleLarge = Base.titleLarge.copy(fontSize = 21.sp, lineHeight = 30.sp),
    titleMedium = Base.titleMedium.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = Base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = Base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 23.sp),
    labelLarge = Base.labelLarge.copy(fontSize = 14.sp),
)

private val Shape = Shapes()

@Composable
fun RootVoiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        darkTheme -> FallbackDark
        else -> FallbackLight
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = VoiceType,
        shapes = Shape,
        content = content,
    )
}
