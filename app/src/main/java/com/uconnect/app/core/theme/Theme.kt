package com.uconnect.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
private val UConnectLightColorScheme = lightColorScheme(
    primary = UConnectPrimary,
    onPrimary = UConnectOnPrimary,
    primaryContainer = UConnectPrimaryContainer,
    onPrimaryContainer = UConnectOnPrimaryContainer,
    secondary = UConnectSecondary,
    onSecondary = UConnectOnSecondary,
    secondaryContainer = UConnectSecondaryContainer,
    onSecondaryContainer = UConnectOnSecondaryContainer,
    tertiary = UConnectTertiary,
    onTertiary = UConnectOnTertiary,
    tertiaryContainer = UConnectTertiaryContainer,
    onTertiaryContainer = UConnectOnTertiaryContainer,
    background = UConnectBackground,
    onBackground = UConnectOnBackground,
    surface = UConnectSurface,
    onSurface = UConnectOnSurface,
    surfaceVariant = UConnectSurfaceVariant,
    onSurfaceVariant = UConnectOnSurfaceVariant,
    surfaceContainerLowest = UConnectSurfaceContainerLowest,
    surfaceContainerLow = UConnectSurfaceContainerLow,
    surfaceContainer = UConnectSurfaceContainer,
    surfaceContainerHigh = UConnectSurfaceContainerHigh,
    surfaceContainerHighest = UConnectSurfaceContainerHighest,
    outline = UConnectOutline,
    outlineVariant = UConnectOutlineVariant,
    error = UConnectError,
    onError = UConnectOnError,
    errorContainer = UConnectErrorContainer,
    onErrorContainer = UConnectOnErrorContainer,
    inverseSurface = UConnectInverseSurface,
    inverseOnSurface = UConnectInverseOnSurface,
    inversePrimary = UConnectInversePrimary,
    scrim = UConnectScrim
)

@Composable
fun UConnectTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UConnectLightColorScheme,
        typography = UConnectTypography,
        shapes = UConnectShapes,
        content = content
    )
}