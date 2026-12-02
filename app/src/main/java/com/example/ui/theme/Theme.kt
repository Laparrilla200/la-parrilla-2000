package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val ParrillaDarkColorScheme = darkColorScheme(
  primary = GrillCrimson,
  onPrimary = PureWhite,
  primaryContainer = GrillRedDark,
  onPrimaryContainer = PureWhite,
  secondary = GrillFireRed,
  onSecondary = PureWhite,
  secondaryContainer = SurfaceVariantDark,
  onSecondaryContainer = PureWhite,
  tertiary = AmberWarning,
  onTertiary = CharcoalBlack,
  background = CharcoalBlack,
  onBackground = PureWhite,
  surface = DeepCharcoal,
  onSurface = PureWhite,
  surfaceVariant = SurfaceCharcoal,
  onSurfaceVariant = OffWhite,
  outline = OutlineDark,
  error = GrillRedLight,
  onError = CharcoalBlack
)

private val ParrillaLightColorScheme = lightColorScheme(
  primary = GrillCrimson,
  onPrimary = PureWhite,
  primaryContainer = Color(0xFFFFEBEE),
  onPrimaryContainer = GrillRedDark,
  secondary = GrillFireRed,
  onSecondary = PureWhite,
  secondaryContainer = Color(0xFFE5E9F0),
  onSecondaryContainer = DarkText,
  tertiary = Color(0xFFD97706),
  onTertiary = PureWhite,
  background = Color(0xFFF3F4F8),
  onBackground = Color(0xFF111827),
  surface = PureWhite,
  onSurface = Color(0xFF111827),
  surfaceVariant = Color(0xFFEDF0F5),
  onSurfaceVariant = Color(0xFF374151),
  outline = Color(0xFFD1D5DB),
  error = GrillRedDark,
  onError = PureWhite
)

val LocalParrillaColors = staticCompositionLocalOf { DarkParrillaPalette }
val LocalIsLightTheme = staticCompositionLocalOf { false }

@Composable
fun MyApplicationTheme(
  isLightTheme: Boolean = false,
  content: @Composable () -> Unit
) {
  val palette = if (isLightTheme) LightParrillaPalette else DarkParrillaPalette
  val colorScheme = if (isLightTheme) ParrillaLightColorScheme else ParrillaDarkColorScheme
  CompositionLocalProvider(
    LocalParrillaColors provides palette,
    LocalIsLightTheme provides isLightTheme
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content
    )
  }
}

