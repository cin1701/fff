package com.example.congluong.data.backup

import com.example.congluong.domain.debt.DebtPayment
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.model.AllowanceCategory
import com.example.congluong.domain.model.AllowanceItem
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.HolidayOverride
import com.example.congluong.domain.model.LineOverride
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.PayslipViewMode
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.model.StandardWorkDaysMode
import com.example.congluong.domain.model.ThemeMode
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class AppBackupPayload(
  val schemaVersion: Int = 3,
  val exportedAt: String = "",
  val generalConfig: GeneralConfig = GeneralConfig(),
  val salaryConfig: SalaryConfig = SalaryConfig(),
  val attendance: Map<String, DayRecord> = emptyMap(),
  val payrollOverrides: Map<String, MonthlyPayrollOverride> = emptyMap(),
  val holidayOverrides: List<HolidayOverride> = emptyList(),
  val debts: List<DebtRecord> = emptyList(),
  val debtPayments: List<DebtPayment> = emptyList(),
)

data class BackupPreview(
  val schemaVersion: Int,
  val exportedAt: String,
  val attendanceDaysCount: Int,
  val overrideMonthsCount: Int,
  val holidayOverridesCount: Int,
  val debtRecordsCount: Int = 0,
  val debtPaymentsCount: Int = 0,
  val migratedFromLegacy: Boolean,
  val payload: AppBackupPayload,
)

sealed class BackupValidationResult {
  data class Valid(val preview: BackupPreview) : BackupValidationResult()

  data class Invalid(val message: String) : BackupValidationResult()
}

/**
 * Handles JSON export, strict validation before overwrite, and migration from legacy v1/web backups.
 */
object BackupManager {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val payloadAdapter = moshi.adapter(AppBackupPayload::class.java).indent("  ")
  private val genericMapAdapter =
    moshi.adapter<Map<String, Any?>>(
      Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

  fun encodeBackup(payload: AppBackupPayload): String = payloadAdapter.toJson(payload)

  fun validateAndMigrate(rawJson: String): BackupValidationResult {
    if (rawJson.isBlank()) {
      return BackupValidationResult.Invalid("Tệp JSON trống hoặc không đọc được nội dung.")
    }

    val rawMap =
      runCatching { genericMapAdapter.fromJson(rawJson) }.getOrNull()
        ?: return BackupValidationResult.Invalid("Cấu trúc JSON không hợp lệ. Vui lòng kiểm tra lại tệp sao lưu.")

    val version = (rawMap["schemaVersion"] as? Number)?.toInt() ?: 1
    val isLegacy = version < 2 || rawMap.containsKey("attendance") && isLegacyAttendanceMap(rawMap["attendance"])

    return try {
      val payload =
        if (!isLegacy && version in 2..3) {
          payloadAdapter.fromJson(rawJson)
            ?: return BackupValidationResult.Invalid("Không thể giải mã dữ liệu sao lưu v$version.")
        } else {
          migrateLegacyMap(rawMap, version)
        }

      // Strict field validation
      for ((dateStr, record) in payload.attendance) {
        if (DateKey.parse(dateStr) == null) {
          return BackupValidationResult.Invalid("Khóa ngày chấm công không hợp lệ: '$dateStr' (yêu cầu YYYY-MM-DD).")
        }
        if (record.workUnits < 0 || record.otHours < 0 || record.sundayHours < 0 || record.holidayHours < 0) {
          return BackupValidationResult.Invalid("Dữ liệu ngày $dateStr chứa giá trị âm không hợp lệ.")
        }
      }
      for (monthStr in payload.payrollOverrides.keys) {
        if (MonthKey.parse(monthStr) == null) {
          return BackupValidationResult.Invalid("Khóa tháng phiếu lương không hợp lệ: '$monthStr' (yêu cầu YYYY-MM).")
        }
      }
      for (debt in payload.debts) {
        if (debt.id.isBlank() || debt.counterpartyName.isBlank()) {
          return BackupValidationResult.Invalid("Khoản sổ nợ thiếu tên người vay/nợ hoặc mã định danh.")
        }
        if (debt.principalAmount <= 0L) {
          return BackupValidationResult.Invalid("Số tiền khoản nợ của '${debt.counterpartyName}' phải lớn hơn 0.")
        }
        if (DateKey.parse(debt.createdDate) == null) {
          return BackupValidationResult.Invalid("Ngày ghi khoản nợ không hợp lệ: '${debt.createdDate}'.")
        }
        if (!debt.dueDate.isNullOrBlank() && DateKey.parse(debt.dueDate) == null) {
          return BackupValidationResult.Invalid("Hạn trả nợ không hợp lệ: '${debt.dueDate}'.")
        }
      }
      for (payment in payload.debtPayments) {
        if (payment.amount <= 0L) {
          return BackupValidationResult.Invalid("Số tiền đợt trả/thu nợ phải lớn hơn 0.")
        }
        if (DateKey.parse(payment.paidDate) == null) {
          return BackupValidationResult.Invalid("Ngày trả/thu nợ không hợp lệ: '${payment.paidDate}'.")
        }
      }

      BackupValidationResult.Valid(
        BackupPreview(
          schemaVersion = payload.schemaVersion,
          exportedAt = payload.exportedAt.ifBlank { "Không rõ" },
          attendanceDaysCount = payload.attendance.size,
          overrideMonthsCount = payload.payrollOverrides.size,
          holidayOverridesCount = payload.holidayOverrides.size,
          debtRecordsCount = payload.debts.size,
          debtPaymentsCount = payload.debtPayments.size,
          migratedFromLegacy = isLegacy,
          payload = payload,
        )
      )
    } catch (e: Exception) {
      BackupValidationResult.Invalid("Lỗi kiểm tra tệp sao lưu: ${e.message ?: "Không xác định"}")
    }
  }

  private fun isLegacyAttendanceMap(node: Any?): Boolean {
    val map = node as? Map<*, *> ?: return false
    val firstVal = map.values.firstOrNull() as? Map<*, *> ?: return false
    return firstVal.containsKey("workUnit") || firstVal["shift"] == "day" || firstVal["shift"] == "night"
  }

  @Suppress("UNCHECKED_CAST")
  private fun migrateLegacyMap(rawMap: Map<String, Any?>, sourceVersion: Int): AppBackupPayload {
    val genMap = rawMap["generalConfig"] as? Map<String, Any?> ?: emptyMap()
    val reminderMap = genMap["reminder"] as? Map<String, Any?> ?: emptyMap()
    val reminderTime = (reminderMap["time"] as? String) ?: "20:00"
    val timeParts = reminderTime.split(":")
    val themeStr = (genMap["themeMode"] as? String) ?: (genMap["theme"] as? String) ?: "SYSTEM"
    val themeMode =
      when (themeStr.uppercase()) {
        "LIGHT" -> ThemeMode.LIGHT
        "DARK" -> ThemeMode.DARK
        else -> ThemeMode.SYSTEM
      }

    val payslipViewModeStr = (genMap["payslipViewMode"] as? String) ?: "CARD"
    val payslipViewMode =
      if (payslipViewModeStr.equals("TABLE", ignoreCase = true)) PayslipViewMode.TABLE
      else PayslipViewMode.CARD

    val generalConfig =
      GeneralConfig(
        cycleStartDay = (genMap["cycleStartDay"] as? Number)?.toInt() ?: 1,
        payday = (genMap["payday"] as? Number)?.toInt() ?: 10,
        annualLeaveQuota = (genMap["annualLeaveQuota"] as? Number)?.toDouble() ?: 12.0,
        annualLeaveUsedOffset = (genMap["annualLeaveUsedOffset"] as? Number)?.toDouble() ?: 0.0,
        reminderEnabled =
          (genMap["reminderEnabled"] as? Boolean)
            ?: (reminderMap["enabled"] as? Boolean)
            ?: false,
        reminderHour =
          (genMap["reminderHour"] as? Number)?.toInt()
            ?: timeParts.getOrNull(0)?.toIntOrNull()
            ?: 20,
        reminderMinute =
          (genMap["reminderMinute"] as? Number)?.toInt()
            ?: timeParts.getOrNull(1)?.toIntOrNull()
            ?: 0,
        themeMode = themeMode,
        payslipViewMode = payslipViewMode,
        lastBackupAt = genMap["lastBackupAt"] as? String,
      )

    val salMap = rawMap["salaryConfig"] as? Map<String, Any?> ?: emptyMap()
    val ratesMap = salMap["rates"] as? Map<String, Any?> ?: emptyMap()
    val dedMap = salMap["deductions"] as? Map<String, Any?> ?: emptyMap()
    val modeStr = (salMap["standardWorkDaysMode"] as? String) ?: "FIXED"
    val standardMode =
      if (modeStr.equals("calendar_minus_sunday", ignoreCase = true) ||
        modeStr.equals("CALENDAR_MINUS_SUNDAY", ignoreCase = true)
      ) {
        StandardWorkDaysMode.CALENDAR_MINUS_SUNDAY
      } else {
        StandardWorkDaysMode.FIXED
      }

    val salaryConfig =
      SalaryConfig(
        baseSalary = (salMap["baseSalary"] as? Number)?.toLong() ?: 10_000_000L,
        skillAllowance = (salMap["skillAllowance"] as? Number)?.toLong() ?: 0L,
        attendanceBonus = (salMap["attendanceBonus"] as? Number)?.toLong() ?: 500_000L,
        mealAllowance = (salMap["mealAllowance"] as? Number)?.toLong() ?: 730_000L,
        lunchMealPerDay = (salMap["lunchMealPerDay"] as? Number)?.toLong() ?: 0L,
        overtimeMealPerDay = (salMap["overtimeMealPerDay"] as? Number)?.toLong() ?: 0L,
        overtimeMealMinHours = (salMap["overtimeMealMinHours"] as? Number)?.toDouble() ?: 2.0,
        overtimeMealStrictGreater = (salMap["overtimeMealStrictGreater"] as? Boolean) ?: true,
        transportAllowance = (salMap["transportAllowance"] as? Number)?.toLong() ?: 300_000L,
        otherAllowance = (salMap["otherAllowance"] as? Number)?.toLong() ?: 0L,
        customAllowances =
          (salMap["customAllowances"] as? List<*>)
            ?.mapIndexedNotNull { idx, rawItem ->
              val m = rawItem as? Map<*, *> ?: return@mapIndexedNotNull null
              val name = (m["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapIndexedNotNull null
              val catStr = (m["category"] as? String)?.uppercase() ?: "OTHER"
              val category =
                AllowanceCategory.entries.firstOrNull { it.name == catStr } ?: AllowanceCategory.OTHER
              AllowanceItem(
                id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: "migrated_$idx",
                name = name,
                amount = (m["amount"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L,
                taxable = (m["taxable"] as? Boolean) ?: category.defaultTaxable,
                category = category,
                prorateByWork = (m["prorateByWork"] as? Boolean) ?: true,
                includeInOvertimeBase = (m["includeInOvertimeBase"] as? Boolean) ?: false,
              )
            }
            ?: emptyList(),
        standardWorkDaysMode = standardMode,
        fixedWorkDays = (salMap["fixedWorkDays"] as? Number)?.toInt() ?: 26,
        hoursPerDay = (salMap["hoursPerDay"] as? Number)?.toDouble() ?: 8.0,
        nightAllowanceRate =
          (salMap["nightAllowanceRate"] as? Number)?.toDouble()
            ?: (ratesMap["nightAllowance"] as? Number)?.toDouble()
            ?: 0.30,
        otWeekdayDayRate =
          (salMap["otWeekdayDayRate"] as? Number)?.toDouble()
            ?: (ratesMap["otWeekdayDay"] as? Number)?.toDouble()
            ?: 1.50,
        otWeekdayNightRate =
          (salMap["otWeekdayNightRate"] as? Number)?.toDouble()
            ?: (ratesMap["otWeekdayNight"] as? Number)?.toDouble()
            ?: 2.10,
        otSundayDayRate =
          (salMap["otSundayDayRate"] as? Number)?.toDouble()
            ?: (ratesMap["otSundayDay"] as? Number)?.toDouble()
            ?: 2.00,
        otSundayNightRate =
          (salMap["otSundayNightRate"] as? Number)?.toDouble()
            ?: (ratesMap["otSundayNight"] as? Number)?.toDouble()
            ?: 2.70,
        otHolidayDayRate =
          (salMap["otHolidayDayRate"] as? Number)?.toDouble()
            ?: (ratesMap["otHolidayDay"] as? Number)?.toDouble()
            ?: 3.00,
        otHolidayNightRate =
          (salMap["otHolidayNightRate"] as? Number)?.toDouble()
            ?: (ratesMap["otHolidayNight"] as? Number)?.toDouble()
            ?: 4.00,
        socialInsuranceRate =
          (salMap["socialInsuranceRate"] as? Number)?.toDouble()
            ?: (dedMap["socialInsuranceRate"] as? Number)?.toDouble()
            ?: 0.105,
        healthInsuranceBackpayRate =
          (salMap["healthInsuranceBackpayRate"] as? Number)?.toDouble()
            ?: (dedMap["healthInsuranceBackpayRate"] as? Number)?.toDouble()
            ?: 0.0,
        healthInsuranceBackpayEnabled =
          (salMap["healthInsuranceBackpayEnabled"] as? Boolean) ?: false,
        unionFee =
          (salMap["unionFee"] as? Number)?.toLong()
            ?: (dedMap["unionFee"] as? Number)?.toLong()
            ?: 50_000L,
        dependentsCount =
          (salMap["dependentsCount"] as? Number)?.toInt()
            ?: (dedMap["dependentsCount"] as? Number)?.toInt()
            ?: 0,
        applyPit2026 =
          (salMap["applyPit2026"] as? Boolean)
            ?: (dedMap["applyPit"] as? Boolean)
            ?: true,
      )

    val rawAtt = rawMap["attendance"] as? Map<String, Any?> ?: emptyMap()
    val attendance = linkedMapOf<String, DayRecord>()
    for ((dateKey, value) in rawAtt) {
      val item = value as? Map<String, Any?> ?: continue
      val shiftStr = (item["shift"] as? String)?.uppercase() ?: "DAY"
      val shift = if (shiftStr == "NIGHT") ShiftType.NIGHT else ShiftType.DAY
      val units =
        (item["workUnits"] as? Number)?.toDouble()
          ?: (item["workUnit"] as? Number)?.toDouble()
          ?: 0.0
      attendance[dateKey] =
        DayRecord(
          date = dateKey,
          shift = shift,
          workUnits = units,
          otHours = (item["otHours"] as? Number)?.toDouble() ?: 0.0,
          sundayHours = (item["sundayHours"] as? Number)?.toDouble() ?: 0.0,
          holidayHours = (item["holidayHours"] as? Number)?.toDouble() ?: 0.0,
          leaveCode = item["leaveCode"] as? String,
          note = (item["note"] as? String) ?: "",
        )
    }

    val rawOv = rawMap["payrollOverrides"] as? Map<String, Any?> ?: emptyMap()
    val payrollOverrides = linkedMapOf<String, MonthlyPayrollOverride>()
    for ((monthKey, value) in rawOv) {
      val monthMap = value as? Map<String, Any?> ?: continue
      val linesRaw = (monthMap["overrides"] as? Map<String, Any?>) ?: monthMap
      val lineMap = linkedMapOf<String, LineOverride>()
      for ((lineId, lineVal) in linesRaw) {
        val lm = lineVal as? Map<String, Any?> ?: continue
        lineMap[lineId] =
          LineOverride(
            extraHours = (lm["extraHours"] as? Number)?.toDouble() ?: 0.0,
            customAmount = (lm["customAmount"] as? Number)?.toLong(),
          )
      }
      payrollOverrides[monthKey] = MonthlyPayrollOverride(monthKey = monthKey, overrides = lineMap)
    }

    return AppBackupPayload(
      schemaVersion = if (sourceVersion >= 3) sourceVersion else 3,
      exportedAt = (rawMap["exportedAt"] as? String) ?: "",
      generalConfig = generalConfig,
      salaryConfig = salaryConfig,
      attendance = attendance,
      payrollOverrides = payrollOverrides,
      holidayOverrides = emptyList(),
      debts = emptyList(),
      debtPayments = emptyList(),
    )
  }
}
