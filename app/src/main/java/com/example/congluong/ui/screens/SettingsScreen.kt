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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarToday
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
import com.example.ui.theme.MonoTabularStyle
import kotlin.math.roundToLong

private enum class SettingsSection(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
) {
  APPEARANCE_CYCLE("Giao diện & Chu kỳ công", "Chế độ sáng/tối, công chuẩn, ngày lương", Icons.Rounded.Palette),
  SALARY_ALLOWANCE("Mức lương & Phụ cấp", "Lương cơ bản, tay nghề, chuyên cần, ăn ca", Icons.Rounded.AccountBalanceWallet),
  OVERTIME_RATES("Hệ số Tăng ca & Ca đêm", "8 mức hệ số ngày, đêm, Chủ nhật, Lễ", Icons.Rounded.Percent),
  DEDUCTIONS_TAX("Khấu trừ & Thuế TNCN", "BHXH 10,5%, truy thu BHYT, thuế 2026", Icons.Rounded.ReceiptLong),
  LEAVE_BACKUP("Phép năm & Sao lưu JSON", "Hạn mức phép, gửi Gmail, khôi phục dữ liệu", Icons.Rounded.Backup),
  REMINDER("Nhắc chấm công hàng ngày", "Bật thông báo và khung giờ nhắc mỗi ngày", Icons.Rounded.NotificationsActive),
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
    val hour: Int,
    val minute: Int,
    val onSave: (Int, Int) -> Unit,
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
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val sem = LocalSemanticColors.current
  val general = uiState.generalConfig
  val salary = uiState.salaryConfig

  var currentSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
  var activeEditModal by remember { mutableStateOf<SettingEditModal?>(null) }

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
                if (salary.skillAllowance > 0L) {
                  "Lương CB ${Formatters.formatVnd(salary.baseSalary)} · Tay nghề ${Formatters.formatVnd(salary.skillAllowance)}"
                } else {
                  "Lương CB ${Formatters.formatVnd(salary.baseSalary)} · Chuyên cần ${Formatters.formatVnd(salary.attendanceBonus)}"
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
                "Phép năm ${Formatters.formatHoursAlways(general.annualLeaveQuota)} ngày" +
                  (general.lastBackupAt?.let { " · Backup $it" } ?: " · Xuất/nhập JSON"),
              onClick = { currentSection = SettingsSection.LEAVE_BACKUP },
            )
          }
          item {
            SettingsCategoryItemCard(
              section = SettingsSection.REMINDER,
              summary =
                if (general.reminderEnabled) {
                  "Đang bật · Nhắc lúc %02d:%02d mỗi ngày".format(general.reminderHour, general.reminderMinute)
                } else {
                  "Đang tắt · Chạm để bật nhắc chấm công"
                },
              onClick = { currentSection = SettingsSection.REMINDER },
            )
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
                      title = "Phụ cấp ăn ca",
                      subtitle = "Miễn thuế TNCN tối đa 730.000 ₫/tháng",
                      value = Formatters.formatVnd(salary.mealAllowance),
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Phụ cấp ăn ca",
                            subtitle = "Phụ cấp cơm trưa / ăn ca hàng tháng",
                            currentValue = salary.mealAllowance,
                            presets = listOf(0L, 500_000L, 730_000L, 1_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(mealAllowance = it)) },
                          )
                      },
                    )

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
                      title = "Phụ cấp khác",
                      subtitle = "Chức vụ, kỹ thuật, độc hại...",
                      value = Formatters.formatVnd(salary.otherAllowance),
                      onClick = {
                        activeEditModal =
                          SettingEditModal.Currency(
                            title = "Phụ cấp khác",
                            subtitle = "Tổng các khoản phụ cấp cố định bổ sung",
                            currentValue = salary.otherAllowance,
                            presets = listOf(0L, 300_000L, 500_000L, 1_000_000L),
                            onSave = { onSaveSalaryConfig(salary.copy(otherAllowance = it)) },
                          )
                      },
                    )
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
                            presets = listOf(12.0, 14.0, 15.0, 16.0),
                            onSave = { v -> onSaveGeneralConfig(general.copy(annualLeaveQuota = v.coerceIn(0.0, 60.0))) },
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
                      title = "Bật nhắc chấm công hàng ngày",
                      subtitle = "Gửi thông báo tự động đúng khung giờ đã chọn",
                      checked = general.reminderEnabled,
                      testTag = "switch_reminder",
                      onCheckedChange = { turnOn ->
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
                    )

                    SettingsDivider()

                    SettingsValueRow(
                      icon = Icons.Rounded.Schedule,
                      title = "Khung giờ nhắc chấm công",
                      subtitle = "Chạm để chọn giờ & phút nhắc nhở",
                      value = "%02d:%02d".format(general.reminderHour, general.reminderMinute),
                      valueColor = MaterialTheme.colorScheme.primary,
                      onClick = {
                        activeEditModal =
                          SettingEditModal.ReminderTime(
                            hour = general.reminderHour,
                            minute = general.reminderMinute,
                            onSave = { h, m ->
                              onSaveGeneralConfig(general.copy(reminderHour = h, reminderMinute = m))
                              onNotifyToast("Đã đặt giờ nhắc lúc %02d:%02d".format(h, m))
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
                            ReminderScheduler.showReminderNow(context)
                            onNotifyToast("Đã gửi thông báo nhắc chấm công thử nghiệm!")
                          }
                        },
                        shape = RoundedCornerShape(GlassTokens.RowRadius),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_reminder_btn"),
                      ) {
                        Text("Gửi thông báo thử nghiệm ngay")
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
          Text("Chọn khung giờ nhắc chấm công", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text("Chọn nhanh khung giờ hoặc nhập trực tiếp", style = MaterialTheme.typography.bodyMedium, color = sem.subtleText)

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(17 to 30, 18 to 0, 20 to 0, 21 to 0, 22 to 0).forEach { (h, m) ->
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
