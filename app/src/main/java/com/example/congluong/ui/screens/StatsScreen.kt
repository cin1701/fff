package com.example.congluong.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle

@Composable
fun StatsScreen(
  uiState: CongLuongUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val stats = uiState.stats
  val quota = uiState.generalConfig.annualLeaveQuota.coerceAtLeast(1.0)
  val usedRatio = (stats.annualLeaveUsedYtd / quota).toFloat().coerceIn(0f, 1f)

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
        GlassCard(modifier = Modifier.fillMaxWidth().testTag("stats_annual_leave_card")) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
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
              Text(
                text = "Còn ${Formatters.formatHoursAlways(stats.annualLeaveRemaining)} ngày",
                style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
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
                text = "Từ đầu năm: ${Formatters.formatHoursAlways(stats.annualLeaveUsedYtd)} / ${Formatters.formatHoursAlways(quota)} ngày",
                style = MaterialTheme.typography.labelSmall,
                color = sem.subtleText,
              )
            }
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
    }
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
