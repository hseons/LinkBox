package com.linkbox.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.linkbox.data.local.entity.ThemeMode

private val LightColors = lightColorScheme(
    primary = Stone800,
    onPrimary = Color.White,
    primaryContainer = Stone100,
    onPrimaryContainer = Stone900,
    secondary = Bronze,
    onSecondary = Color.White,
    secondaryContainer = BronzeLight,
    onSecondaryContainer = Stone900,
    background = Canvas,
    onBackground = Stone900,
    surface = Canvas,
    onSurface = Stone900,
    surfaceVariant = Stone100,
    onSurfaceVariant = Stone600,
    surfaceTint = Stone200,
    outline = Stone300,
    outlineVariant = Stone200,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = NightOnSurface,
    onPrimary = NightCanvas,
    primaryContainer = NightSurfaceVariant,
    onPrimaryContainer = NightOnSurface,
    secondary = Color(0xFFD6B98C),
    onSecondary = NightCanvas,
    secondaryContainer = Color(0xFF3A3327),
    onSecondaryContainer = NightOnSurface,
    background = NightCanvas,
    onBackground = NightOnSurface,
    surface = NightCanvas,
    onSurface = NightOnSurface,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightOnSurfaceVariant,
    surfaceTint = NightSurface,
    outline = NightOutline,
    outlineVariant = NightSurfaceVariant,
    error = Color(0xFFF2B8B5),
    onError = NightCanvas
)

private val LinkBoxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LinkBoxTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = LinkBoxTypography,
        shapes = LinkBoxShapes,
        content = content
    )
}
