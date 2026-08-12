package com.wuwalogdecoder.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val WaveCyan = Color(0xFF65DCEC)
val WaveBlue = Color(0xFF6E94DE)
val WaveViolet = Color(0xFFA98BE0)
val SuccessGreen = Color(0xFF36D399)
val WarningAmber = Color(0xFFFFC857)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB1C8),
    onPrimary = Color(0xFF5D1230),
    primaryContainer = Color(0xFF74334C),
    onPrimaryContainer = Color(0xFFFFD9E3),
    secondary = Color(0xFFBAC7FF),
    onSecondary = Color(0xFF243257),
    secondaryContainer = Color(0xFF3B486E),
    onSecondaryContainer = Color(0xFFDCE1FF),
    tertiary = Color(0xFFD9B9FF),
    onTertiary = Color(0xFF3C1F59),
    tertiaryContainer = Color(0xFF54386F),
    onTertiaryContainer = Color(0xFFF0DCFF),
    background = Color(0xFF17131C),
    onBackground = Color(0xFFECE0E8),
    surface = Color(0xFF17131C),
    onSurface = Color(0xFFECE0E8),
    surfaceVariant = Color(0xFF352B38),
    onSurfaceVariant = Color(0xFFD8C1CE),
    error = Color(0xFFFFB4AB),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF9D4567),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E3),
    onPrimaryContainer = Color(0xFF3F001D),
    secondary = Color(0xFF53679C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE1FF),
    onSecondaryContainer = Color(0xFF0E1B43),
    tertiary = Color(0xFF72548D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF0DCFF),
    onTertiaryContainer = Color(0xFF2B0A46),
    background = Color(0xFFFFF8FB),
    onBackground = Color(0xFF25191F),
    surface = Color(0xFFFFF8FB),
    onSurface = Color(0xFF25191F),
    surfaceVariant = Color(0xFFF2E3E9),
    onSurfaceVariant = Color(0xFF514349),
    error = Color(0xFFBA1A1A),
)

@Composable
fun WuWaLogDecoderTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) {
        DarkColors
    } else {
        LightColors
    }
    MaterialTheme(
        colorScheme = colors,
        content = content,
    )
}
