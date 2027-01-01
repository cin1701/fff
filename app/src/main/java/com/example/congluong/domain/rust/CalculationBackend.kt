package com.example.congluong.domain.rust

import com.example.congluong.domain.calendar.HolidayEngine
import com.example.congluong.domain.calendar.LunarCalendar
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.model.HolidayOverride
import com.example.congluong.domain.model.LunarDate
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.MonthlyStats
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.payroll.FullMonthProjection
import com.example.congluong.domain.payroll.InsuranceBreakdown
import com.example.congluong.domain.payroll.LaborRights2026
import com.example.congluong.domain.payroll.MaternityBenefitResult
import com.example.congluong.domain.payroll.PayrollEngine
import com.example.congluong.domain.payroll.PayslipTableBuilder
import com.example.congluong.domain.payroll.PayslipTableModel
import com.example.congluong.domain.payroll.StatsEngine
import com.example.congluong.domain.payroll.TaxCalculator
import com.example.congluong.domain.payroll.UnemploymentBenefitResult

/**
 * Shared contract implemented by both the UniFFI Rust native library
 * (`src/rustEnabled`) and the Kotlin fallback engine (`KotlinCalculationEngine`).
 */
interface CalculationEngine {
  val isNative: Boolean
  val backendLabel: String
  val coreVersion: String

  fun calculatePit2026(
    taxableGrossIncome: Long,
    insuranceDeductions: Long,
    dependentsCount: Int,
  ): TaxCalculator.PitBreakdown

  fun convertSolarToLunar(date: DateKey, timeZone: Double = 7.0): LunarDate

  fun convertLunarToSolar(
    lunarDay: Int,
    lunarMonth: Int,
    lunarYear: Int,
    lunarLeap: Boolean = false,
    timeZone: Double = 7.0,
  ): DateKey?

  fun getHolidaysForYear(
    year: Int,
    overrides: List<HolidayOverride> = emptyList(),
  ): List<HolidayItem>

  fun calculateProbationSalary(
    officialSalary: Long,
    rate: Double = LaborRights2026.MIN_PROBATION_RATE,
  ): Long

  fun calculateInsuranceBreakdown(
    insuredSalary: Long,
    employeeRate: Double = LaborRights2026.EMPLOYEE_INSURANCE_RATE,
    employerRate: Double = LaborRights2026.EMPLOYER_INSURANCE_RATE,
  ): InsuranceBreakdown

  fun calculateAnnualLeaveQuota(baseDays: Int, seniorityYears: Int): Int

  fun calculateSeveranceAllowance(avgMonthlySalary: Long, yearsWithoutBhtn: Double): Long

  fun calculateUnemploymentBenefit(
    avgMonthlySalary: Long,
    bhtnContributionMonths: Int,
    regionalMaxMonthlyCap: Long? = null,
  ): UnemploymentBenefitResult

  fun calculateMaternityBenefit(
    avg6MonthSalary: Long,
    referenceLevel: Long = LaborRights2026.DEFAULT_REFERENCE_LEVEL,
  ): MaternityBenefitResult

  fun calculateFullMonthWithoutOvertime(
    monthKey: MonthKey,
    salaryConfig: SalaryConfig,
  ): FullMonthProjection

  fun calculatePayslip(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
    monthlyOverride: MonthlyPayrollOverride?,
  ): PayslipResult

  fun calculateMonthlyStats(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    attendanceMap: Map<String, DayRecord>,
    payslipResult: PayslipResult,
    salaryConfig: SalaryConfig,
  ): MonthlyStats

  fun buildPayslipTable(
    payslip: PayslipResult,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
  ): PayslipTableModel
}

/** Pure Kotlin fallback implementation kept for AI Studio previews and unsupported ABIs. */
object KotlinCalculationEngine : CalculationEngine {
  private val holidayEngine = HolidayEngine()

  override val isNative: Boolean = false
  override val backendLabel: String = "Kotlin fallback"
  override val coreVersion: String = "kt"

  override fun calculatePit2026(
    taxableGrossIncome: Long,
    insuranceDeductions: Long,
    dependentsCount: Int,
  ): TaxCalculator.PitBreakdown =
    TaxCalculator.calculatePit2026(taxableGrossIncome, insuranceDeductions, dependentsCount)

  override fun convertSolarToLunar(date: DateKey, timeZone: Double): LunarDate =
    LunarCalendar.convertSolarToLunar(date, timeZone)

  override fun convertLunarToSolar(
    lunarDay: Int,
    lunarMonth: Int,
    lunarYear: Int,
    lunarLeap: Boolean,
    timeZone: Double,
  ): DateKey? =
    LunarCalendar.convertLunarToSolar(lunarDay, lunarMonth, lunarYear, lunarLeap, timeZone)

  override fun getHolidaysForYear(
    year: Int,
    overrides: List<HolidayOverride>,
  ): List<HolidayItem> = holidayEngine.getHolidaysForYear(year, overrides)

  override fun calculateProbationSalary(officialSalary: Long, rate: Double): Long =
    LaborRights2026.calculateProbationSalary(officialSalary, rate)

  override fun calculateInsuranceBreakdown(
    insuredSalary: Long,
    employeeRate: Double,
    employerRate: Double,
  ): InsuranceBreakdown =
    LaborRights2026.calculateInsuranceBreakdown(insuredSalary, employeeRate, employerRate)

  override fun calculateAnnualLeaveQuota(baseDays: Int, seniorityYears: Int): Int =
    LaborRights2026.calculateAnnualLeaveQuota(baseDays, seniorityYears)

  override fun calculateSeveranceAllowance(
    avgMonthlySalary: Long,
    yearsWithoutBhtn: Double,
  ): Long = LaborRights2026.calculateSeveranceAllowance(avgMonthlySalary, yearsWithoutBhtn)

  override fun calculateUnemploymentBenefit(
    avgMonthlySalary: Long,
    bhtnContributionMonths: Int,
    regionalMaxMonthlyCap: Long?,
  ): UnemploymentBenefitResult =
    LaborRights2026.calculateUnemploymentBenefit(
      avgMonthlySalary,
      bhtnContributionMonths,
      regionalMaxMonthlyCap,
    )

  override fun calculateMaternityBenefit(
    avg6MonthSalary: Long,
    referenceLevel: Long,
  ): MaternityBenefitResult =
    LaborRights2026.calculateMaternityBenefit(avg6MonthSalary, referenceLevel)

  override fun calculateFullMonthWithoutOvertime(
    monthKey: MonthKey,
    salaryConfig: SalaryConfig,
  ): FullMonthProjection =
    PayrollEngine.calculateFullMonthWithoutOvertime(monthKey, salaryConfig)

  override fun calculatePayslip(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
    monthlyOverride: MonthlyPayrollOverride?,
  ): PayslipResult =
    PayrollEngine.calculatePayslip(monthKey, generalConfig, salaryConfig, attendanceMap, monthlyOverride)

  override fun calculateMonthlyStats(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    attendanceMap: Map<String, DayRecord>,
    payslipResult: PayslipResult,
    salaryConfig: SalaryConfig,
  ): MonthlyStats =
    StatsEngine.calculateMonthlyStats(monthKey, generalConfig, attendanceMap, payslipResult, salaryConfig)

  override fun buildPayslipTable(
    payslip: PayslipResult,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
  ): PayslipTableModel =
    PayslipTableBuilder.build(payslip, generalConfig, salaryConfig, attendanceMap)
}

/**
 * Resolves the active calculation backend once at startup:
 * - Native Rust (via UniFFI) when compiled with `-PenableRustCore=true` and the `.so` loads cleanly
 * - Pure Kotlin fallback otherwise (including AI Studio cloud previews)
 */
object CalculationBackend {
  val active: CalculationEngine by lazy {
    RustEngineProvider.createOrNull() ?: KotlinCalculationEngine
  }

  val isUsingRust: Boolean
    get() = active.isNative

  val statusLabel: String
    get() = active.backendLabel
}
