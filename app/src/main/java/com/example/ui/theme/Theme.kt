package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArenaDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = CrispWhite,
    primaryContainer = NeonPurpleDark,
    onPrimaryContainer = CrispWhite,
    secondary = ElectricBlue,
    onSecondary = ArenaBlack,
    secondaryContainer = ArenaSurfaceElevated,
    onSecondaryContainer = ElectricBlue,
    tertiary = NeonPurpleLight,
    onTertiary = ArenaBlack,
    background = ArenaBlack,
    onBackground = CrispWhite,
    surface = ArenaObsidian,
    onSurface = CrispWhite,
    surfaceVariant = ArenaSurface,
    onSurfaceVariant = MutedSteel,
    surfaceContainer = ArenaSurface,
    surfaceContainerHigh = ArenaSurfaceElevated,
    outline = ArenaBorder,
    outlineVariant = ArenaBorder,
    error = CrimsonAlert,
    onError = CrispWhite
)

private val ArenaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FFArenaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArenaDarkColorScheme,
        typography = ArenaTypography,
        shapes = ArenaShapes,
        content = content
    )
}
