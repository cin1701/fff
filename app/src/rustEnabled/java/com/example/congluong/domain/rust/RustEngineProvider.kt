package com.example.congluong.domain.rust

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.model.HolidayOverride
import com.example.congluong.domain.model.LunarDate
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.MonthlyStats
import com.example.congluong.domain.model.PayslipGroup
import com.example.congluong.domain.model.PayslipLineItem
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.model.StandardWorkDaysMode
import com.example.congluong.domain.payroll.FullMonthProjection
import com.example.congluong.domain.payroll.InsuranceBreakdown
import com.example.congluong.domain.payroll.MaternityBenefitResult
import com.example.congluong.domain.payroll.PayslipTableModel
import com.example.congluong.domain.payroll.PayslipTableMoneyRow
import com.example.congluong.domain.payroll.PayslipTableSummaryRow
import com.example.congluong.domain.payroll.TaxCalculator
import com.example.congluong.domain.payroll.UnemploymentBenefitResult
import uniffi.congluong_core.RsAllowanceItem
import uniffi.congluong_core.RsDateKey
import uniffi.congluong_core.RsDayRecord
import uniffi.congluong_core.RsHolidayOverride
import uniffi.congluong_core.RsLineOverride
import uniffi.congluong_core.RsMonthKey
import uniffi.congluong_core.RsPayslipGroup
import uniffi.congluong_core.RsPayslipLineItem
import uniffi.congluong_core.RsPayslipResult
import uniffi.congluong_core.RsSalaryConfig
import uniffi.congluong_core.RsShiftType
import uniffi.congluong_core.RsStandardWorkDaysMode
import uniffi.congluong_core.rsBuildPayslipTable
import uniffi.congluong_core.rsCalculateAnnualLeaveQuota
import uniffi.congluong_core.rsCalculateFullMonthWithoutOvertime
import uniffi.congluong_core.rsCalculateInsuranceBreakdown
import uniffi.congluong_core.rsCalculateMaternityBenefit
import uniffi.congluong_core.rsCalculateMonthlyStats
import uniffi.congluong_core.rsCalculatePayslip
import uniffi.congluong_core.rsCalculatePit2026
import uniffi.congluong_core.rsCalculateProbationSalary
import uniffi.congluong_core.rsCalculateSeveranceAllowance
import uniffi.congluong_core.rsCalculateUnemploymentBenefit
import uniffi.congluong_core.rsConvertLunarToSolar
import uniffi.congluong_core.rsConvertSolarToLunar
import uniffi.congluong_core.rsGetHolidaysForYear
import uniffi.congluong_core.rustCoreVersion

/**
 * Compiled when `-PenableRustCore=true` (GitHub Actions / local Rust NDK builds).
 * Calls the UniFFI-generated Kotlin bindings directly and safely falls back to Kotlin
 * if the native `.so` cannot be loaded on an unexpected CPU architecture.
 */
object RustEngineProvider {
  fun createOrNull(): CalculationEngine? =
    try {
      val version = rustCoreVersion()
      NativeRustCalculationEngine(version)
    } catch (_: Throwable) {
      null
    }
}

private class NativeRustCalculationEngine(
  override val coreVersion: String,
) : CalculationEngine {
  override val isNative: Boolean = true
  override val backendLabel: String = "Rust native (UniFFI v$coreVersion)"

  override fun calculatePit2026(
    taxableGrossIncome: Long,
    insuranceDeductions: Long,
    dependentsCount: Int,
  ): TaxCalculator.PitBreakdown {
    val res = rsCalculatePit2026(taxableGrossIncome, insuranceDeductions, dependentsCount)
    return TaxCalculator.PitBreakdown(
      assessableIncome = res.assessableIncome,
      familyDeduction = res.familyDeduction,
      taxableIncome = res.taxableIncome,
      taxAmount = res.taxAmount,
    )
  }

  override fun convertSolarToLunar(date: DateKey, timeZone: Double): LunarDate {
    val res = rsConvertSolarToLunar(date.toRust(), timeZone)
    return LunarDate(day = res.day, month = res.month, year = res.year, isLeap = res.isLeap)
  }

  override fun convertLunarToSolar(
    lunarDay: Int,
    lunarMonth: Int,
    lunarYear: Int,
    lunarLeap: Boolean,
    timeZone: Double,
  ): DateKey? =
    rsConvertLunarToSolar(lunarDay, lunarMonth, lunarYear, lunarLeap, timeZone)?.toKotlin()

  override fun getHolidaysForYear(
    year: Int,
    overrides: List<HolidayOverride>,
  ): List<HolidayItem> {
    val rsOverrides = overrides.map { RsHolidayOverride(it.date, it.name, it.isRemoved) }
    return rsGetHolidaysForYear(year, rsOverrides).map {
      HolidayItem(
        date = it.date.toKotlin(),
        name = it.name,
        isLunar = it.isLunar,
        isCompensatory = it.isCompensatory,
        isCustom = it.isCustom,
      )
    }
  }

  override fun calculateProbationSalary(officialSalary: Long, rate: Double): Long =
    rsCalculateProbationSalary(officialSalary, rate)

  override fun calculateInsuranceBreakdown(
    insuredSalary: Long,
    employeeRate: Double,
    employerRate: Double,
  ): InsuranceBreakdown {
    val res = rsCalculateInsuranceBreakdown(insuredSalary, employeeRate, employerRate)
    return InsuranceBreakdown(
      employeeAmount = res.employeeAmount,
      employerAmount = res.employerAmount,
      totalAmount = res.totalAmount,
    )
  }

  override fun calculateAnnualLeaveQuota(baseDays: Int, seniorityYears: Int): Int =
    rsCalculateAnnualLeaveQuota(baseDays, seniorityYears)

  override fun calculateSeveranceAllowance(
    avgMonthlySalary: Long,
    yearsWithoutBhtn: Double,
  ): Long = rsCalculateSeveranceAllowance(avgMonthlySalary, yearsWithoutBhtn)

  override fun calculateUnemploymentBenefit(
    avgMonthlySalary: Long,
    bhtnContributionMonths: Int,
    regionalMaxMonthlyCap: Long?,
  ): UnemploymentBenefitResult {
    val res =
      rsCalculateUnemploymentBenefit(
        avgMonthlySalary,
        bhtnContributionMonths,
        regionalMaxMonthlyCap,
      )
    return UnemploymentBenefitResult(
      eligible = res.eligible,
      monthlyBenefit = res.monthlyBenefit,
      eligibleMonths = res.eligibleMonths,
      totalEstimatedBenefit = res.totalEstimatedBenefit,
    )
  }

  override fun calculateMaternityBenefit(
    avg6MonthSalary: Long,
    referenceLevel: Long,
  ): MaternityBenefitResult {
    val res = rsCalculateMaternityBenefit(avg6MonthSalary, referenceLevel)
    return MaternityBenefitResult(
      femaleLeaveMonths = res.femaleLeaveMonths,
      monthlyBenefit = res.monthlyBenefit,
      lumpSumAllowance = res.lumpSumAllowance,
      totalFemaleBenefit = res.totalFemaleBenefit,
      maleLeaveDaysRange = res.maleLeaveDaysRange,
    )
  }

  override fun calculateFullMonthWithoutOvertime(
    monthKey: MonthKey,
    salaryConfig: SalaryConfig,
  ): FullMonthProjection {
    val res = rsCalculateFullMonthWithoutOvertime(monthKey.toRust(), salaryConfig.toRust())
    return FullMonthProjection(
      standardWorkDays = res.standardWorkDays,
      grossIncome = res.grossIncome,
      pitTaxAmount = res.pitTaxAmount,
      totalDeductions = res.totalDeductions,
      netPay = res.netPay,
    )
  }

  override fun calculatePayslip(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
    monthlyOverride: MonthlyPayrollOverride?,
  ): PayslipResult {
    val rsRecords = attendanceMap.values.map { it.toRust() }
    val rsOverrides =
      monthlyOverride?.overrides?.map { (lineId, ov) ->
        RsLineOverride(lineId = lineId, extraHours = ov.extraHours, customAmount = ov.customAmount)
      } ?: emptyList()
    return rsCalculatePayslip(
      monthKey = monthKey.toRust(),
      cycleStartDay = generalConfig.cycleStartDay,
      salaryConfig = salaryConfig.toRust(),
      attendanceRecords = rsRecords,
      lineOverrides = rsOverrides,
    ).toKotlin()
  }

  override fun calculateMonthlyStats(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    attendanceMap: Map<String, DayRecord>,
    payslipResult: PayslipResult,
    salaryConfig: SalaryConfig,
  ): MonthlyStats {
    val res =
      rsCalculateMonthlyStats(
        monthKey = monthKey.toRust(),
        cycleStartDay = generalConfig.cycleStartDay,
        annualLeaveQuota = generalConfig.annualLeaveQuota,
        annualLeaveUsedOffset = generalConfig.annualLeaveUsedOffset,
        attendanceRecords = attendanceMap.values.map { it.toRust() },
        payslip = payslipResult.toRust(),
        salaryConfig = salaryConfig.toRust(),
      )
    return MonthlyStats(
      monthKey = res.monthKey.toKotlin(),
      dayShiftWorkUnits = res.dayShiftWorkUnits,
      nightShiftWorkUnits = res.nightShiftWorkUnits,
      dayShiftOtHours = res.dayShiftOtHours,
      nightShiftOtHours = res.nightShiftOtHours,
      dayShiftSundayHours = res.dayShiftSundayHours,
      nightShiftSundayHours = res.nightShiftSundayHours,
      dayShiftHolidayHours = res.dayShiftHolidayHours,
      nightShiftHolidayHours = res.nightShiftHolidayHours,
      paidLeaveDays = res.paidLeaveDays,
      unpaidLeaveDays = res.unpaidLeaveDays,
      annualLeaveUsedInMonth = res.annualLeaveUsedInMonth,
      annualLeaveUsedYtd = res.annualLeaveUsedYtd,
      annualLeaveRemaining = res.annualLeaveRemaining,
      attendancePenaltyDays = res.attendancePenaltyDays,
      grossIncome = res.grossIncome,
      totalDeductions = res.totalDeductions,
      netPay = res.netPay,
      standardWorkDays = res.standardWorkDays,
      fullMonthGrossWithoutOt = res.fullMonthGrossWithoutOt,
      fullMonthDeductionsWithoutOt = res.fullMonthDeductionsWithoutOt,
      fullMonthNetWithoutOt = res.fullMonthNetWithoutOt,
      otHoursInMonth = res.otHoursInMonth,
      otHoursYtd = res.otHoursYtd,
      monthlyOtCapHours = res.monthlyOtCapHours,
      annualOtCapHours = res.annualOtCapHours,
      employerInsuranceAmount = res.employerInsuranceAmount,
    )
  }

  override fun buildPayslipTable(
    payslip: PayslipResult,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
  ): PayslipTableModel {
    val res =
      rsBuildPayslipTable(
        payslip = payslip.toRust(),
        cycleStartDay = generalConfig.cycleStartDay,
        salaryConfig = salaryConfig.toRust(),
        attendanceRecords = attendanceMap.values.map { it.toRust() },
      )
    return PayslipTableModel(
      standardWorkDays = res.standardWorkDays,
      summaryRows = res.summaryRows.map { PayslipTableSummaryRow(it.label, it.value) },
      salaryRows =
        res.salaryRows.map {
          PayslipTableMoneyRow(
            label = it.label,
            amount = it.amount,
            sourceLine = it.sourceLine.toKotlin(),
            fullAmount = it.fullAmount,
            isOverridden = it.isOverridden,
            isDeduction = it.isDeduction,
          )
        },
      totalSalaryBase = res.totalSalaryBase,
      fullTotalSalaryBase = res.fullTotalSalaryBase,
      otherRows =
        res.otherRows.map {
          PayslipTableMoneyRow(
            label = it.label,
            amount = it.amount,
            sourceLine = it.sourceLine.toKotlin(),
            fullAmount = it.fullAmount,
            isOverridden = it.isOverridden,
            isDeduction = it.isDeduction,
          )
        },
      grossIncome = res.grossIncome,
      fullGrossIncome = res.fullGrossIncome,
      deductionRows =
        res.deductionRows.map {
          PayslipTableMoneyRow(
            label = it.label,
            amount = it.amount,
            sourceLine = it.sourceLine.toKotlin(),
            fullAmount = it.fullAmount,
            isOverridden = it.isOverridden,
            isDeduction = it.isDeduction,
          )
        },
      totalDeductions = res.totalDeductions,
      fullTotalDeductions = res.fullTotalDeductions,
      netPay = res.netPay,
      fullNetPay = res.fullNetPay,
      employerInsuranceAmount = res.employerInsuranceAmount,
    )
  }
}

private fun DateKey.toRust() = RsDateKey(year = year, month = month, day = day)

private fun RsDateKey.toKotlin() = DateKey(year = year, month = month, day = day)

private fun MonthKey.toRust() = RsMonthKey(year = year, month = month)

private fun RsMonthKey.toKotlin() = MonthKey(year = year, month = month)

private fun DayRecord.toRust() =
  RsDayRecord(
    date = date,
    shift = if (shift == ShiftType.NIGHT) RsShiftType.NIGHT else RsShiftType.DAY,
    workUnits = workUnits,
    otHours = otHours,
    sundayHours = sundayHours,
    holidayHours = holidayHours,
    leaveCode = leaveCode,
    note = note,
  )

private fun SalaryConfig.toRust() =
  RsSalaryConfig(
    baseSalary = baseSalary,
    skillAllowance = skillAllowance,
    attendanceBonus = attendanceBonus,
    mealAllowance = mealAllowance,
    lunchMealPerDay = lunchMealPerDay,
    overtimeMealPerDay = overtimeMealPerDay,
    overtimeMealMinHours = overtimeMealMinHours,
    overtimeMealStrictGreater = overtimeMealStrictGreater,
    transportAllowance = transportAllowance,
    otherAllowance = otherAllowance,
    customAllowances =
      customAllowances.map {
        RsAllowanceItem(
          id = it.id,
          name = it.name,
          amount = it.amount,
          taxable = it.taxable,
          categoryLabel = it.category.label,
          prorateByWork = it.prorateByWork,
          includeInOvertimeBase = it.includeInOvertimeBase,
        )
      },
    standardWorkDaysMode =
      if (standardWorkDaysMode == StandardWorkDaysMode.CALENDAR_MINUS_SUNDAY) {
        RsStandardWorkDaysMode.CALENDAR_MINUS_SUNDAY
      } else {
        RsStandardWorkDaysMode.FIXED
      },
    fixedWorkDays = fixedWorkDays,
    hoursPerDay = hoursPerDay,
    nightAllowanceRate = nightAllowanceRate,
    otWeekdayDayRate = otWeekdayDayRate,
    otWeekdayNightRate = otWeekdayNightRate,
    otSundayDayRate = otSundayDayRate,
    otSundayNightRate = otSundayNightRate,
    otHolidayDayRate = otHolidayDayRate,
    otHolidayNightRate = otHolidayNightRate,
    socialInsuranceRate = socialInsuranceRate,
    employerInsuranceRate = employerInsuranceRate,
    healthInsuranceBackpayRate = healthInsuranceBackpayRate,
    healthInsuranceBackpayEnabled = healthInsuranceBackpayEnabled,
    unionFee = unionFee,
    dependentsCount = dependentsCount,
    applyPit2026 = applyPit2026,
    probationEnabled = probationEnabled,
    probationRate = probationRate,
    annualOtCapHours = annualOtCapHours,
  )

private fun PayslipGroup.toRust() =
  when (this) {
    PayslipGroup.BASE_AND_ALLOWANCE -> RsPayslipGroup.BASE_AND_ALLOWANCE
    PayslipGroup.OVERTIME_AND_NIGHT -> RsPayslipGroup.OVERTIME_AND_NIGHT
    PayslipGroup.OTHER_EARNINGS -> RsPayslipGroup.OTHER_EARNINGS
    PayslipGroup.DEDUCTIONS -> RsPayslipGroup.DEDUCTIONS
  }

private fun RsPayslipGroup.toKotlin() =
  when (this) {
    RsPayslipGroup.BASE_AND_ALLOWANCE -> PayslipGroup.BASE_AND_ALLOWANCE
    RsPayslipGroup.OVERTIME_AND_NIGHT -> PayslipGroup.OVERTIME_AND_NIGHT
    RsPayslipGroup.OTHER_EARNINGS -> PayslipGroup.OTHER_EARNINGS
    RsPayslipGroup.DEDUCTIONS -> PayslipGroup.DEDUCTIONS
  }

private fun PayslipLineItem.toRust() =
  RsPayslipLineItem(
    id = id,
    group = group.toRust(),
    title = title,
    subtitle = subtitle,
    computedQuantity = computedQuantity,
    quantityUnit = quantityUnit,
    computedAmount = computedAmount,
    extraHours = extraHours,
    customAmount = customAmount,
    isDeduction = isDeduction,
    isEditable = isEditable,
    supportsExtraHours = supportsExtraHours,
  )

private fun RsPayslipLineItem.toKotlin() =
  PayslipLineItem(
    id = id,
    group = group.toKotlin(),
    title = title,
    subtitle = subtitle,
    computedQuantity = computedQuantity,
    quantityUnit = quantityUnit,
    computedAmount = computedAmount,
    extraHours = extraHours,
    customAmount = customAmount,
    isDeduction = isDeduction,
    isEditable = isEditable,
    supportsExtraHours = supportsExtraHours,
  )

private fun PayslipResult.toRust() =
  RsPayslipResult(
    monthKey = monthKey.toRust(),
    standardWorkDays = standardWorkDays,
    hourlyRate = hourlyRate,
    otHourlyRate = otHourlyRate,
    dailyRate = dailyRate,
    lines = lines.map { it.toRust() },
    totalBaseAndAllowance = totalBaseAndAllowance,
    totalOvertimeAndNight = totalOvertimeAndNight,
    totalOtherEarnings = totalOtherEarnings,
    grossIncome = grossIncome,
    taxExemptIncome = taxExemptIncome,
    taxableIncome = taxableIncome,
    totalDeductions = totalDeductions,
    netPay = netPay,
    pitTaxAmount = pitTaxAmount,
    lostAttendanceBonus = lostAttendanceBonus,
    employerInsuranceAmount = employerInsuranceAmount,
    isProbationActive = isProbationActive,
    effectiveBaseSalary = effectiveBaseSalary,
  )

private fun RsPayslipResult.toKotlin() =
  PayslipResult(
    monthKey = monthKey.toKotlin(),
    standardWorkDays = standardWorkDays,
    hourlyRate = hourlyRate,
    otHourlyRate = otHourlyRate,
    dailyRate = dailyRate,
    lines = lines.map { it.toKotlin() },
    totalBaseAndAllowance = totalBaseAndAllowance,
    totalOvertimeAndNight = totalOvertimeAndNight,
    totalOtherEarnings = totalOtherEarnings,
    grossIncome = grossIncome,
    taxExemptIncome = taxExemptIncome,
    taxableIncome = taxableIncome,
    totalDeductions = totalDeductions,
    netPay = netPay,
    pitTaxAmount = pitTaxAmount,
    lostAttendanceBonus = lostAttendanceBonus,
    employerInsuranceAmount = employerInsuranceAmount,
    isProbationActive = isProbationActive,
    effectiveBaseSalary = effectiveBaseSalary,
  )
