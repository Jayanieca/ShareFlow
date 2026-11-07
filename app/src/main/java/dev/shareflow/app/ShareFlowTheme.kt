package dev.shareflow.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4E3AA3),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE6FF),
    onPrimaryContainer = Color(0xFF251653),
    secondary = Color(0xFF605875),
    secondaryContainer = Color(0xFFECE4F5),
    onSecondaryContainer = Color(0xFF281E38),
    background = Color(0xFFFAF8FE),
    surface = Color(0xFFFAF8FE),
    onSurface = Color(0xFF201B2B),
    onSurfaceVariant = Color(0xFF514A5C),
    outlineVariant = Color(0xFFDCD5E7),
    surfaceContainerLow = Color(0xFFF3EFFA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCFBCFF),
    onPrimary = Color(0xFF322064),
    primaryContainer = Color(0xFF3E2D7A),
    onPrimaryContainer = Color(0xFFF0E7FF),
    secondary = Color(0xFFCFC1E2),
    secondaryContainer = Color(0xFF433851),
    onSecondaryContainer = Color(0xFFF0E3FF),
    background = Color(0xFF16131D),
    surface = Color(0xFF16131D),
    onSurface = Color(0xFFECE4F6),
    onSurfaceVariant = Color(0xFFCEC3DA),
    outlineVariant = Color(0xFF4B4459),
    surfaceContainerLow = Color(0xFF211C2C),
)

@Composable
internal fun ShareFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
