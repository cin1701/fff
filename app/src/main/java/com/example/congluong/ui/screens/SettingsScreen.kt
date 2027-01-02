package com.example.congluong.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.congluong.data.backup.BackupPreview
import com.example.congluong.domain.model.AllowanceCategory
import com.example.congluong.domain.model.AllowanceItem
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.ReminderMode
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.StandardWorkDaysMode
import com.example.congluong.domain.model.ThemeMode
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.payroll.LaborRights2026
import com.example.congluong.domain.rust.CalculationBackend
import com.example.congluong.notifications.ReminderKind
import com.example.congluong.notifications.ReminderScheduler
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import java.util.UUID
import kotlin.math.roundToLong

private enum class SettingsSection(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
) {
  APPEARANCE_CYCLE("Giao diện & Chu kỳ công", "Chế độ sáng/tối, công chuẩn, ngày lương", Icons.Rounded.Palette),
  SALARY_ALLOWANCE("Mức lương & Phụ cấp", "Lương cơ bản, tay nghề, cơm trưa, cơm tăng ca", Icons.Rounded.AccountBalanceWallet),
  OVERTIME_RATES("Hệ số Tăng ca & Ca đêm", "8 mức hệ số ngày, đêm, Chủ nhật, Lễ", Icons.Rounded.Percent),
  DEDUCTIONS_TAX("Khấu trừ & Thuế TNCN", "BHXH 10,5%, truy thu BHYT, thuế 2026", Icons.Rounded.ReceiptLong),
  LEAVE_BACKUP("Phép năm & Sao lưu JSON", "Hạn mức phép, gửi Gmail, khôi phục dữ liệu", Icons.Rounded.Backup),
  REMINDER("Hết giờ làm & Hỏi tăng ca", "Nhắc hết ngày công, hỏi tăng ca và tích nhanh số giờ", Icons.Rounded.NotificationsActive),
}

private sealed class SettingEditModal {
  data class Currency(
    val title: String,
    val subtitle: String,
    val currentValue: Long,
    val presets: List<Long>,
    val onSave: (Long) -> Unit,
  ) : SettingEditModal()

  data class DecimalNumber(
    val title: String,
    val subtitle: String,
    val unit: String,
    val currentValue: Double,
    val presets: List<Double>,
    val onSave: (Double) -> Unit,
  ) : SettingEditModal()

  data class IntNumber(
    val title: String,
    val subtitle: String,
    val unit: String,
    val min: Int,
    val max: Int,
    val currentValue: Int,
    val presets: List<Int>,
    val onSave: (Int) -> Unit,
  ) : SettingEditModal()

  data class ReminderTime(
    val title: String,
    val subtitle: String,
    val hour: Int,
    val minute: Int,
    val presets: List<Pair<Int, Int>>,
    val onSave: (Int, Int) -> Unit,
  ) : SettingEditModal()

  data class NotificationContent(
    val modalTitle: String,
    val defaultTitleHint: String,
    val defaultBodyHint: String,
    val currentTitle: String,
    val currentBody: String,
    val titlePresets: List<String>,
    val onSave: (String, String) -> Unit,
  ) : SettingEditModal()
}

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
  onOpenLaborRights: () -> Unit = {},
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val sem = LocalSemanticColors.current
  val general = uiState.generalConfig
  val salary = uiState.salaryConfig

  var currentSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
  var activeEditModal by remember { mutableStateOf<SettingEditModal?>(null) }
  var editingAllowanceItem by remember { mutableStateOf<AllowanceItem?>(null) }
  var showAddAllowanceSheet by remember { mutableStateOf(false) }

  BackHandler(enabled = currentSection != null) {
    currentSection = null
  }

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
      title = currentSection?.title ?: "Cài đặt",
      subtitle = currentSection?.subtitle ?: "Chọn từng mục để thiết lập · Tự động lưu offline",
      leadingAction =
        if (currentSection != null) {
          {
            IconButton(
              onClick = { currentSection = null },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_btn"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Quay lại danh mục cài đặt",
              )
            }
          }
        } else {
          null
        },
    )

    Crossfade(
      targetState = currentSection,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      label = "settingsSectionTransition",
    ) { section ->
      if (section == null) {
        // Top-level Settings Category Menu (Divided cleanly into 6 sections)
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding =
            PaddingValues(
              start = GlassTokens.ScreenHorizontalPadding,
              end = GlassTokens.ScreenHorizontalPadding,
              top = 6.dp,
              bottom = bottomContentPadding + 12.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(GlassTokens.SectionGap),
        ) {
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.APPEARANCE_CYCLE,
              summary =
                "${themeLabel(general.themeMode)} · Chuẩn ${salary.fixedWorkDays} công · Lương ngày ${general.payday}",
              onClick = { currentSection = SettingsSection.APPEARANCE_CYCLE },
            )
          }
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.SALARY_ALLOWANCE,
              summary =
                buildString {
                  append("Lương CB ${Formatters.formatVnd(salary.baseSalary)}")
                  if (salary.customAllowances.isNotEmpty()) {
                    append(" · ${salary.customAllowances.size} PC bổ sung")
                  } else if (salary.lunchMealPerDay > 0L || salary.overtimeMealPerDay > 0L) {
                    append(" · Cơm ${Formatters.formatVnd(salary.lunchMealPerDay)}/${Formatters.formatVnd(salary.overtimeMealPerDay)}")
                  } else if (salary.skillAllowance > 0L) {
                    append(" · Tay nghề ${Formatters.formatVnd(salary.skillAllowance)}")
                  } else {
                    append(" · Chuyên cần ${Formatters.formatVnd(salary.attendanceBonus)}")
                  }
                },
              onClick = { currentSection = SettingsSection.SALARY_ALLOWANCE },
            )
          }
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.OVERTIME_RATES,
              summary =
                "Đêm +${(salary.nightAllowanceRate * 100).roundToLong()}% · Thường ${(salary.otWeekdayDayRate * 100).roundToLong()}% · Đêm lễ ${(salary.otHolidayNightRate * 100).roundToLong()}%",
              onClick = { currentSection = SettingsSection.OVERTIME_RATES },
            )
          }
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.DEDUCTIONS_TAX,
              summary =
                "BHXH ${Formatters.formatHoursAlways(salary.socialInsuranceRate * 100)}% · " +
                  if (salary.applyPit2026) "Thuế 2026 (${salary.dependentsCount} NPT)" else "Tắt thuế TNCN",
              onClick = { currentSection = SettingsSection.DEDUCTIONS_TAX },
            )
          }
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.LEAVE_BACKUP,
              summary =
                buildString {
                  append("Phép năm ${Formatters.formatHoursAlways(general.annualLeaveQuota)} ngày")
                  if (general.annualLeaveUsedOffset > 0.0) {
                    append(" (đã nghỉ ${Formatters.formatHoursAlways(general.annualLeaveUsedOffset)})")
                  }
                  append(general.lastBackupAt?.let { " · Backup $it" } ?: " · Xuất/nhập JSON")
                },
              onClick = { currentSection = SettingsSection.LEAVE_BACKUP },
            )
          }
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.REMINDER,
              summary =
                if (!general.reminderEnabled) {
                  "Đang tắt · Tùy chọn gộp/tách và sửa nội dung thông báo"
                } else if (general.reminderMode == ReminderMode.SEPARATE) {
                  val otSummary =
                    if (general.otReminderEnabled) " · OT %02d:%02d".format(general.otReminderHour, general.otReminderMinute)
                    else ""
                  "Tách riêng · Công %02d:%02d$otSummary".format(general.reminderHour, general.reminderMinute)
                } else {
                  "Gộp chung · Nhắc lúc %02d:%02d mỗi ngày".format(general.reminderHour, general.reminderMinute)
                },
              onClick = { currentSection = SettingsSection.REMINDER },
            )
          }
          item {
            val isRust = CalculationBackend.isUsingRust
            GlassCard(
              modifier = Modifier.fillMaxWidth().testTag("calculation_backend_status_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  color =
                    if (isRust) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = "Lõi tính toán",
                    tint = if (isRust) MaterialTheme.colorScheme.primary else sem.subtleText,
                    modifier = Modifier.padding(8.dp).size(18.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Lõi tính toán",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text =
                      if (isRust) "Đang chạy thư viện gốc Rust qua UniFFI"
                      else "Đang dùng dự phòng Kotlin (bản GitHub Release sẽ nạp Rust)",
                    style = MaterialTheme.typography.labelSmall,
                    color = sem.subtleText,
                  )
                }
                Surface(
                  color =
                    if (isRust) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(999.dp),
                ) {
                  Text(
                    text = CalculationBackend.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isRust) MaterialTheme.colorScheme.primary else sem.subtleText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }
          }
        }
      } else {
        // Dedicated Detail Page for the Selected Category
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding =
            PaddingValues(
              start = GlassTokens.ScreenHorizontalPadding,
              end = GlassTokens.ScreenHorizontalPadding,
              top = 6.dp,
              bottom = bottomContentPadding + 12.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(GlassTokens.SectionGap),
        ) {
          when (section) {
            SettingsSection.APPEARANCE_CYCLE -> {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text("Chế độ giao diện", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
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

                    SettingsDivider()

                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text("Cách tính ngày công chuẩn", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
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
                          Text("Tháng trừ CN")
                        }
                      }
                    }

                    SettingsDivider()

                    SettingsValueRow(
                      icon = Icons.Rounded.CalendarToday,
                      title = "Số công chuẩn cố định",
                      subtitle = "Dùng khi chọn chế độ cố định",
                      value = "${salary.fixedWorkDays} ngày",
                      testTag = "setting_fixed_days",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.IntNumber(
                            title = "Số công chuẩn cố định",
                            subtitle = "Số ngày công chuẩn để chia lương cơ bản",
                            unit = "ngày",
                            min = 1,
                            max = 31,
                            currentValue = salary.fixedWorkDays,
                            presets = listOf(24, 25, 26, 27),
                            onSave = { onSaveSalaryConfig(salary.copy(fixedWorkDays = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      icon = Icons.Rounded.Schedule,
                      title = "Số giờ làm mỗi công",
                      subtitle = "Quy đổi đơn giá giờ tăng ca",
                      value = "${Formatters.formatHoursAlways(salary.hoursPerDay)} giờ",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Số giờ làm mỗi công",
                            subtitle = "Thông thường là 8 giờ/ngày",
                            unit = "giờ",
                            currentValue = salary.hoursPerDay,
                            presets = listOf(7.5, 8.0, 8.5, 9.0),
                            onSave = { v -> onSaveSalaryConfig(salary.copy(hoursPerDay = v.coerceIn(1.0, 24.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      icon = Icons.Rounded.CalendarToday,
                      title = "Ngày bắt đầu chu kỳ lương",
                      subtitle =
                        if (general.cycleStartDay == 1) "Theo tháng dương lịch (ngày 1)"
                        else "Chốt công từ ngày ${general.cycleStartDay}",
                      value = "Ngày ${general.cycleStartDay}",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.IntNumber(
                            title = "Ngày bắt đầu chu kỳ lương",
                            subtitle = "Mặc định ngày 1 (dương lịch) hoặc ngày 26 (nhà máy)",
                            unit = "",
                            min = 1,
                            max = 28,
                            currentValue = general.cycleStartDay,
                            presets = listOf(1, 21, 25, 26),
                            onSave = { onSaveGeneralConfig(general.copy(cycleStartDay = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      icon = Icons.Rounded.CalendarToday,
                      title = "Ngày nhận lương hàng tháng",
                      subtitle = "Đánh dấu nổi bật trên bảng công",
                      value = "Ngày ${general.payday}",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.IntNumber(
                            title = "Ngày nhận lương hàng tháng",
                            subtitle = "Ví dụ mùng 5, 10 hoặc 15 hàng tháng",
                            unit = "",
                            min = 1,
                            max = 31,
                            currentValue = general.payday,
                            presets = listOf(5, 10, 15, 25),
                            onSave = { onSaveGeneralConfig(general.copy(payday = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = "Giới hạn làm thêm giờ (OT) trong năm",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                      )
                      Text(
                        text = "Cảnh báo trong Thống kê khi vượt 40 giờ/tháng hoặc trần năm",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.subtleText,
                      )
                      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val caps = listOf(200 to "200 giờ (Chuẩn)", 300 to "300 giờ (Đặc thù)")
                        caps.forEachIndexed { idx, (capHours, label) ->
                          SegmentedButton(
                            selected = salary.annualOtCapHours == capHours,
                            onClick = { onSaveSalaryConfig(salary.copy(annualOtCapHours = capHours)) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = caps.size),
                            modifier = Modifier.testTag("ot_cap_${capHours}_btn"),
                          ) {
                            Text(label, maxLines = 1, fontSize = 12.sp)
                          }
                        }
                      }
                    }
                  }
                }
              }
            }

            SettingsSection.SALARY_ALLOWANCE -> {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsValueRow(
                      title = "Lương cơ bản / Đóng BHXH",
                      subtitle = "Căn cứ tính ngày công, bảo hiểm và một phần tăng ca",
                      value = Formatters.formatVnd(salary.baseSalary),
                      valueColor = MaterialTheme.colorScheme.primary,
                      testTag = "input_base_salary",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Lương cơ bản / Đóng BHXH",
                            subtitle = "Nhập mức lương cơ bản hàng tháng",
                            currentValue = salary.baseSalary,
                            presets = listOf(6_000_000L, 8_000_000L, 10_000_000L, 12_000_000L, 15_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(baseSalary = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    val probationMinSalary =
                      LaborRights2026.calculateProbationSalary(salary.baseSalary, salary.probationRate)
                    SettingsSwitchRow(
                      title = "Chế độ lương thử việc (≥ 85%)",
                      subtitle =
                        if (salary.probationEnabled)
                          "Đang áp dụng ${(salary.probationRate * 100).roundToLong()}% · ${Formatters.formatVnd(probationMinSalary)}/tháng"
                        else "Bật nếu đang trong thời gian thử việc (tối thiểu 85% lương chính thức)",
                      checked = salary.probationEnabled,
                      testTag = "switch_probation_mode",
                      onCheckedChange = { enabled ->
                        onSaveSalaryConfig(salary.copy(probationEnabled = enabled))
                      },
                    )
                    if (salary.probationEnabled) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        val rates = listOf(0.85 to "85%", 0.90 to "90%", 0.95 to "95%")
                        rates.forEach { (rate, label) ->
                          FilterChip(
                            selected = kotlin.math.abs(salary.probationRate - rate) < 0.005,
                            onClick = { onSaveSalaryConfig(salary.copy(probationRate = rate)) },
                            label = { Text(label) },
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("probation_rate_$label"),
                          )
                        }
                      }
                    }

                    SettingsDivider()

                    val otBaseSalary = salary.baseSalary + salary.skillAllowance
                    val otHourlyPreview =
                      otBaseSalary.toDouble() / salary.fixedWorkDays.coerceAtLeast(1) / salary.hoursPerDay.coerceAtLeast(1.0)
                    SettingsValueRow(
                      title = "Phụ cấp tay nghề",
                      subtitle = "Cộng vào lương cơ bản để tính tăng ca (${Formatters.formatVnd(otHourlyPreview.roundToLong())}/h)",
                      value = Formatters.formatVnd(salary.skillAllowance),
                      valueColor =
                        if (salary.skillAllowance > 0L) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                      testTag = "input_skill_allowance",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Phụ cấp tay nghề",
                            subtitle = "Cộng cùng lương cơ bản (${Formatters.formatVnd(salary.baseSalary)}) để tính mức tăng ca",
                            currentValue = salary.skillAllowance,
                            presets = listOf(0L, 500_000L, 1_000_000L, 1_500_000L, 2_000_000L, 3_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(skillAllowance = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Thưởng chuyên cần",
                      subtitle = "Tự động trừ nếu có ngày VR, PB hoặc KP",
                      value = Formatters.formatVnd(salary.attendanceBonus),
                      testTag = "input_attendance_bonus",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Thưởng chuyên cần",
                            subtitle = "Thưởng tháng khi không nghỉ việc riêng / bệnh / không phép",
                            currentValue = salary.attendanceBonus,
                            presets = listOf(0L, 300_000L, 500_000L, 800_000L, 1_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(attendanceBonus = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Phụ cấp ăn ca (theo tháng)",
                      subtitle = "Khoản cố định/tháng theo tỷ lệ công · Miễn thuế tối đa 730k",
                      value = Formatters.formatVnd(salary.mealAllowance),
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Phụ cấp ăn ca (theo tháng)",
                            subtitle = "Khoản phụ cấp ăn ca cố định hàng tháng (tính theo tỷ lệ công)",
                            currentValue = salary.mealAllowance,
                            presets = listOf(0L, 500_000L, 730_000L, 1_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(mealAllowance = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Tiền cơm trưa (theo ngày đi làm)",
                      subtitle = "Nhân với số ngày đi làm thực tế trong chu kỳ",
                      value =
                        if (salary.lunchMealPerDay > 0L) "${Formatters.formatVnd(salary.lunchMealPerDay)}/ngày"
                        else "Chưa bật (0 ₫)",
                      valueColor =
                        if (salary.lunchMealPerDay > 0L) MaterialTheme.colorScheme.primary
                        else sem.subtleText,
                      testTag = "input_lunch_meal_per_day",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Tiền cơm trưa / ngày đi làm",
                            subtitle = "Số tiền cơm trưa được tính cho mỗi ngày công đi làm thực tế",
                            currentValue = salary.lunchMealPerDay,
                            presets = listOf(0L, 20_000L, 25_000L, 30_000L, 35_000L, 40_000L, 50_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(lunchMealPerDay = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Tiền cơm tăng ca (theo ngày OT)",
                      subtitle = "Mỗi ngày đạt mốc giờ tăng ca sẽ được cộng khoản này",
                      value =
                        if (salary.overtimeMealPerDay > 0L) "${Formatters.formatVnd(salary.overtimeMealPerDay)}/ngày"
                        else "Chưa bật (0 ₫)",
                      valueColor =
                        if (salary.overtimeMealPerDay > 0L) MaterialTheme.colorScheme.primary
                        else sem.subtleText,
                      testTag = "input_ot_meal_per_day",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Tiền cơm tăng ca / ngày đạt mốc",
                            subtitle = "Khoản hỗ trợ cơm khi tăng ca vượt mốc giờ quy định",
                            currentValue = salary.overtimeMealPerDay,
                            presets = listOf(0L, 20_000L, 25_000L, 30_000L, 35_000L, 40_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(overtimeMealPerDay = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    val otMealHoursStr = Formatters.formatHoursAlways(salary.overtimeMealMinHours)
                    SettingsValueRow(
                      title = "Mốc giờ tăng ca được tính cơm",
                      subtitle =
                        if (salary.overtimeMealStrictGreater) {
                          "Làm tăng ca trên $otMealHoursStr giờ/ngày (> ${otMealHoursStr}h) mới tính"
                        } else {
                          "Làm tăng ca từ $otMealHoursStr giờ/ngày trở lên (≥ ${otMealHoursStr}h) là tính"
                        },
                      value =
                        if (salary.overtimeMealStrictGreater) "> $otMealHoursStr giờ"
                        else "≥ $otMealHoursStr giờ",
                      valueColor = MaterialTheme.colorScheme.primary,
                      testTag = "input_ot_meal_min_hours",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Mốc giờ tăng ca tính cơm",
                            subtitle = "Nhập số giờ tăng ca tối thiểu trong ngày để được hưởng tiền cơm tăng ca",
                            unit = "giờ",
                            currentValue = salary.overtimeMealMinHours,
                            presets = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0),
                            onSave = { v -> onSaveSalaryConfig(salary.copy(overtimeMealMinHours = v.coerceIn(0.0, 12.0))) },
                          )
                      },
                    )

                    Column(
                      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = "Điều kiện so sánh giờ tăng ca",
                        style = MaterialTheme.typography.labelMedium,
                        color = sem.subtleText,
                      )
                      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                          selected = salary.overtimeMealStrictGreater,
                          onClick = { onSaveSalaryConfig(salary.copy(overtimeMealStrictGreater = true)) },
                          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                          modifier = Modifier.testTag("ot_meal_condition_gt"),
                        ) {
                          Text("Làm trên (> ${otMealHoursStr}h)", maxLines = 1)
                        }
                        SegmentedButton(
                          selected = !salary.overtimeMealStrictGreater,
                          onClick = { onSaveSalaryConfig(salary.copy(overtimeMealStrictGreater = false)) },
                          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                          modifier = Modifier.testTag("ot_meal_condition_gte"),
                        ) {
                          Text("Làm từ (≥ ${otMealHoursStr}h)", maxLines = 1)
                        }
                      }
                    }

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Phụ cấp đi lại / Nhà ở",
                      subtitle = "Tính theo tỷ lệ ngày công thực tế",
                      value = Formatters.formatVnd(salary.transportAllowance),
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Phụ cấp đi lại / Nhà ở",
                            subtitle = "Hỗ trợ xăng xe, nhà trọ hàng tháng",
                            currentValue = salary.transportAllowance,
                            presets = listOf(0L, 300_000L, 500_000L, 800_000L, 1_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(transportAllowance = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Phụ cấp khác (khoản gộp)",
                      subtitle = "Khoản phụ cấp bổ sung chung (tỷ lệ theo công)",
                      value = Formatters.formatVnd(salary.otherAllowance),
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Phụ cấp khác (khoản gộp)",
                            subtitle = "Khoản phụ cấp chung bổ sung mỗi tháng",
                            currentValue = salary.otherAllowance,
                            presets = listOf(0L, 300_000L, 500_000L, 1_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(otherAllowance = it)) },
                          )
                      },
                    )
                  }
                }
              }

              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "Các phụ cấp khác & Phân loại",
                          style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                          fontWeight = FontWeight.Bold,
                        )
                        Text(
                          text =
                            if (salary.customAllowances.isEmpty()) {
                              "Thêm chức vụ, độc hại, điện thoại, nhà trọ... và phân loại"
                            } else {
                              "${salary.customAllowances.size} khoản · Tổng ${Formatters.formatVnd(salary.customAllowances.sumOf { it.amount })}"
                            },
                          style = MaterialTheme.typography.labelSmall,
                          color = sem.subtleText,
                        )
                      }
                    }

                    salary.customAllowances.forEach { item ->
                      SettingsDivider()
                      val ruleText =
                        buildList {
                          add(item.category.label)
                          add(if (item.prorateByWork) "Theo công" else "Cố định")
                          add(if (item.taxable) "Tính thuế" else "Miễn thuế")
                          if (item.includeInOvertimeBase) add("Cộng OT")
                        }.joinToString(" · ")
                      Row(
                        modifier =
                          Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { editingAllowanceItem = item }
                            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                            .testTag("custom_allowance_row_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = item.name,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                            fontWeight = FontWeight.SemiBold,
                          )
                          Text(
                            text = ruleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.subtleText,
                          )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = Formatters.formatVnd(item.amount),
                          style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                          color = MaterialTheme.colorScheme.primary,
                        )
                        IconButton(
                          onClick = {
                            onSaveSalaryConfig(
                              salary.copy(customAllowances = salary.customAllowances.filterNot { it.id == item.id })
                            )
                            onNotifyToast("Đã xóa phụ cấp \"${item.name}\"")
                          },
                          modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_allowance_${item.id}"),
                        ) {
                          Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa ${item.name}",
                            tint = sem.deductionNegative,
                            modifier = Modifier.size(18.dp),
                          )
                        }
                      }
                    }

                    SettingsDivider()

                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                      OutlinedButton(
                        onClick = { showAddAllowanceSheet = true },
                        shape = RoundedCornerShape(GlassTokens.RowRadius),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_custom_allowance_btn"),
                      ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Thêm phụ cấp khác & phân loại", fontWeight = FontWeight.SemiBold)
                      }
                    }
                  }
                }
              }
            }

            SettingsSection.OVERTIME_RATES -> {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text("Chọn nhanh hệ số đêm Ngày lễ", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                          selected = salary.otHolidayNightRate == 3.90,
                          onClick = { onSaveSalaryConfig(salary.copy(otHolidayNightRate = 3.90)) },
                          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                          modifier = Modifier.testTag("rate_holiday_night_390"),
                        ) {
                          Text("390% (BLLĐ)")
                        }
                        SegmentedButton(
                          selected = salary.otHolidayNightRate == 4.00,
                          onClick = { onSaveSalaryConfig(salary.copy(otHolidayNightRate = 4.00)) },
                          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                          modifier = Modifier.testTag("rate_holiday_night_400"),
                        ) {
                          Text("400% (Phổ biến)")
                        }
                      }
                    }

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Phụ cấp làm ca đêm",
                      subtitle = "Cộng thêm trên đơn giá giờ ca đêm",
                      value = "+${(salary.nightAllowanceRate * 100).roundToLong()}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Phụ cấp làm ca đêm (%)",
                            subtitle = "Chuẩn Bộ luật Lao động tối thiểu 30%",
                            unit = "%",
                            currentValue = salary.nightAllowanceRate * 100,
                            presets = listOf(30.0, 35.0, 40.0),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(nightAllowanceRate = (pct / 100.0).coerceAtLeast(0.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Tăng ca ngày thường - Ca ngày",
                      subtitle = "Hệ số nhân theo giờ làm thêm ban ngày",
                      value = "${(salary.otWeekdayDayRate * 100).roundToLong()}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Tăng ca ngày thường - Ca ngày (%)",
                            subtitle = "Chuẩn Bộ luật Lao động tối thiểu 150%",
                            unit = "%",
                            currentValue = salary.otWeekdayDayRate * 100,
                            presets = listOf(150.0, 160.0, 175.0),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(otWeekdayDayRate = (pct / 100.0).coerceAtLeast(1.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Tăng ca ngày thường - Ca đêm",
                      subtitle = "Bao gồm lương OT + phụ cấp ca đêm",
                      value = "${(salary.otWeekdayNightRate * 100).roundToLong()}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Tăng ca ngày thường - Ca đêm (%)",
                            subtitle = "Phổ biến 200% hoặc 210%",
                            unit = "%",
                            currentValue = salary.otWeekdayNightRate * 100,
                            presets = listOf(200.0, 210.0, 220.0),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(otWeekdayNightRate = (pct / 100.0).coerceAtLeast(1.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Làm Chủ nhật - Ca ngày",
                      subtitle = "Chạm để điều chỉnh hệ số Chủ nhật ngày",
                      value = "${(salary.otSundayDayRate * 100).roundToLong()}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Làm Chủ nhật - Ca ngày (%)",
                            subtitle = "Chuẩn Bộ luật Lao động tối thiểu 200%",
                            unit = "%",
                            currentValue = salary.otSundayDayRate * 100,
                            presets = listOf(200.0, 220.0, 250.0),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(otSundayDayRate = (pct / 100.0).coerceAtLeast(1.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Làm Chủ nhật - Ca đêm",
                      subtitle = "Chạm để điều chỉnh hệ số Chủ nhật đêm",
                      value = "${(salary.otSundayNightRate * 100).roundToLong()}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Làm Chủ nhật - Ca đêm (%)",
                            subtitle = "Chuẩn Bộ luật Lao động tối thiểu 270%",
                            unit = "%",
                            currentValue = salary.otSundayNightRate * 100,
                            presets = listOf(260.0, 270.0, 280.0),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(otSundayNightRate = (pct / 100.0).coerceAtLeast(1.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Làm Ngày lễ - Ca ngày",
                      subtitle = "Chưa gồm lương ngày lễ hưởng nguyên lương",
                      value = "${(salary.otHolidayDayRate * 100).roundToLong()}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Làm Ngày lễ - Ca ngày (%)",
                            subtitle = "Chuẩn Bộ luật Lao động tối thiểu 300%",
                            unit = "%",
                            currentValue = salary.otHolidayDayRate * 100,
                            presets = listOf(300.0, 320.0, 350.0),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(otHolidayDayRate = (pct / 100.0).coerceAtLeast(1.0))) },
                          )
                      },
                    )
                  }
                }
              }
            }

            SettingsSection.DEDUCTIONS_TAX -> {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsValueRow(
                      title = "BHXH, BHYT, BHTN",
                      subtitle = "Khấu trừ trên lương cơ bản hàng tháng",
                      value = "${Formatters.formatHoursAlways(salary.socialInsuranceRate * 100)}%",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Tỷ lệ BHXH, BHYT, BHTN (%)",
                            subtitle = "Mức đóng người lao động chuẩn là 10,5%",
                            unit = "%",
                            currentValue = salary.socialInsuranceRate * 100,
                            presets = listOf(0.0, 10.5, 8.0, 1.5),
                            onSave = { pct -> onSaveSalaryConfig(salary.copy(socialInsuranceRate = (pct / 100.0).coerceIn(0.0, 50.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                      title = "Truy thu BHYT (4,5%)",
                      subtitle = "Bật nếu tháng phát sinh truy thu thẻ BHYT",
                      checked = salary.healthInsuranceBackpayEnabled,
                      testTag = "switch_bhyt_backpay",
                      onCheckedChange = { onSaveSalaryConfig(salary.copy(healthInsuranceBackpayEnabled = it)) },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      title = "Đoàn phí Công đoàn",
                      subtitle = "Mức đóng cố định hàng tháng",
                      value = Formatters.formatVnd(salary.unionFee),
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Đoàn phí Công đoàn",
                            subtitle = "Số tiền trừ đoàn phí mỗi kỳ lương",
                            currentValue = salary.unionFee,
                            presets = listOf(0L, 30_000L, 50_000L, 100_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(unionFee = it)) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsSwitchRow(
                      title = "Thuế TNCN 5 bậc 2026",
                      subtitle = "Giảm trừ 15,5tr · Miễn thuế phần trội OT/đêm",
                      checked = salary.applyPit2026,
                      testTag = "switch_pit_2026",
                      onCheckedChange = { onSaveSalaryConfig(salary.copy(applyPit2026 = it)) },
                    )

                    SettingsDivider()

                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text("Người phụ thuộc giảm trừ", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                          text = "Mỗi người được giảm trừ 6.200.000 ₫/tháng",
                          style = MaterialTheme.typography.labelSmall,
                          color = sem.subtleText,
                        )
                      }
                      Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                          onClick = {
                            onSaveSalaryConfig(salary.copy(dependentsCount = (salary.dependentsCount - 1).coerceAtLeast(0)))
                          },
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.Remove, contentDescription = "Giảm người phụ thuộc")
                        }
                        Text(
                          text = "${salary.dependentsCount}",
                          style = MonoTabularStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                          modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        IconButton(
                          onClick = {
                            onSaveSalaryConfig(salary.copy(dependentsCount = (salary.dependentsCount + 1).coerceAtMost(20)))
                          },
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.Add, contentDescription = "Tăng người phụ thuộc")
                        }
                      }
                    }

                    SettingsDivider()

                    val employerInsAmount = (salary.baseSalary * salary.employerInsuranceRate).roundToLong()
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = "Đóng BH phía công ty (${Formatters.formatHoursAlways(salary.employerInsuranceRate * 100)}%)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                          )
                          Text(
                            text = "Tham khảo · không trừ vào lương thực nhận của bạn",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.subtleText,
                          )
                        }
                        Text(
                          text = Formatters.formatVnd(employerInsAmount),
                          style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                      OutlinedButton(
                        onClick = onOpenLaborRights,
                        shape = RoundedCornerShape(GlassTokens.RowRadius),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_labor_rights_settings_btn"),
                      ) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tra cứu & Tính quyền lợi NLĐ 2026")
                      }
                    }
                  }
                }
              }
            }

            SettingsSection.LEAVE_BACKUP -> {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsValueRow(
                      icon = Icons.Rounded.BeachAccess,
                      title = "Hạn mức Phép năm (PN)",
                      subtitle = "Số ngày phép hưởng lương tối đa trong năm",
                      value = "${Formatters.formatHoursAlways(general.annualLeaveQuota)} ngày",
                      testTag = "input_leave_quota",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Hạn mức Phép năm (PN)",
                            subtitle = "Số ngày phép hưởng lương mỗi năm",
                            unit = "ngày",
                            currentValue = general.annualLeaveQuota,
                            presets = listOf(12.0, 13.0, 14.0, 15.0, 16.0, 18.0),
                            onSave = { v -> onSaveGeneralConfig(general.copy(annualLeaveQuota = v.coerceIn(0.0, 60.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      icon = Icons.Rounded.BeachAccess,
                      title = "Phép năm đã nghỉ trước đó",
                      subtitle = "Số ngày đã nghỉ ngoài bảng công (trừ vào phép còn lại)",
                      value = "${Formatters.formatHoursAlways(general.annualLeaveUsedOffset)} ngày",
                      testTag = "input_leave_used_offset",
                      onClick = {
                        activeEditModal =
                          SettingEditModal.DecimalNumber(
                            title = "Phép năm đã nghỉ trước đó",
                            subtitle = "Nhập số ngày phép năm bạn đã nghỉ trước khi theo dõi trên app",
                            unit = "ngày",
                            currentValue = general.annualLeaveUsedOffset,
                            presets = listOf(0.0, 1.0, 2.0, 3.0, 5.0),
                            onSave = { v -> onSaveGeneralConfig(general.copy(annualLeaveUsedOffset = v.coerceIn(0.0, 60.0))) },
                          )
                      },
                    )

                    SettingsDivider()

                    Column(
                      modifier = Modifier.fillMaxWidth().padding(16.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text(
                        text =
                          general.lastBackupAt?.let { "Sao lưu gần nhất: $it" }
                            ?: "Chưa có lịch sử sao lưu. Xuất file JSON gửi qua Gmail để lưu trữ an toàn khi đổi máy.",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.subtleText,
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
                        onClick = {
                          importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        shape = RoundedCornerShape(GlassTokens.RowRadius),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("import_json_btn"),
                      ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Nhập file JSON khôi phục dữ liệu")
                      }
                    }
                  }
                }
              }
            }

            SettingsSection.REMINDER -> {
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsSwitchRow(
                      title = "Bật thông báo nhắc chấm công",
                      subtitle = "Tự động nhắc và cho phép tích nhanh ngày công, số giờ ngay từ thông báo",
                      checked = general.reminderEnabled,
                      testTag = "switch_reminder",
                      onCheckedChange = { turnOn ->
                        if (!turnOn) {
                          onSaveGeneralConfig(general.copy(reminderEnabled = false))
                          onNotifyToast("Đã tắt thông báo nhắc chấm công")
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                          PackageManager.PERMISSION_GRANTED
                        ) {
                          notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                          onSaveGeneralConfig(general.copy(reminderEnabled = true))
                          onNotifyToast(
                            "Đã bật thông báo lúc %02d:%02d".format(general.reminderHour, general.reminderMinute)
                          )
                        }
                      },
                    )

                    SettingsDivider()

                    Column(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = "Kiểu thông báo Ngày công & Tăng ca",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                        fontWeight = FontWeight.Medium,
                      )
                      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                          selected = general.reminderMode == ReminderMode.COMBINED,
                          onClick = {
                            onSaveGeneralConfig(general.copy(reminderMode = ReminderMode.COMBINED))
                            onNotifyToast("Đã chuyển sang gộp 1 thông báo Công & Tăng ca")
                          },
                          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                          modifier = Modifier.testTag("reminder_mode_combined"),
                        ) {
                          Text("Gộp lại (1 TB)", maxLines = 1)
                        }
                        SegmentedButton(
                          selected = general.reminderMode == ReminderMode.SEPARATE,
                          onClick = {
                            onSaveGeneralConfig(general.copy(reminderMode = ReminderMode.SEPARATE))
                            onNotifyToast("Đã tách riêng thông báo Ngày công và Tăng ca")
                          },
                          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                          modifier = Modifier.testTag("reminder_mode_separate"),
                        ) {
                          Text("Tách riêng (2 TB)", maxLines = 1)
                        }
                      }
                      Text(
                        text =
                          if (general.reminderMode == ReminderMode.COMBINED) {
                            "Gửi 1 thông báo khi hết ngày công để hỏi tăng ca và tích luôn cả công lẫn giờ OT."
                          } else {
                            "Gửi 2 thông báo độc lập: 1 thông báo chốt ngày công khi tan ca và 1 thông báo riêng hỏi tăng ca."
                          },
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.subtleText,
                      )
                    }
                  }
                }
              }

              if (general.reminderMode == ReminderMode.COMBINED) {
                item {
                  GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                      SettingsValueRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Giờ thông báo (Gộp Công & Tăng ca)",
                        subtitle = "Chạm để chỉnh giờ gửi thông báo mỗi ngày",
                        value = "%02d:%02d".format(general.reminderHour, general.reminderMinute),
                        valueColor = MaterialTheme.colorScheme.primary,
                        testTag = "reminder_combined_time_row",
                        onClick = {
                          activeEditModal =
                            SettingEditModal.ReminderTime(
                              title = "Chọn giờ thông báo gộp",
                              subtitle = "Thời điểm kết thúc ngày công để hỏi tăng ca và tích giờ",
                              hour = general.reminderHour,
                              minute = general.reminderMinute,
                              presets = listOf(17 to 0, 17 to 30, 18 to 0, 20 to 0, 21 to 0, 22 to 0),
                              onSave = { h, m ->
                                onSaveGeneralConfig(general.copy(reminderHour = h, reminderMinute = m))
                                onNotifyToast("Đã đặt giờ thông báo gộp lúc %02d:%02d".format(h, m))
                              },
                            )
                        },
                      )

                      SettingsDivider()

                      SettingsValueRow(
                        icon = Icons.Rounded.Edit,
                        title = "Sửa tiêu đề & nội dung thông báo",
                        subtitle =
                          general.reminderCustomTitle.ifBlank { "Hết ngày công hôm nay · Có tăng ca không? (Mặc định)" },
                        value = if (general.reminderCustomTitle.isBlank() && general.reminderCustomBody.isBlank()) "Mặc định" else "Đã sửa",
                        valueColor =
                          if (general.reminderCustomTitle.isNotBlank() || general.reminderCustomBody.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                          } else {
                            sem.subtleText
                          },
                        testTag = "edit_combined_notif_content",
                        onClick = {
                          activeEditModal =
                            SettingEditModal.NotificationContent(
                              modalTitle = "Sửa thông báo Gộp Công & Tăng ca",
                              defaultTitleHint = "Hết ngày công hôm nay · Có tăng ca không?",
                              defaultBodyHint = "Chọn nhanh ngày công và số giờ tăng ca ngay trên thông báo.",
                              currentTitle = general.reminderCustomTitle,
                              currentBody = general.reminderCustomBody,
                              titlePresets =
                                listOf(
                                  "Hết ngày công · Có tăng ca không?",
                                  "Tan ca rồi! Chốt công & giờ OT hôm nay",
                                  "Nhắc chấm công & tăng ca cuối ngày",
                                ),
                              onSave = { newTitle, newBody ->
                                onSaveGeneralConfig(
                                  general.copy(
                                    reminderCustomTitle = newTitle,
                                    reminderCustomBody = newBody,
                                  )
                                )
                                onNotifyToast("Đã cập nhật nội dung thông báo")
                              },
                            )
                        },
                      )

                      SettingsDivider()

                      Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        OutlinedButton(
                          onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                              ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                              PackageManager.PERMISSION_GRANTED
                            ) {
                              notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                              ReminderScheduler.showReminderNow(context, ReminderKind.COMBINED)
                              onNotifyToast("Đã gửi thông báo gộp Công & Tăng ca thử nghiệm!")
                            }
                          },
                          shape = RoundedCornerShape(GlassTokens.RowRadius),
                          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_reminder_btn"),
                        ) {
                          Text("Gửi thông báo gộp thử nghiệm")
                        }
                      }
                    }
                  }
                }
              } else {
                // SEPARATE Mode: Card A (Work Notification) + Card B (Overtime Notification)
                item {
                  GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                      Text(
                        text = "1. Thông báo Ngày công",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                      )

                      SettingsValueRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Giờ nhắc Ngày công",
                        subtitle = "Nhắc chốt 1 công, 0.5 công hoặc nghỉ phép khi tan ca",
                        value = "%02d:%02d".format(general.reminderHour, general.reminderMinute),
                        valueColor = MaterialTheme.colorScheme.primary,
                        testTag = "reminder_work_time_row",
                        onClick = {
                          activeEditModal =
                            SettingEditModal.ReminderTime(
                              title = "Chọn giờ nhắc Ngày công",
                              subtitle = "Thường là giờ tan ca hành chính (vd: 17:00, 17:30)",
                              hour = general.reminderHour,
                              minute = general.reminderMinute,
                              presets = listOf(16 to 30, 17 to 0, 17 to 30, 18 to 0, 19 to 0),
                              onSave = { h, m ->
                                onSaveGeneralConfig(general.copy(reminderHour = h, reminderMinute = m))
                                onNotifyToast("Đã đặt giờ nhắc Ngày công lúc %02d:%02d".format(h, m))
                              },
                            )
                        },
                      )

                      SettingsDivider()

                      SettingsValueRow(
                        icon = Icons.Rounded.Edit,
                        title = "Sửa nội dung thông báo Ngày công",
                        subtitle =
                          general.reminderCustomTitle.ifBlank { "Hết ca làm · Chốt ngày công hôm nay (Mặc định)" },
                        value = if (general.reminderCustomTitle.isBlank() && general.reminderCustomBody.isBlank()) "Mặc định" else "Đã sửa",
                        valueColor =
                          if (general.reminderCustomTitle.isNotBlank() || general.reminderCustomBody.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                          } else {
                            sem.subtleText
                          },
                        testTag = "edit_work_notif_content",
                        onClick = {
                          activeEditModal =
                            SettingEditModal.NotificationContent(
                              modalTitle = "Sửa thông báo Ngày công",
                              defaultTitleHint = "Hết ca làm · Chốt ngày công hôm nay",
                              defaultBodyHint = "Hôm nay bạn đi làm đủ ngày công, 0.5 công hay nghỉ phép?",
                              currentTitle = general.reminderCustomTitle,
                              currentBody = general.reminderCustomBody,
                              titlePresets =
                                listOf(
                                  "Hết ca làm · Chốt ngày công hôm nay",
                                  "Đến giờ chấm ngày công rồi!",
                                  "Hôm nay bạn đi làm đủ công không?",
                                ),
                              onSave = { newTitle, newBody ->
                                onSaveGeneralConfig(
                                  general.copy(
                                    reminderCustomTitle = newTitle,
                                    reminderCustomBody = newBody,
                                  )
                                )
                                onNotifyToast("Đã cập nhật thông báo Ngày công")
                              },
                            )
                        },
                      )

                      SettingsDivider()

                      Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        OutlinedButton(
                          onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                              ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                              PackageManager.PERMISSION_GRANTED
                            ) {
                              notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                              ReminderScheduler.showReminderNow(context, ReminderKind.WORK_ONLY)
                              onNotifyToast("Đã gửi thông báo Ngày công thử nghiệm!")
                            }
                          },
                          shape = RoundedCornerShape(GlassTokens.RowRadius),
                          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_work_reminder_btn"),
                        ) {
                          Text("Gửi thử thông báo Ngày công")
                        }
                      }
                    }
                  }
                }

                item {
                  GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                      Text(
                        text = "2. Thông báo Tăng ca (riêng)",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = sem.paydayText,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                      )

                      SettingsSwitchRow(
                        title = "Bật thông báo hỏi tăng ca riêng",
                        subtitle = "Gửi riêng một thông báo hỏi có tăng ca không & tích số giờ OT",
                        checked = general.otReminderEnabled,
                        testTag = "switch_ot_reminder",
                        onCheckedChange = { on ->
                          onSaveGeneralConfig(general.copy(otReminderEnabled = on))
                          onNotifyToast(if (on) "Đã bật thông báo Tăng ca riêng" else "Đã tắt thông báo Tăng ca riêng")
                        },
                      )

                      SettingsDivider()

                      SettingsValueRow(
                        icon = Icons.Rounded.Schedule,
                        title = "Giờ nhắc Tăng ca",
                        subtitle = "Thường đặt sau giờ tan ca tăng ca (vd: 20:00, 21:00)",
                        value = "%02d:%02d".format(general.otReminderHour, general.otReminderMinute),
                        valueColor = sem.paydayText,
                        testTag = "reminder_ot_time_row",
                        onClick = {
                          activeEditModal =
                            SettingEditModal.ReminderTime(
                              title = "Chọn giờ nhắc Tăng ca",
                              subtitle = "Thời điểm hỏi hôm nay bạn có tăng ca mấy giờ",
                              hour = general.otReminderHour,
                              minute = general.otReminderMinute,
                              presets = listOf(19 to 30, 20 to 0, 20 to 30, 21 to 0, 21 to 30, 22 to 0),
                              onSave = { h, m ->
                                onSaveGeneralConfig(general.copy(otReminderHour = h, otReminderMinute = m))
                                onNotifyToast("Đã đặt giờ nhắc Tăng ca lúc %02d:%02d".format(h, m))
                              },
                            )
                        },
                      )

                      SettingsDivider()

                      SettingsValueRow(
                        icon = Icons.Rounded.Edit,
                        title = "Sửa nội dung thông báo Tăng ca",
                        subtitle =
                          general.otReminderCustomTitle.ifBlank { "Thông báo tăng ca · Có tăng ca không? (Mặc định)" },
                        value = if (general.otReminderCustomTitle.isBlank() && general.otReminderCustomBody.isBlank()) "Mặc định" else "Đã sửa",
                        valueColor =
                          if (general.otReminderCustomTitle.isNotBlank() || general.otReminderCustomBody.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                          } else {
                            sem.subtleText
                          },
                        testTag = "edit_ot_notif_content",
                        onClick = {
                          activeEditModal =
                            SettingEditModal.NotificationContent(
                              modalTitle = "Sửa thông báo Tăng ca",
                              defaultTitleHint = "Thông báo tăng ca · Có tăng ca không?",
                              defaultBodyHint = "Chọn nhanh số giờ tăng ca hôm nay ngay trên thông báo.",
                              currentTitle = general.otReminderCustomTitle,
                              currentBody = general.otReminderCustomBody,
                              titlePresets =
                                listOf(
                                  "Hôm nay bạn có tăng ca không?",
                                  "Hết giờ tăng ca · Tích số giờ OT",
                                  "Nhắc ghi nhận giờ tăng ca hôm nay",
                                ),
                              onSave = { newTitle, newBody ->
                                onSaveGeneralConfig(
                                  general.copy(
                                    otReminderCustomTitle = newTitle,
                                    otReminderCustomBody = newBody,
                                  )
                                )
                                onNotifyToast("Đã cập nhật thông báo Tăng ca")
                              },
                            )
                        },
                      )

                      SettingsDivider()

                      Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        OutlinedButton(
                          onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                              ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                              PackageManager.PERMISSION_GRANTED
                            ) {
                              notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                              ReminderScheduler.showReminderNow(context, ReminderKind.OVERTIME_ONLY)
                              onNotifyToast("Đã gửi thông báo Tăng ca thử nghiệm!")
                            }
                          },
                          shape = RoundedCornerShape(GlassTokens.RowRadius),
                          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_ot_reminder_btn"),
                        ) {
                          Text("Gửi thử thông báo Tăng ca")
                        }
                      }
                    }
                  }
                }
              }

              // Card 3: Customize default work unit & quick OT hour options shown on notification
              item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Text(
                      text = "Tùy chỉnh nút tích nhanh trên thông báo",
                      style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                      fontWeight = FontWeight.Bold,
                    )

                    Text(
                      text = "Mức ngày công mặc định khi tích 1 chạm",
                      style = MaterialTheme.typography.labelLarge,
                      color = sem.subtleText,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                      SegmentedButton(
                        selected = general.reminderDefaultWorkUnits == 1.0,
                        onClick = { onSaveGeneralConfig(general.copy(reminderDefaultWorkUnits = 1.0)) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("notif_default_work_1"),
                      ) {
                        Text("1 công (Đủ ngày)", maxLines = 1)
                      }
                      SegmentedButton(
                        selected = general.reminderDefaultWorkUnits == 0.5,
                        onClick = { onSaveGeneralConfig(general.copy(reminderDefaultWorkUnits = 0.5)) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("notif_default_work_05"),
                      ) {
                        Text("0.5 công (Nửa ngày)", maxLines = 1)
                      }
                    }

                    Text(
                      text = "Các mốc giờ tăng ca hiển thị sẵn để chọn",
                      style = MaterialTheme.typography.labelLarge,
                      color = sem.subtleText,
                    )
                    val availableOtOptions = listOf(0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 5.0, 6.0)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      availableOtOptions.forEach { hr ->
                        val active = general.reminderQuickOtPresets.contains(hr)
                        FilterChip(
                          selected = active,
                          onClick = {
                            val current = general.reminderQuickOtPresets.toMutableList()
                            if (active) {
                              if (current.size > 1) {
                                current.remove(hr)
                                onSaveGeneralConfig(general.copy(reminderQuickOtPresets = current.sorted()))
                              } else {
                                onNotifyToast("Cần giữ ít nhất 1 mốc giờ tăng ca")
                              }
                            } else {
                              current.add(hr)
                              onSaveGeneralConfig(general.copy(reminderQuickOtPresets = current.distinct().sorted()))
                            }
                          },
                          label = { Text("${Formatters.formatHoursAlways(hr)}h") },
                          modifier = Modifier.testTag("notif_preset_ot_${hr}"),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  activeEditModal?.let { modal ->
    SettingEditBottomSheet(
      modal = modal,
      onDismiss = { activeEditModal = null },
    )
  }

  if (showAddAllowanceSheet || editingAllowanceItem != null) {
    CustomAllowanceBottomSheet(
      initialItem = editingAllowanceItem,
      onDismiss = {
        showAddAllowanceSheet = false
        editingAllowanceItem = null
      },
      onSave = { savedItem ->
        val updated =
          if (editingAllowanceItem == null) {
            salary.customAllowances + savedItem
          } else {
            salary.customAllowances.map { if (it.id == savedItem.id) savedItem else it }
          }
        onSaveSalaryConfig(salary.copy(customAllowances = updated))
        onNotifyToast("Đã lưu phụ cấp \"${savedItem.name}\" (${savedItem.category.label})")
        showAddAllowanceSheet = false
        editingAllowanceItem = null
      },
      onDelete =
        editingAllowanceItem?.let { target ->
          {
            onSaveSalaryConfig(
              salary.copy(customAllowances = salary.customAllowances.filterNot { it.id == target.id })
            )
            onNotifyToast("Đã xóa phụ cấp \"${target.name}\"")
            showAddAllowanceSheet = false
            editingAllowanceItem = null
          }
        },
    )
  }

  uiState.backupPreview?.let { preview ->
    BackupPreviewDialog(
      preview = preview,
      onConfirm = onConfirmRestore,
      onDismiss = onDismissBackupPreview,
    )
  }
}

private fun themeLabel(mode: ThemeMode): String =
  when (mode) {
    ThemeMode.SYSTEM -> "Theo hệ thống"
    ThemeMode.LIGHT -> "Sáng"
    ThemeMode.DARK -> "Tối"
  }

@Composable
private fun SettingsCategoryItemCard(
  section: SettingsSection,
  summary: String,
  onClick: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  GlassCard(
    modifier =
      Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .testTag("settings_section_${section.name.lowercase()}"),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(GlassTokens.RowRadius))
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = section.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = section.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = summary,
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Mở mục ${section.title}",
        tint = sem.subtleText,
      )
    }
  }
}

@Composable
private fun SettingsDivider() {
  HorizontalDivider(
    color = LocalSemanticColors.current.dividerLine,
    modifier = Modifier.padding(horizontal = 16.dp),
  )
}

@Composable
private fun SettingsValueRow(
  title: String,
  subtitle: String,
  value: String,
  onClick: () -> Unit,
  icon: ImageVector? = null,
  valueColor: Color? = null,
  testTag: String? = null,
) {
  val sem = LocalSemanticColors.current
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = sem.subtleText,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
      }
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
          fontWeight = FontWeight.Medium,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = sem.subtleText,
        )
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = value,
        style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        color = valueColor ?: MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.width(4.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = "Chỉnh sửa",
        tint = sem.subtleText.copy(alpha = 0.65f),
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
        fontWeight = FontWeight.Medium,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = LocalSemanticColors.current.subtleText,
      )
    }
    Spacer(modifier = Modifier.width(8.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SettingEditBottomSheet(
  modal: SettingEditModal,
  onDismiss: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sem.glassSurfaceElevated,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (modal) {
        is SettingEditModal.Currency -> {
          var digits by remember(modal) {
            mutableStateOf(if (modal.currentValue == 0L) "" else modal.currentValue.toString())
          }
          Text(modal.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(modal.subtitle, style = MaterialTheme.typography.bodyMedium, color = sem.subtleText)

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            modal.presets.forEach { preset ->
              FilterChip(
                selected = digits.toLongOrNull() == preset,
                onClick = { digits = preset.toString() },
                label = { Text(Formatters.formatVnd(preset)) },
              )
            }
          }

          OutlinedTextField(
            value = digits,
            onValueChange = { input -> digits = input.filter { it.isDigit() }.take(12) },
            label = { Text("Số tiền (VND)") },
            supportingText = {
              val parsed = digits.toLongOrNull() ?: 0L
              Text("Hiển thị: ${Formatters.formatVnd(parsed)}")
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("modal_currency_input"),
          )

          Button(
            onClick = {
              modal.onSave(digits.toLongOrNull() ?: 0L)
              onDismiss()
            },
            shape = RoundedCornerShape(GlassTokens.RowRadius),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("modal_save_btn"),
          ) {
            Text("Lưu thay đổi", fontWeight = FontWeight.Bold)
          }
        }

        is SettingEditModal.DecimalNumber -> {
          var txt by remember(modal) {
            mutableStateOf(Formatters.formatHoursAlways(modal.currentValue).replace(',', '.'))
          }
          Text(modal.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(modal.subtitle, style = MaterialTheme.typography.bodyMedium, color = sem.subtleText)

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            modal.presets.forEach { preset ->
              val label = "${Formatters.formatHoursAlways(preset)} ${modal.unit}".trim()
              FilterChip(
                selected = txt.replace(',', '.').toDoubleOrNull() == preset,
                onClick = { txt = preset.toString() },
                label = { Text(label) },
              )
            }
          }

          OutlinedTextField(
            value = txt,
            onValueChange = { txt = it },
            label = { Text("Giá trị (${modal.unit})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("modal_decimal_input"),
          )

          Button(
            onClick = {
              val v = txt.replace(',', '.').toDoubleOrNull()
              if (v != null) modal.onSave(v)
              onDismiss()
            },
            shape = RoundedCornerShape(GlassTokens.RowRadius),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("modal_save_btn"),
          ) {
            Text("Lưu thay đổi", fontWeight = FontWeight.Bold)
          }
        }

        is SettingEditModal.IntNumber -> {
          var txt by remember(modal) { mutableStateOf(modal.currentValue.toString()) }
          Text(modal.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(modal.subtitle, style = MaterialTheme.typography.bodyMedium, color = sem.subtleText)

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            modal.presets.forEach { preset ->
              val label = if (modal.unit.isBlank()) "Ngày $preset" else "$preset ${modal.unit}"
              FilterChip(
                selected = txt.toIntOrNull() == preset,
                onClick = { txt = preset.toString() },
                label = { Text(label) },
              )
            }
          }

          OutlinedTextField(
            value = txt,
            onValueChange = { input -> txt = input.filter { it.isDigit() }.take(3) },
            label = { Text("Giá trị (${modal.min}–${modal.max})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("modal_int_input"),
          )

          Button(
            onClick = {
              val parsed = txt.toIntOrNull()?.coerceIn(modal.min, modal.max) ?: modal.currentValue
              modal.onSave(parsed)
              onDismiss()
            },
            shape = RoundedCornerShape(GlassTokens.RowRadius),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("modal_save_btn"),
          ) {
            Text("Lưu thay đổi", fontWeight = FontWeight.Bold)
          }
        }

        is SettingEditModal.ReminderTime -> {
          var hourTxt by remember(modal) { mutableStateOf("%02d".format(modal.hour)) }
          var minTxt by remember(modal) { mutableStateOf("%02d".format(modal.minute)) }
          Text(modal.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(modal.subtitle, style = MaterialTheme.typography.bodyMedium, color = sem.subtleText)

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            modal.presets.forEach { (h, m) ->
              FilterChip(
                selected = hourTxt.toIntOrNull() == h && minTxt.toIntOrNull() == m,
                onClick = {
                  hourTxt = "%02d".format(h)
                  minTxt = "%02d".format(m)
                },
                label = { Text("%02d:%02d".format(h, m)) },
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = hourTxt,
              onValueChange = { hourTxt = it.filter { c -> c.isDigit() }.take(2) },
              label = { Text("Giờ (0-23)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = minTxt,
              onValueChange = { minTxt = it.filter { c -> c.isDigit() }.take(2) },
              label = { Text("Phút (0-59)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
          }

          Button(
            onClick = {
              val h = (hourTxt.toIntOrNull() ?: modal.hour).coerceIn(0, 23)
              val m = (minTxt.toIntOrNull() ?: modal.minute).coerceIn(0, 59)
              modal.onSave(h, m)
              onDismiss()
            },
            shape = RoundedCornerShape(GlassTokens.RowRadius),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("modal_save_btn"),
          ) {
            Text("Lưu giờ nhắc", fontWeight = FontWeight.Bold)
          }
        }

        is SettingEditModal.NotificationContent -> {
          var customTitle by remember(modal) { mutableStateOf(modal.currentTitle) }
          var customBody by remember(modal) { mutableStateOf(modal.currentBody) }
          Text(modal.modalTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text(
            text = "Để trống để dùng nội dung tự động theo ngày thường / Chủ nhật / Lễ.",
            style = MaterialTheme.typography.bodyMedium,
            color = sem.subtleText,
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            modal.titlePresets.forEach { preset ->
              FilterChip(
                selected = customTitle == preset,
                onClick = { customTitle = preset },
                label = { Text(preset) },
              )
            }
          }

          OutlinedTextField(
            value = customTitle,
            onValueChange = { customTitle = it },
            label = { Text("Tiêu đề thông báo") },
            placeholder = { Text(modal.defaultTitleHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("notif_custom_title_input"),
          )

          OutlinedTextField(
            value = customBody,
            onValueChange = { customBody = it },
            label = { Text("Nội dung lời nhắc") },
            placeholder = { Text(modal.defaultBodyHint) },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("notif_custom_body_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                modal.onSave("", "")
                onDismiss()
              },
              shape = RoundedCornerShape(GlassTokens.RowRadius),
              modifier = Modifier.height(48.dp).testTag("notif_reset_default_btn"),
            ) {
              Text("Mặc định")
            }
            Button(
              onClick = {
                modal.onSave(customTitle.trim(), customBody.trim())
                onDismiss()
              },
              shape = RoundedCornerShape(GlassTokens.RowRadius),
              modifier = Modifier.weight(1f).height(48.dp).testTag("modal_save_btn"),
            ) {
              Text("Lưu thông báo", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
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
        Text("• Khoản sổ nợ: ${preview.debtRecordsCount} khoản (${preview.debtPaymentsCount} đợt trả)")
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CustomAllowanceBottomSheet(
  initialItem: AllowanceItem?,
  onDismiss: () -> Unit,
  onSave: (AllowanceItem) -> Unit,
  onDelete: (() -> Unit)?,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isNew = initialItem == null

  var name by remember(initialItem) { mutableStateOf(initialItem?.name ?: "") }
  var category by remember(initialItem) { mutableStateOf(initialItem?.category ?: AllowanceCategory.POSITION) }
  var digits by remember(initialItem) {
    mutableStateOf(if (initialItem == null || initialItem.amount == 0L) "" else initialItem.amount.toString())
  }
  var prorateByWork by remember(initialItem) { mutableStateOf(initialItem?.prorateByWork ?: true) }
  var taxable by remember(initialItem) {
    mutableStateOf(initialItem?.taxable ?: AllowanceCategory.POSITION.defaultTaxable)
  }
  var includeInOt by remember(initialItem) { mutableStateOf(initialItem?.includeInOvertimeBase ?: false) }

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
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (isNew) "Thêm phụ cấp khác & phân loại" else "Chỉnh sửa phụ cấp",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )

      // Quick templates
      Text(
        text = "Gợi ý nhanh",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(
          Triple("Phụ cấp chức vụ", AllowanceCategory.POSITION, true),
          Triple("Phụ cấp độc hại", AllowanceCategory.HAZARD, false),
          Triple("Hỗ trợ điện thoại", AllowanceCategory.PHONE_TRAVEL, false),
          Triple("Phụ cấp nhà trọ", AllowanceCategory.HOUSING_TRANSPORT, true),
          Triple("Phụ cấp kỹ thuật", AllowanceCategory.TECHNICAL, true),
          Triple("Hỗ trợ con nhỏ", AllowanceCategory.OTHER, true),
        ).forEach { (presetName, presetCat, presetTax) ->
          FilterChip(
            selected = name == presetName,
            onClick = {
              name = presetName
              category = presetCat
              taxable = presetTax
            },
            label = { Text(presetName) },
          )
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Tên khoản phụ cấp") },
        placeholder = { Text("Ví dụ: Phụ cấp chức vụ, độc hại...") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("custom_allowance_name_input"),
      )

      Text(
        text = "Phân loại phụ cấp",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AllowanceCategory.entries.forEach { cat ->
          FilterChip(
            selected = category == cat,
            onClick = {
              category = cat
              if (isNew) taxable = cat.defaultTaxable
            },
            label = { Text(cat.label) },
            modifier = Modifier.testTag("allowance_cat_${cat.name.lowercase()}"),
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(200_000L, 300_000L, 500_000L, 1_000_000L, 1_500_000L).forEach { preset ->
          FilterChip(
            selected = digits.toLongOrNull() == preset,
            onClick = { digits = preset.toString() },
            label = { Text(Formatters.formatVnd(preset)) },
          )
        }
      }

      OutlinedTextField(
        value = digits,
        onValueChange = { input -> digits = input.filter { it.isDigit() }.take(12) },
        label = { Text("Số tiền hàng tháng (VND)") },
        supportingText = {
          val parsed = digits.toLongOrNull() ?: 0L
          Text("Hiển thị: ${Formatters.formatVnd(parsed)}")
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag("custom_allowance_amount_input"),
      )

      Text(
        text = "Cách tính theo ngày công",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = prorateByWork,
          onClick = { prorateByWork = true },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          modifier = Modifier.testTag("allowance_prorate_btn"),
        ) {
          Text("Theo tỷ lệ công", maxLines = 1)
        }
        SegmentedButton(
          selected = !prorateByWork,
          onClick = { prorateByWork = false },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          modifier = Modifier.testTag("allowance_fixed_btn"),
        ) {
          Text("Cố định tháng", maxLines = 1)
        }
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { taxable = !taxable }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Miễn thuế TNCN", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            text =
              if (!taxable) "Khoản này không tính vào thu nhập chịu thuế"
              else "Khoản này có tính vào thu nhập chịu thuế",
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
        }
        Switch(
          checked = !taxable,
          onCheckedChange = { exempt -> taxable = !exempt },
          modifier = Modifier.testTag("allowance_tax_exempt_switch"),
        )
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { includeInOt = !includeInOt }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Cộng vào đơn giá tăng ca", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
          Text(
            text = "Tính chung cùng lương cơ bản khi chia đơn giá OT/giờ",
            style = MaterialTheme.typography.labelSmall,
            color = sem.subtleText,
          )
        }
        Switch(
          checked = includeInOt,
          onCheckedChange = { includeInOt = it },
          modifier = Modifier.testTag("allowance_ot_base_switch"),
        )
      }

      val parsedAmount = digits.toLongOrNull() ?: 0L
      val canSave = name.isNotBlank() && parsedAmount > 0L

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (onDelete != null) {
          OutlinedButton(
            onClick = onDelete,
            shape = RoundedCornerShape(GlassTokens.RowRadius),
            border = BorderStroke(1.dp, sem.deductionNegative.copy(alpha = 0.5f)),
            modifier = Modifier.height(48.dp).testTag("delete_custom_allowance_modal_btn"),
          ) {
            Text("Xóa", color = sem.deductionNegative)
          }
        }
        Button(
          onClick = {
            onSave(
              AllowanceItem(
                id = initialItem?.id ?: UUID.randomUUID().toString().take(8),
                name = name.trim(),
                amount = parsedAmount,
                taxable = taxable,
                category = category,
                prorateByWork = prorateByWork,
                includeInOvertimeBase = includeInOt,
              )
            )
          },
          enabled = canSave,
          shape = RoundedCornerShape(GlassTokens.RowRadius),
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_custom_allowance_btn"),
        ) {
          Text("Lưu phụ cấp", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
