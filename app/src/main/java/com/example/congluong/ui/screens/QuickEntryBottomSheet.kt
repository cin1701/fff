package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.TimesheetRowModel
import com.example.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickEntryBottomSheet(
  row: TimesheetRowModel,
  onDismiss: () -> Unit,
  onSave: (DayRecord) -> Unit,
  onClear: (String) -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val existing = row.record ?: DayRecord(date = row.date.toIsoString())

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

  fun buildAndSave() {
    val units = workText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val ot = otText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val sun = sunText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val hol = holText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    onSave(
      DayRecord(
        date = row.date.toIsoString(),
        shift = shift,
        workUnits = units,
        otHours = ot,
        sundayHours = sun,
        holidayHours = hol,
        leaveCode = selectedLeave?.code,
        note = noteText.trim(),
      )
    )
    onDismiss()
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sem.glassSurfaceElevated,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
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
          text =
            if (row.holiday != null) "$lunarStr · ${row.holiday.name}" else lunarStr,
          style = MaterialTheme.typography.bodyMedium,
          color = if (row.holiday != null) sem.holidayText else sem.subtleText,
        )
      }

      // Shift selector (Day / Night)
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = shift == ShiftType.DAY,
          onClick = { shift = ShiftType.DAY },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          icon = {
            Icon(Icons.Rounded.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp))
          },
          modifier = Modifier.testTag("shift_day_btn"),
        ) {
          Text("Ca ngày")
        }
        SegmentedButton(
          selected = shift == ShiftType.NIGHT,
          onClick = { shift = ShiftType.NIGHT },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          icon = {
            Icon(Icons.Rounded.NightsStay, contentDescription = null, modifier = Modifier.size(18.dp))
          },
          modifier = Modifier.testTag("shift_night_btn"),
        ) {
          Text("Ca đêm (+30%)")
        }
      }

      // Quick Work Presets
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Chấm công nhanh (Ngày công)", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("0" to "0", "0.5" to "0.5 công", "1" to "1 công").forEach { (valStr, label) ->
            val active = workText == valStr && selectedLeave == null
            FilterChip(
              selected = active,
              onClick = {
                selectedLeave = null
                workText = valStr
              },
              label = { Text(label) },
              modifier = Modifier.weight(1f).testTag("quick_work_$valStr"),
            )
          }
        }
      }

      // 4 numeric inputs (Công, Tăng ca, Chủ nhật, Làm lễ)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = workText,
          onValueChange = { workText = it },
          label = { Text("Số công") },
          placeholder = { Text("1.0") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("input_work_units"),
        )
        OutlinedTextField(
          value = otText,
          onValueChange = { otText = it },
          label = { Text("Tăng ca (h)") },
          placeholder = { Text("0") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("input_ot_hours"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = sunText,
          onValueChange = { sunText = it },
          label = { Text("Chủ nhật (h)") },
          placeholder = { Text("0") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("input_sunday_hours"),
        )
        OutlinedTextField(
          value = holText,
          onValueChange = { holText = it },
          label = { Text("Làm lễ (h)") },
          placeholder = { Text("0") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("input_holiday_hours"),
        )
      }

      // 5 Leave Codes
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Mã nghỉ phép (PN, PL hưởng lương · VR, PB, KP trừ chuyên cần)",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          LeaveCode.entries.forEach { code ->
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
              label = { Text("${code.code} · ${if (code.isPaid) "Hưởng lương" else "Trừ CC"}") },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor =
                    if (code.isPaid) MaterialTheme.colorScheme.primaryContainer
                    else sem.warningSurface,
                  selectedLabelColor =
                    if (code.isPaid) MaterialTheme.colorScheme.onPrimaryContainer
                    else sem.warningText,
                ),
              modifier = Modifier.testTag("leave_chip_${code.code}"),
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
            onClear(row.date.toIsoString())
            onDismiss()
          },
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
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_day_btn"),
        ) {
          Text("Lưu chấm công", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

private fun formatPlainDecimal(value: Double): String {
  val asLong = value.toLong()
  return if (value == asLong.toDouble()) asLong.toString() else value.toString()
}
