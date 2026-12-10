package com.example.congluong.domain.calendar

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.LunarDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Vietnamese Solar <-> Lunar calendar converter (GMT+7 / UTC+7)
 * based on Ho Ngoc Duc & Jean Meeus astronomical New Moon and Solar Term algorithms.
 */
object LunarCalendar {
  private const val TIME_ZONE = 7.0

  private fun newMoon(k: Int): Double {
    val t = k / 1236.85
    val t2 = t * t
    val t3 = t2 * t
    val dr = PI / 180.0
    var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3
    jd1 += 0.00033 * sin((166.56 + 132.87 * t - 0.009173 * t2) * dr)
    val m = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
    val mpr = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
    val f = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
    var c1 = (0.1734 - 0.000393 * t) * sin(m * dr) + 0.0021 * sin(2 * dr * m)
    c1 = c1 - 0.4068 * sin(mpr * dr) + 0.0161 * sin(dr * 2 * mpr)
    c1 -= 0.0004 * sin(dr * 3 * mpr)
    c1 = c1 + 0.0104 * sin(dr * 2 * f) - 0.0051 * sin(dr * (m + mpr))
    c1 = c1 - 0.0074 * sin(dr * (m - mpr)) + 0.0004 * sin(dr * (2 * f + m))
    c1 = c1 - 0.0004 * sin(dr * (2 * f - m)) - 0.0006 * sin(dr * (2 * f + mpr))
    c1 = c1 + 0.0010 * sin(dr * (2 * f - mpr)) + 0.0005 * sin(dr * (2 * mpr + m))
    val deltat =
      if (t < -11) {
        0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
      } else {
        -0.000278 + 0.000265 * t + 0.000262 * t2
      }
    return jd1 + c1 - deltat
  }

  private fun sunLongitude(jdn: Double): Double {
    val t = (jdn - 2451545.0) / 36525.0
    val t2 = t * t
    val dr = PI / 180.0
    val m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
    val l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2
    var dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * sin(dr * m)
    dl += (0.019993 - 0.000101 * t) * sin(dr * 2 * m) + 0.000290 * sin(dr * 3 * m)
    var l = l0 + dl
    l *= dr
    l -= PI * 2 * floor(l / (PI * 2))
    return l
  }

  private fun getSunLongitudeIndex(dayNumber: Int, timeZone: Double = TIME_ZONE): Int =
    floor(sunLongitude(dayNumber - 0.5 - timeZone / 24.0) / PI * 6).toInt()

  private fun getNewMoonDay(k: Int, timeZone: Double = TIME_ZONE): Int =
    floor(newMoon(k) + 0.5 + timeZone / 24.0).toInt()

  private fun getLunarMonth11(yy: Int, timeZone: Double = TIME_ZONE): Int {
    val off = DateKey(yy, 12, 31).toJulianDay() - 2415021
    val k = floor(off / 29.530588853).toInt()
    var nm = getNewMoonDay(k, timeZone)
    val sunLong = getSunLongitudeIndex(nm, timeZone)
    if (sunLong >= 9) {
      nm = getNewMoonDay(k - 1, timeZone)
    }
    return nm
  }

  private fun getLeapMonthOffset(a11: Int, timeZone: Double = TIME_ZONE): Int {
    val k = floor((a11 - 2415021.076998695) / 29.530588853 + 0.5).toInt()
    var last: Int
    var i = 1
    var arc = getSunLongitudeIndex(getNewMoonDay(k + i, timeZone), timeZone)
    do {
      last = arc
      i++
      arc = getSunLongitudeIndex(getNewMoonDay(k + i, timeZone), timeZone)
    } while (arc != last && i < 14)
    return i - 1
  }

  fun convertSolarToLunar(date: DateKey, timeZone: Double = TIME_ZONE): LunarDate {
    val dayNumber = date.toJulianDay()
    val k = floor((dayNumber - 2415021.076998695) / 29.530588853).toInt()
    var monthStart = getNewMoonDay(k + 1, timeZone)
    if (monthStart > dayNumber) {
      monthStart = getNewMoonDay(k, timeZone)
    }
    var a11 = getLunarMonth11(date.year, timeZone)
    var b11 = a11
    val lunarYear: Int
    if (a11 >= monthStart) {
      lunarYear = date.year
      a11 = getLunarMonth11(date.year - 1, timeZone)
    } else {
      lunarYear = date.year + 1
      b11 = getLunarMonth11(date.year + 1, timeZone)
    }
    val lunarDay = dayNumber - monthStart + 1
    val diff = floor((monthStart - a11) / 29.0).toInt()
    var lunarLeap = false
    var lunarMonth = diff + 11
    if (b11 - a11 > 365) {
      val leapMonthDiff = getLeapMonthOffset(a11, timeZone)
      if (diff >= leapMonthDiff) {
        lunarMonth = diff + 10
        if (diff == leapMonthDiff) {
          lunarLeap = true
        }
      }
    }
    if (lunarMonth > 12) {
      lunarMonth -= 12
    }
    if (lunarMonth >= 11 && diff < 4) {
      // Already handled by lunarYear assignment above? Check edge case for months 11-12
    }
    val adjustedYear =
      if (lunarMonth >= 11 && diff < 4) lunarYear - 1 else lunarYear
    return LunarDate(lunarDay, lunarMonth, adjustedYear, lunarLeap)
  }

  fun convertLunarToSolar(
    lunarDay: Int,
    lunarMonth: Int,
    lunarYear: Int,
    lunarLeap: Boolean = false,
    timeZone: Double = TIME_ZONE,
  ): DateKey? {
    val a11: Int
    val b11: Int
    if (lunarMonth < 11) {
      a11 = getLunarMonth11(lunarYear - 1, timeZone)
      b11 = getLunarMonth11(lunarYear, timeZone)
    } else {
      a11 = getLunarMonth11(lunarYear, timeZone)
      b11 = getLunarMonth11(lunarYear + 1, timeZone)
    }
    var off = lunarMonth - 11
    if (off < 0) {
      off += 12
    }
    if (b11 - a11 > 365) {
      val leapOff = getLeapMonthOffset(a11, timeZone)
      var leapMonth = leapOff - 2
      if (leapMonth < 0) {
        leapMonth += 12
      }
      if (lunarLeap && lunarMonth != leapMonth) {
        return null
      } else if (lunarLeap || off >= leapOff) {
        off += 1
      }
    }
    val k = floor(0.5 + (a11 - 2415021.076998695) / 29.530588853).toInt()
    val monthStart = getNewMoonDay(k + off, timeZone)
    return DateKey.fromJulianDay(monthStart + lunarDay - 1)
  }
}
