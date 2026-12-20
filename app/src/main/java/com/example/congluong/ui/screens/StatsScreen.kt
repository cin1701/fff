package com.example.congluong.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import kotlin.math.max
import kotlin.math.round

@Composable
fun StatsScreen(
  uiState: CongLuongUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSaveGeneralConfig: (GeneralConfig) -> Unit,
  onNotifyToast: (String) -> Unit,
  onOpenLaborRights: () -> Unit = {},
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val stats = uiState.stats
  val general = uiState.generalConfig
  val quota = general.annualLeaveQuota.coerceAtLeast(1.0)
  val usedRatio = (stats.annualLeaveUsedYtd / quota).toFloat().coerceIn(0f, 1f)
  var showAnnualLeaveSheet by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxSize()) {
    FrostedScreenHeader(
      title = "Thống kê",
      subtitle = "Tổng hợp công, phép năm & thu nhập đồng bộ 100%",
      monthLabel = stats.monthKey.displayLabel(),
      onPreviousMonth = onPreviousMonth,
      onNextMonth = onNextMonth,
      metricLabel = "Phép còn: ${Formatters.formatHoursAlways(stats.annualLeaveRemaining)} ngày",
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
        GlassCard(modifier = Modifier.fillMaxWidth().testTag("stats_finance_card"), elevated = true) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Tóm tắt Thu nhập – Khấu trừ – Thực lãnh",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            FinanceSummaryRow("Tổng thu nhập", Formatters.formatVnd(stats.grossIncome), sem.incomePositive)
            FinanceSummaryRow("Tổng khấu trừ", "-${Formatters.formatVnd(stats.totalDeductions)}", sem.deductionNegative)
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(GlassTokens.RowRadius))
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                  .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Thực lãnh",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = Formatters.formatVnd(stats.netPay),
                  style = MonoTabularStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            HorizontalDivider(color = sem.dividerLine)

            Column(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(GlassTokens.RowRadius))
                  .background(sem.rowDaySurface)
                  .padding(12.dp)
                  .testTag("stats_full_month_no_ot_box"),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Lương làm đủ ${stats.standardWorkDays} công (chưa tăng ca)",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Thu nhập đủ tháng",
                  style = MaterialTheme.typography.bodySmall,
                  color = sem.subtleText,
                )
                Text(
                  text = Formatters.formatVnd(stats.fullMonthGrossWithoutOt),
                  style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                  color = sem.incomePositive,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Khấu trừ dự kiến (BHXH, thuế)",
                  style = MaterialTheme.typography.bodySmall,
                  color = sem.subtleText,
                )
                Text(
                  text = "-${Formatters.formatVnd(stats.fullMonthDeductionsWithoutOt)}",
                  style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                  color = sem.deductionNegative,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Thực lãnh đủ tháng (chưa OT)",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = Formatters.formatVnd(stats.fullMonthNetWithoutOt),
                  style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      item {
        val hasPenalty = stats.attendancePenaltyDays > 0
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("stats_attendance_alert"),
          containerColor = if (hasPenalty) sem.warningSurface else sem.todaySurface,
          borderColor = if (hasPenalty) sem.warningText.copy(alpha = 0.40f) else sem.todayBorder.copy(alpha = 0.40f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = if (hasPenalty) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = if (hasPenalty) sem.warningText else sem.todayText,
              modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text =
                  if (hasPenalty) "Cảnh báo mất thưởng chuyên cần"
                  else "Trạng thái chuyên cần: Đạt",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
                color = if (hasPenalty) sem.warningText else sem.todayText,
              )
              Text(
                text =
                  if (hasPenalty) {
                    "Tháng này có ${stats.attendancePenaltyDays} ngày nghỉ trừ chuyên cần (VR, PB hoặc KP)."
                  } else {
                    "Không có ngày nghỉ VR, PB hoặc KP trong kỳ công này."
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasPenalty) sem.warningText else sem.todayText,
              )
            }
          }
        }
      }

      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("stats_annual_leave_card"),
          onClick = { showAnnualLeaveSheet = true },
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.BeachAccess,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Phép năm (PN) năm ${stats.monthKey.year}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = "Còn ${Formatters.formatHoursAlways(stats.annualLeaveRemaining)} ngày",
                  style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = "Chỉnh sửa số ngày phép năm",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(16.dp),
                )
              }
            }

            LinearProgressIndicator(
              progress = { usedRatio },
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Tháng này: ${Formatters.formatHoursAlways(stats.annualLeaveUsedInMonth)} ngày",
                style = MaterialTheme.typography.labelSmall,
                color = sem.subtleText,
              )
              Text(
                text =
                  "Đã nghỉ: ${Formatters.formatHoursAlways(stats.annualLeaveUsedYtd)} / " +
                    "${Formatters.formatHoursAlways(general.annualLeaveQuota)} ngày",
                style = MaterialTheme.typography.labelSmall,
                color = sem.subtleText,
              )
            }

            Text(
              text =
                if (general.annualLeaveUsedOffset > 0.0) {
                  "Gồm ${Formatters.formatHoursAlways(general.annualLeaveUsedOffset)} ngày đã nghỉ trước đó · Chạm để chỉnh sửa"
                } else {
                  "Chạm vào thẻ để chỉnh sửa hạn mức hoặc số ngày đã nghỉ"
                },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            )
          }
        }
      }

      item {
        GlassCard(modifier = Modifier.fillMaxWidth().testTag("stats_day_night_card")) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Tổng hợp Công & Giờ (Tách Ca ngày / Ca đêm)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              DayNightStatTile(
                title = "Ngày công",
                unit = "công",
                dayValue = stats.dayShiftWorkUnits,
                nightValue = stats.nightShiftWorkUnits,
                modifier = Modifier.weight(1f),
              )
              DayNightStatTile(
                title = "Tăng ca",
                unit = "giờ",
                dayValue = stats.dayShiftOtHours,
                nightValue = stats.nightShiftOtHours,
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              DayNightStatTile(
                title = "Chủ nhật",
                unit = "giờ",
                dayValue = stats.dayShiftSundayHours,
                nightValue = stats.nightShiftSundayHours,
                modifier = Modifier.weight(1f),
              )
              DayNightStatTile(
                title = "Làm lễ",
                unit = "giờ",
                dayValue = stats.dayShiftHolidayHours,
                nightValue = stats.nightShiftHolidayHours,
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Nghỉ hưởng lương (PN/PL): ${Formatters.formatHoursAlways(stats.paidLeaveDays)} ngày",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Nghỉ không lương: ${Formatters.formatHoursAlways(stats.unpaidLeaveDays)} ngày",
                style = MaterialTheme.typography.labelSmall,
                color = sem.warningText,
              )
            }
          }
        }
      }

      // OT Statutory Limit Tracker (40h/month · 200-300h/year)
      item {
        val monthCap = stats.monthlyOtCapHours.coerceAtLeast(1.0)
        val yearCap = stats.annualOtCapHours.coerceAtLeast(1.0)
        val monthRatio = (stats.otHoursInMonth / monthCap).toFloat().coerceIn(0f, 1f)
        val yearRatio = (stats.otHoursYtd / yearCap).toFloat().coerceIn(0f, 1f)
        val overMonth = stats.otHoursInMonth > monthCap
        val overYear = stats.otHoursYtd > yearCap

        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("stats_ot_limit_card"),
          borderColor = if (overMonth || overYear) sem.warningText.copy(alpha = 0.45f) else sem.glassBorder,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Schedule,
                  contentDescription = null,
                  tint = if (overMonth || overYear) sem.warningText else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Giới hạn làm thêm giờ (OT)",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              Text(
                text = if (overMonth || overYear) "Vượt trần" else "Trong chuẩn",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (overMonth || overYear) sem.warningText else sem.todayText,
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tháng này (trần 40 giờ)", style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
                Text(
                  text = "${Formatters.formatHoursAlways(stats.otHoursInMonth)} / 40 giờ",
                  style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                  color = if (overMonth) sem.warningText else MaterialTheme.colorScheme.onSurface,
                )
              }
              LinearProgressIndicator(
                progress = { monthRatio },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = if (overMonth) sem.warningText else MaterialTheme.colorScheme.primary,
                trackColor = (if (overMonth) sem.warningText else MaterialTheme.colorScheme.primary).copy(alpha = 0.15f),
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                  "Lũy kế năm ${stats.monthKey.year} (trần ${stats.annualOtCapHours.toInt()} giờ)",
                  style = MaterialTheme.typography.labelSmall,
                  color = sem.subtleText,
                )
                Text(
                  text = "${Formatters.formatHoursAlways(stats.otHoursYtd)} / ${stats.annualOtCapHours.toInt()} giờ",
                  style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                  color = if (overYear) sem.warningText else MaterialTheme.colorScheme.onSurface,
                )
              }
              LinearProgressIndicator(
                progress = { yearRatio },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = if (overYear) sem.warningText else sem.todayText,
                trackColor = (if (overYear) sem.warningText else sem.todayText).copy(alpha = 0.15f),
              )
            }
          }
        }
      }

      // 2026 Labor Rights & Benefit Calculators Entry Card
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("stats_labor_rights_card"),
          onClick = onOpenLaborRights,
          borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .size(42.dp)
                  .clip(RoundedCornerShape(GlassTokens.RowRadius))
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Gavel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Quyền lợi Người lao động 2026",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  "NLĐ 10,5% · Cty 21,5% (${Formatters.formatVnd(stats.employerInsuranceAmount)}) · " +
                    "15 quyền lợi & máy tính trợ cấp",
                style = MaterialTheme.typography.labelSmall,
                color = sem.subtleText,
              )
            }
          }
        }
      }
    }
  }

  if (showAnnualLeaveSheet) {
    AnnualLeaveEditBottomSheet(
      year = stats.monthKey.year,
      currentQuota = general.annualLeaveQuota,
      currentOffset = general.annualLeaveUsedOffset,
      usedInAttendanceRecords = (stats.annualLeaveUsedYtd - general.annualLeaveUsedOffset).coerceAtLeast(0.0),
      onDismiss = { showAnnualLeaveSheet = false },
      onSave = { newQuota, newOffset ->
        onSaveGeneralConfig(
          general.copy(
            annualLeaveQuota = newQuota,
            annualLeaveUsedOffset = newOffset,
          )
        )
        val remaining = max(0.0, newQuota - ((stats.annualLeaveUsedYtd - general.annualLeaveUsedOffset).coerceAtLeast(0.0) + newOffset))
        onNotifyToast(
          "Đã lưu phép năm: hạn mức ${Formatters.formatHoursAlways(newQuota)} ngày, còn ${Formatters.formatHoursAlways(remaining)} ngày"
        )
        showAnnualLeaveSheet = false
      },
    )
  }
}

@Composable
private fun FinanceSummaryRow(
  label: String,
  amount: String,
  color: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = LocalSemanticColors.current.subtleText)
    Text(amount, style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = color)
  }
}

@Composable
private fun DayNightStatTile(
  title: String,
  unit: String,
  dayValue: Double,
  nightValue: Double,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(GlassTokens.RowRadius))
        .background(sem.rowDaySurface)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text(text = title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Ngày", style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
      }
      Text(
        text = "${Formatters.formatHoursAlways(dayValue)} $unit",
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.NightsStay, contentDescription = null, tint = sem.rowNightAccent, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Đêm", style = MaterialTheme.typography.labelSmall, color = sem.rowNightAccent)
      }
      Text(
        text = "${Formatters.formatHoursAlways(nightValue)} $unit",
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = sem.rowNightAccent,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AnnualLeaveEditBottomSheet(
  year: Int,
  currentQuota: Double,
  currentOffset: Double,
  usedInAttendanceRecords: Double,
  onDismiss: () -> Unit,
  onSave: (newQuota: Double, newOffset: Double) -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var quotaText by remember(currentQuota) { mutableStateOf(formatLeaveDecimal(currentQuota)) }
  var offsetText by remember(currentOffset) { mutableStateOf(formatLeaveDecimal(currentOffset)) }

  val parsedQuota = quotaText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 60.0) ?: currentQuota
  val parsedOffset = offsetText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 60.0) ?: 0.0
  val previewTotalUsed = (usedInAttendanceRecords + parsedOffset).coerceAtLeast(0.0)
  val previewRemaining = max(0.0, parsedQuota - previewTotalUsed)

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
        text = "Chỉnh sửa Phép năm ($year)",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "Điều chỉnh tổng số ngày phép năm và số ngày đã nghỉ trước khi dùng ứng dụng",
        style = MaterialTheme.typography.bodyMedium,
        color = sem.subtleText,
      )

      Text(
        text = "Tổng số ngày phép năm (12 / 14 / 16 · +1 ngày/5 năm thâm niên)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(
          12.0 to "12 ngày (Thường)",
          14.0 to "14 ngày (Nặng nhọc)",
          16.0 to "16 ngày (Độc hại)",
          13.0 to "13 ngày (+5 năm)",
          15.0 to "15 ngày",
          18.0 to "18 ngày",
        ).forEach { (preset, label) ->
          FilterChip(
            selected = parsedQuota == preset,
            onClick = { quotaText = formatLeaveDecimal(preset) },
            label = { Text(label) },
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(
          onClick = {
            val next = roundStepHalf((parsedQuota - 0.5).coerceIn(0.0, 60.0))
            quotaText = formatLeaveDecimal(next)
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("leave_quota_minus_btn"),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = "Giảm 0,5 ngày phép năm")
        }
        OutlinedTextField(
          value = quotaText,
          onValueChange = { quotaText = it },
          label = { Text("Hạn mức phép năm (ngày)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("sheet_leave_quota_input"),
        )
        IconButton(
          onClick = {
            val next = roundStepHalf((parsedQuota + 0.5).coerceIn(0.0, 60.0))
            quotaText = formatLeaveDecimal(next)
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("leave_quota_plus_btn"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Tăng 0,5 ngày phép năm")
        }
      }

      // Section 2: Pre-existing / prior used leave offset
      Text(
        text = "Số ngày đã nghỉ trước đó (ngoài bảng công)",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(0.0, 1.0, 2.0, 3.0, 5.0).forEach { preset ->
          FilterChip(
            selected = parsedOffset == preset,
            onClick = { offsetText = formatLeaveDecimal(preset) },
            label = { Text("${formatLeaveDecimal(preset)} ngày") },
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        IconButton(
          onClick = {
            val next = roundStepHalf((parsedOffset - 0.5).coerceIn(0.0, 60.0))
            offsetText = formatLeaveDecimal(next)
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("leave_offset_minus_btn"),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = "Giảm 0,5 ngày đã nghỉ trước đó")
        }
        OutlinedTextField(
          value = offsetText,
          onValueChange = { offsetText = it },
          label = { Text("Đã nghỉ trước đó (ngày)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("sheet_leave_offset_input"),
        )
        IconButton(
          onClick = {
            val next = roundStepHalf((parsedOffset + 0.5).coerceIn(0.0, 60.0))
            offsetText = formatLeaveDecimal(next)
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("leave_offset_plus_btn"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Tăng 0,5 ngày đã nghỉ trước đó")
        }
      }

      // Live summary box
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GlassTokens.RowRadius))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "Tóm tắt sau khi lưu",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text =
            "Đã nghỉ trên bảng công: ${Formatters.formatHoursAlways(usedInAttendanceRecords)} ngày" +
              if (parsedOffset > 0.0) " + Trước đó: ${Formatters.formatHoursAlways(parsedOffset)} ngày" else "",
          style = MaterialTheme.typography.labelSmall,
          color = sem.subtleText,
        )
        Text(
          text =
            "Còn lại: ${Formatters.formatHoursAlways(previewRemaining)} / ${Formatters.formatHoursAlways(parsedQuota)} ngày",
          style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Button(
        onClick = { onSave(parsedQuota, parsedOffset) },
        shape = RoundedCornerShape(GlassTokens.RowRadius),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_annual_leave_btn"),
      ) {
        Text("Lưu số ngày phép năm", fontWeight = FontWeight.Bold)
      }
    }
  }
}

private fun roundStepHalf(value: Double): Double = round(value * 2.0) / 2.0

private fun formatLeaveDecimal(value: Double): String {
  val asLong = value.toLong()
  return if (value == asLong.toDouble()) asLong.toString() else value.toString()
}
