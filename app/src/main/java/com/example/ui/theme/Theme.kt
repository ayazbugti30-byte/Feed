package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = LightLavender,
    onPrimary = Color(0xFF0A192F),
    primaryContainer = RoyalBlue,
    onPrimaryContainer = Color.White,
    secondary = SkyBlue,
    onSecondary = Color.White,
    tertiary = OnlineTeal,
    background = Color(0xFF0A0F14),
    onBackground = Color(0xFFE9EDEF),
    surface = Color(0xFF121A22),
    onSurface = Color(0xFFE9EDEF),
    surfaceVariant = Color(0xFF1F2C34),
    onSurfaceVariant = Color(0xFF8696A0),
    outline = Color(0xFF2A3942),
    error = ErrorRose,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = PastelLavender,
    onPrimaryContainer = DeepPlum,
    secondary = RoyalBlue,
    onSecondary = Color.White,
    tertiary = OnlineTeal,
    background = IceBlueBackground,
    onBackground = InkSlate,
    surface = Color.White,
    onSurface = InkSlate,
    surfaceVariant = SoftBlueTint,
    onSurfaceVariant = MutedSlate,
    outline = SlateDivider,
    error = ErrorRose,
  )

@Composable
fun ChatFeedTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
