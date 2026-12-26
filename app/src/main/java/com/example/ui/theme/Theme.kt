package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = TacticalAmber,
    onPrimary = InkOnAmber,
    primaryContainer = TacticalAmberContainer,
    onPrimaryContainer = TacticalAmberBright,
    secondary = SignalGreen,
    onSecondary = ObsidianBackground,
    secondaryContainer = SignalGreenContainer,
    onSecondaryContainer = SignalGreen,
    tertiary = TacticalAmberDeep,
    onTertiary = InkOnAmber,
    background = ObsidianBackground,
    onBackground = InkPrimary,
    surface = GraphiteSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceHigh,
    onSurfaceVariant = InkSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorderActive,
    error = AlertCrimson,
    onError = ObsidianBackground,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson
)

val TorchShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TorchUnlockTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = TorchTypography,
        shapes = TorchShapes,
        content = content
    )
}
