package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
  primary = NeonCrimson,
  onPrimary = Color.White,
  primaryContainer = NeonCrimsonDark,
  onPrimaryContainer = Color(0xFFFFD9DF),
  secondary = ElectricCyan,
  onSecondary = Color(0xFF002026),
  secondaryContainer = ElectricCyanDark,
  onSecondaryContainer = Color(0xFFB3F7FF),
  tertiary = AmberPulse,
  onTertiary = Color(0xFF261900),
  tertiaryContainer = Color(0xFF3E2900),
  onTertiaryContainer = Color(0xFFFFE1A8),
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = ObsidianSurface,
  onSurface = TextPrimary,
  surfaceVariant = ObsidianSurfaceVariant,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurfaceVariant,
  surfaceContainerHigh = ObsidianSurfaceElevated,
  surfaceContainerHighest = Color(0xFF292E42),
  outline = TacticalOutline,
  outlineVariant = Color(0xFF1F2334),
  error = Color(0xFFFF4D6D),
  onError = Color.White,
)

private val TacticalShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun DragPulseTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = TacticalDarkColorScheme,
    typography = AppTypography,
    shapes = TacticalShapes,
    content = content,
  )
}
