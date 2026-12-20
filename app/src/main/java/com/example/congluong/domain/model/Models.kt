package com.example.congluong.domain.model

import com.squareup.moshi.JsonClass
import java.util.Calendar

data class DateKey(
  val year: Int,
  val month: Int,
  val day: Int,
) : Comparable<DateKey> {
  fun toIsoString(): String = "%04d-%02d-%02d".format(year, month, day)

  fun toMonthKey(): MonthKey = MonthKey(year, month)

  fun toJulianDay(): Int {
    val a = (14 - month) / 12
    val y = year + 4800 - a
    val m = month + 12 * a - 3
    return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
  }

  /** 1 = Monday .. 7 = Sunday */
  fun dayOfWeek(): Int {
    val jd = toJulianDay()
    return (jd % 7) + 1
  }

  fun isSunday(): Boolean = dayOfWeek() == 7

  fun plusDays(days: Int): DateKey = fromJulianDay(toJulianDay() + days)

  override fun compareTo(other: DateKey): Int =
    compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

  companion object {
    fun today(): DateKey {
      val cal = Calendar.getInstance()
      return DateKey(
        year = cal.get(Calendar.YEAR),
        month = cal.get(Calendar.MONTH) + 1,
        day = cal.get(Calendar.DAY_OF_MONTH),
      )
    }

    fun parse(iso: String): DateKey? {
      val parts = iso.trim().split("-")
      if (parts.size != 3) return null
      val y = parts[0].toIntOrNull() ?: return null
      val m = parts[1].toIntOrNull() ?: return null
      val d = parts[2].toIntOrNull() ?: return null
      if (m !in 1..12 || d !in 1..daysInMonth(y, m)) return null
      return DateKey(y, m, d)
    }

    fun fromJulianDay(jd: Int): DateKey {
      val a = jd + 32044
      val b = (4 * a + 3) / 146097
      val c = a - (b * 146097) / 4
      val d = (4 * c + 3) / 1461
      val e = c - (1461 * d) / 4
      val m = (5 * e + 2) / 153
      val day = e - (153 * m + 2) / 5 + 1
      val month = m + 3 - 12 * (m / 10)
      val year = b * 100 + d - 4800 + m / 10
      return DateKey(year, month, day)
    }

    fun daysInMonth(year: Int, month: Int): Int =
      when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 30
      }

    fun isLeapYear(year: Int): Boolean =
      (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
  }
}

data class MonthKey(
  val year: Int,
  val month: Int,
) : Comparable<MonthKey> {
  fun toIsoString(): String = "%04d-%02d".format(year, month)

  fun previous(): MonthKey = if (month == 1) MonthKey(year - 1, 12) else MonthKey(year, month - 1)

  fun next(): MonthKey = if (month == 12) MonthKey(year + 1, 1) else MonthKey(year, month + 1)

  fun displayLabel(): String = "Tháng %02d/%04d".format(month, year)

  override fun compareTo(other: MonthKey): Int =
    compareValuesBy(this, other, { it.year }, { it.month })

  companion object {
    fun current(): MonthKey = DateKey.today().toMonthKey()

    fun parse(iso: String): MonthKey? {
      val parts = iso.trim().split("-")
      if (parts.size != 2) return null
      val y = parts[0].toIntOrNull() ?: return null
      val m = parts[1].toIntOrNull() ?: return null
      if (m !in 1..12) return null
      return MonthKey(y, m)
    }
  }
}

enum class ShiftType {
  DAY,
  NIGHT,
}

enum class LeaveCode(
  val code: String,
  val label: String,
  val isPaid: Boolean,
  val affectsAttendanceBonus: Boolean,
  val shortLabel: String = if (isPaid) "Hưởng lương" else "Trừ CC",
  val maxPaidDays: Int? = null,
) {
  PN("PN", "Phép năm (hưởng lương)", isPaid = true, affectsAttendanceBonus = false, shortLabel = "Phép năm"),
  PL("PL", "Phép lễ / Nghỉ lễ (hưởng lương)", isPaid = true, affectsAttendanceBonus = false, shortLabel = "Phép lễ"),
  NK("NK", "Việc riêng – Kết hôn (3 ngày hưởng lương)", isPaid = true, affectsAttendanceBonus = false, shortLabel = "Kết hôn 3ng", maxPaidDays = 3),
  NT("NT", "Việc riêng – Tang (3 ngày hưởng lương)", isPaid = true, affectsAttendanceBonus = false, shortLabel = "Tang 3ng", maxPaidDays = 3),
  NC("NC", "Việc riêng – Con kết hôn (1 ngày hưởng lương)", isPaid = true, affectsAttendanceBonus = false, shortLabel = "Con cưới 1ng", maxPaidDays = 1),
  VR("VR", "Việc riêng không lương", isPaid = false, affectsAttendanceBonus = true, shortLabel = "Trừ CC"),
  PB("PB", "Phép bệnh", isPaid = false, affectsAttendanceBonus = true, shortLabel = "Trừ CC"),
  KP("KP", "Không phép", isPaid = false, affectsAttendanceBonus = true, shortLabel = "Trừ CC");

  companion object {
    fun fromCode(code: String?): LeaveCode? = entries.firstOrNull { it.code == code }
  }
}

@JsonClass(generateAdapter = true)
data class DayRecord(
  val date: String, // YYYY-MM-DD
  val shift: ShiftType = ShiftType.DAY,
  val workUnits: Double = 0.0, // e.g., 0.0, 0.5, 1.0 or custom
  val otHours: Double = 0.0,
  val sundayHours: Double = 0.0,
  val holidayHours: Double = 0.0,
  val leaveCode: String? = null,
  val note: String = "",
) {
  val hasAnyData: Boolean
    get() =
      workUnits > 0.0 ||
        otHours > 0.0 ||
        sundayHours > 0.0 ||
        holidayHours > 0.0 ||
        !leaveCode.isNullOrBlank() ||
        note.isNotBlank() ||
        shift == ShiftType.NIGHT
}

enum class ThemeMode {
  SYSTEM,
  LIGHT,
  DARK,
}

enum class StandardWorkDaysMode {
  FIXED,
  CALENDAR_MINUS_SUNDAY,
}

enum class ReminderMode {
  COMBINED,
  SEPARATE,
}

enum class PayslipViewMode {
  CARD,
  TABLE,
}

@JsonClass(generateAdapter = true)
data class GeneralConfig(
  val cycleStartDay: Int = 1,
  val payday: Int = 10,
  val annualLeaveQuota: Double = 12.0,
  val annualLeaveUsedOffset: Double = 0.0,
  val reminderEnabled: Boolean = false,
  val reminderMode: ReminderMode = ReminderMode.COMBINED,
  val reminderHour: Int = 20,
  val reminderMinute: Int = 0,
  val otReminderEnabled: Boolean = true,
  val otReminderHour: Int = 21,
  val otReminderMinute: Int = 0,
  val reminderCustomTitle: String = "",
  val reminderCustomBody: String = "",
  val otReminderCustomTitle: String = "",
  val otReminderCustomBody: String = "",
  val reminderQuickOtPresets: List<Double> = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0),
  val reminderDefaultWorkUnits: Double = 1.0,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val payslipViewMode: PayslipViewMode = PayslipViewMode.CARD,
  val lastBackupAt: String? = null,
)

enum class AllowanceCategory(
  val label: String,
  val defaultTaxable: Boolean,
) {
  POSITION("Chức vụ / Trách nhiệm", defaultTaxable = true),
  HAZARD("Độc hại / Môi trường", defaultTaxable = false),
  PHONE_TRAVEL("Điện thoại / Công tác", defaultTaxable = false),
  HOUSING_TRANSPORT("Nhà ở / Xăng xe", defaultTaxable = true),
  TECHNICAL("Kỹ thuật / Chứng chỉ", defaultTaxable = true),
  OTHER("Phụ cấp khác", defaultTaxable = true),
}

@JsonClass(generateAdapter = true)
data class AllowanceItem(
  val id: String,
  val name: String,
  val amount: Long,
  val taxable: Boolean = true,
  val category: AllowanceCategory = AllowanceCategory.OTHER,
  val prorateByWork: Boolean = true,
  val includeInOvertimeBase: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class SalaryConfig(
  val baseSalary: Long = 10_000_000L,
  val skillAllowance: Long = 0L,
  val attendanceBonus: Long = 500_000L,
  val mealAllowance: Long = 730_000L,
  val lunchMealPerDay: Long = 0L,
  val overtimeMealPerDay: Long = 0L,
  val overtimeMealMinHours: Double = 2.0,
  val overtimeMealStrictGreater: Boolean = true,
  val transportAllowance: Long = 300_000L,
  val otherAllowance: Long = 0L,
  val customAllowances: List<AllowanceItem> = emptyList(),
  val standardWorkDaysMode: StandardWorkDaysMode = StandardWorkDaysMode.FIXED,
  val fixedWorkDays: Int = 26,
  val hoursPerDay: Double = 8.0,
  val nightAllowanceRate: Double = 0.30, // 30%
  val otWeekdayDayRate: Double = 1.50, // 150%
  val otWeekdayNightRate: Double = 2.10, // 210%
  val otSundayDayRate: Double = 2.00, // 200%
  val otSundayNightRate: Double = 2.70, // 270%
  val otHolidayDayRate: Double = 3.00, // 300%
  val otHolidayNightRate: Double = 4.00, // 400% or 390% configurable
  val socialInsuranceRate: Double = 0.105, // 10.5%
  val employerInsuranceRate: Double = 0.215, // 21.5% reference employer contribution
  val healthInsuranceBackpayRate: Double = 0.0, // 4.5% when applicable
  val healthInsuranceBackpayEnabled: Boolean = false,
  val unionFee: Long = 50_000L,
  val dependentsCount: Int = 0,
  val applyPit2026: Boolean = true,
  val probationEnabled: Boolean = false,
  val probationRate: Double = 0.85, // >= 85% official salary
  val annualOtCapHours: Int = 200, // 200h standard, 300h special industries
)

@JsonClass(generateAdapter = true)
data class LineOverride(
  val extraHours: Double = 0.0,
  val customAmount: Long? = null,
)

@JsonClass(generateAdapter = true)
data class MonthlyPayrollOverride(
  val monthKey: String, // YYYY-MM
  val overrides: Map<String, LineOverride> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class HolidayOverride(
  val date: String, // YYYY-MM-DD
  val name: String,
  val isRemoved: Boolean = false,
)

data class LunarDate(
  val day: Int,
  val month: Int,
  val year: Int,
  val isLeap: Boolean,
) {
  fun shortLabel(): String = if (day == 1) "$day/$month ÂL" else "$day/$month"
}

data class HolidayItem(
  val date: DateKey,
  val name: String,
  val isLunar: Boolean = false,
  val isCompensatory: Boolean = false,
  val isCustom: Boolean = false,
)

enum class PayslipGroup {
  BASE_AND_ALLOWANCE,
  OVERTIME_AND_NIGHT,
  OTHER_EARNINGS,
  DEDUCTIONS,
}

data class PayslipLineItem(
  val id: String,
  val group: PayslipGroup,
  val title: String,
  val subtitle: String,
  val computedQuantity: Double,
  val quantityUnit: String,
  val computedAmount: Long,
  val extraHours: Double = 0.0,
  val customAmount: Long? = null,
  val isDeduction: Boolean = false,
  val isEditable: Boolean = true,
  val supportsExtraHours: Boolean = false,
) {
  val finalAmount: Long
    get() = customAmount ?: computedAmount

  val isOverridden: Boolean
    get() = customAmount != null || extraHours != 0.0
}

data class PayslipResult(
  val monthKey: MonthKey,
  val standardWorkDays: Int,
  val hourlyRate: Double,
  val otHourlyRate: Double = hourlyRate,
  val dailyRate: Double,
  val lines: List<PayslipLineItem>,
  val totalBaseAndAllowance: Long,
  val totalOvertimeAndNight: Long,
  val totalOtherEarnings: Long,
  val grossIncome: Long,
  val taxExemptIncome: Long,
  val taxableIncome: Long,
  val totalDeductions: Long,
  val netPay: Long,
  val pitTaxAmount: Long,
  val lostAttendanceBonus: Boolean,
  val employerInsuranceAmount: Long = 0L,
  val isProbationActive: Boolean = false,
  val effectiveBaseSalary: Long = 0L,
)

data class MonthlyStats(
  val monthKey: MonthKey,
  val dayShiftWorkUnits: Double,
  val nightShiftWorkUnits: Double,
  val dayShiftOtHours: Double,
  val nightShiftOtHours: Double,
  val dayShiftSundayHours: Double,
  val nightShiftSundayHours: Double,
  val dayShiftHolidayHours: Double,
  val nightShiftHolidayHours: Double,
  val paidLeaveDays: Double,
  val unpaidLeaveDays: Double,
  val annualLeaveUsedInMonth: Double,
  val annualLeaveUsedYtd: Double,
  val annualLeaveRemaining: Double,
  val attendancePenaltyDays: Int,
  val grossIncome: Long,
  val totalDeductions: Long,
  val netPay: Long,
  val standardWorkDays: Int = 26,
  val fullMonthGrossWithoutOt: Long = 0L,
  val fullMonthDeductionsWithoutOt: Long = 0L,
  val fullMonthNetWithoutOt: Long = 0L,
  val otHoursInMonth: Double = 0.0,
  val otHoursYtd: Double = 0.0,
  val monthlyOtCapHours: Double = 40.0,
  val annualOtCapHours: Double = 200.0,
  val employerInsuranceAmount: Long = 0L,
)
