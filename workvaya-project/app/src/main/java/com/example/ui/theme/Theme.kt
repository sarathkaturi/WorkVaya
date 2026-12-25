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

private val DarkColorScheme = darkColorScheme(
  primary = Color(0xFFF04E72),
  onPrimary = Color.White,
  primaryContainer = Color(0xFF5D1330),
  onPrimaryContainer = WorkvayaRedSoft,
  secondary = Color(0xFFD68CC7),
  onSecondary = Color(0xFF280C22),
  secondaryContainer = Color(0xFF471B3E),
  onSecondaryContainer = WorkvayaPurpleSoft,
  tertiary = Color(0xFFE0A3D1),
  onTertiary = Color(0xFF260920),
  tertiaryContainer = Color(0xFF4A1840),
  onTertiaryContainer = WorkvayaPurpleSoft,
  error = Color(0xFFF87171),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = WorkvayaErrorSoft,
  background = WorkvayaBackgroundDark,
  onBackground = WorkvayaTextPrimaryDark,
  surface = WorkvayaSurfaceDark,
  onSurface = WorkvayaTextPrimaryDark,
  surfaceVariant = WorkvayaSurfaceVariantDark,
  onSurfaceVariant = WorkvayaTextSecondaryDark,
  outline = WorkvayaOutlineDark
)

private val LightColorScheme = lightColorScheme(
  primary = WorkvayaRed,
  onPrimary = Color.White,
  primaryContainer = WorkvayaRedSoft,
  onPrimaryContainer = WorkvayaBurgundy,
  secondary = WorkvayaPurple,
  onSecondary = Color.White,
  secondaryContainer = WorkvayaPurpleSoft,
  onSecondaryContainer = WorkvayaBurgundy,
  tertiary = WorkvayaBurgundyElevated,
  onTertiary = Color.White,
  tertiaryContainer = WorkvayaPurpleSoft,
  onTertiaryContainer = WorkvayaBurgundy,
  error = WorkvayaError,
  errorContainer = WorkvayaErrorSoft,
  onErrorContainer = Color(0xFF7F1D1D),
  background = WorkvayaLightGrey,
  onBackground = WorkvayaTextPrimaryLight,
  surface = WorkvayaWhite,
  onSurface = WorkvayaTextPrimaryLight,
  surfaceVariant = WorkvayaSurfaceVariantLight,
  onSurfaceVariant = WorkvayaTextSecondaryLight,
  outline = WorkvayaOutlineLight
)

val WorkvayaShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(12.dp),
  medium = RoundedCornerShape(18.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun WorkvayaTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = WorkvayaShapes,
    content = content
  )
}

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  WorkvayaTheme(darkTheme = darkTheme, content = content)
}
