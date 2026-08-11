package com.yunxi.wuwalogdecoder.ui.theme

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

val WaveCyan = Color(0xFF20D5F8)
val WaveBlue = Color(0xFF277CFF)
val WaveViolet = Color(0xFF7B6DFF)
val SuccessGreen = Color(0xFF36D399)
val WarningAmber = Color(0xFFFFC857)

private val DarkColors = darkColorScheme(
    primary = WaveCyan,
    onPrimary = Color(0xFF001F28),
    primaryContainer = Color(0xFF063849),
    onPrimaryContainer = Color(0xFFB5EBFA),
    secondary = Color(0xFF9EBEFF),
    tertiary = Color(0xFFC1B7FF),
    background = Color(0xFF061019),
    onBackground = Color(0xFFE4F1F7),
    surface = Color(0xFF0B1822),
    onSurface = Color(0xFFE4F1F7),
    surfaceVariant = Color(0xFF142633),
    onSurfaceVariant = Color(0xFFB7C8D2),
    error = Color(0xFFFFB4AB),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF006780),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB6EAFA),
    onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF3C5F9E),
    tertiary = Color(0xFF5949B8),
    background = Color(0xFFF5FAFD),
    onBackground = Color(0xFF101D24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF101D24),
    surfaceVariant = Color(0xFFE2EEF3),
    onSurfaceVariant = Color(0xFF3E4B52),
    error = Color(0xFFBA1A1A),
)

@Composable
fun WuWaLogDecoderTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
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
