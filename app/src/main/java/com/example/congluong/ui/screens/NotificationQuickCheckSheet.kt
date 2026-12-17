package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.notifications.NotificationCheckParser
import com.example.congluong.notifications.ReminderKind
import com.example.congluong.ui.TimesheetRowModel
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationQuickCheckSheet(
  row: TimesheetRowModel,
  hoursPerDay: Double,
  initialKind: ReminderKind = ReminderKind.COMBINED,
  otPresets: List<Double> = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0),
  defaultWorkUnits: Double = 1.0,
  onDismiss: () -> Unit,
  onSave: (DayRecord) -> Unit,
  onOpenFullEditor: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val existing = row.record
  val isSunday = row.date.isSunday()
  val isHoliday = row.holiday != null

  var shift by remember(row.date) { mutableStateOf(existing?.shift ?: ShiftType.DAY) }
  var selectedWorkUnits by remember(row.date, initialKind) {
    mutableStateOf(
      when {
        existing != null -> existing.workUnits
        isSunday -> 0.0
        else -> defaultWorkUnits.coerceIn(0.0, 2.0)
      }
    )
  }
  var selectedLeave by remember(row.date) { mutableStateOf(LeaveCode.fromCode(existing?.leaveCode)) }
  var hasOvertime by remember(row.date, initialKind) {
    mutableStateOf((existing?.otHours ?: 0.0) > 0.0 || initialKind == ReminderKind.OVERTIME_ONLY)
  }
  var otHoursText by remember(row.date, initialKind) {
    mutableStateOf(
      when {
        (existing?.otHours ?: 0.0) > 0.0 ->
          Formatters.formatHoursAlways(existing!!.otHours).replace(',', '.')
        initialKind == ReminderKind.OVERTIME_ONLY ->
          Formatters.formatHoursAlways(otPresets.firstOrNull() ?: 2.0).replace(',', '.')
        else -> ""
      }
    )
  }
  var sundayHoursText by remember(row.date) {
    mutableStateOf(
      if ((existing?.sundayHours ?: 0.0) > 0.0) {
        Formatters.formatHoursAlways(existing!!.sundayHours).replace(',', '.')
      } else {
        ""
      }
    )
  }
  var holidayHoursText by remember(row.date) {
    mutableStateOf(
      if ((existing?.holidayHours ?: 0.0) > 0.0) {
        Formatters.formatHoursAlways(existing!!.holidayHours).replace(',', '.')
      } else {
        ""
      }
    )
  }

  val parsedOt = if (hasOvertime) otHoursText.trim().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0 else 0.0
  val parsedSun = sundayHoursText.trim().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0
  val parsedHol = holidayHoursText.trim().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0

  val previewRecord =
    DayRecord(
      date = row.date.toIsoString(),
      shift = shift,
      workUnits = selectedWorkUnits,
      otHours = parsedOt,
      sundayHours = parsedSun,
      holidayHours = parsedHol,
      leaveCode = selectedLeave?.code,
      note = existing?.note ?: "",
    )

  fun closeThen(after: () -> Unit) {
    focusManager.clearFocus(force = true)
    scope.launch {
      try {
        if (sheetState.isVisible) sheetState.hide()
      } catch (_: Exception) {
      } finally {
        after()
        onDismiss()
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = {
      focusManager.clearFocus(force = true)
      onDismiss()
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
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        ) {
          Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(10.dp).size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text =
              when (initialKind) {
                ReminderKind.WORK_ONLY -> "Chốt ngày công hôm nay"
                ReminderKind.OVERTIME_ONLY -> "Thông báo tăng ca · Tích số giờ"
                ReminderKind.COMBINED -> "Hết ngày công · Có tăng ca không?"
              },
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              "${Formatters.shortWeekdayVi(row.date)}, %02d/%02d/%04d".format(
                row.date.day,
                row.date.month,
                row.date.year,
              ) + (row.holiday?.let { " · ${it.name}" } ?: ""),
            style = MaterialTheme.typography.labelMedium,
            color = if (isHoliday) sem.holidayText else sem.subtleText,
          )
        }
      }

      // 1. Shift selection
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        QuickShiftOptionCard(
          label = "Ca ngày",
          selected = shift == ShiftType.DAY,
          icon = Icons.Rounded.WbSunny,
          accentColor = sem.paydayText,
          onClick = { shift = ShiftType.DAY },
          modifier = Modifier.weight(1f).testTag("notif_shift_day"),
        )
        QuickShiftOptionCard(
          label = "Ca đêm (+30%)",
          selected = shift == ShiftType.NIGHT,
          icon = Icons.Rounded.NightsStay,
          accentColor = sem.rowNightAccent,
          onClick = { shift = ShiftType.NIGHT },
          modifier = Modifier.weight(1f).testTag("notif_shift_night"),
        )
      }

      // 2. Checkboxes / selectable chips for Work Units (Ngày công)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "1. Tích chọn ngày công hôm nay",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
        val stdHoursLabel = Formatters.formatHoursAlways(hoursPerDay)
        val halfHoursLabel = Formatters.formatHoursAlways(hoursPerDay / 2.0)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          WorkCheckRow(
            label = "Đủ 1 ngày công (${stdHoursLabel}h)",
            checked = selectedLeave == null && selectedWorkUnits == 1.0,
            onClick = {
              selectedLeave = null
              selectedWorkUnits = 1.0
            },
            modifier = Modifier.testTag("notif_check_work_1"),
          )
          WorkCheckRow(
            label = "Nửa ngày công 0.5 (${halfHoursLabel}h)",
            checked = selectedLeave == null && selectedWorkUnits == 0.5,
            onClick = {
              selectedLeave = null
              selectedWorkUnits = 0.5
            },
            modifier = Modifier.testTag("notif_check_work_05"),
          )
          WorkCheckRow(
            label = "Không tính ngày công (0 công)",
            checked = selectedLeave == null && selectedWorkUnits == 0.0,
            onClick = {
              selectedLeave = null
              selectedWorkUnits = 0.0
            },
            modifier = Modifier.testTag("notif_check_work_0"),
          )
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          listOf(LeaveCode.PN, LeaveCode.PL).forEach { code ->
            val active = selectedLeave == code
            FilterChip(
              selected = active,
              onClick = {
                if (active) {
                  selectedLeave = null
                } else {
                  selectedLeave = code
                  selectedWorkUnits = 1.0
                }
              },
              leadingIcon = {
                Icon(
                  imageVector = if (active) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              },
              label = { Text("${code.code} · Nghỉ hưởng lương") },
              modifier = Modifier.heightIn(min = 48.dp).testTag("notif_check_leave_${code.code}"),
            )
          }
        }
      }

      // 3. Overtime prompt & selectable hour ticks
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "2. Hôm nay có tăng ca không?",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WorkCheckRow(
            label = "Không OT (0h)",
            checked = !hasOvertime,
            onClick = {
              hasOvertime = false
              otHoursText = ""
            },
            modifier = Modifier.weight(1f).testTag("notif_check_no_ot"),
          )
          WorkCheckRow(
            label = "Có tăng ca",
            checked = hasOvertime,
            onClick = {
              hasOvertime = true
              if (otHoursText.isBlank()) otHoursText = "2"
            },
            modifier = Modifier.weight(1f).testTag("notif_check_has_ot"),
          )
        }

        if (hasOvertime) {
          Text(
            text = "Tích chọn số giờ tăng ca:",
            style = MaterialTheme.typography.labelMedium,
            color = sem.subtleText,
          )
          val chipHours =
            otPresets
              .filter { it > 0.0 }
              .distinct()
              .sorted()
              .ifEmpty { listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0) }
              .map { Formatters.formatHoursAlways(it).replace(',', '.') }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            chipHours.forEach { hr ->
              val selected = otHoursText.trim().replace(',', '.') == hr
              FilterChip(
                selected = selected,
                onClick = { otHoursText = hr },
                leadingIcon = {
                  Icon(
                    imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text("${hr}h", style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("notif_ot_chip_$hr"),
              )
            }
          }

          OutlinedTextField(
            value = otHoursText,
            onValueChange = { otHoursText = it },
            label = { Text("Hoặc nhập số giờ tăng ca (h)") },
            placeholder = { Text("Ví dụ: 1.5 hoặc 2.5") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("notif_ot_custom_input"),
          )
        }
      }

      // Optional Sunday / Holiday hours ticks when today is Sunday or Holiday
      if (isSunday) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "3. Giờ làm Chủ nhật (CN)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = sem.paydayText,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf("0", "4", "8", "10", "12").forEach { hr ->
              val currentClean = if (sundayHoursText.isBlank()) "0" else sundayHoursText.trim().replace(',', '.')
              val selected = currentClean == hr
              FilterChip(
                selected = selected,
                onClick = { sundayHoursText = if (hr == "0") "" else hr },
                leadingIcon = {
                  Icon(
                    imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text("${hr}h CN") },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
          }
        }
      }

      if (isHoliday) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "3. Giờ làm Ngày lễ (Lễ)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = sem.holidayText,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf("0", "4", "8", "10", "12").forEach { hr ->
              val currentClean = if (holidayHoursText.isBlank()) "0" else holidayHoursText.trim().replace(',', '.')
              val selected = currentClean == hr
              FilterChip(
                selected = selected,
                onClick = { holidayHoursText = if (hr == "0") "" else hr },
                leadingIcon = {
                  Icon(
                    imageVector = if (selected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text("${hr}h Lễ") },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
          }
        }
      }

      // Live summary box
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(GlassTokens.RowRadius),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Sẽ lưu: ${NotificationCheckParser.formatSummary(previewRecord)}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = { closeThen { onOpenFullEditor() } },
          shape = RoundedCornerShape(GlassTokens.RowRadius),
          modifier = Modifier.height(48.dp).testTag("notif_open_full_editor_btn"),
        ) {
          Text("Chi tiết")
        }
        Button(
          onClick = { closeThen { onSave(previewRecord) } },
          shape = RoundedCornerShape(GlassTokens.RowRadius),
          modifier = Modifier.weight(1f).height(48.dp).testTag("notif_save_quick_check_btn"),
        ) {
          Text("Lưu công hôm nay", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun QuickShiftOptionCard(
  label: String,
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  Surface(
    modifier = modifier.heightIn(min = 48.dp).clickable(onClick = onClick),
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    color = if (selected) accentColor.copy(alpha = 0.14f) else sem.glassSurface,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else sem.glassBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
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
      )
    }
  }
}

@Composable
private fun WorkCheckRow(
  label: String,
  checked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val accent = MaterialTheme.colorScheme.primary
  Surface(
    modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    color = if (checked) accent.copy(alpha = 0.12f) else sem.glassSurface,
    border = BorderStroke(if (checked) 1.5.dp else 1.dp, if (checked) accent else sem.glassBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
        contentDescription = null,
        tint = if (checked) accent else sem.subtleText,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
        color = if (checked) accent else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
