package com.example

import com.example.congluong.data.backup.BackupManager
import com.example.congluong.data.backup.BackupValidationResult
import com.example.congluong.domain.calendar.HolidayEngine
import com.example.congluong.domain.calendar.LunarCalendar
import com.example.congluong.domain.model.AllowanceCategory
import com.example.congluong.domain.model.AllowanceItem
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.LineOverride
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.payroll.PayrollEngine
import com.example.congluong.domain.payroll.StatsEngine
import com.example.congluong.domain.payroll.TaxCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CongLuongEngineTest {

  @Test
  fun lunarCalendar_convertsKnownTetDatesAccurately() {
    // Tet 2024: 10/02/2024
    val tet2024 = LunarCalendar.convertLunarToSolar(1, 1, 2024)
    assertEquals(DateKey(2024, 2, 10), tet2024)
    val lunar2024 = LunarCalendar.convertSolarToLunar(DateKey(2024, 2, 10))
    assertEquals(1, lunar2024.day)
    assertEquals(1, lunar2024.month)
    assertEquals(2024, lunar2024.year)

    // Tet 2025: 29/01/2025
    val tet2025 = LunarCalendar.convertLunarToSolar(1, 1, 2025)
    assertEquals(DateKey(2025, 1, 29), tet2025)

    // Tet 2026: 17/02/2026
    val tet2026 = LunarCalendar.convertLunarToSolar(1, 1, 2026)
    assertEquals(DateKey(2026, 2, 17), tet2026)
  }

  @Test
  fun holidayEngine_enforces2026And2027EffectiveDatesAndCompensatoryOff() {
    val engine = HolidayEngine()

    val hol2025 = engine.getHolidaysForYear(2025)
    assertFalse(hol2025.any { it.date == DateKey(2025, 11, 24) })
    assertFalse(hol2025.any { it.date == DateKey(2025, 7, 27) })

    val hol2026 = engine.getHolidaysForYear(2026)
    assertTrue(hol2026.any { it.date == DateKey(2026, 11, 24) })
    assertFalse(hol2026.any { it.date == DateKey(2026, 7, 27) })

    val hol2027 = engine.getHolidaysForYear(2027)
    assertTrue(hol2027.any { it.date == DateKey(2027, 11, 24) })
    assertTrue(hol2027.any { it.date == DateKey(2027, 7, 27) })

    // 2026-04-26 is Hung Kings 10/3 Lunar (Sunday) -> compensatory off on Monday 2026-04-27
    val hungKings2026 = LunarCalendar.convertLunarToSolar(10, 3, 2026)
    assertNotNull(hungKings2026)
    if (hungKings2026!!.isSunday()) {
      assertTrue(hol2026.any { it.isCompensatory && it.date == hungKings2026.plusDays(1) })
    }
  }

  @Test
  fun payrollAndStats_syncPerfectlyWithNightShiftAndPenaltyLeave() {
    val month = MonthKey(2026, 5)
    val general = GeneralConfig(annualLeaveQuota = 12.0)
    val salary =
      SalaryConfig(
        baseSalary = 10_400_000L, // dailyRate = 400,000, hourlyRate = 50,000
        fixedWorkDays = 26,
        hoursPerDay = 8.0,
        attendanceBonus = 500_000L,
        otHolidayNightRate = 4.00,
      )

    val attendance =
      mapOf(
        "2026-05-04" to DayRecord(date = "2026-05-04", shift = ShiftType.DAY, workUnits = 1.0, otHours = 2.0),
        "2026-05-05" to DayRecord(date = "2026-05-05", shift = ShiftType.NIGHT, workUnits = 1.0, holidayHours = 4.0),
        "2026-05-06" to DayRecord(date = "2026-05-06", shift = ShiftType.DAY, workUnits = 1.0, leaveCode = LeaveCode.PN.code),
        "2026-05-07" to DayRecord(date = "2026-05-07", shift = ShiftType.DAY, workUnits = 0.0, leaveCode = LeaveCode.VR.code),
      )

    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, null)
    val stats = StatsEngine.calculateMonthlyStats(month, general, attendance, payslip)

    // VR causes lost attendance bonus
    assertTrue(payslip.lostAttendanceBonus)
    assertEquals(1, stats.attendancePenaltyDays)
    assertEquals(11.0, stats.annualLeaveRemaining, 0.001)
    assertEquals(1.0, stats.dayShiftWorkUnits, 0.001)
    assertEquals(1.0, stats.nightShiftWorkUnits, 0.001)
    assertEquals(2.0, stats.dayShiftOtHours, 0.001)
    assertEquals(4.0, stats.nightShiftHolidayHours, 0.001)
    assertEquals(payslip.grossIncome, stats.grossIncome)
    assertEquals(payslip.netPay, stats.netPay)

    // Check 400% holiday night OT: 4h * 50,000 * 4.0 = 800,000
    val holidayNightLine = payslip.lines.first { it.id == "ot_holiday_night" }
    assertEquals(800_000L, holidayNightLine.finalAmount)

    // Check line override
    val override = MonthlyPayrollOverride("2026-05", mapOf("other_earnings" to LineOverride(customAmount = 250_000L)))
    val overriddenPayslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, override)
    assertEquals(payslip.grossIncome + 250_000L, overriddenPayslip.grossIncome)
  }

  @Test
  fun taxCalculator_2026FiveBracketsCalculatesCorrectly() {
    // Taxable gross 30,000,000 - insurance 3,150,000 - personal 15,500,000 = 11,350,000 taxable base
    // Bracket 1 (0..10M @ 5% = 500,000) + Bracket 2 (1.35M @ 10% = 135,000) = 635,000
    val pit = TaxCalculator.calculatePit2026(30_000_000L, 3_150_000L, 0)
    assertEquals(11_350_000L, pit.taxableIncome)
    assertEquals(635_000L, pit.taxAmount)
  }

  @Test
  fun backupManager_validatesAndMigratesLegacyJson() {
    val legacyJson =
      """
      {
        "schemaVersion": 1,
        "generalConfig": { "payday": 15, "reminder": { "enabled": true, "time": "21:30" } },
        "salaryConfig": { "baseSalary": 12000000, "rates": { "otHolidayNight": 3.9 } },
        "attendance": {
          "2026-05-01": { "shift": "night", "workUnit": 1.0, "holidayHours": 8.0 }
        }
      }
      """.trimIndent()

    val res = BackupManager.validateAndMigrate(legacyJson)
    assertTrue(res is BackupValidationResult.Valid)
    val valid = res as BackupValidationResult.Valid
    assertTrue(valid.preview.migratedFromLegacy)
    assertEquals(15, valid.preview.payload.generalConfig.payday)
    assertEquals(true, valid.preview.payload.generalConfig.reminderEnabled)
    assertEquals(21, valid.preview.payload.generalConfig.reminderHour)
    assertEquals(3.9, valid.preview.payload.salaryConfig.otHolidayNightRate, 0.001)
    assertEquals(ShiftType.NIGHT, valid.preview.payload.attendance["2026-05-01"]?.shift)

    val badRes = BackupManager.validateAndMigrate("""{"attendance":{"bad-date":{"workUnits":1}}}""")
    assertTrue(badRes is BackupValidationResult.Invalid)
  }

  @Test
  fun payrollEngine_includesSkillAllowanceInAllowanceAndOvertimeRate() {
    val month = MonthKey(2026, 6)
    val general = GeneralConfig()
    val salary =
      SalaryConfig(
        baseSalary = 10_400_000L, // 400,000/day, 50,000/h regular
        skillAllowance = 2_600_000L, // +100,000/day -> 62,500/h for OT
        fixedWorkDays = 26,
        hoursPerDay = 8.0,
        mealAllowance = 0L,
        transportAllowance = 0L,
        otherAllowance = 0L,
        attendanceBonus = 0L,
      )
    val attendance =
      mapOf(
        "2026-06-01" to DayRecord(date = "2026-06-01", shift = ShiftType.DAY, workUnits = 1.0, otHours = 2.0),
      )

    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, null)
    assertEquals(50_000.0, payslip.hourlyRate, 0.01)
    assertEquals(62_500.0, payslip.otHourlyRate, 0.01)

    // 1/26 of 2,600,000 = 100,000
    val skillLine = payslip.lines.first { it.id == "skill_allowance" }
    assertEquals(100_000L, skillLine.finalAmount)

    // 2h weekday OT @ 150% on 62,500/h = 187,500
    val otLine = payslip.lines.first { it.id == "ot_weekday_day" }
    assertEquals(187_500L, otLine.finalAmount)
  }

  @Test
  fun payrollEngine_calculatesDailyLunchAndThresholdOvertimeMealAllowances() {
    val month = MonthKey(2026, 7)
    val general = GeneralConfig()
    val salaryStrictGt =
      SalaryConfig(
        baseSalary = 10_400_000L,
        fixedWorkDays = 26,
        hoursPerDay = 8.0,
        mealAllowance = 0L,
        lunchMealPerDay = 30_000L,
        overtimeMealPerDay = 25_000L,
        overtimeMealMinHours = 2.0,
        overtimeMealStrictGreater = true,
      )

    val attendance =
      mapOf(
        // Full day, exact 2.0h OT -> gets lunch (1.0), NOT OT meal when strict > 2.0h
        "2026-07-01" to DayRecord(date = "2026-07-01", shift = ShiftType.DAY, workUnits = 1.0, otHours = 2.0),
        // Full day, 2.5h OT -> gets lunch (1.0) AND OT meal (1)
        "2026-07-02" to DayRecord(date = "2026-07-02", shift = ShiftType.DAY, workUnits = 1.0, otHours = 2.5),
        // Half day, 3.0h OT -> gets 0.5 lunch AND OT meal (1)
        "2026-07-03" to DayRecord(date = "2026-07-03", shift = ShiftType.DAY, workUnits = 0.5, otHours = 3.0),
        // Paid leave (PN) -> does NOT attend work, 0 lunch, 0 OT meal
        "2026-07-04" to DayRecord(date = "2026-07-04", shift = ShiftType.DAY, workUnits = 1.0, leaveCode = LeaveCode.PN.code),
        // Sunday 11h (8h + 3h extra > 2h) -> gets lunch (1.0) AND OT meal (1)
        "2026-07-05" to DayRecord(date = "2026-07-05", shift = ShiftType.DAY, workUnits = 0.0, sundayHours = 11.0),
      )

    val strictPayslip = PayrollEngine.calculatePayslip(month, general, salaryStrictGt, attendance, null)
    val lunchLineStrict = strictPayslip.lines.first { it.id == "lunch_meal_allowance" }
    val otMealLineStrict = strictPayslip.lines.first { it.id == "ot_meal_allowance" }

    // Worked days = 1.0 + 1.0 + 0.5 + 1.0 (Sunday >= 4h) = 3.5 days -> 105,000 VND
    assertEquals(3.5, lunchLineStrict.computedQuantity, 0.001)
    assertEquals(105_000L, lunchLineStrict.finalAmount)
    // Qualifying OT meal days with > 2.0h = 3 days (Jul 2, Jul 3, Jul 5) -> 75,000 VND
    assertEquals(3.0, otMealLineStrict.computedQuantity, 0.001)
    assertEquals(75_000L, otMealLineStrict.finalAmount)

    // With >= 2.0h (overtimeMealStrictGreater = false), Jul 1 (2.0h) also qualifies -> 4 days = 100,000 VND
    val salaryGte = salaryStrictGt.copy(overtimeMealStrictGreater = false)
    val gtePayslip = PayrollEngine.calculatePayslip(month, general, salaryGte, attendance, null)
    val otMealLineGte = gtePayslip.lines.first { it.id == "ot_meal_allowance" }
    assertEquals(4.0, otMealLineGte.computedQuantity, 0.001)
    assertEquals(100_000L, otMealLineGte.finalAmount)

    // Monthly override on lunch_meal_allowance works cleanly
    val override = MonthlyPayrollOverride("2026-07", mapOf("lunch_meal_allowance" to LineOverride(customAmount = 200_000L)))
    val overriddenPayslip = PayrollEngine.calculatePayslip(month, general, salaryStrictGt, attendance, override)
    assertEquals(200_000L, overriddenPayslip.lines.first { it.id == "lunch_meal_allowance" }.finalAmount)
  }

  @Test
  fun statsEngine_respectsAnnualLeaveQuotaAndUsedOffset() {
    val month = MonthKey(2026, 8)
    val general = GeneralConfig(annualLeaveQuota = 15.0, annualLeaveUsedOffset = 3.5)
    val salary = SalaryConfig()
    val attendance =
      mapOf(
        "2026-08-05" to DayRecord(date = "2026-08-05", workUnits = 1.0, leaveCode = LeaveCode.PN.code),
        "2026-08-10" to DayRecord(date = "2026-08-10", workUnits = 0.5, leaveCode = LeaveCode.PN.code),
      )

    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, null)
    val stats = StatsEngine.calculateMonthlyStats(month, general, attendance, payslip)

    // In-month PN = 1.5 days; total YTD with 3.5 offset = 5.0 days; remaining from 15.0 = 10.0 days
    assertEquals(1.5, stats.annualLeaveUsedInMonth, 0.001)
    assertEquals(5.0, stats.annualLeaveUsedYtd, 0.001)
    assertEquals(10.0, stats.annualLeaveRemaining, 0.001)
  }

  @Test
  fun payrollEngine_calculatesCategorizedCustomAllowancesWithTaxAndOtRules() {
    val month = MonthKey(2026, 9)
    val general = GeneralConfig()
    val salary =
      SalaryConfig(
        baseSalary = 10_400_000L, // 400,000/day
        fixedWorkDays = 26,
        hoursPerDay = 8.0,
        mealAllowance = 0L,
        transportAllowance = 0L,
        attendanceBonus = 0L,
        customAllowances =
          listOf(
            AllowanceItem(
              id = "pos",
              name = "Phụ cấp chức vụ",
              amount = 2_600_000L, // +100,000/day -> 62,500/h OT base
              taxable = true,
              category = AllowanceCategory.POSITION,
              prorateByWork = true,
              includeInOvertimeBase = true,
            ),
            AllowanceItem(
              id = "haz",
              name = "Phụ cấp độc hại",
              amount = 400_000L, // Fixed full month when active, tax exempt
              taxable = false,
              category = AllowanceCategory.HAZARD,
              prorateByWork = false,
              includeInOvertimeBase = false,
            ),
          ),
      )

    val attendance =
      mapOf(
        "2026-09-01" to DayRecord(date = "2026-09-01", workUnits = 1.0, otHours = 2.0),
      )

    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, null)

    // OT hourly rate includes Phụ cấp chức vụ: (10,400,000 + 2,600,000) / 26 / 8 = 62,500/h
    assertEquals(62_500.0, payslip.otHourlyRate, 0.01)
    assertEquals(100_000L, payslip.lines.first { it.id == "custom_allowance_pos" }.finalAmount)
    assertEquals(400_000L, payslip.lines.first { it.id == "custom_allowance_haz" }.finalAmount)
    assertEquals(187_500L, payslip.lines.first { it.id == "ot_weekday_day" }.finalAmount)

    // Tax exempt includes 400,000 hazard allowance + 62,500 OT differential = 462,500
    assertEquals(462_500L, payslip.taxExemptIncome)
  }

  @Test
  fun statsEngine_calculatesFullMonthWithoutOvertimeAndCycleLookupContainsDate() {
    // 1. Cycle resolution always puts date inside its cycle dates
    val lateDate = DateKey(2026, 12, 28)
    val resolvedMonth = Formatters.getCycleMonthForDate(lateDate, cycleStartDay = 26)
    assertEquals(MonthKey(2027, 1), resolvedMonth)
    assertTrue(Formatters.getDatesForCycle(resolvedMonth, 26).contains(lateDate))

    // 2. Full-month projection without OT includes base, skill, fixed/lunch meals, custom allowances, attendance bonus
    val month = MonthKey(2026, 10)
    val general = GeneralConfig()
    val salary =
      SalaryConfig(
        baseSalary = 10_000_000L,
        skillAllowance = 1_000_000L,
        attendanceBonus = 500_000L,
        mealAllowance = 0L,
        lunchMealPerDay = 30_000L, // 26 * 30,000 = 780,000
        overtimeMealPerDay = 25_000L, // NOT counted in non-OT projection
        transportAllowance = 300_000L,
        fixedWorkDays = 26,
        socialInsuranceRate = 0.105, // 1,050,000
        unionFee = 50_000L,
        applyPit2026 = true,
      )

    // Even with empty attendance or with OT attendance, full-month non-OT stats remain consistent
    val attendanceWithOt =
      mapOf(
        "2026-10-01" to DayRecord(date = "2026-10-01", workUnits = 1.0, otHours = 4.0),
      )
    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendanceWithOt, null)
    val stats = StatsEngine.calculateMonthlyStats(month, general, attendanceWithOt, payslip, salary)

    // Gross full month no OT = 10,000,000 + 1,000,000 + 500,000 + 780,000 + 300,000 = 12,580,000
    assertEquals(26, stats.standardWorkDays)
    assertEquals(12_580_000L, stats.fullMonthGrossWithoutOt)
    // Deductions = 1,050,000 + 50,000 = 1,100,000 (PIT = 0 below 15.5M)
    assertEquals(1_100_000L, stats.fullMonthDeductionsWithoutOt)
    assertEquals(11_480_000L, stats.fullMonthNetWithoutOt)
  }

  @Test
  fun notificationCheckParser_parsesWorkUnitsAndOvertimeHoursAccurately() {
    val fullPlusOt = com.example.congluong.notifications.NotificationCheckParser.parse("1 công + 2.5h OT")!!
    assertEquals(1.0, fullPlusOt.workUnits!!, 0.001)
    assertEquals(2.5, fullPlusOt.otHours!!, 0.001)

    val halfPlusOt = com.example.congluong.notifications.NotificationCheckParser.parse("0.5 công + 2h OT")!!
    assertEquals(0.5, halfPlusOt.workUnits!!, 0.001)
    assertEquals(2.0, halfPlusOt.otHours!!, 0.001)

    val plainHours = com.example.congluong.notifications.NotificationCheckParser.parse("3")!!
    assertEquals(1.0, plainHours.workUnits!!, 0.001)
    assertEquals(3.0, plainHours.otHours!!, 0.001)

    val noOt = com.example.congluong.notifications.NotificationCheckParser.parse("không")!!
    assertEquals(1.0, noOt.workUnits!!, 0.001)
    assertEquals(0.0, noOt.otHours!!, 0.001)

    val sunday = com.example.congluong.notifications.NotificationCheckParser.parse("CN 10h", isSunday = true)!!
    assertEquals(10.0, sunday.sundayHours!!, 0.001)

    val existingNight = DayRecord(date = "2026-10-05", shift = ShiftType.NIGHT, otHours = 2.0, note = "Ca 3")
    val workOnlyKeepOt =
      com.example.congluong.notifications.NotificationCheckParser.parse(
        rawInput = "0.5 công",
        preserveExistingHoursOnWorkOnly = true,
      )!!
    assertNull(workOnlyKeepOt.otHours)
    val appliedWorkOnly =
      com.example.congluong.notifications.NotificationCheckParser.applyToRecord(
        dateIso = "2026-10-05",
        existing = existingNight,
        selection = workOnlyKeepOt,
      )
    assertEquals(0.5, appliedWorkOnly.workUnits, 0.001)
    assertEquals(2.0, appliedWorkOnly.otHours, 0.001)

    val leavePn = com.example.congluong.notifications.NotificationCheckParser.parse("Nghỉ phép PN")!!
    assertEquals("PN", leavePn.leaveCode)
    assertEquals(1.0, leavePn.workUnits!!, 0.001)

    val applied =
      com.example.congluong.notifications.NotificationCheckParser.applyToRecord(
        dateIso = "2026-10-05",
        existing = existingNight,
        selection = fullPlusOt,
      )
    assertEquals(ShiftType.NIGHT, applied.shift)
    assertEquals("Ca 3", applied.note)
    assertEquals(1.0, applied.workUnits, 0.001)
    assertEquals(2.5, applied.otHours, 0.001)
  }
}
