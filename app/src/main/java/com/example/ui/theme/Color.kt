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
  val tableBorder: Color,
  val tableHeaderSurface: Color,
  val tableNetHighlightSurface: Color,
  val tableNetHighlightText: Color,
)

val LightSemanticColors =
  CongLuongSemanticColors(
    isDark = false,
    canvasTop = Color(0xFFF4F6F9),
    canvasMiddle = Color(0xFFF4F6F9),
    canvasBottom = Color(0xFFF4F6F9),
    glassSurface = Color(0xFFFFFFFF),
    glassSurfaceElevated = Color(0xFFFFFFFF),
    glassBorder = Color(0xFFE2E8F0),
    rowDaySurface = Color(0xFFFFFFFF),
    rowNightSurface = Color(0xFFEEF2FF),
    rowNightAccent = Color(0xFF4338CA),
    todaySurface = Color(0xFFECFDF5),
    todayBorder = Color(0xFF059669),
    todayText = Color(0xFF047857),
    paydaySurface = Color(0xFFFEF3C7),
    paydayText = Color(0xFFB45309),
    holidayText = Color(0xFFDC2626),
    holidaySurface = Color(0xFFFEF2F2),
    incomePositive = Color(0xFF059669),
    deductionNegative = Color(0xFFDC2626),
    warningSurface = Color(0xFFFFF7ED),
    warningText = Color(0xFFC2410C),
    subtleText = Color(0xFF475569),
    dividerLine = Color(0xFFE2E8F0),
    tableBorder = Color(0xFF94A3B8),
    tableHeaderSurface = Color(0xFFF1F5F9),
    tableNetHighlightSurface = Color(0xFFFDE047),
    tableNetHighlightText = Color(0xFF0F172A),
  )

val DarkSemanticColors =
  CongLuongSemanticColors(
    isDark = true,
    canvasTop = Color(0xFF0F172A),
    canvasMiddle = Color(0xFF0F172A),
    canvasBottom = Color(0xFF0F172A),
    glassSurface = Color(0xFF182234),
    glassSurfaceElevated = Color(0xFF1E293B),
    glassBorder = Color(0xFF2E3A4F),
    rowDaySurface = Color(0xFF182234),
    rowNightSurface = Color(0xFF211F45),
    rowNightAccent = Color(0xFFA5B4FC),
    todaySurface = Color(0xFF064E3B),
    todayBorder = Color(0xFF34D399),
    todayText = Color(0xFF6EE7B7),
    paydaySurface = Color(0xFF451A03),
    paydayText = Color(0xFFFCD34D),
    holidayText = Color(0xFFF87171),
    holidaySurface = Color(0xFF3A131A),
    incomePositive = Color(0xFF34D399),
    deductionNegative = Color(0xFFF87171),
    warningSurface = Color(0xFF431407),
    warningText = Color(0xFFFDBA74),
    subtleText = Color(0xFF94A3B8),
    dividerLine = Color(0xFF2E3A4F),
    tableBorder = Color(0xFF475569),
    tableHeaderSurface = Color(0xFF263348),
    tableNetHighlightSurface = Color(0xFFFACC15),
    tableNetHighlightText = Color(0xFF0F172A),
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
