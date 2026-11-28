package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BhonduDarkColorScheme =
  darkColorScheme(
    primary = ElectricCoral,
    onPrimary = VelvetObsidian,
    primaryContainer = ElectricCoralSoft,
    onPrimaryContainer = WarmAmber,
    secondary = WarmAmber,
    onSecondary = VelvetObsidian,
    secondaryContainer = WarmAmberDark,
    onSecondaryContainer = WarmAmber,
    tertiary = SyncMint,
    onTertiary = VelvetObsidian,
    tertiaryContainer = SyncMintDark,
    onTertiaryContainer = SyncMint,
    background = VelvetObsidian,
    onBackground = IvoryText,
    surface = VelvetNight,
    onSurface = IvoryText,
    surfaceVariant = VelvetSurface,
    onSurfaceVariant = LavenderMuted,
    surfaceContainerHigh = VelvetElevated,
    outline = VelvetOutline,
    error = RoseError,
    onError = VelvetObsidian,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseError,
  )

private val BhonduLightColorScheme =
  lightColorScheme(
    primary = CoralDeep,
    onPrimary = Color.White,
    primaryContainer = WarmPaper,
    onPrimaryContainer = CoralDeep,
    secondary = WarmAmberDark,
    onSecondary = Color.White,
    tertiary = SyncMintDark,
    onTertiary = Color.White,
    background = CreamLight,
    onBackground = PlumInk,
    surface = Color.White,
    onSurface = PlumInk,
    surfaceVariant = WarmPaper,
    onSurfaceVariant = PlumMuted,
  )

val BhonduShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
  )

@Composable
fun BhonduMusicTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) BhonduDarkColorScheme else BhonduLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = BhonduTypography,
    shapes = BhonduShapes,
    content = content,
  )
}
