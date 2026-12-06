package com.remote.haiertv.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.remote.haiertv.data.ThemeMode

/** Extra colors for remote-specific surfaces (key caps, D-pad ring). */
data class RemoteColors(
    val body: Color, val key: Color, val keyContent: Color, val ring: Color, val ringContent: Color,
    val okKey: Color, val power: Color,
)

val LocalRemoteColors = staticCompositionLocalOf {
    RemoteColors(Color(0xFF161B22), Color(0xFF232A34), Color(0xFFE6EDF3), Color(0xFFE4E7EB), Color(0xFF30363D), Color(0xFF14181F), Color(0xFFE5484D))
}

private val Dark = darkColorScheme(
    primary = Color(0xFF4C8DFF), onPrimary = Color.White,
    secondary = Color(0xFF7CC4FF), background = Color(0xFF0D1117), onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF0D1117), onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF1C222B), onSurfaceVariant = Color(0xFF9DA7B3),
    surfaceContainer = Color(0xFF161B22), surfaceContainerHigh = Color(0xFF1C222B),
    error = Color(0xFFFF6B6B), outline = Color(0xFF30363D),
)
private val Light = lightColorScheme(
    primary = Color(0xFF0B5FFF), onPrimary = Color.White,
    background = Color(0xFFF3F5F8), surface = Color(0xFFF3F5F8),
    surfaceVariant = Color(0xFFE3E8EF), surfaceContainer = Color(0xFFFFFFFF),
)

@Composable
fun HaierRemoteTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> isSystemInDarkTheme() }
    val remote = if (dark) RemoteColors(
        body = Color(0xFF14181F), key = Color(0xFF232A34), keyContent = Color(0xFFE6EDF3),
        ring = Color(0xFFE4E7EB), ringContent = Color(0xFF3A414B), okKey = Color(0xFF111418), power = Color(0xFFE5484D)
    ) else RemoteColors(
        body = Color(0xFF1B1F26), key = Color(0xFF2B323C), keyContent = Color(0xFFF2F4F7),
        ring = Color(0xFFE9ECF0), ringContent = Color(0xFF3A414B), okKey = Color(0xFF15191F), power = Color(0xFFE5484D)
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalRemoteColors provides remote) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Typography(), content = content)
    }
}
