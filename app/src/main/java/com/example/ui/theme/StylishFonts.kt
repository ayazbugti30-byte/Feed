package com.example.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

data class StylishFontPreset(
  val id: Int,
  val name: String,
  val fontFamily: FontFamily,
  val fontWeight: FontWeight = FontWeight.Normal,
  val fontStyle: FontStyle = FontStyle.Normal,
  val letterSpacingMultiplier: Float = 1.0f,
  val isUppercase: Boolean = false,
  val hasShadow: Boolean = false,
)

object StylishFonts {
  val presets = listOf(
    StylishFontPreset(1, "Classic Sans", FontFamily.Default, FontWeight.Normal),
    StylishFontPreset(2, "Bold Serif", FontFamily.Serif, FontWeight.Bold),
    StylishFontPreset(3, "Modern Mono", FontFamily.Monospace, FontWeight.Medium),
    StylishFontPreset(4, "Cursive Script", FontFamily.Cursive, FontWeight.Normal),
    StylishFontPreset(5, "Heavy Blackletter", FontFamily.Serif, FontWeight.Bold, hasShadow = true),
    StylishFontPreset(6, "Sans Condensed", FontFamily.SansSerif, FontWeight.SemiBold),
    StylishFontPreset(7, "Light Elegant", FontFamily.Default, FontWeight.Light, letterSpacingMultiplier = 1.3f),
    StylishFontPreset(8, "Slanted Italic", FontFamily.Default, FontWeight.Normal, fontStyle = FontStyle.Italic),
    StylishFontPreset(9, "Rounded Soft", FontFamily.Default, FontWeight.Medium),
    StylishFontPreset(10, "Typewriter Mono", FontFamily.Monospace, FontWeight.Bold),
    StylishFontPreset(11, "Bold Display", FontFamily.Default, FontWeight.ExtraBold),
    StylishFontPreset(12, "Vintage Deco", FontFamily.Serif, FontWeight.SemiBold, isUppercase = true),
    StylishFontPreset(13, "Signature Script", FontFamily.Cursive, FontWeight.Bold, fontStyle = FontStyle.Italic),
    StylishFontPreset(14, "Minimal Clean", FontFamily.Default, FontWeight.Light),
    StylishFontPreset(15, "Expressive Pop", FontFamily.Default, FontWeight.Black, fontStyle = FontStyle.Italic),
    StylishFontPreset(16, "Cyberpunk Bold", FontFamily.Monospace, FontWeight.Bold, isUppercase = true, hasShadow = true),
    StylishFontPreset(17, "Luxury Serif", FontFamily.Serif, FontWeight.Medium, letterSpacingMultiplier = 1.2f),
    StylishFontPreset(18, "Soft Casual", FontFamily.Default, FontWeight.Normal),
    StylishFontPreset(19, "Sharp Condensed", FontFamily.SansSerif, FontWeight.Bold, isUppercase = true),
    StylishFontPreset(20, "Ultimate Glow", FontFamily.Default, FontWeight.ExtraBold, hasShadow = true),
  )

  fun getPreset(id: Int): StylishFontPreset {
    return presets.firstOrNull { it.id == id } ?: presets[0]
  }
}
