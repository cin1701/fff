package com.example.congluong.domain.payroll

import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.PayslipLineItem
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.SalaryConfig
import kotlin.math.roundToLong

data class PayslipTableSummaryRow(
  val label: String,
  val value: String,
)

data class PayslipTableMoneyRow(
  val label: String,
  val amount: Long,
  val sourceLine: PayslipLineItem,
  val fullAmount: Long? = null,
  val isOverridden: Boolean = sourceLine.isOverridden,
  val isDeduction: Boolean = sourceLine.isDeduction,
)

data class PayslipTableModel(
  val standardWorkDays: Int,
  val summaryRows: List<PayslipTableSummaryRow>,
  val salaryRows: List<PayslipTableMoneyRow>,
  val totalSalaryBase: Long,
  val fullTotalSalaryBase: Long,
  val otherRows: List<PayslipTableMoneyRow>,
  val grossIncome: Long,
  val fullGrossIncome: Long,
  val deductionRows: List<PayslipTableMoneyRow>,
  val totalDeductions: Long,
  val fullTotalDeductions: Long,
  val netPay: Long,
  val fullNetPay: Long,
  val employerInsuranceAmount: Long,
)

object PayslipTableBuilder {
  fun build(
    payslip: PayslipResult,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
  ): PayslipTableModel {
    val cycleDates = Formatters.getDatesForCycle(payslip.monthKey, generalConfig.cycleStartDay)
    val fullProjection = PayrollEngine.calculateFullMonthWithoutOvertime(payslip.monthKey, salaryConfig)
    val standardDays = fullProjection.standardWorkDays
    val effectiveFullBase =
      if (salaryConfig.probationEnabled) {
        LaborRights2026.calculateProbationSalary(salaryConfig.baseSalary, salaryConfig.probationRate)
      } else {
        salaryConfig.baseSalary
      }

    var workedDays = 0.0
    var weddingFuneralDays = 0.0
    var annualHolidayLeaveDays = 0.0
    var unexcusedDays = 0.0
    var otherPenaltyDays = 0.0

    for (date in cycleDates) {
      val rec = attendanceMap[date.toIsoString()] ?: continue
      val leave = LeaveCode.fromCode(rec.leaveCode)
      when (leave) {
        LeaveCode.NK, LeaveCode.NT, LeaveCode.NC -> {
          weddingFuneralDays += if (rec.workUnits > 0.0) rec.workUnits else 1.0
        }
        LeaveCode.PN, LeaveCode.PL -> {
          annualHolidayLeaveDays += if (rec.workUnits > 0.0) rec.workUnits else 1.0
        }
        LeaveCode.KP -> {
          unexcusedDays += 1.0
        }
        LeaveCode.VR, LeaveCode.PB -> {
          otherPenaltyDays += 1.0
        }
        null -> {
          if (rec.workUnits > 0.0) {
            workedDays += rec.workUnits
          }
        }
      }
    }

    val summaryRows = buildList {
      val workLabel =
        if (payslip.isProbationActive) "Ngày công thử việc"
        else "Ngày công chính thức"
      val workText = Formatters.formatHoursAlways(workedDays)
      add(PayslipTableSummaryRow(workLabel, "$workText / $standardDays ngày"))

      if (weddingFuneralDays > 0.0) {
        add(
          PayslipTableSummaryRow(
            "Phép cưới / Phép tang",
            "${Formatters.formatHoursAlways(weddingFuneralDays)} ngày",
          )
        )
      }
      if (annualHolidayLeaveDays > 0.0) {
        add(
          PayslipTableSummaryRow(
            "Phép năm / Phép lễ",
            "${Formatters.formatHoursAlways(annualHolidayLeaveDays)} ngày",
          )
        )
      }
      if (unexcusedDays > 0.0) {
        add(
          PayslipTableSummaryRow(
            "Không phép",
            "${Formatters.formatHoursAlways(unexcusedDays)} ngày",
          )
        )
      }
      if (otherPenaltyDays > 0.0) {
        add(
          PayslipTableSummaryRow(
            "Nghỉ việc riêng / bệnh",
            "${Formatters.formatHoursAlways(otherPenaltyDays)} ngày",
          )
        )
      }
    }

    val lineById = payslip.lines.associateBy { it.id }

    // Section 1: MỨC LƯƠNG (fixed & allowance base + attendance bonus)
    val salaryRows = buildList {
      lineById["base_work"]?.let { line ->
        val label =
          if (payslip.isProbationActive) {
            "Lương cơ bản (TV ${(salaryConfig.probationRate.coerceIn(0.85, 1.0) * 100).roundToLong()}%)"
          } else {
            "Lương cơ bản"
          }
        add(
          PayslipTableMoneyRow(
            label = label,
            amount = line.finalAmount,
            sourceLine = line,
            fullAmount = effectiveFullBase,
          )
        )
      }

      lineById["skill_allowance"]?.let { line ->
        if (salaryConfig.skillAllowance > 0L || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Phụ cấp kỹ năng / tay nghề",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.skillAllowance,
            )
          )
        }
      }

      lineById["transport_allowance"]?.let { line ->
        if (salaryConfig.transportAllowance > 0L || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Hỗ trợ đi lại / Nhà ở",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.transportAllowance,
            )
          )
        }
      }

      // Custom configured allowances in exact user order
      for (custom in salaryConfig.customAllowances) {
        val line = lineById["custom_allowance_${custom.id}"] ?: continue
        if (custom.amount > 0L || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = custom.name,
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = custom.amount,
            )
          )
        }
      }

      lineById["other_allowance"]?.let { line ->
        if (salaryConfig.otherAllowance > 0L || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Phụ cấp khác",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.otherAllowance,
            )
          )
        }
      }

      lineById["attendance_bonus"]?.let { line ->
        if (salaryConfig.attendanceBonus > 0L || line.finalAmount > 0L || line.isOverridden) {
          val label =
            if (payslip.lostAttendanceBonus && !line.isOverridden) "Chuyên cần (bị trừ)"
            else "Chuyên cần"
          add(
            PayslipTableMoneyRow(
              label = label,
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.attendanceBonus,
            )
          )
        }
      }
    }

    val totalSalaryBase = salaryRows.sumOf { it.amount }
    val fullTotalSalaryBase = salaryRows.sumOf { it.fullAmount ?: 0L }

    // Section 2: KHOẢN KHÁC (OT rates, night allowance, meal allowances, other earnings)
    val otherRows = buildList {
      val otSpecs =
        listOf(
          Triple("ot_weekday_day", "Tăng ca", salaryConfig.otWeekdayDayRate),
          Triple("ot_sunday_day", "Tăng ca CN", salaryConfig.otSundayDayRate),
          Triple("ot_weekday_night", "Tăng ca đêm", salaryConfig.otWeekdayNightRate),
          Triple("ot_night_200", "Tăng ca đêm (không làm ngày)", 2.0),
          Triple("ot_sunday_night", "Tăng ca CN đêm", salaryConfig.otSundayNightRate),
          Triple("ot_holiday_day", "Tăng ca lễ", salaryConfig.otHolidayDayRate),
          Triple("ot_holiday_night", "Tăng ca lễ đêm", salaryConfig.otHolidayNightRate),
        )
      for ((id, prefix, rate) in otSpecs) {
        val line = lineById[id] ?: continue
        if (line.finalAmount > 0L || line.computedQuantity > 0.0 || line.isOverridden) {
          val rateLabel = formatRateMultiplier(rate)
          val hrs =
            if (line.computedQuantity > 0.0) " (${Formatters.formatHoursAlways(line.computedQuantity)}h)"
            else ""
          add(
            PayslipTableMoneyRow(
              label = "$prefix x $rateLabel$hrs",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = null,
            )
          )
        }
      }

      lineById["night_allowance"]?.let { line ->
        if (line.finalAmount > 0L || line.computedQuantity > 0.0 || line.isOverridden) {
          val pct = (salaryConfig.nightAllowanceRate * 100).roundToLong()
          val hrs =
            if (line.computedQuantity > 0.0) " (${Formatters.formatHoursAlways(line.computedQuantity)}h)"
            else ""
          add(
            PayslipTableMoneyRow(
              label = "Phụ cấp ca đêm $pct%$hrs",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = null,
            )
          )
        }
      }

      lineById["meal_allowance"]?.let { line ->
        if (salaryConfig.mealAllowance > 0L || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Tiền cơm cố định",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.mealAllowance,
            )
          )
        }
      }

      lineById["lunch_meal_allowance"]?.let { line ->
        if (salaryConfig.lunchMealPerDay > 0L || line.finalAmount > 0L || line.isOverridden) {
          val days =
            if (line.computedQuantity > 0.0) " (${Formatters.formatHoursAlways(line.computedQuantity)} ngày)"
            else ""
          add(
            PayslipTableMoneyRow(
              label = "Tiền cơm trưa$days",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.lunchMealPerDay * standardDays,
            )
          )
        }
      }

      lineById["ot_meal_allowance"]?.let { line ->
        if (salaryConfig.overtimeMealPerDay > 0L || line.finalAmount > 0L || line.isOverridden) {
          val days =
            if (line.computedQuantity > 0.0) " (${Formatters.formatHoursAlways(line.computedQuantity)} ngày)"
            else ""
          add(
            PayslipTableMoneyRow(
              label = "Tiền cơm tăng ca$days",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = null,
            )
          )
        }
      }

      lineById["other_earnings"]?.let { line ->
        if (line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Tiền thưởng / Bù khác",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = null,
            )
          )
        }
      }
    }

    // Reconcile gross income strictly from PayslipResult so no rounding drift ever happens
    val totalOther = otherRows.sumOf { it.amount }
    val reconciledGross = if (totalSalaryBase + totalOther == payslip.grossIncome) payslip.grossIncome else totalSalaryBase + totalOther

    val fullSocialIns = (salaryConfig.baseSalary * salaryConfig.socialInsuranceRate).roundToLong()
    val fullBackpayRate =
      if (salaryConfig.healthInsuranceBackpayEnabled) {
        if (salaryConfig.healthInsuranceBackpayRate > 0.0) salaryConfig.healthInsuranceBackpayRate else 0.045
      } else {
        0.0
      }
    val fullBackpay = (salaryConfig.baseSalary * fullBackpayRate).roundToLong()

    // Section 3: Deductions
    val deductionRows = buildList {
      lineById["social_insurance"]?.let { line ->
        if (salaryConfig.socialInsuranceRate > 0.0 || line.finalAmount > 0L || line.isOverridden) {
          val pct = Formatters.formatHoursAlways(salaryConfig.socialInsuranceRate * 100)
          add(
            PayslipTableMoneyRow(
              label = "Trừ BHXH, YT, TN ($pct%)",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = fullSocialIns,
            )
          )
        }
      }

      lineById["health_backpay"]?.let { line ->
        if (salaryConfig.healthInsuranceBackpayEnabled || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Truy thu BHYT (4,5%)",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = fullBackpay,
            )
          )
        }
      }

      lineById["union_fee"]?.let { line ->
        if (salaryConfig.unionFee > 0L || line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Công đoàn",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = salaryConfig.unionFee,
            )
          )
        }
      }

      lineById["pit_tax"]?.let { line ->
        if (line.finalAmount > 0L || fullProjection.pitTaxAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Tổng thuế TNCN",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = fullProjection.pitTaxAmount,
            )
          )
        }
      }

      lineById["other_deduction"]?.let { line ->
        if (line.finalAmount > 0L || line.isOverridden) {
          add(
            PayslipTableMoneyRow(
              label = "Khấu trừ khác",
              amount = line.finalAmount,
              sourceLine = line,
              fullAmount = null,
            )
          )
        }
      }
    }

    return PayslipTableModel(
      standardWorkDays = standardDays,
      summaryRows = summaryRows,
      salaryRows = salaryRows,
      totalSalaryBase = totalSalaryBase,
      fullTotalSalaryBase = fullTotalSalaryBase,
      otherRows = otherRows,
      grossIncome = reconciledGross,
      fullGrossIncome = fullProjection.grossIncome,
      deductionRows = deductionRows,
      totalDeductions = payslip.totalDeductions,
      fullTotalDeductions = fullProjection.totalDeductions,
      netPay = payslip.netPay,
      fullNetPay = fullProjection.netPay,
      employerInsuranceAmount = payslip.employerInsuranceAmount,
    )
  }

  private fun formatRateMultiplier(rate: Double): String {
    val rounded = (rate * 10.0).roundToLong() / 10.0
    return if (rounded == rounded.toLong().toDouble()) {
      "${rounded.toLong()}.0"
    } else {
      "%.1f".format(java.util.Locale.US, rounded)
    }
  }
}
