package com.example.congluong.domain.calendar

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.model.HolidayOverride
import java.util.concurrent.ConcurrentHashMap

/**
 * Computes Vietnamese paid public holidays per year with caching,
 * Sunday compensatory day-off logic, and custom per-year overrides.
 */
class HolidayEngine {
  private val yearCache = ConcurrentHashMap<Int, List<HolidayItem>>()

  fun clearCache() {
    yearCache.clear()
  }

  fun getHolidaysForYear(
    year: Int,
    overrides: List<HolidayOverride> = emptyList(),
  ): List<HolidayItem> {
    val baseHolidays =
      yearCache.getOrPut(year) {
        computeBaseHolidays(year)
      }
    if (overrides.isEmpty()) return baseHolidays

    val overrideMap = overrides.associateBy { it.date }
    val filtered =
      baseHolidays.filterNot { item ->
        val ov = overrideMap[item.date.toIsoString()]
        ov?.isRemoved == true
      }.toMutableList()

    val existingDates = filtered.map { it.date.toIsoString() }.toMutableSet()
    for (ov in overrides) {
      if (!ov.isRemoved) {
        val parsed = DateKey.parse(ov.date) ?: continue
        if (parsed.year == year) {
          filtered.removeAll { it.date == parsed }
          filtered.add(HolidayItem(date = parsed, name = ov.name, isCustom = true))
          existingDates.add(ov.date)
        }
      }
    }
    return filtered.sortedBy { it.date }
  }

  fun getHolidayMapForMonth(
    year: Int,
    month: Int,
    overrides: List<HolidayOverride> = emptyList(),
  ): Map<DateKey, HolidayItem> =
    getHolidaysForYear(year, overrides)
      .filter { it.date.month == month }
      .associateBy { it.date }

  private fun computeBaseHolidays(year: Int): List<HolidayItem> {
    val raw = mutableListOf<HolidayItem>()

    // 1. Fixed Solar Holidays
    raw.add(HolidayItem(DateKey(year, 1, 1), "Tết Dương lịch"))
    raw.add(HolidayItem(DateKey(year, 4, 30), "Giải phóng miền Nam"))
    raw.add(HolidayItem(DateKey(year, 5, 1), "Quốc tế Lao động"))

    // 2. National Day (2/9 + 3/9)
    raw.add(HolidayItem(DateKey(year, 9, 2), "Quốc khánh 2/9"))
    raw.add(HolidayItem(DateKey(year, 9, 3), "Nghỉ lễ Quốc khánh"))

    // 3. Vietnamese Culture Day (24/11) effective from 2026
    if (year >= 2026) {
      raw.add(HolidayItem(DateKey(year, 11, 24), "Ngày Văn hóa Việt Nam"))
    }

    // 4. National Gratitude / Martyrs' Day (27/7) effective from 2027
    if (year >= 2027) {
      raw.add(HolidayItem(DateKey(year, 7, 27), "Ngày Tổ quốc tri ân"))
    }

    // 5. Hung Kings' Commemoration Day (10/3 Lunar)
    LunarCalendar.convertLunarToSolar(10, 3, year)?.let { date ->
      if (date.year == year) {
        raw.add(HolidayItem(date, "Giỗ Tổ Hùng Vương (10/3 ÂL)", isLunar = true))
      }
    }

    // 6. Tet Nguyen Dan (5 days: 1 day before 1/1 Lunar + Mùng 1..4 Tết)
    LunarCalendar.convertLunarToSolar(1, 1, year)?.let { tetDay1 ->
      val allTet =
        listOf(
          tetDay1.plusDays(-1) to "Tất niên (Giao thừa)",
          tetDay1 to "Mùng 1 Tết Nguyên Đán",
          tetDay1.plusDays(1) to "Mùng 2 Tết Nguyên Đán",
          tetDay1.plusDays(2) to "Mùng 3 Tết Nguyên Đán",
          tetDay1.plusDays(3) to "Mùng 4 Tết Nguyên Đán",
        )
      allTet.forEach { (date, label) ->
        if (date.year == year) {
          raw.add(HolidayItem(date, label, isLunar = true))
        }
      }
    }

    // Also check if next year's Tet eve falls in late December of `year`
    LunarCalendar.convertLunarToSolar(1, 1, year + 1)?.let { nextTet ->
      val eve = nextTet.plusDays(-1)
      if (eve.year == year) {
        raw.add(HolidayItem(eve, "Tất niên (Giao thừa)", isLunar = true))
      }
    }

    // Deduplicate by date preserving priority order
    val uniqueByDate = linkedMapOf<DateKey, HolidayItem>()
    for (item in raw.sortedBy { it.date }) {
      uniqueByDate.putIfAbsent(item.date, item)
    }

    // 7. Automatic Compensatory Day-Off if a holiday falls on Sunday
    val result = uniqueByDate.toMutableMap()
    for (holiday in uniqueByDate.values.toList()) {
      if (holiday.date.isSunday()) {
        var candidate = holiday.date.plusDays(1)
        while (candidate.isSunday() || result.containsKey(candidate)) {
          candidate = candidate.plusDays(1)
        }
        if (candidate.year == year) {
          result[candidate] =
            HolidayItem(
              date = candidate,
              name = "Nghỉ bù ${holiday.name}",
              isLunar = holiday.isLunar,
              isCompensatory = true,
            )
        }
      }
    }

    return result.values.sortedBy { it.date }
  }
}
