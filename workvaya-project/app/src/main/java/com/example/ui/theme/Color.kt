package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// WORKVAYA New Visual Direction: Primary Red, Deep Burgundy, Rich Purple, White & Light Grey
val WorkvayaRed = Color(0xFFC8103D)
val WorkvayaRedSoft = Color(0xFFFCE7ED)
val WorkvayaCrimson = Color(0xFF7E1138)
val WorkvayaBurgundy = Color(0xFF35132F)
val WorkvayaDarkPurple = Color(0xFF32132F)
val WorkvayaBurgundyElevated = Color(0xFF4A1840)
val WorkvayaPurple = Color(0xFF6B215B)
val WorkvayaPurpleSoft = Color(0xFFF2E6F0)

// Neutral Surfaces (exact Master Specification tokens)
val WorkvayaWhite = Color(0xFFFFFFFF)
val WorkvayaLightGrey = Color(0xFFF5F3F5)
val WorkvayaSurfaceVariantLight = Color(0xFFEBE8EC)
val WorkvayaOutlineLight = Color(0xFFE5E5EA)
val WorkvayaTextPrimaryLight = Color(0xFF202027)
val WorkvayaTextSecondaryLight = Color(0xFF777780)

// Dark Neutrals
val WorkvayaBackgroundDark = Color(0xFF160B15)
val WorkvayaSurfaceDark = Color(0xFF221120)
val WorkvayaSurfaceVariantDark = Color(0xFF31192E)
val WorkvayaOutlineDark = Color(0xFF4B2846)
val WorkvayaTextPrimaryDark = Color(0xFFF9F2F7)
val WorkvayaTextSecondaryDark = Color(0xFFCBB8C8)

// Semantic Status (aligned cleanly with Red / Burgundy / Purple aesthetic — no green)
val WorkvayaAmber = Color(0xFFB45309)
val WorkvayaAmberSoft = Color(0xFFFEF3C7)
val WorkvayaError = Color(0xFFB91C1C)
val WorkvayaErrorSoft = Color(0xFFFEE2E2)

// Shared Gradient Brushes
val WorkvayaHeaderGradient: Brush
  get() = Brush.linearGradient(
    colors = listOf(WorkvayaRed, WorkvayaCrimson, WorkvayaBurgundy)
  )

val WorkvayaButtonGradient: Brush
  get() = Brush.horizontalGradient(
    colors = listOf(WorkvayaRed, WorkvayaBurgundy)
  )

// Compatibility aliases mapped cleanly to the Red / Burgundy / Purple palette
val WorkvayaNavy = WorkvayaRed
val WorkvayaNavyElevated = WorkvayaBurgundy
val WorkvayaBlue = WorkvayaCrimson
val WorkvayaBlueSoft = WorkvayaRedSoft
val WorkvayaGold = WorkvayaPurple
val WorkvayaGoldBright = Color(0xFFFFD6E0)
val WorkvayaGoldSoft = WorkvayaPurpleSoft
val WorkvayaEmerald = WorkvayaPurple
val WorkvayaEmeraldSoft = WorkvayaPurpleSoft
val WorkvayaCoral = WorkvayaError
val WorkvayaCoralSoft = WorkvayaErrorSoft
val WorkvayaViolet = WorkvayaPurple
val WorkvayaVioletSoft = WorkvayaPurpleSoft
val WorkvayaWarning = WorkvayaAmber
val WorkvayaWarningSoft = WorkvayaAmberSoft
val WorkvayaSuccess = WorkvayaPurple
val WorkvayaSuccessSoft = WorkvayaPurpleSoft
val WorkvayaPrimary = WorkvayaRed
val WorkvayaPrimaryDark = WorkvayaBurgundy
val WorkvayaSecondary = WorkvayaPurple
val WorkvayaAccent = Color(0xFFFFD6E0)
