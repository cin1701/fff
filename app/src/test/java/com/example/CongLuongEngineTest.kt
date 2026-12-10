package com.example

import com.example.congluong.data.backup.BackupManager
import com.example.congluong.data.backup.BackupValidationResult
import com.example.congluong.domain.calendar.HolidayEngine
import com.example.congluong.domain.calendar.LunarCalendar
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.LineOverride
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.PayrollEngine
import com.example.congluong.domain.payroll.StatsEngine
import com.example.congluong.domain.payroll.TaxCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
}
