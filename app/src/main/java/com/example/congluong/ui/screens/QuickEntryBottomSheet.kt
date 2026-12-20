package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.TimesheetRowModel
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickEntryBottomSheet(
  row: TimesheetRowModel,
  initialFocus: EntryFocusField = EntryFocusField.WORK,
  onDismiss: () -> Unit,
  onSave: (DayRecord) -> Unit,
  onClear: (String) -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val existing = row.record ?: DayRecord(date = row.date.toIsoString())

  var isSubmitting by remember(row.date) { mutableStateOf(false) }
  var activeTab by remember(row.date, initialFocus) { mutableStateOf(initialFocus) }
  var shift by remember(row.date) { mutableStateOf(existing.shift) }
  var workText by remember(row.date) {
    mutableStateOf(if (existing.workUnits == 0.0) "" else formatPlainDecimal(existing.workUnits))
  }
  var otText by remember(row.date) {
    mutableStateOf(if (existing.otHours == 0.0) "" else formatPlainDecimal(existing.otHours))
  }
  var sunText by remember(row.date) {
    mutableStateOf(if (existing.sundayHours == 0.0) "" else formatPlainDecimal(existing.sundayHours))
  }
  var holText by remember(row.date) {
    mutableStateOf(if (existing.holidayHours == 0.0) "" else formatPlainDecimal(existing.holidayHours))
  }
  var selectedLeave by remember(row.date) { mutableStateOf(LeaveCode.fromCode(existing.leaveCode)) }
  var noteText by remember(row.date) { mutableStateOf(existing.note) }

  val isSunday = row.date.isSunday()
  val isHoliday = row.holiday != null
  val weekdayLabel = Formatters.shortWeekdayVi(row.date)
  val formattedDate = "%02d/%02d/%04d".format(row.date.day, row.date.month, row.date.year)
  val parsedOtValue = otText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
  val parsedSunValue = sunText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
  val parsedHolValue = holText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0

  var pendingRecordToSave by remember(row.date) { mutableStateOf<DayRecord?>(null) }
  var mismatchMessages by remember(row.date) { mutableStateOf<List<String>>(emptyList()) }
  var mismatchFocusTab by remember(row.date) { mutableStateOf<EntryFocusField?>(null) }

  fun hideSheetThen(afterHidden: () -> Unit) {
    focusManager.clearFocus(force = true)
    scope.launch {
      try {
        if (sheetState.isVisible) {
          sheetState.hide()
        }
      } catch (_: Exception) {
      } finally {
        afterHidden()
        onDismiss()
      }
    }
  }

  fun buildCurrentRecord(): DayRecord {
    val units = workText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
    val ot = otText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
    val sun = sunText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
    val hol = holText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
    return DayRecord(
      date = row.date.toIsoString(),
      shift = shift,
      workUnits = units,
      otHours = ot,
      sundayHours = sun,
      holidayHours = hol,
      leaveCode = selectedLeave?.code,
      note = noteText.trim(),
    )
  }

  fun commitSave(record: DayRecord) {
    if (isSubmitting) return
    isSubmitting = true
    hideSheetThen { onSave(record) }
  }

  fun buildAndSave() {
    if (isSubmitting) return
    val record = buildCurrentRecord()
    val warnings = mutableListOf<String>()
    var focusTab: EntryFocusField? = null
    if (!isSunday && record.sundayHours > 0.0) {
      warnings +=
        "Bạn đang nhập ${Formatters.formatHoursOrUnits(record.sundayHours)}h Chủ nhật (CN) vào $weekdayLabel, $formattedDate (không phải ngày Chủ nhật)."
      focusTab = EntryFocusField.SUNDAY
    }
    if (!isHoliday && record.holidayHours > 0.0) {
      warnings +=
        "Bạn đang nhập ${Formatters.formatHoursOrUnits(record.holidayHours)}h Làm lễ (Lễ) vào $weekdayLabel, $formattedDate (không phải ngày Lễ trên lịch)."
      if (focusTab == null) focusTab = EntryFocusField.HOLIDAY
    }
    if (warnings.isNotEmpty()) {
      pendingRecordToSave = record
      mismatchMessages = warnings
      mismatchFocusTab = focusTab
    } else {
      commitSave(record)
    }
  }

  ModalBottomSheet(
    onDismissRequest = {
      if (!isSubmitting) {
        focusManager.clearFocus(force = true)
        onDismiss()
      }
    },
    sheetState = sheetState,
    containerColor = sem.glassSurfaceElevated,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Title
      Column {
        Text(
          text =
            "${Formatters.shortWeekdayVi(row.date)}, %02d/%02d/%04d".format(
              row.date.day,
              row.date.month,
              row.date.year,
            ),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        val lunarStr =
          "Âm lịch: ${row.lunar.day}/${row.lunar.month}/${row.lunar.year}" +
            if (row.lunar.isLeap) " (Nhuận)" else ""
        Text(
          text = if (row.holiday != null) "$lunarStr · ${row.holiday.name}" else lunarStr,
          style = MaterialTheme.typography.bodyMedium,
          color = if (row.holiday != null) sem.holidayText else sem.subtleText,
        )
      }

      // Shift selector (Day / Night) using simple stable Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ShiftToggleCard(
          label = "Ca ngày",
          icon = Icons.Rounded.WbSunny,
          selected = shift == ShiftType.DAY,
          accentColor = sem.paydayText,
          onClick = { shift = ShiftType.DAY },
          modifier = Modifier.weight(1f).testTag("shift_day_btn"),
        )
        ShiftToggleCard(
          label = "Ca đêm (+30%)",
          icon = Icons.Rounded.NightsStay,
          selected = shift == ShiftType.NIGHT,
          accentColor = sem.rowNightAccent,
          onClick = { shift = ShiftType.NIGHT },
          modifier = Modifier.weight(1f).testTag("shift_night_btn"),
        )
      }

      // 4 Dedicated Board Tabs: Ngày công | Tăng ca | Chủ nhật | Làm lễ
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val workSummary =
          selectedLeave?.code
            ?: workText.replace(',', '.').toDoubleOrNull()?.let {
              if (it > 0.0) Formatters.formatHoursOrUnits(it) else "0"
            }
            ?: "0"
        val otSummary = formatTabHours(otText)
        val sunSummary = formatTabHours(sunText)
        val holSummary = formatTabHours(holText)

        EntryBoardTab(
          title = "Công",
          valueText = workSummary,
          icon = Icons.Rounded.EventAvailable,
          selected = activeTab == EntryFocusField.WORK,
          accentColor = MaterialTheme.colorScheme.primary,
          onClick = { activeTab = EntryFocusField.WORK },
          modifier = Modifier.weight(1f).testTag("entry_tab_work"),
        )
        EntryBoardTab(
          title = "T.Ca",
          valueText = otSummary,
          icon = Icons.Rounded.AccessTime,
          selected = activeTab == EntryFocusField.OT,
          accentColor = MaterialTheme.colorScheme.primary,
          onClick = { activeTab = EntryFocusField.OT },
          modifier = Modifier.weight(1f).testTag("entry_tab_ot"),
        )
        EntryBoardTab(
          title = "CN",
          valueText = sunSummary,
          icon = Icons.Rounded.Weekend,
          selected = activeTab == EntryFocusField.SUNDAY,
          accentColor = sem.paydayText,
          onClick = { activeTab = EntryFocusField.SUNDAY },
          modifier = Modifier.weight(1f).testTag("entry_tab_sunday"),
        )
        EntryBoardTab(
          title = "Lễ",
          valueText = holSummary,
          icon = Icons.Rounded.Celebration,
          selected = activeTab == EntryFocusField.HOLIDAY,
          accentColor = sem.holidayText,
          onClick = { activeTab = EntryFocusField.HOLIDAY },
          modifier = Modifier.weight(1f).testTag("entry_tab_holiday"),
        )
      }

      // Dedicated Entry Board for selected category
      when (activeTab) {
        EntryFocusField.WORK -> {
          DedicatedBoardCard(
            title = "Bảng nhập Ngày công",
            subtitle = "Chọn nhanh số công, tự nhập hoặc đánh dấu nghỉ phép",
            accentColor = MaterialTheme.colorScheme.primary,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              listOf("0" to "0", "0.5" to "0.5 công", "1" to "1 công").forEach { (valStr, label) ->
                val active = workText == valStr && selectedLeave == null
                QuickPresetButton(
                  label = label,
                  selected = active,
                  accentColor = MaterialTheme.colorScheme.primary,
                  onClick = {
                    selectedLeave = null
                    workText = valStr
                  },
                  modifier = Modifier.weight(1f).testTag("quick_work_$valStr"),
                )
              }
            }

            OutlinedTextField(
              value = workText,
              onValueChange = {
                selectedLeave = null
                workText = it
              },
              label = { Text("Số công tùy chỉnh") },
              placeholder = { Text("Ví dụ: 1 hoặc 0.5") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("input_work_units"),
            )

            Text(
              text = "Mã nghỉ phép (PN, PL, NK 3ng, NT 3ng, NC 1ng hưởng lương · VR, PB, KP trừ CC)",
              style = MaterialTheme.typography.labelMedium,
              color = sem.subtleText,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              LeaveCode.entries.chunked(2).forEach { pair ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  pair.forEach { code ->
                    val selected = selectedLeave == code
                    FilterChip(
                      selected = selected,
                      onClick = {
                        if (selected) {
                          selectedLeave = null
                        } else {
                          selectedLeave = code
                          if (code.isPaid && (workText.toDoubleOrNull() ?: 0.0) == 0.0) {
                            workText = "1"
                          } else if (!code.isPaid) {
                            workText = "0"
                          }
                        }
                      },
                      label = {
                        Text(
                          text = "${code.code} · ${code.shortLabel}",
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor =
                            if (code.isPaid) MaterialTheme.colorScheme.primaryContainer
                            else sem.warningSurface,
                          selectedLabelColor =
                            if (code.isPaid) MaterialTheme.colorScheme.onPrimaryContainer
                            else sem.warningText,
                        ),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("leave_chip_${code.code}"),
                    )
                  }
                  if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }

        EntryFocusField.OT -> {
          DedicatedBoardCard(
            title = "Bảng nhập Tăng ca (T.Ca)",
            subtitle =
              if (shift == ShiftType.NIGHT) "Hệ số ca đêm 210% (+ phụ cấp đêm 30%)"
              else "Hệ số ca ngày thường 150%",
            accentColor = MaterialTheme.colorScheme.primary,
          ) {
            PresetHoursGrid(
              hoursList = listOf("0", "1", "1.5", "2", "2.5", "3", "4"),
              currentText = otText,
              accentColor = MaterialTheme.colorScheme.primary,
              tagPrefix = "quick_ot",
              onSelect = { h -> otText = if (h == "0") "" else h },
            )

            OutlinedTextField(
              value = otText,
              onValueChange = { otText = it },
              label = { Text("Giờ tăng ca (h)") },
              placeholder = { Text("Ví dụ: 2 hoặc 3.5") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("input_ot_hours"),
            )
          }
        }

        EntryFocusField.SUNDAY -> {
          DedicatedBoardCard(
            title = "Bảng nhập Chủ nhật (CN)",
            subtitle =
              if (shift == ShiftType.NIGHT) "Hệ số đêm Chủ nhật 270% (+ phụ cấp đêm 30%)"
              else "Hệ số ngày Chủ nhật 200%",
            accentColor = sem.paydayText,
          ) {
            if (!isSunday) {
              MismatchWarningBanner(
                message =
                  if (parsedSunValue > 0.0)
                    "Ngày $formattedDate là $weekdayLabel, không phải Chủ nhật! Bạn đang nhập ${Formatters.formatHoursOrUnits(parsedSunValue)}h vào mục CN."
                  else
                    "Ngày $formattedDate là $weekdayLabel (ngày thường), không phải Chủ nhật. Nếu tăng ca ngày thường, hãy nhập ở tab T.Ca.",
                actionLabel =
                  if (parsedSunValue > 0.0) "Chuyển ${Formatters.formatHoursOrUnits(parsedSunValue)}h sang T.Ca"
                  else null,
                onActionClick =
                  if (parsedSunValue > 0.0) {
                    {
                      otText = formatPlainDecimal(parsedOtValue + parsedSunValue)
                      sunText = ""
                      activeTab = EntryFocusField.OT
                    }
                  } else null,
                testTag = "warning_not_sunday_banner",
              )
            }

            PresetHoursGrid(
              hoursList = listOf("0", "4", "8", "10", "12"),
              currentText = sunText,
              accentColor = sem.paydayText,
              tagPrefix = "quick_sunday",
              onSelect = { h -> sunText = if (h == "0") "" else h },
            )

            OutlinedTextField(
              value = sunText,
              onValueChange = { sunText = it },
              label = { Text("Giờ làm Chủ nhật (h)") },
              placeholder = { Text("Ví dụ: 8 hoặc 12") },
              singleLine = true,
              isError = !isSunday && parsedSunValue > 0.0,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("input_sunday_hours"),
            )
          }
        }

        EntryFocusField.HOLIDAY -> {
          DedicatedBoardCard(
            title = "Bảng nhập Làm lễ (Lễ)",
            subtitle =
              if (shift == ShiftType.NIGHT) "Hệ số đêm Lễ 390%/400% (+ phụ cấp đêm 30%)"
              else "Hệ số ngày Lễ 300%",
            accentColor = sem.holidayText,
          ) {
            if (!isHoliday) {
              MismatchWarningBanner(
                message =
                  if (parsedHolValue > 0.0)
                    "Ngày $formattedDate ($weekdayLabel) không phải ngày Lễ trên lịch! Bạn đang nhập ${Formatters.formatHoursOrUnits(parsedHolValue)}h vào mục Lễ."
                  else
                    "Ngày $formattedDate ($weekdayLabel) không phải ngày Lễ trên lịch. Hãy kiểm tra trước khi nhập.",
                testTag = "warning_not_holiday_banner",
              )
            }

            PresetHoursGrid(
              hoursList = listOf("0", "4", "8", "10", "12"),
              currentText = holText,
              accentColor = sem.holidayText,
              tagPrefix = "quick_holiday",
              onSelect = { h -> holText = if (h == "0") "" else h },
            )

            OutlinedTextField(
              value = holText,
              onValueChange = { holText = it },
              label = { Text("Giờ làm Ngày lễ (h)") },
              placeholder = { Text("Ví dụ: 8 hoặc 12") },
              singleLine = true,
              isError = !isHoliday && parsedHolValue > 0.0,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("input_holiday_hours"),
            )
          }
        }
      }

      OutlinedTextField(
        value = noteText,
        onValueChange = { noteText = it },
        label = { Text("Ghi chú (tùy chọn)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("input_day_note"),
      )

      // Actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = {
            if (!isSubmitting) {
              isSubmitting = true
              val dateIso = row.date.toIsoString()
              hideSheetThen { onClear(dateIso) }
            }
          },
          enabled = !isSubmitting,
          border = BorderStroke(1.dp, sem.deductionNegative.copy(alpha = 0.5f)),
          modifier = Modifier.height(48.dp).testTag("clear_day_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Xóa",
            tint = sem.deductionNegative,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Xóa", color = sem.deductionNegative)
        }
        Button(
          onClick = { buildAndSave() },
          enabled = !isSubmitting,
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_day_btn"),
        ) {
          Text("Lưu chấm công", fontWeight = FontWeight.Bold)
        }
      }
    }
  }

  pendingRecordToSave?.let { record ->
    AlertDialog(
      onDismissRequest = { pendingRecordToSave = null },
      icon = {
        Icon(
          imageVector = Icons.Rounded.WarningAmber,
          contentDescription = null,
          tint = sem.warningText,
        )
      },
      title = {
        Text(
          text = "Cảnh báo nhập sai ngày",
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          mismatchMessages.forEach { msg ->
            Text(
              text = "• $msg",
              style = MaterialTheme.typography.bodyMedium,
            )
          }
          Text(
            text = "Bạn có chắc chắn muốn lưu chấm công vào ngày này không?",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = sem.warningText,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingRecordToSave = null
            commitSave(record)
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_mismatch_save_btn"),
        ) {
          Text("Vẫn lưu", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            pendingRecordToSave = null
            mismatchFocusTab?.let { activeTab = it }
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_mismatch_save_btn"),
        ) {
          Text("Quay lại sửa")
        }
      },
    )
  }
}

@Composable
private fun MismatchWarningBanner(
  message: String,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
  testTag: String,
) {
  val sem = LocalSemanticColors.current
  Surface(
    modifier = Modifier.fillMaxWidth().testTag(testTag),
    shape = RoundedCornerShape(12.dp),
    color = sem.warningSurface,
    border = BorderStroke(1.dp, sem.warningText.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        Icon(
          imageVector = Icons.Rounded.WarningAmber,
          contentDescription = null,
          tint = sem.warningText,
          modifier = Modifier.padding(top = 2.dp).size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = sem.warningText,
        )
      }
      if (actionLabel != null && onActionClick != null) {
        OutlinedButton(
          onClick = onActionClick,
          border = BorderStroke(1.dp, sem.warningText.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("move_sunday_to_ot_btn"),
        ) {
          Text(
            text = actionLabel,
            color = sem.warningText,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
private fun ShiftToggleCard(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  Surface(
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(14.dp),
    color = if (selected) accentColor.copy(alpha = 0.14f) else sem.glassSurface,
    border =
      if (selected) BorderStroke(1.5.dp, accentColor)
      else BorderStroke(1.dp, sem.glassBorder),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) accentColor else sem.subtleText,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun PresetHoursGrid(
  hoursList: List<String>,
  currentText: String,
  accentColor: Color,
  tagPrefix: String,
  onSelect: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    hoursList.chunked(4).forEach { chunk ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        chunk.forEach { h ->
          val label = if (h == "0") "0h" else "${h}h"
          QuickPresetButton(
            label = label,
            selected = currentText == h || (h == "0" && currentText.isBlank()),
            accentColor = accentColor,
            onClick = { onSelect(h) },
            modifier = Modifier.weight(1f).testTag("${tagPrefix}_$h"),
          )
        }
        repeat(4 - chunk.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun EntryBoardTab(
  title: String,
  valueText: String,
  icon: ImageVector,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val container =
    if (selected) accentColor.copy(alpha = 0.14f) else sem.glassSurface
  val border =
    if (selected) BorderStroke(1.5.dp, accentColor)
    else BorderStroke(1.dp, sem.glassBorder)
  val contentColor = if (selected) accentColor else MaterialTheme.colorScheme.onSurface

  Surface(
    modifier =
      modifier
        .heightIn(min = 56.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(14.dp),
    color = container,
    border = border,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(13.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
          fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
          color = contentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = valueText,
        style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
        color = if (valueText != "0") accentColor else sem.subtleText,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun DedicatedBoardCard(
  title: String,
  subtitle: String,
  accentColor: Color,
  content: @Composable () -> Unit,
) {
  val sem = LocalSemanticColors.current
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = sem.glassSurface,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = accentColor,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = sem.subtleText,
        )
      }
      content()
    }
  }
}

@Composable
private fun QuickPresetButton(
  label: String,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  Surface(
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(12.dp),
    color = if (selected) accentColor.copy(alpha = 0.16f) else sem.glassSurfaceElevated,
    border =
      if (selected) BorderStroke(1.5.dp, accentColor)
      else BorderStroke(1.dp, sem.glassBorder),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
        color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
  }
}

private fun formatTabHours(raw: String): String {
  val v = raw.replace(',', '.').toDoubleOrNull() ?: 0.0
  if (v <= 0.0) return "0"
  return "${Formatters.formatHoursOrUnits(v)}h"
}

private fun formatPlainDecimal(value: Double): String {
  val asLong = value.toLong()
  return if (value == asLong.toDouble()) asLong.toString() else value.toString()
}
