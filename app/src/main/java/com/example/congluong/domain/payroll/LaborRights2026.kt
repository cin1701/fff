package com.example.congluong.domain.payroll

import kotlin.math.floor
import kotlin.math.roundToLong

enum class LaborRightCategory(val title: String) {
  SALARY_TIME("Lương & Thời gian làm việc"),
  LEAVE_HOLIDAY("Nghỉ phép & Lễ, Tết"),
  INSURANCE_MATERNITY("Bảo hiểm & Thai sản"),
  TERMINATION_BENEFITS("Nghỉ việc & Trợ cấp"),
}

data class LaborRightSummaryItem(
  val id: String,
  val category: LaborRightCategory,
  val title: String,
  val highlightValue: String,
  val detailNote: String,
)

data class InsuranceBreakdown(
  val employeeAmount: Long,
  val employerAmount: Long,
  val totalAmount: Long,
)

data class UnemploymentBenefitResult(
  val eligible: Boolean,
  val monthlyBenefit: Long,
  val eligibleMonths: Int,
  val totalEstimatedBenefit: Long,
)

data class MaternityBenefitResult(
  val femaleLeaveMonths: Int,
  val monthlyBenefit: Long,
  val lumpSumAllowance: Long,
  val totalFemaleBenefit: Long,
  val maleLeaveDaysRange: String,
)

object LaborRights2026 {
  const val MIN_PROBATION_RATE = 0.85
  const val MAX_NORMAL_HOURS_PER_DAY = 8.0
  const val MAX_NORMAL_HOURS_PER_WEEK = 48.0
  const val MONTHLY_OT_CAP_HOURS = 40.0
  const val ANNUAL_OT_CAP_STANDARD = 200
  const val ANNUAL_OT_CAP_SPECIAL = 300
  const val STATUTORY_HOLIDAY_DAYS = 11
  const val EMPLOYEE_INSURANCE_RATE = 0.105
  const val EMPLOYER_INSURANCE_RATE = 0.215
  const val DEFAULT_REFERENCE_LEVEL = 2_340_000L

  val summaryItems: List<LaborRightSummaryItem> =
    listOf(
      // 1. Salary & working time
      LaborRightSummaryItem(
        id = "probation_salary",
        category = LaborRightCategory.SALARY_TIME,
        title = "Lương thử việc",
        highlightValue = "Ít nhất 85% lương chính thức",
        detailNote = "Có thể bật chế độ thử việc trong Cài đặt → Mức lương & Phụ cấp.",
      ),
      LaborRightSummaryItem(
        id = "probation_duration",
        category = LaborRightCategory.SALARY_TIME,
        title = "Thời gian thử việc tối đa",
        highlightValue = "180 / 60 / 30 / 6 ngày",
        detailNote = "Quản lý DN (180) · Cao đẳng trở lên (60) · Trung cấp/CNKT (30) · Khác (6).",
      ),
      LaborRightSummaryItem(
        id = "overtime_pay",
        category = LaborRightCategory.SALARY_TIME,
        title = "Lương làm thêm (OT)",
        highlightValue = "150% / 200% / 300%",
        detailNote = "Ngày thường 150% · Ngày nghỉ hàng tuần 200% · Lễ, Tết 300% (chưa gồm lương lễ).",
      ),
      LaborRightSummaryItem(
        id = "night_work",
        category = LaborRightCategory.SALARY_TIME,
        title = "Làm việc ban đêm",
        highlightValue = "Thêm ≥ 30% (+20% nếu OT)",
        detailNote = "Từ 22:00 đến 06:00 sáng hôm sau. Đã tích hợp tự động cho Ca đêm trong app.",
      ),
      LaborRightSummaryItem(
        id = "max_hours",
        category = LaborRightCategory.SALARY_TIME,
        title = "Giờ làm việc tối đa",
        highlightValue = "8 giờ/ngày (48 giờ/tuần)",
        detailNote = "Nếu làm việc bình thường vượt 8h/ngày cần tách thành giờ làm thêm.",
      ),
      LaborRightSummaryItem(
        id = "ot_limit",
        category = LaborRightCategory.SALARY_TIME,
        title = "Giới hạn làm thêm",
        highlightValue = "40 giờ/tháng (200–300 giờ/năm)",
        detailNote = "Theo dõi trực tiếp trên màn hình Thống kê để tránh vượt trần luật định.",
      ),
      // 2. Leave & holidays
      LaborRightSummaryItem(
        id = "annual_leave",
        category = LaborRightCategory.LEAVE_HOLIDAY,
        title = "Nghỉ phép năm",
        highlightValue = "12 / 14 / 16 ngày (+1 ngày/5 năm)",
        detailNote = "Thường 12 · Nặng nhọc/dưới 18t 14 · Đặc biệt độc hại 16. Cứ 5 năm thâm niên +1 ngày.",
      ),
      LaborRightSummaryItem(
        id = "public_holidays",
        category = LaborRightCategory.LEAVE_HOLIDAY,
        title = "Nghỉ lễ, Tết",
        highlightValue = "11 ngày/năm hưởng nguyên lương",
        detailNote = "Bấm tra cứu ngày lễ trên Bảng công để xem đầy đủ lịch nghỉ & ngày nghỉ bù năm.",
      ),
      LaborRightSummaryItem(
        id = "paid_personal_leave",
        category = LaborRightCategory.LEAVE_HOLIDAY,
        title = "Nghỉ việc riêng hưởng lương",
        highlightValue = "3 ngày (kết hôn/tang) · 1 ngày (con kết hôn)",
        detailNote = "Dùng mã NK (kết hôn), NT (tang), NC (con kết hôn) khi chấm công — không trừ chuyên cần.",
      ),
      // 3. Insurance & maternity
      LaborRightSummaryItem(
        id = "social_insurance",
        category = LaborRightCategory.INSURANCE_MATERNITY,
        title = "Đóng BH, BHYT, BHTN",
        highlightValue = "NLĐ: 10,5% | Công ty: 21,5%",
        detailNote = "Tính trên mức lương đóng bảo hiểm (tổng quỹ 32%). Phiếu lương chỉ trừ 10,5% của bạn.",
      ),
      LaborRightSummaryItem(
        id = "maternity",
        category = LaborRightCategory.INSURANCE_MATERNITY,
        title = "Chế độ thai sản",
        highlightValue = "Nữ 6 tháng (+2× mức tham chiếu) · Nam 5–14 ngày",
        detailNote = "Lao động nữ hưởng 100% bình quân lương 6 tháng đóng BHXH × 6 tháng + trợ cấp một lần.",
      ),
      // 4. Termination & benefits
      LaborRightSummaryItem(
        id = "notice_period",
        category = LaborRightCategory.TERMINATION_BENEFITS,
        title = "Báo trước nghỉ việc",
        highlightValue = "45 / 30 / 3 ngày tùy loại HĐ",
        detailNote = "Không xác định thời hạn: 45 ngày · XĐTH 12–36 tháng: 30 ngày · Dưới 12 tháng: 3 ngày.",
      ),
      LaborRightSummaryItem(
        id = "settlement_deadline",
        category = LaborRightCategory.TERMINATION_BENEFITS,
        title = "Chốt sổ & trả lương",
        highlightValue = "Trong 14 ngày làm việc",
        detailNote = "Kể từ ngày chấm dứt HĐLĐ (đặc biệt có thể kéo dài nhưng không quá 30 ngày).",
      ),
      LaborRightSummaryItem(
        id = "severance",
        category = LaborRightCategory.TERMINATION_BENEFITS,
        title = "Trợ cấp thôi việc",
        highlightValue = "1/2 tháng lương / năm (không có BHTN)*",
        detailNote = "Tính trên bình quân lương 6 tháng liền kề × số năm làm việc chưa đóng BHTN.",
      ),
      LaborRightSummaryItem(
        id = "unemployment",
        category = LaborRightCategory.TERMINATION_BENEFITS,
        title = "Trợ cấp thất nghiệp",
        highlightValue = "60% lương bình quân (tối đa 12 tháng)",
        detailNote = "Đóng đủ 12–36 tháng được 3 tháng; thêm đủ mỗi 12 tháng được +1 tháng (tối đa 12 tháng).",
      ),
    )

  fun calculateProbationSalary(officialSalary: Long, rate: Double = MIN_PROBATION_RATE): Long {
    val safeRate = rate.coerceIn(MIN_PROBATION_RATE, 1.0)
    return (officialSalary.coerceAtLeast(0L) * safeRate).roundToLong()
  }

  fun calculateInsuranceBreakdown(
    insuredSalary: Long,
    employeeRate: Double = EMPLOYEE_INSURANCE_RATE,
    employerRate: Double = EMPLOYER_INSURANCE_RATE,
  ): InsuranceBreakdown {
    val base = insuredSalary.coerceAtLeast(0L)
    val emp = (base * employeeRate.coerceAtLeast(0.0)).roundToLong()
    val comp = (base * employerRate.coerceAtLeast(0.0)).roundToLong()
    return InsuranceBreakdown(
      employeeAmount = emp,
      employerAmount = comp,
      totalAmount = emp + comp,
    )
  }

  fun calculateAnnualLeaveQuota(baseDays: Int, seniorityYears: Int): Int {
    val safeBase = baseDays.coerceIn(0, 30)
    val bonus = (seniorityYears.coerceAtLeast(0)) / 5
    return safeBase + bonus
  }

  fun calculateSeveranceAllowance(avgMonthlySalary: Long, yearsWithoutBhtn: Double): Long {
    val salary = avgMonthlySalary.coerceAtLeast(0L)
    val years = yearsWithoutBhtn.coerceAtLeast(0.0)
    return (salary * 0.5 * years).roundToLong()
  }

  fun calculateUnemploymentBenefit(
    avgMonthlySalary: Long,
    bhtnContributionMonths: Int,
    regionalMaxMonthlyCap: Long? = null,
  ): UnemploymentBenefitResult {
    val months = bhtnContributionMonths.coerceAtLeast(0)
    if (months < 12) {
      return UnemploymentBenefitResult(
        eligible = false,
        monthlyBenefit = 0L,
        eligibleMonths = 0,
        totalEstimatedBenefit = 0L,
      )
    }
    val rawMonthly = (avgMonthlySalary.coerceAtLeast(0L) * 0.60).roundToLong()
    val monthly =
      if (regionalMaxMonthlyCap != null && regionalMaxMonthlyCap > 0L) {
        minOf(rawMonthly, regionalMaxMonthlyCap)
      } else {
        rawMonthly
      }
    val eligibleMonths =
      if (months <= 36) {
        3
      } else {
        val extraYears = floor((months - 36).toDouble() / 12.0).toInt()
        (3 + extraYears).coerceAtMost(12)
      }
    return UnemploymentBenefitResult(
      eligible = true,
      monthlyBenefit = monthly,
      eligibleMonths = eligibleMonths,
      totalEstimatedBenefit = monthly * eligibleMonths,
    )
  }

  fun calculateMaternityBenefit(
    avg6MonthSalary: Long,
    referenceLevel: Long = DEFAULT_REFERENCE_LEVEL,
  ): MaternityBenefitResult {
    val monthly = avg6MonthSalary.coerceAtLeast(0L)
    val ref = referenceLevel.coerceAtLeast(0L)
    val lumpSum = ref * 2L
    return MaternityBenefitResult(
      femaleLeaveMonths = 6,
      monthlyBenefit = monthly,
      lumpSumAllowance = lumpSum,
      totalFemaleBenefit = monthly * 6L + lumpSum,
      maleLeaveDaysRange = "5–14 ngày làm việc",
    )
  }
}
