package com.example.congluong.domain.payroll

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.MonthKey
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object Formatters {
  private val viSymbols =
    DecimalFormatSymbols(Locale("vi", "VN")).apply {
      groupingSeparator = '.'
      decimalSeparator = ','
    }

  private val integerFormatter: ThreadLocal<DecimalFormat> =
    ThreadLocal.withInitial { DecimalFormat("#,##0", viSymbols) }
  private val decimalFormatter: ThreadLocal<DecimalFormat> =
    ThreadLocal.withInitial { DecimalFormat("#,##0.##", viSymbols) }

  fun formatVnd(amount: Long): String {
    val sign = if (amount < 0) "-" else ""
    return "$sign${integerFormatter.get()!!.format(abs(amount))} ₫"
  }

  fun formatNumber(amount: Long): String {
    val sign = if (amount < 0) "-" else ""
    return "$sign${integerFormatter.get()!!.format(abs(amount))}"
  }

  fun formatHoursOrUnits(value: Double): String {
    if (value == 0.0) return "—"
    return decimalFormatter.get()!!.format(value)
  }

  fun formatHoursAlways(value: Double): String = decimalFormatter.get()!!.format(value)

  fun shortWeekdayVi(date: DateKey): String =
    when (date.dayOfWeek()) {
      1 -> "T2"
      2 -> "T3"
      3 -> "T4"
      4 -> "T5"
      5 -> "T6"
      6 -> "T7"
      7 -> "CN"
      else -> ""
    }

  fun getCycleMonthForDate(date: DateKey, cycleStartDay: Int): MonthKey {
    val clampedStart = cycleStartDay.coerceIn(1, 28)
    return if (clampedStart == 1 || date.day < clampedStart) {
      date.toMonthKey()
    } else {
      date.toMonthKey().next()
    }
  }

  fun getDatesForCycle(monthKey: MonthKey, cycleStartDay: Int): List<DateKey> {
    val clampedStart = cycleStartDay.coerceIn(1, 28)
    if (clampedStart == 1) {
      val total = DateKey.daysInMonth(monthKey.year, monthKey.month)
      return (1..total).map { day -> DateKey(monthKey.year, monthKey.month, day) }
    }
    val prev = monthKey.previous()
    val prevTotal = DateKey.daysInMonth(prev.year, prev.month)
    val startFrom = clampedStart.coerceAtMost(prevTotal)
    val firstPart = (startFrom..prevTotal).map { day -> DateKey(prev.year, prev.month, day) }
    val secondEnd = (clampedStart - 1).coerceAtMost(DateKey.daysInMonth(monthKey.year, monthKey.month))
    val secondPart = (1..secondEnd).map { day -> DateKey(monthKey.year, monthKey.month, day) }
    return firstPart + secondPart
  }
}
