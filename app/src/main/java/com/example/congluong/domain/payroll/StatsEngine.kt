package com.example.congluong.domain.payroll

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyStats
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import kotlin.math.max

object StatsEngine {
  fun calculateMonthlyStats(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    attendanceMap: Map<String, DayRecord>,
    payslipResult: PayslipResult,
    salaryConfig: SalaryConfig = SalaryConfig(),
  ): MonthlyStats {
    val cycleDates = Formatters.getDatesForCycle(monthKey, generalConfig.cycleStartDay)

    var dayWork = 0.0
    var nightWork = 0.0
    var dayOt = 0.0
    var nightOt = 0.0
    var daySun = 0.0
    var nightSun = 0.0
    var dayHol = 0.0
    var nightHol = 0.0
    var paidLeave = 0.0
    var unpaidLeave = 0.0
    var pnInMonth = 0.0
    var penaltyDays = 0

    for (date in cycleDates) {
      val rec = attendanceMap[date.toIsoString()] ?: continue
      val leave = LeaveCode.fromCode(rec.leaveCode)
      if (leave != null) {
        val unit = if (rec.workUnits > 0.0) rec.workUnits else 1.0
        if (leave.isPaid) {
          paidLeave += unit
        } else {
          unpaidLeave += unit
        }
        if (leave == LeaveCode.PN) {
          pnInMonth += unit
        }
        if (leave.affectsAttendanceBonus) {
          penaltyDays++
        }
      } else {
        if (rec.shift == ShiftType.NIGHT) {
          nightWork += rec.workUnits
        } else {
          dayWork += rec.workUnits
        }
      }

      if (rec.shift == ShiftType.NIGHT) {
        nightOt += rec.otHours
        nightSun += rec.sundayHours
        nightHol += rec.holidayHours
      } else {
        dayOt += rec.otHours
        daySun += rec.sundayHours
        dayHol += rec.holidayHours
      }
    }

    // Calculate PN used and OT hours YTD across the entire calendar year of monthKey.year
    var pnYtd = 0.0
    var otYtd = 0.0
    val yearPrefix = "%04d-".format(monthKey.year)
    for ((dateIso, rec) in attendanceMap) {
      if (dateIso.startsWith(yearPrefix)) {
        val parsed = DateKey.parse(dateIso)
        if (parsed != null && parsed.month <= monthKey.month) {
          if (rec.leaveCode == LeaveCode.PN.code) {
            pnYtd += if (rec.workUnits > 0.0) rec.workUnits else 1.0
          }
          otYtd += rec.otHours
        }
      }
    }

    val totalPnUsed = (pnYtd + generalConfig.annualLeaveUsedOffset).coerceAtLeast(0.0)
    val remainingPn = max(0.0, generalConfig.annualLeaveQuota - totalPnUsed)
    val fullMonthProjection = PayrollEngine.calculateFullMonthWithoutOvertime(monthKey, salaryConfig)

    return MonthlyStats(
      monthKey = monthKey,
      dayShiftWorkUnits = dayWork,
      nightShiftWorkUnits = nightWork,
      dayShiftOtHours = dayOt,
      nightShiftOtHours = nightOt,
      dayShiftSundayHours = daySun,
      nightShiftSundayHours = nightSun,
      dayShiftHolidayHours = dayHol,
      nightShiftHolidayHours = nightHol,
      paidLeaveDays = paidLeave,
      unpaidLeaveDays = unpaidLeave,
      annualLeaveUsedInMonth = pnInMonth,
      annualLeaveUsedYtd = totalPnUsed,
      annualLeaveRemaining = remainingPn,
      attendancePenaltyDays = penaltyDays,
      grossIncome = payslipResult.grossIncome,
      totalDeductions = payslipResult.totalDeductions,
      netPay = payslipResult.netPay,
      standardWorkDays = fullMonthProjection.standardWorkDays,
      fullMonthGrossWithoutOt = fullMonthProjection.grossIncome,
      fullMonthDeductionsWithoutOt = fullMonthProjection.totalDeductions,
      fullMonthNetWithoutOt = fullMonthProjection.netPay,
      otHoursInMonth = dayOt + nightOt,
      otHoursYtd = otYtd,
      monthlyOtCapHours = LaborRights2026.MONTHLY_OT_CAP_HOURS,
      annualOtCapHours = salaryConfig.annualOtCapHours.coerceAtLeast(1).toDouble(),
      employerInsuranceAmount = payslipResult.employerInsuranceAmount,
    )
  }
}
