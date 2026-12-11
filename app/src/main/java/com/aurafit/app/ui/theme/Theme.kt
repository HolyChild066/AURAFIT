package com.aurafit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AuraDarkColorScheme = darkColorScheme(
    primary = AuraPrimary,
    onPrimary = AuraOnPrimary,
    primaryContainer = AuraPrimaryContainer,
    onPrimaryContainer = AuraOnPrimaryContainer,
    secondary = AuraSecondary,
    onSecondary = AuraOnSecondary,
    secondaryContainer = AuraSecondaryContainer,
    onSecondaryContainer = AuraOnSecondaryContainer,
    tertiary = AuraTertiary,
    onTertiary = AuraOnTertiary,
    tertiaryContainer = AuraTertiaryContainer,
    onTertiaryContainer = AuraOnTertiaryContainer,
    background = AuraBackground,
    onBackground = AuraOnSurface,
    surface = AuraSurface,
    onSurface = AuraOnSurface,
    surfaceVariant = AuraSurfaceContainerHighest,
    onSurfaceVariant = AuraOnSurfaceVariant,
    surfaceContainerLowest = AuraSurfaceContainerLowest,
    surfaceContainerLow = AuraSurfaceContainerLow,
    surfaceContainer = AuraSurfaceContainer,
    surfaceContainerHigh = AuraSurfaceContainerHigh,
    surfaceContainerHighest = AuraSurfaceContainerHighest,
    outline = AuraOutline,
    outlineVariant = AuraOutlineVariant,
    error = AuraError,
    onError = AuraBackground,
    errorContainer = AuraErrorContainer,
    onErrorContainer = AuraOnErrorContainer
)

@Composable
fun AuraFitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AuraDarkColorScheme,
        typography = AuraTypography,
        shapes = AuraShapes,
        content = content
    )
}
