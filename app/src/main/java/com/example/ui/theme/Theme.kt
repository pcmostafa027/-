package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = AbyssPrimary,
    onPrimary = AbyssOnPrimary,
    primaryContainer = AbyssPrimaryContainer,
    onPrimaryContainer = AbyssOnPrimaryContainer,
    secondary = AbyssSecondary,
    onSecondary = AbyssOnSecondary,
    secondaryContainer = AbyssSecondaryContainer,
    onSecondaryContainer = AbyssOnSecondaryContainer,
    tertiary = AbyssTertiary,
    onTertiary = AbyssOnTertiary,
    tertiaryContainer = AbyssTertiaryContainer,
    onTertiaryContainer = AbyssOnTertiaryContainer,
    background = AbyssBackground,
    onBackground = AbyssOnBackground,
    surface = AbyssSurface,
    onSurface = AbyssOnSurface,
    surfaceVariant = AbyssSurfaceVariant,
    onSurfaceVariant = AbyssOnSurfaceVariant,
    outline = AbyssOutline,
    outlineVariant = AbyssOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = LagoonPrimary,
    onPrimary = LagoonOnPrimary,
    primaryContainer = LagoonPrimaryContainer,
    onPrimaryContainer = LagoonOnPrimaryContainer,
    secondary = LagoonSecondary,
    onSecondary = LagoonOnSecondary,
    secondaryContainer = LagoonSecondaryContainer,
    onSecondaryContainer = LagoonOnSecondaryContainer,
    tertiary = LagoonTertiary,
    onTertiary = LagoonOnTertiary,
    tertiaryContainer = LagoonTertiaryContainer,
    onTertiaryContainer = LagoonOnTertiaryContainer,
    background = LagoonBackground,
    onBackground = LagoonOnBackground,
    surface = LagoonSurface,
    onSurface = LagoonOnSurface,
    surfaceVariant = LagoonSurfaceVariant,
    onSurfaceVariant = LagoonOnSurfaceVariant,
    outline = LagoonOutline,
    outlineVariant = LagoonOutlineVariant
)

val AquaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun AquaOSTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AquaTypography,
        shapes = AquaShapes,
        content = content
    )
}
