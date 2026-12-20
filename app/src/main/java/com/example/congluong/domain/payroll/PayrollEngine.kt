package com.example.congluong.domain.payroll

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.LineOverride
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.PayslipGroup
import com.example.congluong.domain.model.PayslipLineItem
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.model.StandardWorkDaysMode
import kotlin.math.min
import kotlin.math.roundToLong

data class FullMonthProjection(
  val standardWorkDays: Int,
  val grossIncome: Long,
  val pitTaxAmount: Long = 0L,
  val totalDeductions: Long,
  val netPay: Long,
)

object PayrollEngine {
  fun calculateStandardWorkDays(monthKey: MonthKey, salaryConfig: SalaryConfig): Int {
    return when (salaryConfig.standardWorkDaysMode) {
      StandardWorkDaysMode.FIXED -> salaryConfig.fixedWorkDays.coerceIn(1, 31)
      StandardWorkDaysMode.CALENDAR_MINUS_SUNDAY -> {
        val total = DateKey.daysInMonth(monthKey.year, monthKey.month)
        (1..total).count { day -> !DateKey(monthKey.year, monthKey.month, day).isSunday() }.coerceAtLeast(1)
      }
    }
  }

  fun calculateFullMonthWithoutOvertime(
    monthKey: MonthKey,
    salaryConfig: SalaryConfig,
  ): FullMonthProjection {
    val standardDays = calculateStandardWorkDays(monthKey, salaryConfig)
    val effectiveBase =
      if (salaryConfig.probationEnabled) {
        LaborRights2026.calculateProbationSalary(salaryConfig.baseSalary, salaryConfig.probationRate)
      } else {
        salaryConfig.baseSalary
      }
    val lunchMealFull = salaryConfig.lunchMealPerDay * standardDays
    val customTotal = salaryConfig.customAllowances.sumOf { it.amount }
    val gross =
      effectiveBase +
        salaryConfig.skillAllowance +
        salaryConfig.mealAllowance +
        lunchMealFull +
        salaryConfig.transportAllowance +
        salaryConfig.otherAllowance +
        customTotal +
        salaryConfig.attendanceBonus

    val social = (salaryConfig.baseSalary * salaryConfig.socialInsuranceRate).roundToLong()
    val backpayRate =
      if (salaryConfig.healthInsuranceBackpayEnabled) {
        if (salaryConfig.healthInsuranceBackpayRate > 0.0) salaryConfig.healthInsuranceBackpayRate else 0.045
      } else {
        0.0
      }
    val backpay = (salaryConfig.baseSalary * backpayRate).roundToLong()
    val union = salaryConfig.unionFee

    val exemptMeal = min(salaryConfig.mealAllowance + lunchMealFull, 730_000L)
    val exemptCustom = salaryConfig.customAllowances.filter { !it.taxable }.sumOf { it.amount }
    val taxableGross = (gross - exemptMeal - exemptCustom).coerceAtLeast(0L)
    val pitTax =
      if (salaryConfig.applyPit2026) {
        TaxCalculator.calculatePit2026(
          taxableGrossIncome = taxableGross,
          insuranceDeductions = social + backpay,
          dependentsCount = salaryConfig.dependentsCount,
        ).taxAmount
      } else {
        0L
      }
    val deductions = social + backpay + union + pitTax
    return FullMonthProjection(
      standardWorkDays = standardDays,
      grossIncome = gross,
      pitTaxAmount = pitTax,
      totalDeductions = deductions,
      netPay = gross - deductions,
    )
  }

  fun calculatePayslip(
    monthKey: MonthKey,
    generalConfig: GeneralConfig,
    salaryConfig: SalaryConfig,
    attendanceMap: Map<String, DayRecord>,
    monthlyOverride: MonthlyPayrollOverride?,
  ): PayslipResult {
    val cycleDates = Formatters.getDatesForCycle(monthKey, generalConfig.cycleStartDay)
    val standardDays = calculateStandardWorkDays(monthKey, salaryConfig)
    val hoursPerDay = salaryConfig.hoursPerDay.coerceAtLeast(1.0)
    val effectiveBase =
      if (salaryConfig.probationEnabled) {
        LaborRights2026.calculateProbationSalary(salaryConfig.baseSalary, salaryConfig.probationRate)
      } else {
        salaryConfig.baseSalary
      }
    val dailyRate = effectiveBase.toDouble() / standardDays
    val hourlyRate = dailyRate / hoursPerDay
    val customOtAllowancesTotal =
      salaryConfig.customAllowances.filter { it.includeInOvertimeBase }.sumOf { it.amount }
    val otHourlyRate =
      (effectiveBase + salaryConfig.skillAllowance + customOtAllowancesTotal).toDouble() /
        standardDays /
        hoursPerDay

    var dayWorkUnits = 0.0
    var nightWorkUnits = 0.0
    var workedAttendanceDays = 0.0
    var qualifiedOtMealDays = 0
    var paidLeaveDays = 0.0
    var dayOtHours = 0.0
    var nightOtHours = 0.0
    var daySundayHours = 0.0
    var nightSundayHours = 0.0
    var dayHolidayHours = 0.0
    var nightHolidayHours = 0.0
    var penaltyLeaveCount = 0

    val otMealMinHours = salaryConfig.overtimeMealMinHours.coerceAtLeast(0.0)

    for (date in cycleDates) {
      val rec = attendanceMap[date.toIsoString()] ?: continue
      val leave = LeaveCode.fromCode(rec.leaveCode)
      if (leave != null) {
        if (leave.isPaid) {
          paidLeaveDays += if (rec.workUnits > 0.0) rec.workUnits else 1.0
        }
        if (leave.affectsAttendanceBonus) {
          penaltyLeaveCount++
        }
      } else {
        if (rec.shift == ShiftType.NIGHT) {
          nightWorkUnits += rec.workUnits
        } else {
          dayWorkUnits += rec.workUnits
        }
        if (rec.workUnits > 0.0) {
          workedAttendanceDays += rec.workUnits
        } else if (rec.sundayHours >= 4.0 || rec.holidayHours >= 4.0) {
          workedAttendanceDays += 1.0
        }
      }

      if (rec.shift == ShiftType.NIGHT) {
        nightOtHours += rec.otHours
        nightSundayHours += rec.sundayHours
        nightHolidayHours += rec.holidayHours
      } else {
        dayOtHours += rec.otHours
        daySundayHours += rec.sundayHours
        dayHolidayHours += rec.holidayHours
      }

      val dailyOtHoursForMeal =
        rec.otHours +
          (rec.sundayHours - hoursPerDay).coerceAtLeast(0.0) +
          (rec.holidayHours - hoursPerDay).coerceAtLeast(0.0)
      val qualifiesOtMeal =
        if (salaryConfig.overtimeMealStrictGreater) {
          dailyOtHoursForMeal > otMealMinHours
        } else {
          dailyOtHoursForMeal >= otMealMinHours && dailyOtHoursForMeal > 0.0
        }
      if (qualifiesOtMeal) {
        qualifiedOtMealDays++
      }
    }

    val totalPaidUnits = dayWorkUnits + nightWorkUnits + paidLeaveDays
    val overrides = monthlyOverride?.overrides ?: emptyMap()

    fun lineOverride(id: String): LineOverride = overrides[id] ?: LineOverride()

    val workRatio = if (totalPaidUnits > 0.0) min(1.0, totalPaidUnits / standardDays) else 0.0

    // --- GROUP 1: BASE & ALLOWANCES ---
    val ovBase = lineOverride("base_work")
    val computedBasePay = ((totalPaidUnits + (ovBase.extraHours / hoursPerDay)) * dailyRate).roundToLong()

    val ovSkill = lineOverride("skill_allowance")
    val computedSkill = (salaryConfig.skillAllowance * workRatio).roundToLong()

    val ovMeal = lineOverride("meal_allowance")
    val computedMeal = (salaryConfig.mealAllowance * workRatio).roundToLong()

    val ovLunchMeal = lineOverride("lunch_meal_allowance")
    val computedLunchMeal = (workedAttendanceDays * salaryConfig.lunchMealPerDay).roundToLong()

    val ovOtMeal = lineOverride("ot_meal_allowance")
    val computedOtMeal = qualifiedOtMealDays * salaryConfig.overtimeMealPerDay

    val otMealOpLabel = if (salaryConfig.overtimeMealStrictGreater) ">" else "≥"
    val otMealThresholdLabel = Formatters.formatHoursAlways(otMealMinHours)

    val ovTransport = lineOverride("transport_allowance")
    val computedTransport = (salaryConfig.transportAllowance * workRatio).roundToLong()

    val ovOtherAllow = lineOverride("other_allowance")
    val computedOtherAllow = (salaryConfig.otherAllowance * workRatio).roundToLong()

    val customAllowanceLines =
      salaryConfig.customAllowances.map { item ->
        val lineId = "custom_allowance_${item.id}"
        val ovCustom = lineOverride(lineId)
        val computedCustom =
          if (item.prorateByWork) {
            (item.amount * workRatio).roundToLong()
          } else if (totalPaidUnits > 0.0) {
            item.amount
          } else {
            0L
          }
        val subtitleParts = buildList {
          add(item.category.label)
          add(if (item.prorateByWork) "Theo công" else "Cố định")
          if (!item.taxable) add("Miễn thuế")
          if (item.includeInOvertimeBase) add("Cộng OT")
        }
        PayslipLineItem(
          id = lineId,
          group = PayslipGroup.BASE_AND_ALLOWANCE,
          title = item.name,
          subtitle = subtitleParts.joinToString(" · "),
          computedQuantity =
            if (item.prorateByWork) workRatio * 100
            else if (totalPaidUnits > 0.0) 100.0
            else 0.0,
          quantityUnit = "%",
          computedAmount = computedCustom,
          extraHours = ovCustom.extraHours,
          customAmount = ovCustom.customAmount,
        )
      }

    val includeLegacyOtherAllowance =
      salaryConfig.customAllowances.isEmpty() ||
        salaryConfig.otherAllowance > 0L ||
        overrides.containsKey("other_allowance")

    val baseLines =
      buildList {
        add(
          PayslipLineItem(
            id = "base_work",
            group = PayslipGroup.BASE_AND_ALLOWANCE,
            title =
              if (salaryConfig.probationEnabled) {
                "Lương ngày công (Thử việc ${(salaryConfig.probationRate.coerceIn(0.85, 1.0) * 100).roundToLong()}%)"
              } else {
                "Lương ngày công & Phép hưởng lương"
              },
            subtitle =
              "Công chuẩn $standardDays ngày (${Formatters.formatNumber(dailyRate.roundToLong())} ₫/ngày)",
            computedQuantity = totalPaidUnits,
            quantityUnit = "công",
            computedAmount = computedBasePay,
            extraHours = ovBase.extraHours,
            customAmount = ovBase.customAmount,
            supportsExtraHours = true,
          )
        )
        add(
          PayslipLineItem(
            id = "skill_allowance",
            group = PayslipGroup.BASE_AND_ALLOWANCE,
            title = "Phụ cấp tay nghề",
            subtitle =
              if (salaryConfig.skillAllowance > 0L) {
                "Tính vào đơn giá OT (${Formatters.formatNumber(otHourlyRate.roundToLong())} ₫/h)"
              } else {
                "Tỷ lệ theo công thực tế · Cộng tính tăng ca"
              },
            computedQuantity = workRatio * 100,
            quantityUnit = "%",
            computedAmount = computedSkill,
            extraHours = ovSkill.extraHours,
            customAmount = ovSkill.customAmount,
          )
        )
        add(
          PayslipLineItem(
            id = "meal_allowance",
            group = PayslipGroup.BASE_AND_ALLOWANCE,
            title = "Phụ cấp ăn ca",
            subtitle = "Tỷ lệ theo công thực tế",
            computedQuantity = workRatio * 100,
            quantityUnit = "%",
            computedAmount = computedMeal,
            extraHours = ovMeal.extraHours,
            customAmount = ovMeal.customAmount,
          )
        )
        add(
          PayslipLineItem(
            id = "lunch_meal_allowance",
            group = PayslipGroup.BASE_AND_ALLOWANCE,
            title = "Tiền cơm trưa (theo ngày đi làm)",
            subtitle =
              if (salaryConfig.lunchMealPerDay > 0L) {
                "${Formatters.formatHoursAlways(workedAttendanceDays)} ngày × ${Formatters.formatVnd(salaryConfig.lunchMealPerDay)}/ngày"
              } else {
                "Chưa đặt mức/ngày · Cấu hình trong Cài đặt"
              },
            computedQuantity = workedAttendanceDays,
            quantityUnit = "ngày",
            computedAmount = computedLunchMeal,
            extraHours = ovLunchMeal.extraHours,
            customAmount = ovLunchMeal.customAmount,
          )
        )
        add(
          PayslipLineItem(
            id = "ot_meal_allowance",
            group = PayslipGroup.BASE_AND_ALLOWANCE,
            title = "Tiền cơm tăng ca",
            subtitle =
              if (salaryConfig.overtimeMealPerDay > 0L) {
                "$qualifiedOtMealDays ngày (OT $otMealOpLabel ${otMealThresholdLabel}h) × ${Formatters.formatVnd(salaryConfig.overtimeMealPerDay)}"
              } else {
                "Tính khi tăng ca $otMealOpLabel ${otMealThresholdLabel}h/ngày"
              },
            computedQuantity = qualifiedOtMealDays.toDouble(),
            quantityUnit = "ngày",
            computedAmount = computedOtMeal,
            extraHours = ovOtMeal.extraHours,
            customAmount = ovOtMeal.customAmount,
          )
        )
        add(
          PayslipLineItem(
            id = "transport_allowance",
            group = PayslipGroup.BASE_AND_ALLOWANCE,
            title = "Phụ cấp đi lại / Nhà ở",
            subtitle = "Tỷ lệ theo công thực tế",
            computedQuantity = workRatio * 100,
            quantityUnit = "%",
            computedAmount = computedTransport,
            extraHours = ovTransport.extraHours,
            customAmount = ovTransport.customAmount,
          )
        )
        if (includeLegacyOtherAllowance) {
          add(
            PayslipLineItem(
              id = "other_allowance",
              group = PayslipGroup.BASE_AND_ALLOWANCE,
              title = "Phụ cấp khác",
              subtitle = "Chức vụ / Kỹ thuật / Độc hại",
              computedQuantity = workRatio * 100,
              quantityUnit = "%",
              computedAmount = computedOtherAllow,
              extraHours = ovOtherAllow.extraHours,
              customAmount = ovOtherAllow.customAmount,
            )
          )
        }
        addAll(customAllowanceLines)
      }

    // --- GROUP 2: OVERTIME & NIGHT (8 RATE LEVELS) ---
    val ovNightAllow = lineOverride("night_allowance")
    val nightRegularHours = (nightWorkUnits * hoursPerDay) + ovNightAllow.extraHours
    val computedNightAllow = (nightRegularHours * otHourlyRate * salaryConfig.nightAllowanceRate).roundToLong()

    val ovOtWeekdayDay = lineOverride("ot_weekday_day")
    val qtyOtWeekdayDay = dayOtHours + ovOtWeekdayDay.extraHours
    val computedOtWeekdayDay = (qtyOtWeekdayDay * otHourlyRate * salaryConfig.otWeekdayDayRate).roundToLong()

    val ovOtWeekdayNight = lineOverride("ot_weekday_night")
    val qtyOtWeekdayNight = nightOtHours + ovOtWeekdayNight.extraHours
    val computedOtWeekdayNight = (qtyOtWeekdayNight * otHourlyRate * salaryConfig.otWeekdayNightRate).roundToLong()

    val ovOtSundayDay = lineOverride("ot_sunday_day")
    val qtyOtSundayDay = daySundayHours + ovOtSundayDay.extraHours
    val computedOtSundayDay = (qtyOtSundayDay * otHourlyRate * salaryConfig.otSundayDayRate).roundToLong()

    val ovOtSundayNight = lineOverride("ot_sunday_night")
    val qtyOtSundayNight = nightSundayHours + ovOtSundayNight.extraHours
    val computedOtSundayNight = (qtyOtSundayNight * otHourlyRate * salaryConfig.otSundayNightRate).roundToLong()

    val ovOtHolidayDay = lineOverride("ot_holiday_day")
    val qtyOtHolidayDay = dayHolidayHours + ovOtHolidayDay.extraHours
    val computedOtHolidayDay = (qtyOtHolidayDay * otHourlyRate * salaryConfig.otHolidayDayRate).roundToLong()

    val ovOtHolidayNight = lineOverride("ot_holiday_night")
    val qtyOtHolidayNight = nightHolidayHours + ovOtHolidayNight.extraHours
    val computedOtHolidayNight = (qtyOtHolidayNight * otHourlyRate * salaryConfig.otHolidayNightRate).roundToLong()

    val ovOtNightNoOt = lineOverride("ot_night_200")
    val qtyOtNight200 = ovOtNightNoOt.extraHours
    val computedOtNight200 = (qtyOtNight200 * otHourlyRate * 2.00).roundToLong()

    val otLines =
      listOf(
        PayslipLineItem(
          id = "night_allowance",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Phụ cấp ca đêm (${(salaryConfig.nightAllowanceRate * 100).roundToLong()}%)",
          subtitle = "Công ca đêm quy đổi giờ (${Formatters.formatHoursAlways(nightRegularHours)}h)",
          computedQuantity = nightRegularHours,
          quantityUnit = "giờ",
          computedAmount = computedNightAllow,
          extraHours = ovNightAllow.extraHours,
          customAmount = ovNightAllow.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_weekday_day",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Tăng ca ngày thường - Ngày (${(salaryConfig.otWeekdayDayRate * 100).roundToLong()}%)",
          subtitle = "Đơn giá ${(salaryConfig.otWeekdayDayRate * 100).roundToLong()}%",
          computedQuantity = qtyOtWeekdayDay,
          quantityUnit = "giờ",
          computedAmount = computedOtWeekdayDay,
          extraHours = ovOtWeekdayDay.extraHours,
          customAmount = ovOtWeekdayDay.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_weekday_night",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Tăng ca ngày thường - Đêm (${(salaryConfig.otWeekdayNightRate * 100).roundToLong()}%)",
          subtitle = "Đơn giá ${(salaryConfig.otWeekdayNightRate * 100).roundToLong()}%",
          computedQuantity = qtyOtWeekdayNight,
          quantityUnit = "giờ",
          computedAmount = computedOtWeekdayNight,
          extraHours = ovOtWeekdayNight.extraHours,
          customAmount = ovOtWeekdayNight.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_night_200",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Tăng ca đêm không làm ngày (200%)",
          subtitle = "Bổ sung giờ ca đêm đặc thù (200%)",
          computedQuantity = qtyOtNight200,
          quantityUnit = "giờ",
          computedAmount = computedOtNight200,
          extraHours = ovOtNightNoOt.extraHours,
          customAmount = ovOtNightNoOt.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_sunday_day",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Làm Chủ nhật - Ngày (${(salaryConfig.otSundayDayRate * 100).roundToLong()}%)",
          subtitle = "Đơn giá ${(salaryConfig.otSundayDayRate * 100).roundToLong()}%",
          computedQuantity = qtyOtSundayDay,
          quantityUnit = "giờ",
          computedAmount = computedOtSundayDay,
          extraHours = ovOtSundayDay.extraHours,
          customAmount = ovOtSundayDay.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_sunday_night",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Làm Chủ nhật - Đêm (${(salaryConfig.otSundayNightRate * 100).roundToLong()}%)",
          subtitle = "Đơn giá ${(salaryConfig.otSundayNightRate * 100).roundToLong()}%",
          computedQuantity = qtyOtSundayNight,
          quantityUnit = "giờ",
          computedAmount = computedOtSundayNight,
          extraHours = ovOtSundayNight.extraHours,
          customAmount = ovOtSundayNight.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_holiday_day",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Làm Ngày lễ - Ngày (${(salaryConfig.otHolidayDayRate * 100).roundToLong()}%)",
          subtitle = "Đơn giá ${(salaryConfig.otHolidayDayRate * 100).roundToLong()}%",
          computedQuantity = qtyOtHolidayDay,
          quantityUnit = "giờ",
          computedAmount = computedOtHolidayDay,
          extraHours = ovOtHolidayDay.extraHours,
          customAmount = ovOtHolidayDay.customAmount,
          supportsExtraHours = true,
        ),
        PayslipLineItem(
          id = "ot_holiday_night",
          group = PayslipGroup.OVERTIME_AND_NIGHT,
          title = "Làm Ngày lễ - Đêm (${(salaryConfig.otHolidayNightRate * 100).roundToLong()}%)",
          subtitle = "Đơn giá ${(salaryConfig.otHolidayNightRate * 100).roundToLong()}%",
          computedQuantity = qtyOtHolidayNight,
          quantityUnit = "giờ",
          computedAmount = computedOtHolidayNight,
          extraHours = ovOtHolidayNight.extraHours,
          customAmount = ovOtHolidayNight.customAmount,
          supportsExtraHours = true,
        ),
      )

    // --- GROUP 3: OTHER EARNINGS ---
    val lostAttendanceBonus = penaltyLeaveCount > 0
    val ovAttBonus = lineOverride("attendance_bonus")
    val computedAttBonus =
      if (totalPaidUnits > 0.0 && !lostAttendanceBonus) salaryConfig.attendanceBonus else 0L

    val ovOtherEarn = lineOverride("other_earnings")

    val otherLines =
      listOf(
        PayslipLineItem(
          id = "attendance_bonus",
          group = PayslipGroup.OTHER_EARNINGS,
          title = "Thưởng chuyên cần",
          subtitle =
            if (lostAttendanceBonus) {
              "Mất chuyên cần ($penaltyLeaveCount ngày VR/PB/KP)"
            } else if (totalPaidUnits > 0.0) {
              "Đủ điều kiện chuyên cần"
            } else {
              "Chưa có dữ liệu công"
            },
          computedQuantity = if (lostAttendanceBonus || totalPaidUnits == 0.0) 0.0 else 1.0,
          quantityUnit = "kỳ",
          computedAmount = computedAttBonus,
          extraHours = ovAttBonus.extraHours,
          customAmount = ovAttBonus.customAmount,
        ),
        PayslipLineItem(
          id = "other_earnings",
          group = PayslipGroup.OTHER_EARNINGS,
          title = "Thưởng / Khoản cộng khác",
          subtitle = "Thưởng năng suất, lễ, hỗ trợ thêm",
          computedQuantity = 0.0,
          quantityUnit = "khoản",
          computedAmount = 0L,
          extraHours = ovOtherEarn.extraHours,
          customAmount = ovOtherEarn.customAmount,
        ),
      )

    val totalBaseAndAllowance = baseLines.sumOf { it.finalAmount }
    val totalOvertimeAndNight = otLines.sumOf { it.finalAmount }
    val totalOtherEarnings = otherLines.sumOf { it.finalAmount }
    val grossIncome = totalBaseAndAllowance + totalOvertimeAndNight + totalOtherEarnings

    // --- GROUP 4: DEDUCTIONS & TAX ---
    val hasActivity = totalPaidUnits > 0.0 || grossIncome > 0L

    val ovSocial = lineOverride("social_insurance")
    val computedSocial =
      if (hasActivity) (salaryConfig.baseSalary * salaryConfig.socialInsuranceRate).roundToLong() else 0L
    val socialLine =
      PayslipLineItem(
        id = "social_insurance",
        group = PayslipGroup.DEDUCTIONS,
        title = "BHXH, BHYT, BHTN (${Formatters.formatHoursAlways(salaryConfig.socialInsuranceRate * 100)}%)",
        subtitle = "Trên lương cơ bản ${Formatters.formatVnd(salaryConfig.baseSalary)}",
        computedQuantity = salaryConfig.socialInsuranceRate * 100,
        quantityUnit = "%",
        computedAmount = computedSocial,
        extraHours = ovSocial.extraHours,
        customAmount = ovSocial.customAmount,
        isDeduction = true,
      )

    val ovBackpay = lineOverride("health_backpay")
    val backpayRate =
      if (salaryConfig.healthInsuranceBackpayEnabled) {
        if (salaryConfig.healthInsuranceBackpayRate > 0.0) salaryConfig.healthInsuranceBackpayRate else 0.045
      } else {
        0.0
      }
    val computedBackpay = if (hasActivity) (salaryConfig.baseSalary * backpayRate).roundToLong() else 0L
    val backpayLine =
      PayslipLineItem(
        id = "health_backpay",
        group = PayslipGroup.DEDUCTIONS,
        title = "Truy thu BHYT (4,5%)",
        subtitle = if (salaryConfig.healthInsuranceBackpayEnabled) "Đang bật truy thu 4,5%" else "Không áp dụng (bấm để nhập riêng)",
        computedQuantity = backpayRate * 100,
        quantityUnit = "%",
        computedAmount = computedBackpay,
        extraHours = ovBackpay.extraHours,
        customAmount = ovBackpay.customAmount,
        isDeduction = true,
      )

    val ovUnion = lineOverride("union_fee")
    val computedUnion = if (hasActivity) salaryConfig.unionFee else 0L
    val unionLine =
      PayslipLineItem(
        id = "union_fee",
        group = PayslipGroup.DEDUCTIONS,
        title = "Đoàn phí Công đoàn",
        subtitle = "Mức đóng cố định hàng tháng",
        computedQuantity = 1.0,
        quantityUnit = "kỳ",
        computedAmount = computedUnion,
        extraHours = ovUnion.extraHours,
        customAmount = ovUnion.customAmount,
        isDeduction = true,
      )

    // Tax-exempt calculation:
    // 1. Meal allowances up to 730,000 VND
    val mealFinal = baseLines.first { it.id == "meal_allowance" }.finalAmount
    val lunchMealFinal = baseLines.first { it.id == "lunch_meal_allowance" }.finalAmount
    val otMealFinal = baseLines.first { it.id == "ot_meal_allowance" }.finalAmount
    val exemptMeal = min(mealFinal + lunchMealFinal + otMealFinal, 730_000L)
    // 2. Night shift allowance (+30%) is 100% exempt
    val nightAllowFinal = otLines.first { it.id == "night_allowance" }.finalAmount
    // 3. OT differential above 100% base rate is exempt
    val otRateMap =
      mapOf(
        "ot_weekday_day" to salaryConfig.otWeekdayDayRate,
        "ot_weekday_night" to salaryConfig.otWeekdayNightRate,
        "ot_night_200" to 2.00,
        "ot_sunday_day" to salaryConfig.otSundayDayRate,
        "ot_sunday_night" to salaryConfig.otSundayNightRate,
        "ot_holiday_day" to salaryConfig.otHolidayDayRate,
        "ot_holiday_night" to salaryConfig.otHolidayNightRate,
      )
    val exemptOtDiff =
      otLines.sumOf { line ->
        val rate = otRateMap[line.id]
        if (rate != null && rate > 1.0 && line.finalAmount > 0L) {
          val basePart = (line.finalAmount / rate).roundToLong()
          (line.finalAmount - basePart).coerceAtLeast(0L)
        } else {
          0L
        }
      }

    val exemptCustomAllowances =
      salaryConfig.customAllowances
        .filter { !it.taxable }
        .sumOf { item ->
          baseLines.firstOrNull { it.id == "custom_allowance_${item.id}" }?.finalAmount ?: 0L
        }

    val taxExemptIncome = exemptMeal + nightAllowFinal + exemptOtDiff + exemptCustomAllowances
    val taxableGross = (grossIncome - taxExemptIncome).coerceAtLeast(0L)
    val insuranceForTax = socialLine.finalAmount + backpayLine.finalAmount
    val pitBreakdown =
      if (salaryConfig.applyPit2026 && hasActivity) {
        TaxCalculator.calculatePit2026(
          taxableGrossIncome = taxableGross,
          insuranceDeductions = insuranceForTax,
          dependentsCount = salaryConfig.dependentsCount,
        )
      } else {
        TaxCalculator.PitBreakdown(0L, 0L, 0L, 0L)
      }

    val ovPit = lineOverride("pit_tax")
    val pitLine =
      PayslipLineItem(
        id = "pit_tax",
        group = PayslipGroup.DEDUCTIONS,
        title = "Thuế TNCN (Biểu 5 bậc 2026)",
        subtitle =
          if (!salaryConfig.applyPit2026) {
            "Đang tắt tính thuế TNCN"
          } else if (pitBreakdown.taxableIncome <= 0L) {
            "Chưa đến mức chịu thuế (Miễn OT: ${Formatters.formatVnd(exemptOtDiff + nightAllowFinal)})"
          } else {
            "TN tính thuế ${Formatters.formatVnd(pitBreakdown.taxableIncome)} (${salaryConfig.dependentsCount} NPT)"
          },
        computedQuantity = if (pitBreakdown.taxableIncome > 0L) 1.0 else 0.0,
        quantityUnit = "kỳ",
        computedAmount = pitBreakdown.taxAmount,
        extraHours = ovPit.extraHours,
        customAmount = ovPit.customAmount,
        isDeduction = true,
      )

    val ovOtherDed = lineOverride("other_deduction")
    val otherDedLine =
      PayslipLineItem(
        id = "other_deduction",
        group = PayslipGroup.DEDUCTIONS,
        title = "Tạm ứng / Khấu trừ khác",
        subtitle = "Tiền ứng trước, đồng phục, phạt...",
        computedQuantity = 0.0,
        quantityUnit = "khoản",
        computedAmount = 0L,
        extraHours = ovOtherDed.extraHours,
        customAmount = ovOtherDed.customAmount,
        isDeduction = true,
      )

    val deductionLines = listOf(socialLine, backpayLine, unionLine, pitLine, otherDedLine)
    val totalDeductions = deductionLines.sumOf { it.finalAmount }
    val netPay = grossIncome - totalDeductions
    val employerInsuranceAmount =
      if (hasActivity) {
        (salaryConfig.baseSalary * salaryConfig.employerInsuranceRate.coerceAtLeast(0.0)).roundToLong()
      } else {
        0L
      }

    return PayslipResult(
      monthKey = monthKey,
      standardWorkDays = standardDays,
      hourlyRate = hourlyRate,
      otHourlyRate = otHourlyRate,
      dailyRate = dailyRate,
      lines = baseLines + otLines + otherLines + deductionLines,
      totalBaseAndAllowance = totalBaseAndAllowance,
      totalOvertimeAndNight = totalOvertimeAndNight,
      totalOtherEarnings = totalOtherEarnings,
      grossIncome = grossIncome,
      taxExemptIncome = taxExemptIncome,
      taxableIncome = pitBreakdown.taxableIncome,
      totalDeductions = totalDeductions,
      netPay = netPay,
      pitTaxAmount = pitLine.finalAmount,
      lostAttendanceBonus = lostAttendanceBonus,
      employerInsuranceAmount = employerInsuranceAmount,
      isProbationActive = salaryConfig.probationEnabled,
      effectiveBaseSalary = effectiveBase,
    )
  }
}
