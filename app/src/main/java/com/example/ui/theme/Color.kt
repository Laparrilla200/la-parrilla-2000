package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// La Parrilla 200 - Brand Identity: Red, Black, and White
val CharcoalBlack = Color(0xFF121212)
val DeepCharcoal = Color(0xFF18181A)
val SurfaceCharcoal = Color(0xFF222226)
val SurfaceVariantDark = Color(0xFF2C2C30)
val OutlineDark = Color(0xFF404046)

// Crimson & Flame Red
val GrillCrimson = Color(0xFFD32F2F)
val GrillFireRed = Color(0xFFE53935)
val GrillRedDark = Color(0xFFB71C1C)
val GrillRedLight = Color(0xFFFF5252)

// White & Neutrals
val PureWhite = Color(0xFFFFFFFF)
val OffWhite = Color(0xFFF5F5F7)
val MutedWhite = Color(0xFFB3B3B7)
val DarkText = Color(0xFF1A1A1A)

// Status & Indicators
val AmberWarning = Color(0xFFFFB300)
val GreenSuccess = Color(0xFF43A047)
val BlueInfo = Color(0xFF1E88E5)
val ThermalPaper = Color(0xFFFFFDF5)
val ThermalInk = Color(0xFF1B1B1B)

@Immutable
data class ParrillaPalette(
  val isLight: Boolean,
  val bgBase: Color,
  val bgSurface: Color,
  val bgCard: Color,
  val bgCardElevated: Color,
  val bgChip: Color,
  val bgInput: Color,
  val bgBannerAmber: Color,
  val bgBannerRed: Color,
  val bgBannerGreen: Color,
  val bgBannerBlue: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val borderSubtle: Color,
  val borderStrong: Color,
  val accentAmberText: Color,
  val accentBlueText: Color,
  val accentGreenText: Color,
  val accentRedText: Color,
  val navBarBg: Color,
  val navUnselected: Color
)

val DarkParrillaPalette = ParrillaPalette(
  isLight = false,
  bgBase = CharcoalBlack,
  bgSurface = DeepCharcoal,
  bgCard = Color(0xFF1E1E24),
  bgCardElevated = SurfaceCharcoal,
  bgChip = Color(0xFF24242C),
  bgInput = Color(0xFF1A1A20),
  bgBannerAmber = Color(0xFF282214),
  bgBannerRed = Color(0xFF2A1215),
  bgBannerGreen = Color(0xFF0F2E1E),
  bgBannerBlue = Color(0xFF0E2231),
  textPrimary = PureWhite,
  textSecondary = Color(0xFFD6D6DE),
  textMuted = Color(0xFFA1A1AA),
  borderSubtle = Color(0xFF303038),
  borderStrong = Color(0xFF475569),
  accentAmberText = Color(0xFFFFD54F),
  accentBlueText = Color(0xFF7DD3FC),
  accentGreenText = Color(0xFF86EFAC),
  accentRedText = Color(0xFFFCA5A5),
  navBarBg = DeepCharcoal,
  navUnselected = Color(0xFF999999)
)

val LightParrillaPalette = ParrillaPalette(
  isLight = true,
  bgBase = Color(0xFFF3F4F8),
  bgSurface = PureWhite,
  bgCard = PureWhite,
  bgCardElevated = Color(0xFFEDF0F5),
  bgChip = Color(0xFFE5E9F0),
  bgInput = PureWhite,
  bgBannerAmber = Color(0xFFFFF8E1),
  bgBannerRed = Color(0xFFFEE2E2),
  bgBannerGreen = Color(0xFFDCFCE7),
  bgBannerBlue = Color(0xFFE0F2FE),
  textPrimary = Color(0xFF111827),
  textSecondary = Color(0xFF374151),
  textMuted = Color(0xFF6B7280),
  borderSubtle = Color(0xFFD1D5DB),
  borderStrong = Color(0xFF9CA3AF),
  accentAmberText = Color(0xFF92400E),
  accentBlueText = Color(0xFF0369A1),
  accentGreenText = Color(0xFF166534),
  accentRedText = Color(0xFFB91C1C),
  navBarBg = PureWhite,
  navUnselected = Color(0xFF6B7280)
)

