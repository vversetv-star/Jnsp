package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JnspColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidNavy,
    primaryContainer = SlatePanel,
    onPrimaryContainer = TextIce,
    secondary = HeroCrimson,
    onSecondary = TextIce,
    secondaryContainer = HeroCrimsonDark,
    onSecondaryContainer = TextIce,
    tertiary = PlasmaViolet,
    onTertiary = TextIce,
    background = VoidNavy,
    onBackground = TextIce,
    surface = ObsidianSurface,
    onSurface = TextIce,
    surfaceVariant = SlatePanel,
    onSurfaceVariant = TextMuted,
    outline = SlateBorder
)

private val JnspShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun JnspTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JnspColorScheme,
        typography = AppTypography,
        shapes = JnspShapes,
        content = content
    )
}
