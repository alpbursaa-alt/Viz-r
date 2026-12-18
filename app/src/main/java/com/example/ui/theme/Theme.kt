package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VizorDarkColorScheme = darkColorScheme(
    primary = ApertureAmber,
    onPrimary = ObsidianBg,
    primaryContainer = ApertureAmberDark,
    onPrimaryContainer = ApertureAmberLight,
    secondary = HorizonEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = HorizonEmeraldDark,
    onSecondaryContainer = HorizonEmerald,
    tertiary = WarningGold,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = SilverInk,
    surface = SlateSurface,
    onSurface = SilverInk,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = MutedInk,
    outline = OpticalBorder,
    outlineVariant = SlateElevated,
    error = TiltCoral,
    onError = ObsidianBg,
    errorContainer = TiltCoralDark,
    onErrorContainer = TiltCoral
)

private val VizorLightColorScheme = lightColorScheme(
    primary = AmberDeep,
    onPrimary = PaperSurface,
    primaryContainer = Color(0xFFFFE7BE),
    onPrimaryContainer = Color(0xFF472C00),
    secondary = EmeraldDeep,
    onSecondary = PaperSurface,
    secondaryContainer = Color(0xFFD2F7E7),
    onSecondaryContainer = Color(0xFF003B23),
    tertiary = WarningGold,
    onTertiary = InkCharcoal,
    background = PaperBg,
    onBackground = InkCharcoal,
    surface = PaperSurface,
    onSurface = InkCharcoal,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = PaperBorder,
    outlineVariant = PaperSurfaceVariant,
    error = Color(0xFFD32F2F),
    onError = PaperSurface
)

val VizorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VizorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VizorDarkColorScheme else VizorLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = VizorTypography,
        shapes = VizorShapes,
        content = content
    )
}
