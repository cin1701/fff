package com.example.congluong.notifications

import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters

data class QuickCheckParsedResult(
  val workUnits: Double? = null,
  val otHours: Double? = null,
  val sundayHours: Double? = null,
  val holidayHours: Double? = null,
  val leaveCode: String? = null,
  val clearLeaveCode: Boolean = false,
)

object NotificationCheckParser {
  private val WORK_UNITS_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(?:công|cong|c\b)""", RegexOption.IGNORE_CASE)
  private val HOURS_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(?:h|giờ|gio)\b""", RegexOption.IGNORE_CASE)
  private val PLAIN_NUMBER_REGEX = Regex("""^\s*(\d+(?:[.,]\d+)?)\s*$""")

  fun parse(
    rawInput: String,
    defaultWorkUnits: Double = 1.0,
    isSunday: Boolean = false,
    isHoliday: Boolean = false,
    preserveExistingHoursOnWorkOnly: Boolean = false,
  ): QuickCheckParsedResult? {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return null
    val normalized = trimmed.replace(',', '.').lowercase()

    if (normalized.contains("pn") || normalized.contains("phép năm") || normalized.contains("phep nam")) {
      return QuickCheckParsedResult(
        workUnits = 1.0,
        otHours = if (preserveExistingHoursOnWorkOnly) null else 0.0,
        leaveCode = "PN",
        clearLeaveCode = false,
      )
    }

    if (normalized.contains("pl") || normalized.contains("phép lễ") || normalized.contains("phep le")) {
      return QuickCheckParsedResult(
        workUnits = 1.0,
        otHours = if (preserveExistingHoursOnWorkOnly) null else 0.0,
        leaveCode = "PL",
        clearLeaveCode = false,
      )
    }

    if (normalized in setOf("không", "khong", "ko", "k", "nghỉ", "nghi", "0", "0h", "0 giờ", "không ot", "khong ot")) {
      return if (isSunday) {
        QuickCheckParsedResult(sundayHours = 0.0, otHours = 0.0, clearLeaveCode = true)
      } else {
        QuickCheckParsedResult(workUnits = defaultWorkUnits, otHours = 0.0, clearLeaveCode = true)
      }
    }

    val workMatch = WORK_UNITS_REGEX.find(normalized)
    val parsedWork = workMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.coerceIn(0.0, 2.0)

    val hoursWithoutWork =
      if (workMatch != null) {
        normalized.removeRange(workMatch.range)
      } else {
        normalized
      }

    val hourMatch = HOURS_REGEX.find(hoursWithoutWork)
    val parsedHours =
      hourMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.coerceIn(0.0, 24.0)
        ?: PLAIN_NUMBER_REGEX.find(hoursWithoutWork)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.coerceIn(0.0, 24.0)

    if (normalized.contains("cn") || normalized.contains("chủ nhật") || normalized.contains("chu nhat")) {
      val sunH = parsedHours ?: 8.0
      return QuickCheckParsedResult(
        workUnits = parsedWork,
        sundayHours = sunH,
        clearLeaveCode = true,
      )
    }

    if (normalized.contains("lễ") || normalized.contains("le ")) {
      val holH = parsedHours ?: 8.0
      return QuickCheckParsedResult(
        workUnits = parsedWork ?: 1.0,
        holidayHours = holH,
        clearLeaveCode = true,
      )
    }

    if (parsedWork != null || parsedHours != null) {
      return if (parsedWork == null && parsedHours != null) {
        when {
          isSunday -> QuickCheckParsedResult(sundayHours = parsedHours, clearLeaveCode = true)
          isHoliday -> QuickCheckParsedResult(workUnits = defaultWorkUnits, holidayHours = parsedHours, clearLeaveCode = true)
          else -> QuickCheckParsedResult(workUnits = defaultWorkUnits, otHours = parsedHours, clearLeaveCode = true)
        }
      } else {
        QuickCheckParsedResult(
          workUnits = parsedWork ?: defaultWorkUnits,
          otHours = parsedHours ?: if (preserveExistingHoursOnWorkOnly) null else 0.0,
          clearLeaveCode = true,
        )
      }
    }

    return null
  }

  fun applyToRecord(
    dateIso: String,
    existing: DayRecord?,
    selection: QuickCheckParsedResult,
  ): DayRecord {
    val base = existing ?: DayRecord(date = dateIso, shift = ShiftType.DAY)
    return base.copy(
      date = dateIso,
      workUnits = selection.workUnits ?: base.workUnits,
      otHours = selection.otHours ?: base.otHours,
      sundayHours = selection.sundayHours ?: base.sundayHours,
      holidayHours = selection.holidayHours ?: base.holidayHours,
      leaveCode =
        when {
          selection.leaveCode != null -> selection.leaveCode
          selection.clearLeaveCode -> null
          else -> base.leaveCode
        },
    )
  }

  fun formatSummary(record: DayRecord): String {
    val parts = buildList {
      if (!record.leaveCode.isNullOrBlank()) {
        add("Nghỉ ${record.leaveCode}")
      } else if (record.workUnits > 0.0) {
        add("${Formatters.formatHoursAlways(record.workUnits)} công")
      }
      if (record.otHours > 0.0) {
        add("Tăng ca ${Formatters.formatHoursAlways(record.otHours)} giờ")
      } else if (record.workUnits > 0.0 && record.sundayHours == 0.0 && record.holidayHours == 0.0) {
        add("Không tăng ca")
      }
      if (record.sundayHours > 0.0) {
        add("Chủ nhật ${Formatters.formatHoursAlways(record.sundayHours)} giờ")
      }
      if (record.holidayHours > 0.0) {
        add("Làm lễ ${Formatters.formatHoursAlways(record.holidayHours)} giờ")
      }
      if (record.shift == ShiftType.NIGHT && isNotEmpty()) {
        add("Ca đêm")
      }
    }
    return if (parts.isEmpty()) "Chưa ghi nhận công hôm nay (0 giờ)" else parts.joinToString(" · ")
  }
}
