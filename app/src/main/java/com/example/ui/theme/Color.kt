package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand & Semantic Palette
val CobaltPrimaryLight = Color(0xFF0F766E)
val CobaltPrimaryDark = Color(0xFF2DD4BF)
val IndigoAccentLight = Color(0xFF4F46E5)
val IndigoAccentDark = Color(0xFF818CF8)

@Immutable
data class CongLuongSemanticColors(
  val isDark: Boolean,
  val canvasTop: Color,
  val canvasMiddle: Color,
  val canvasBottom: Color,
  val glassSurface: Color,
  val glassSurfaceElevated: Color,
  val glassBorder: Color,
  val rowDaySurface: Color,
  val rowNightSurface: Color,
  val rowNightAccent: Color,
  val todaySurface: Color,
  val todayBorder: Color,
  val todayText: Color,
  val paydaySurface: Color,
  val paydayText: Color,
  val holidayText: Color,
  val holidaySurface: Color,
  val incomePositive: Color,
  val deductionNegative: Color,
  val warningSurface: Color,
  val warningText: Color,
  val subtleText: Color,
  val dividerLine: Color,
)

val LightSemanticColors =
  CongLuongSemanticColors(
    isDark = false,
    canvasTop = Color(0xFFE6F4F1),
    canvasMiddle = Color(0xFFF3F7FA),
    canvasBottom = Color(0xFFE7EFF8),
    glassSurface = Color(0xCCFFFFFF),
    glassSurfaceElevated = Color(0xEDFFFFFF),
    glassBorder = Color(0xBDFFFFFF),
    rowDaySurface = Color(0xC2FFFFFF),
    rowNightSurface = Color(0xCBECEBFF),
    rowNightAccent = Color(0xFF4338CA),
    todaySurface = Color(0xD6D1FAE5),
    todayBorder = Color(0xFF059669),
    todayText = Color(0xFF047857),
    paydaySurface = Color(0xD9FEF3C7),
    paydayText = Color(0xFFB45309),
    holidayText = Color(0xFFDC2626),
    holidaySurface = Color(0xB8FEE2E2),
    incomePositive = Color(0xFF059669),
    deductionNegative = Color(0xFFDC2626),
    warningSurface = Color(0xD6FFEDD5),
    warningText = Color(0xFFC2410C),
    subtleText = Color(0xFF475569),
    dividerLine = Color(0x140F172A),
  )

val DarkSemanticColors =
  CongLuongSemanticColors(
    isDark = true,
    canvasTop = Color(0xFF061317),
    canvasMiddle = Color(0xFF0B1424),
    canvasBottom = Color(0xFF101C32),
    glassSurface = Color(0xBA182336),
    glassSurfaceElevated = Color(0xDE1B283D),
    glassBorder = Color(0x2EFFFFFF),
    rowDaySurface = Color(0xA6182336),
    rowNightSurface = Color(0xB825224D),
    rowNightAccent = Color(0xFFA5B4FC),
    todaySurface = Color(0xBF064E3B),
    todayBorder = Color(0xFF34D399),
    todayText = Color(0xFF6EE7B7),
    paydaySurface = Color(0xBF451A03),
    paydayText = Color(0xFFFCD34D),
    holidayText = Color(0xFFF87171),
    holidaySurface = Color(0xB0450A0A),
    incomePositive = Color(0xFF34D399),
    deductionNegative = Color(0xFFF87171),
    warningSurface = Color(0xBF431407),
    warningText = Color(0xFFFDBA74),
    subtleText = Color(0xFF94A3B8),
    dividerLine = Color(0x22FFFFFF),
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
