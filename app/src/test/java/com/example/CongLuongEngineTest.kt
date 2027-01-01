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
import com.example.congluong.domain.rust.CalculationBackend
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

  @Test
  fun laborRights2026_calculatorsMatchStatutoryRules() {
    val rights = com.example.congluong.domain.payroll.LaborRights2026
    assertEquals(15, rights.summaryItems.size)

    // Probation salary min 85% (coerces below 85% up to 85%)
    assertEquals(8_500_000L, rights.calculateProbationSalary(10_000_000L, 0.70))
    assertEquals(9_000_000L, rights.calculateProbationSalary(10_000_000L, 0.90))

    // Insurance breakdown 10.5% employee / 21.5% employer
    val ins = rights.calculateInsuranceBreakdown(10_000_000L)
    assertEquals(1_050_000L, ins.employeeAmount)
    assertEquals(2_150_000L, ins.employerAmount)
    assertEquals(3_200_000L, ins.totalAmount)

    // Annual leave quota with +1 day per 5 seniority years
    assertEquals(12, rights.calculateAnnualLeaveQuota(12, 4))
    assertEquals(13, rights.calculateAnnualLeaveQuota(12, 5))
    assertEquals(16, rights.calculateAnnualLeaveQuota(14, 12))

    // Severance allowance: 1/2 month per year without BHTN
    assertEquals(15_000_000L, rights.calculateSeveranceAllowance(10_000_000L, 3.0))

    // Unemployment benefit: <12 months ineligible; 12..36 -> 3 months; 48 -> 4 months; 180 -> capped at 12 months
    assertFalse(rights.calculateUnemploymentBenefit(10_000_000L, 11).eligible)
    val u3 = rights.calculateUnemploymentBenefit(10_000_000L, 36)
    assertTrue(u3.eligible)
    assertEquals(6_000_000L, u3.monthlyBenefit)
    assertEquals(3, u3.eligibleMonths)
    assertEquals(18_000_000L, u3.totalEstimatedBenefit)

    val u4 = rights.calculateUnemploymentBenefit(10_000_000L, 48)
    assertEquals(4, u4.eligibleMonths)

    val uCap = rights.calculateUnemploymentBenefit(10_000_000L, 180)
    assertEquals(12, uCap.eligibleMonths)
    assertEquals(72_000_000L, uCap.totalEstimatedBenefit)

    // Maternity: 6 months avg salary + 2x reference level (default 2,340,000)
    val mat = rights.calculateMaternityBenefit(8_000_000L)
    assertEquals(6, mat.femaleLeaveMonths)
    assertEquals(4_680_000L, mat.lumpSumAllowance)
    assertEquals(52_680_000L, mat.totalFemaleBenefit)
  }

  @Test
  fun payrollAndStats_supportPersonalPaidLeaveProbationEmployerInsuranceAndOtLimits() {
    // NK, NT, NC are paid personal leave codes with no attendance penalty
    assertTrue(LeaveCode.NK.isPaid && !LeaveCode.NK.affectsAttendanceBonus)
    assertTrue(LeaveCode.NT.isPaid && !LeaveCode.NT.affectsAttendanceBonus)
    assertTrue(LeaveCode.NC.isPaid && !LeaveCode.NC.affectsAttendanceBonus)
    assertEquals(3, LeaveCode.NK.maxPaidDays)
    assertEquals(3, LeaveCode.NT.maxPaidDays)
    assertEquals(1, LeaveCode.NC.maxPaidDays)

    val month = MonthKey(2026, 6)
    val general = GeneralConfig(annualLeaveQuota = 12.0)
    val salary =
      SalaryConfig(
        baseSalary = 10_400_000L, // Official base for insurance (21.5% = 2,236,000)
        fixedWorkDays = 26,
        hoursPerDay = 8.0,
        attendanceBonus = 500_000L,
        mealAllowance = 0L,
        transportAllowance = 0L,
        probationEnabled = true,
        probationRate = 0.85, // Effective base = 8,840,000 -> daily 340,000
        annualOtCapHours = 200,
      )
    val attendance =
      mapOf(
        "2026-05-10" to DayRecord(date = "2026-05-10", workUnits = 1.0, otHours = 15.0),
        "2026-06-01" to DayRecord(date = "2026-06-01", workUnits = 1.0, otHours = 20.0),
        "2026-06-02" to DayRecord(date = "2026-06-02", workUnits = 1.0, leaveCode = LeaveCode.NK.code),
        "2026-06-03" to DayRecord(date = "2026-06-03", workUnits = 1.0, leaveCode = LeaveCode.NC.code),
      )

    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, null)
    val stats = StatsEngine.calculateMonthlyStats(month, general, attendance, payslip, salary)

    // Personal paid leave does not penalize attendance bonus
    assertFalse(payslip.lostAttendanceBonus)
    assertEquals(0, stats.attendancePenaltyDays)
    // Paid personal leave does NOT deduct from annual leave (PN)
    assertEquals(12.0, stats.annualLeaveRemaining, 0.001)

    // Probation rate applied to effective base salary
    assertTrue(payslip.isProbationActive)
    assertEquals(8_840_000L, payslip.effectiveBaseSalary)
    assertEquals(340_000.0, payslip.dailyRate, 0.01)

    // Employer insurance 21.5% is informational and NOT added to employee totalDeductions
    assertEquals(2_236_000L, payslip.employerInsuranceAmount)
    assertEquals(payslip.employerInsuranceAmount, stats.employerInsuranceAmount)
    assertEquals(payslip.grossIncome - payslip.totalDeductions, payslip.netPay)
    assertFalse(payslip.lines.any { it.id == "employer_insurance" })

    // Monthly & YTD OT tracking
    assertEquals(20.0, stats.otHoursInMonth, 0.001)
    assertEquals(35.0, stats.otHoursYtd, 0.001)
    assertEquals(40.0, stats.monthlyOtCapHours, 0.001)
    assertEquals(200.0, stats.annualOtCapHours, 0.001)
  }

  @Test
  fun payslipTableBuilder_filtersEmptyRowsGroupsLeavesAndReconcilesTotals() {
    val month = MonthKey(2026, 11)
    val general = GeneralConfig()
    val salary =
      SalaryConfig(
        baseSalary = 10_400_000L, // 400,000/day
        skillAllowance = 0L, // unconfigured -> hidden
        mealAllowance = 0L, // unconfigured -> hidden
        lunchMealPerDay = 30_000L,
        overtimeMealPerDay = 0L, // unconfigured -> hidden
        transportAllowance = 460_000L,
        otherAllowance = 0L, // hidden
        attendanceBonus = 250_000L,
        customAllowances =
          listOf(
            AllowanceItem(id = "housing", name = "Hỗ trợ Nhà ở", amount = 460_000L, prorateByWork = false),
          ),
        fixedWorkDays = 26,
        hoursPerDay = 8.0,
        socialInsuranceRate = 0.105,
        unionFee = 40_000L,
        healthInsuranceBackpayEnabled = false, // hidden
        applyPit2026 = true,
      )
    val attendance =
      mapOf(
        "2026-11-02" to DayRecord(date = "2026-11-02", workUnits = 1.0, otHours = 2.0),
        "2026-11-03" to DayRecord(date = "2026-11-03", workUnits = 1.0, leaveCode = LeaveCode.NK.code),
        "2026-11-04" to DayRecord(date = "2026-11-04", workUnits = 1.0, leaveCode = LeaveCode.PN.code),
      )
    // Override other_earnings -> must appear even though computed is 0
    val override = MonthlyPayrollOverride("2026-11", mapOf("other_earnings" to LineOverride(customAmount = 100_000L)))

    val payslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, override)
    val table = com.example.congluong.domain.payroll.PayslipTableBuilder.build(payslip, general, salary, attendance)

    // Summary rows include official worked days vs 26 standard days, wedding/funeral leave, and annual leave (no KP row)
    assertEquals(26, table.standardWorkDays)
    assertTrue(table.summaryRows.any { it.label == "Ngày công chính thức" && it.value == "1 / 26 ngày" })
    assertTrue(table.summaryRows.any { it.label == "Phép cưới / Phép tang" && it.value == "1 ngày" })
    assertTrue(table.summaryRows.any { it.label == "Phép năm / Phép lễ" && it.value == "1 ngày" })
    assertFalse(table.summaryRows.any { it.label == "Không phép" })

    // Hidden zero/unconfigured rows stay absent
    assertFalse(table.salaryRows.any { it.sourceLine.id == "skill_allowance" })
    assertFalse(table.otherRows.any { it.sourceLine.id == "ot_meal_allowance" })
    assertFalse(table.otherRows.any { it.sourceLine.id == "ot_holiday_day" })
    assertFalse(table.deductionRows.any { it.sourceLine.id == "health_backpay" })
    assertFalse(table.deductionRows.any { it.sourceLine.id == "pit_tax" })

    // Salary section includes custom allowance + attendance bonus
    assertTrue(table.salaryRows.any { it.label == "Hỗ trợ Nhà ở" && it.amount == 460_000L && it.fullAmount == 460_000L })
    assertTrue(table.salaryRows.any { it.sourceLine.id == "attendance_bonus" && it.amount == 250_000L && it.fullAmount == 250_000L })

    // Other section includes active OT (fullAmount = null), lunch meal (26 * 30,000 = 780,000), and overridden other_earnings
    assertTrue(table.otherRows.any { it.sourceLine.id == "ot_weekday_day" && it.label.contains("x 1.5") && it.fullAmount == null })
    assertTrue(table.otherRows.any { it.sourceLine.id == "lunch_meal_allowance" && it.fullAmount == 780_000L })
    assertTrue(table.otherRows.any { it.sourceLine.id == "other_earnings" && it.isOverridden && it.amount == 100_000L })

    // Exact total reconciliation for both actual and full 26-day columns
    assertEquals(table.salaryRows.sumOf { it.amount }, table.totalSalaryBase)
    assertEquals(11_570_000L, table.fullTotalSalaryBase) // 10.4M + 460k + 460k + 250k
    assertEquals(table.totalSalaryBase + table.otherRows.sumOf { it.amount }, table.grossIncome)
    assertEquals(payslip.grossIncome, table.grossIncome)
    assertEquals(12_350_000L, table.fullGrossIncome) // + 780k lunch meal
    assertEquals(payslip.totalDeductions, table.totalDeductions)
    assertEquals(1_132_000L, table.fullTotalDeductions) // 1,092,000 BH + 40,000 union
    assertEquals(payslip.netPay, table.netPay)
    assertEquals(11_218_000L, table.fullNetPay)
  }

  @Test
  fun calculationBackend_matchesPureKotlinFallback() {
    val backend = CalculationBackend.active

    // Stage 1: PIT 2026
    assertEquals(
      TaxCalculator.calculatePit2026(40_000_000L, 2_000_000L, 1),
      backend.calculatePit2026(40_000_000L, 2_000_000L, 1),
    )

    // Stage 2: Lunar & Holidays
    assertEquals(
      LunarCalendar.convertLunarToSolar(1, 1, 2026),
      backend.convertLunarToSolar(1, 1, 2026),
    )
    assertEquals(
      LunarCalendar.convertSolarToLunar(DateKey(2026, 2, 17)),
      backend.convertSolarToLunar(DateKey(2026, 2, 17)),
    )
    assertEquals(
      HolidayEngine().getHolidaysForYear(2026).map { it.date to it.isCompensatory },
      backend.getHolidaysForYear(2026).map { it.date to it.isCompensatory },
    )

    // Stage 3: Labor rights 2026
    assertEquals(8_500_000L, backend.calculateProbationSalary(10_000_000L, 0.70))
    assertEquals(2_150_000L, backend.calculateInsuranceBreakdown(10_000_000L).employerAmount)
    assertEquals(14, backend.calculateAnnualLeaveQuota(12, 10))
    assertEquals(15_000_000L, backend.calculateSeveranceAllowance(10_000_000L, 3.0))
    assertEquals(4, backend.calculateUnemploymentBenefit(10_000_000L, 48).eligibleMonths)
    assertEquals(52_680_000L, backend.calculateMaternityBenefit(8_000_000L).totalFemaleBenefit)

    // Stage 4: Payroll, stats & 3-column payslip table
    val month = MonthKey(2026, 5)
    val general = GeneralConfig(cycleStartDay = 1, annualLeaveQuota = 12.0)
    val salary = SalaryConfig(baseSalary = 10_400_000L, fixedWorkDays = 26, attendanceBonus = 500_000L)
    val attendance =
      mapOf(
        "2026-05-04" to DayRecord(date = "2026-05-04", shift = ShiftType.DAY, workUnits = 1.0, otHours = 2.0),
        "2026-05-05" to DayRecord(date = "2026-05-05", shift = ShiftType.NIGHT, workUnits = 1.0, holidayHours = 4.0),
      )
    val ktPayslip = PayrollEngine.calculatePayslip(month, general, salary, attendance, null)
    val activePayslip = backend.calculatePayslip(month, general, salary, attendance, null)
    assertEquals(ktPayslip.grossIncome, activePayslip.grossIncome)
    assertEquals(ktPayslip.totalDeductions, activePayslip.totalDeductions)
    assertEquals(ktPayslip.netPay, activePayslip.netPay)

    val ktStats = StatsEngine.calculateMonthlyStats(month, general, attendance, ktPayslip, salary)
    val activeStats = backend.calculateMonthlyStats(month, general, attendance, activePayslip, salary)
    assertEquals(ktStats.netPay, activeStats.netPay)
    assertEquals(ktStats.otHoursInMonth, activeStats.otHoursInMonth, 0.0001)

    val ktTable = com.example.congluong.domain.payroll.PayslipTableBuilder.build(ktPayslip, general, salary, attendance)
    val activeTable = backend.buildPayslipTable(activePayslip, general, salary, attendance)
    assertEquals(ktTable.fullNetPay, activeTable.fullNetPay)
    assertEquals(ktTable.netPay, activeTable.netPay)
  }
}
