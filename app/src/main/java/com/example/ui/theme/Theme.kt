package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LuminaGlassTokens(
  val isMidnight: Boolean,
  val adaptiveTint: Color,
  val luminanceTop: Color,
  val luminanceMid: Color,
  val luminanceBottom: Color,
  val rimTopLeft: Color,
  val rimCenter: Color,
  val rimBottomRight: Color,
  val innerBevelGlow: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val iconLabelColor: Color,
  val accent: Color,
  val accentTimer: Color,
)

val LocalLuminaTokens =
  staticCompositionLocalOf {
    LuminaGlassTokens(
      isMidnight = true,
      adaptiveTint = Color(0xFF141824).copy(alpha = 0.28f),
      luminanceTop = Color.White.copy(alpha = 0.22f),
      luminanceMid = Color.White.copy(alpha = 0.14f),
      luminanceBottom = Color.White.copy(alpha = 0.06f),
      rimTopLeft = Color.White.copy(alpha = 0.65f),
      rimCenter = Color.White.copy(alpha = 0.12f),
      rimBottomRight = Color.White.copy(alpha = 0.35f),
      innerBevelGlow = Color.White.copy(alpha = 0.15f),
      textPrimary = MidnightTextPrimary,
      textSecondary = MidnightTextSecondary,
      iconLabelColor = Color.White,
      accent = LuminaCyan,
      accentTimer = LuminaOrange,
    )
  }

private val MidnightColorScheme =
  darkColorScheme(
    primary = LuminaCyan,
    secondary = LuminaIndigo,
    tertiary = LuminaOrange,
    background = Color(0xFF0A0D16),
    surface = Color(0x47141824),
    onPrimary = Color.White,
    onBackground = MidnightTextPrimary,
    onSurface = MidnightTextPrimary,
  )

private val DaylightColorScheme =
  lightColorScheme(
    primary = LuminaBlue,
    secondary = LuminaTeal,
    tertiary = LuminaOrange,
    background = Color(0xFFEAF2FA),
    surface = Color(0x24FFFFFF),
    onPrimary = Color.White,
    onBackground = DaylightTextPrimary,
    onSurface = DaylightTextPrimary,
  )

@Composable
fun LuminaTheme(
  isMidnight: Boolean,
  content: @Composable () -> Unit,
) {
  val tokens =
    LuminaGlassTokens(
      isMidnight = isMidnight,
      adaptiveTint =
        if (isMidnight) Color(0xFF141824).copy(alpha = 0.28f)
        else Color.White.copy(alpha = 0.14f),
      luminanceTop = Color.White.copy(alpha = 0.22f),
      luminanceMid = Color.White.copy(alpha = 0.14f),
      luminanceBottom = Color.White.copy(alpha = 0.06f),
      rimTopLeft = Color.White.copy(alpha = 0.65f),
      rimCenter = Color.White.copy(alpha = 0.12f),
      rimBottomRight = Color.White.copy(alpha = 0.35f),
      innerBevelGlow = Color.White.copy(alpha = 0.15f),
      textPrimary = if (isMidnight) MidnightTextPrimary else DaylightTextPrimary,
      textSecondary = if (isMidnight) MidnightTextSecondary else DaylightTextSecondary,
      iconLabelColor = Color.White,
      accent = if (isMidnight) LuminaCyan else LuminaBlue,
      accentTimer = LuminaOrange,
    )

  val colorScheme = if (isMidnight) MidnightColorScheme else DaylightColorScheme

  CompositionLocalProvider(LocalLuminaTokens provides tokens) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = LuminaTypography,
      content = content,
    )
  }
}
