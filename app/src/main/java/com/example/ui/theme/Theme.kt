package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val MomentraDarkScheme = darkColorScheme(
    primary = SignalCoral,
    onPrimary = CanvasVoid,
    primaryContainer = SignalCoralDim,
    onPrimaryContainer = TextPrimary,
    secondary = SoftCoral,
    onSecondary = CanvasVoid,
    secondaryContainer = SignalCoralDim,
    onSecondaryContainer = TextPrimary,
    tertiary = MintSignal,
    onTertiary = CanvasVoid,
    tertiaryContainer = MintSignalDim,
    onTertiaryContainer = TextPrimary,
    background = CanvasVoid,
    onBackground = TextPrimary,
    surface = CanvasVoid,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = DeepVoid,
    surfaceContainerLow = SurfaceDeep,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = GlassSurfaceHigh,
    surfaceContainerHighest = SurfaceBright,
    outline = HairlineStrong,
    outlineVariant = HairlineWhite,
    error = MutedCoral,
    onError = CanvasVoid,
    errorContainer = MutedCoralDim,
    onErrorContainer = TextPrimary
)

// Restrained modern radii — avoids overly bulbous "generic" cards
val MomentraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MomentraTheme(content: @Composable () -> Unit) {
    val reducedMotion = rememberReducedMotion()
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = MomentraDarkScheme,
            typography = MomentraTypography,
            shapes = MomentraShapes,
            content = content
        )
    }
}
