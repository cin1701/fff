package com.example.congluong.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.congluong.data.backup.BackupPreview
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.StandardWorkDaysMode
import com.example.congluong.domain.model.ThemeMode
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.notifications.ReminderScheduler
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.roundToLong

@Composable
fun SettingsScreen(
  uiState: CongLuongUiState,
  onSaveGeneralConfig: (GeneralConfig) -> Unit,
  onSaveSalaryConfig: (SalaryConfig) -> Unit,
  onExportJson: () -> Unit,
  onInspectImportJson: (String) -> Unit,
  onConfirmRestore: () -> Unit,
  onDismissBackupPreview: () -> Unit,
  onNotifyToast: (String) -> Unit,
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val sem = LocalSemanticColors.current
  val general = uiState.generalConfig
  val salary = uiState.salaryConfig

  var expandedGroup by remember { mutableIntStateOf(1) }

  val importLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.onSuccess { text ->
          if (text != null) onInspectImportJson(text)
          else onNotifyToast("Không thể đọc nội dung tệp đã chọn.")
        }.onFailure {
          onNotifyToast("Lỗi đọc tệp: ${it.message}")
        }
      }
    }

  val notificationPermLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
      if (granted) {
        onSaveGeneralConfig(general.copy(reminderEnabled = true))
        onNotifyToast("Đã bật nhắc chấm công lúc %02d:%02d".format(general.reminderHour, general.reminderMinute))
      } else {
        onSaveGeneralConfig(general.copy(reminderEnabled = false))
        onNotifyToast("Chưa cấp quyền thông báo. Vui lòng cho phép trong Cài đặt hệ thống.")
      }
    }

  Column(modifier = modifier.fillMaxSize()) {
    FrostedScreenHeader(
      title = "Cài đặt",
      subtitle = "Lưu tự động offline · Hỗ trợ sao lưu JSON & chuyển đổi dữ liệu cũ",
    )

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding =
        PaddingValues(
          start = GlassTokens.ScreenHorizontalPadding,
          end = GlassTokens.ScreenHorizontalPadding,
          top = 4.dp,
          bottom = bottomContentPadding + 12.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(GlassTokens.SectionGap),
    ) {
      item {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Giao diện kính mờ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              listOf(
                ThemeMode.SYSTEM to "Hệ thống",
                ThemeMode.LIGHT to "Sáng",
                ThemeMode.DARK to "Tối",
              ).forEachIndexed { idx, (mode, label) ->
                SegmentedButton(
                  selected = general.themeMode == mode,
                  onClick = { onSaveGeneralConfig(general.copy(themeMode = mode)) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                  modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                ) {
                  Text(label, maxLines = 1)
                }
              }
            }
          }
        }
      }

      item {
        AccordionGroupCard(
          title = "1. Mức lương, Hệ số & Thuế 2026",
          subtitle = "Lương cơ bản ${Formatters.formatVnd(salary.baseSalary)} · Đêm lễ ${(salary.otHolidayNightRate * 100).roundToLong()}%",
          icon = Icons.Rounded.Paid,
          expanded = expandedGroup == 1,
          onToggle = { expandedGroup = if (expandedGroup == 1) 0 else 1 },
          testTag = "accordion_salary",
        ) {
          SalarySettingsSection(
            general = general,
            salary = salary,
            onSaveGeneralConfig = onSaveGeneralConfig,
            onSaveSalaryConfig = onSaveSalaryConfig,
          )
        }
      }

      item {
        AccordionGroupCard(
          title = "2. Sao lưu JSON, Gmail & Phép năm",
          subtitle =
            "Hạn mức ${Formatters.formatHoursAlways(general.annualLeaveQuota)} ngày/năm" +
              (general.lastBackupAt?.let { " · Backup: $it" } ?: ""),
          icon = Icons.Rounded.Backup,
          expanded = expandedGroup == 2,
          onToggle = { expandedGroup = if (expandedGroup == 2) 0 else 2 },
          testTag = "accordion_backup",
        ) {
          BackupAndLeaveSection(
            general = general,
            onSaveGeneralConfig = onSaveGeneralConfig,
            onExportJson = onExportJson,
            onPickImportJson = {
              importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
          )
        }
      }

      item {
        AccordionGroupCard(
          title = "3. Nhắc chấm công hàng ngày",
          subtitle =
            if (general.reminderEnabled) {
              "Đang bật lúc %02d:%02d mỗi ngày".format(general.reminderHour, general.reminderMinute)
            } else {
              "Đang tắt"
            },
          icon = Icons.Rounded.NotificationsActive,
          expanded = expandedGroup == 3,
          onToggle = { expandedGroup = if (expandedGroup == 3) 0 else 3 },
          testTag = "accordion_reminder",
        ) {
          ReminderSettingsSection(
            general = general,
            onToggleReminder = { turnOn ->
              if (!turnOn) {
                onSaveGeneralConfig(general.copy(reminderEnabled = false))
                onNotifyToast("Đã tắt nhắc chấm công hàng ngày")
              } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
              ) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                onSaveGeneralConfig(general.copy(reminderEnabled = true))
                onNotifyToast(
                  "Đã bật nhắc chấm công lúc %02d:%02d".format(general.reminderHour, general.reminderMinute)
                )
              }
            },
            onSaveTime = { h, m ->
              onSaveGeneralConfig(general.copy(reminderHour = h, reminderMinute = m))
            },
            onTestReminder = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
              ) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                ReminderScheduler.showReminderNow(context)
                onNotifyToast("Đã gửi thông báo nhắc chấm công thử nghiệm!")
              }
            },
          )
        }
      }
    }
  }

  uiState.backupPreview?.let { preview ->
    BackupPreviewDialog(
      preview = preview,
      onConfirm = onConfirmRestore,
      onDismiss = onDismissBackupPreview,
    )
  }
}

@Composable
private fun AccordionGroupCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  expanded: Boolean,
  onToggle: () -> Unit,
  testTag: String,
  content: @Composable () -> Unit,
) {
  val sem = LocalSemanticColors.current
  GlassCard(modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (expanded) "Thu gọn" else "Mở rộng",
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          content()
        }
      }
    }
  }
}

@Composable
private fun SalarySettingsSection(
  general: GeneralConfig,
  salary: SalaryConfig,
  onSaveGeneralConfig: (GeneralConfig) -> Unit,
  onSaveSalaryConfig: (SalaryConfig) -> Unit,
) {
  CurrencyInputField(
    label = "Lương cơ bản / Đóng BHXH (VND)",
    value = salary.baseSalary,
    onValueChange = { onSaveSalaryConfig(salary.copy(baseSalary = it)) },
    testTag = "input_base_salary",
  )
  CurrencyInputField(
    label = "Thưởng chuyên cần (VND)",
    value = salary.attendanceBonus,
    onValueChange = { onSaveSalaryConfig(salary.copy(attendanceBonus = it)) },
    testTag = "input_attendance_bonus",
  )
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    CurrencyInputField(
      label = "Phụ cấp ăn ca",
      value = salary.mealAllowance,
      onValueChange = { onSaveSalaryConfig(salary.copy(mealAllowance = it)) },
      modifier = Modifier.weight(1f),
    )
    CurrencyInputField(
      label = "Đi lại / Nhà ở",
      value = salary.transportAllowance,
      onValueChange = { onSaveSalaryConfig(salary.copy(transportAllowance = it)) },
      modifier = Modifier.weight(1f),
    )
  }
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    CurrencyInputField(
      label = "Phụ cấp khác",
      value = salary.otherAllowance,
      onValueChange = { onSaveSalaryConfig(salary.copy(otherAllowance = it)) },
      modifier = Modifier.weight(1f),
    )
    CurrencyInputField(
      label = "Phí Công đoàn",
      value = salary.unionFee,
      onValueChange = { onSaveSalaryConfig(salary.copy(unionFee = it)) },
      modifier = Modifier.weight(1f),
    )
  }

  Text("Chế độ ngày công chuẩn", style = MaterialTheme.typography.labelLarge)
  SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
    SegmentedButton(
      selected = salary.standardWorkDaysMode == StandardWorkDaysMode.FIXED,
      onClick = { onSaveSalaryConfig(salary.copy(standardWorkDaysMode = StandardWorkDaysMode.FIXED)) },
      shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
    ) {
      Text("Cố định (${salary.fixedWorkDays} ngày)")
    }
    SegmentedButton(
      selected = salary.standardWorkDaysMode == StandardWorkDaysMode.CALENDAR_MINUS_SUNDAY,
      onClick = {
        onSaveSalaryConfig(salary.copy(standardWorkDaysMode = StandardWorkDaysMode.CALENDAR_MINUS_SUNDAY))
      },
      shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
    ) {
      Text("Theo tháng trừ CN")
    }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    var fixedText by remember(salary.fixedWorkDays) { mutableStateOf(salary.fixedWorkDays.toString()) }
    OutlinedTextField(
      value = fixedText,
      onValueChange = { txt ->
        val clean = txt.filter { it.isDigit() }
        fixedText = clean
        clean.toIntOrNull()?.coerceIn(1, 31)?.let {
          onSaveSalaryConfig(salary.copy(fixedWorkDays = it))
        }
      },
      label = { Text("Công chuẩn cố định") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = Modifier.weight(1f),
    )

    var paydayText by remember(general.payday) { mutableStateOf(general.payday.toString()) }
    OutlinedTextField(
      value = paydayText,
      onValueChange = { txt ->
        val clean = txt.filter { it.isDigit() }
        paydayText = clean
        clean.toIntOrNull()?.coerceIn(1, 31)?.let {
          onSaveGeneralConfig(general.copy(payday = it))
        }
      },
      label = { Text("Ngày nhận lương") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = Modifier.weight(1f),
    )
  }

  Text("Hệ số tăng ca đêm Ngày lễ", style = MaterialTheme.typography.labelLarge)
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilterChip(
      selected = salary.otHolidayNightRate == 3.90,
      onClick = { onSaveSalaryConfig(salary.copy(otHolidayNightRate = 3.90)) },
      label = { Text("390% (Chuẩn BLLĐ)") },
      modifier = Modifier.weight(1f).testTag("rate_holiday_night_390"),
    )
    FilterChip(
      selected = salary.otHolidayNightRate == 4.00,
      onClick = { onSaveSalaryConfig(salary.copy(otHolidayNightRate = 4.00)) },
      label = { Text("400% (Phổ biến)") },
      modifier = Modifier.weight(1f).testTag("rate_holiday_night_400"),
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text("Áp dụng Thuế TNCN 5 bậc 2026", style = MaterialTheme.typography.bodyLarge)
      Text(
        "Giảm trừ 15,5tr + 6,2tr/NPT · Miễn phần trội OT",
        style = MaterialTheme.typography.labelSmall,
        color = LocalSemanticColors.current.subtleText,
      )
    }
    Switch(
      checked = salary.applyPit2026,
      onCheckedChange = { onSaveSalaryConfig(salary.copy(applyPit2026 = it)) },
      modifier = Modifier.testTag("switch_pit_2026"),
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text("Truy thu BHYT (4,5%)", style = MaterialTheme.typography.bodyLarge)
      Text(
        "Bật nếu tháng này phát sinh truy thu BHYT",
        style = MaterialTheme.typography.labelSmall,
        color = LocalSemanticColors.current.subtleText,
      )
    }
    Switch(
      checked = salary.healthInsuranceBackpayEnabled,
      onCheckedChange = { onSaveSalaryConfig(salary.copy(healthInsuranceBackpayEnabled = it)) },
      modifier = Modifier.testTag("switch_bhyt_backpay"),
    )
  }

  var depText by remember(salary.dependentsCount) { mutableStateOf(salary.dependentsCount.toString()) }
  OutlinedTextField(
    value = depText,
    onValueChange = { txt ->
      val clean = txt.filter { it.isDigit() }
      depText = clean
      clean.toIntOrNull()?.coerceIn(0, 20)?.let {
        onSaveSalaryConfig(salary.copy(dependentsCount = it))
      }
    },
    label = { Text("Số người phụ thuộc giảm trừ (6,2tr/người)") },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun BackupAndLeaveSection(
  general: GeneralConfig,
  onSaveGeneralConfig: (GeneralConfig) -> Unit,
  onExportJson: () -> Unit,
  onPickImportJson: () -> Unit,
) {
  var quotaText by remember(general.annualLeaveQuota) {
    mutableStateOf(Formatters.formatHoursAlways(general.annualLeaveQuota))
  }
  OutlinedTextField(
    value = quotaText,
    onValueChange = { txt ->
      quotaText = txt
      txt.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 60.0)?.let {
        onSaveGeneralConfig(general.copy(annualLeaveQuota = it))
      }
    },
    label = { Text("Hạn mức Phép năm (PN) mỗi năm (ngày)") },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    modifier = Modifier.fillMaxWidth().testTag("input_leave_quota"),
  )

  Button(
    onClick = onExportJson,
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_json_btn"),
  ) {
    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(8.dp))
    Text("Xuất JSON & Gửi sao lưu qua Gmail")
  }

  OutlinedButton(
    onClick = onPickImportJson,
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("import_json_btn"),
  ) {
    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(modifier = Modifier.width(8.dp))
    Text("Nhập file JSON khôi phục dữ liệu")
  }
}

@Composable
private fun ReminderSettingsSection(
  general: GeneralConfig,
  onToggleReminder: (Boolean) -> Unit,
  onSaveTime: (Int, Int) -> Unit,
  onTestReminder: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text("Bật nhắc chấm công hàng ngày", style = MaterialTheme.typography.bodyLarge)
      Text(
        "Gửi thông báo tự động đúng khung giờ đã chọn",
        style = MaterialTheme.typography.labelSmall,
        color = LocalSemanticColors.current.subtleText,
      )
    }
    Switch(
      checked = general.reminderEnabled,
      onCheckedChange = onToggleReminder,
      modifier = Modifier.testTag("switch_reminder"),
    )
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    var hourText by remember(general.reminderHour) { mutableStateOf("%02d".format(general.reminderHour)) }
    var minText by remember(general.reminderMinute) { mutableStateOf("%02d".format(general.reminderMinute)) }

    OutlinedTextField(
      value = hourText,
      onValueChange = { txt ->
        val clean = txt.filter { it.isDigit() }.take(2)
        hourText = clean
        clean.toIntOrNull()?.coerceIn(0, 23)?.let {
          onSaveTime(it, general.reminderMinute)
        }
      },
      label = { Text("Giờ (0-23)") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = Modifier.weight(1f),
    )

    OutlinedTextField(
      value = minText,
      onValueChange = { txt ->
        val clean = txt.filter { it.isDigit() }.take(2)
        minText = clean
        clean.toIntOrNull()?.coerceIn(0, 59)?.let {
          onSaveTime(general.reminderHour, it)
        }
      },
      label = { Text("Phút (0-59)") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      modifier = Modifier.weight(1f),
    )
  }

  OutlinedButton(
    onClick = onTestReminder,
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_reminder_btn"),
  ) {
    Text("Gửi thông báo thử nghiệm ngay")
  }
}

@Composable
private fun CurrencyInputField(
  label: String,
  value: Long,
  onValueChange: (Long) -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
) {
  var rawText by remember(value) { mutableStateOf(if (value == 0L) "" else value.toString()) }
  OutlinedTextField(
    value = rawText,
    onValueChange = { input ->
      val digits = input.filter { it.isDigit() }.take(12)
      rawText = digits
      onValueChange(digits.toLongOrNull() ?: 0L)
    },
    label = { Text(label) },
    singleLine = true,
    visualTransformation = ThousandSeparatorVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    modifier = modifier.fillMaxWidth().then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
  )
}

private class ThousandSeparatorVisualTransformation : VisualTransformation {
  override fun filter(text: AnnotatedString): TransformedText {
    val original = text.text
    if (original.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

    val formatted = buildString {
      var count = 0
      for (i in original.length - 1 downTo 0) {
        append(original[i])
        count++
        if (count % 3 == 0 && i != 0) {
          append('.')
        }
      }
    }.reversed()

    val offsetMapping =
      object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int {
          if (offset <= 0) return 0
          val digitsAfter = original.length - offset
          val totalDots = (original.length - 1) / 3
          val dotsAfter = (digitsAfter) / 3
          return (offset + (totalDots - dotsAfter)).coerceIn(0, formatted.length)
        }

        override fun transformedToOriginal(offset: Int): Int {
          if (offset <= 0) return 0
          val digitsBefore = formatted.take(offset).count { it != '.' }
          return digitsBefore.coerceIn(0, original.length)
        }
      }

    return TransformedText(AnnotatedString(formatted), offsetMapping)
  }
}

@Composable
private fun BackupPreviewDialog(
  preview: BackupPreview,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Xác nhận khôi phục dữ liệu") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tệp sao lưu hợp lệ và sẵn sàng khôi phục:")
        Text("• Số ngày chấm công: ${preview.attendanceDaysCount} ngày")
        Text("• Số tháng ghi đè phiếu lương: ${preview.overrideMonthsCount} tháng")
        Text("• Ngày lễ tùy chỉnh: ${preview.holidayOverridesCount} ngày")
        if (preview.migratedFromLegacy) {
          Text(
            "• Đã tự động chuyển đổi từ định dạng dữ liệu cũ.",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          "Thao tác này sẽ ghi đè dữ liệu hiện tại trên thiết bị.",
          color = LocalSemanticColors.current.warningText,
        )
      }
    },
    confirmButton = {
      Button(onClick = onConfirm, modifier = Modifier.testTag("confirm_restore_btn")) {
        Text("Khôi phục ngay")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Hủy")
      }
    },
  )
}
