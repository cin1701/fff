package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.LeaveCode
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.TimesheetRowModel
import com.example.congluong.ui.TimesheetTotals
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle

@Composable
fun TimesheetScreen(
  uiState: CongLuongUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenHolidayModal: () -> Unit,
  onExportCsv: () -> Unit,
  onRowClick: (TimesheetRowModel) -> Unit,
  onPendingScrollHandled: () -> Unit,
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val listState = rememberLazyListState()

  LaunchedEffect(uiState.pendingScrollDateIso, uiState.timesheetRows) {
    val target = uiState.pendingScrollDateIso ?: return@LaunchedEffect
    val idx = uiState.timesheetRows.indexOfFirst { it.date.toIsoString() == target }
    if (idx >= 0) {
      listState.animateScrollToItem(idx)
      onPendingScrollHandled()
    }
  }

  Column(modifier = modifier.fillMaxSize()) {
    FrostedScreenHeader(
      title = "Bảng công",
      subtitle = "Chạm vào ngày để chấm công nhanh Ca ngày / Ca đêm",
      monthLabel = uiState.selectedMonth.displayLabel(),
      onPreviousMonth = onPreviousMonth,
      onNextMonth = onNextMonth,
      metricLabel = "Dự kiến: ${Formatters.formatVnd(uiState.payslip.netPay)}",
      actions = {
        IconButton(
          onClick = onOpenHolidayModal,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("open_holidays_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Celebration,
            contentDescription = "Tra cứu ngày lễ",
            tint = sem.holidayText,
          )
        }
        IconButton(
          onClick = onExportCsv,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("export_csv_btn"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FileDownload,
            contentDescription = "Xuất bảng công CSV",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      },
    )

    // Compact Uniform Legend Bar
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LegendChip(icon = Icons.Rounded.WbSunny, label = "Ngày", tint = MaterialTheme.colorScheme.primary)
      LegendChip(icon = Icons.Rounded.NightsStay, label = "Đêm", tint = sem.rowNightAccent)
      LegendDot(color = sem.todayBorder, label = "Hôm nay")
      LegendDot(color = sem.holidayText, label = "Lễ/Bù")
      LegendDot(color = sem.paydayText, label = "Lương mùng ${uiState.generalConfig.payday}")
    }

    // 6-Column Header
    TimesheetColumnHeader(
      modifier = Modifier.padding(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 2.dp),
    )

    // Scrollable Vertical 6-Column Grid
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 4.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items(
        items = uiState.timesheetRows,
        key = { it.date.toIsoString() },
      ) { row ->
        TimesheetDayRow(
          row = row,
          onClick = { onRowClick(row) },
        )
      }
    }

    // Sticky Real-Time Total Row above Floating Bottom Nav
    TimesheetStickyTotalBar(
      totals = uiState.timesheetTotals,
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(
            start = GlassTokens.ScreenHorizontalPadding,
            end = GlassTokens.ScreenHorizontalPadding,
            top = 4.dp,
            bottom = bottomContentPadding + 6.dp,
          ),
    )
  }
}

@Composable
private fun LegendChip(
  icon: ImageVector,
  label: String,
  tint: Color,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
    Spacer(modifier = Modifier.width(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = LocalSemanticColors.current.subtleText,
    )
  }
}

@Composable
private fun LegendDot(
  color: Color,
  label: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = LocalSemanticColors.current.subtleText,
    )
  }
}

@Composable
private fun TimesheetColumnHeader(modifier: Modifier = Modifier) {
  val sem = LocalSemanticColors.current
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    color = sem.glassSurfaceElevated,
    border = BorderStroke(1.dp, sem.glassBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Ngày", modifier = Modifier.weight(1.4f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sem.subtleText)
      Text("Thứ", modifier = Modifier.weight(0.65f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sem.subtleText, textAlign = TextAlign.Center)
      Text("Công", modifier = Modifier.weight(0.95f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sem.subtleText, textAlign = TextAlign.End)
      Text("T.Ca", modifier = Modifier.weight(0.85f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sem.subtleText, textAlign = TextAlign.End)
      Text("CN", modifier = Modifier.weight(0.85f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sem.subtleText, textAlign = TextAlign.End)
      Text("Lễ", modifier = Modifier.weight(0.85f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sem.subtleText, textAlign = TextAlign.End)
    }
  }
}

@Composable
private fun TimesheetDayRow(
  row: TimesheetRowModel,
  onClick: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val rec = row.record
  val isNight = rec?.shift == ShiftType.NIGHT
  val isHoliday = row.holiday != null
  val isSunday = row.date.isSunday()
  val leave = LeaveCode.fromCode(rec?.leaveCode)

  val rowBg =
    when {
      row.isToday -> sem.todaySurface
      isNight -> sem.rowNightSurface
      isHoliday -> sem.holidaySurface
      else -> sem.rowDaySurface
    }

  val border =
    when {
      row.isToday -> BorderStroke(1.5.dp, sem.todayBorder)
      isNight -> BorderStroke(1.dp, sem.rowNightAccent.copy(alpha = 0.35f))
      isHoliday -> BorderStroke(1.dp, sem.holidayText.copy(alpha = 0.25f))
      else -> BorderStroke(1.dp, sem.glassBorder)
    }

  val dateTextColor =
    when {
      isHoliday -> sem.holidayText
      row.isToday -> sem.todayText
      isSunday -> sem.holidayText.copy(alpha = 0.85f)
      isNight -> sem.rowNightAccent
      else -> MaterialTheme.colorScheme.onSurface
    }

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(GlassTokens.RowRadius))
        .clickable(onClick = onClick)
        .testTag("day_row_${row.date.toIsoString()}"),
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    color = rowBg,
    border = border,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1.4f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "%02d/%02d".format(row.date.day, row.date.month),
            style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            color = dateTextColor,
            maxLines = 1,
          )
          if (isNight) {
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
              imageVector = Icons.Rounded.NightsStay,
              contentDescription = "Ca đêm",
              tint = sem.rowNightAccent,
              modifier = Modifier.size(13.dp),
            )
          }
          if (row.isPayday) {
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
              imageVector = Icons.Rounded.Payments,
              contentDescription = "Ngày nhận lương",
              tint = sem.paydayText,
              modifier = Modifier.size(13.dp),
            )
          }
        }
        val subText =
          when {
            row.holiday != null -> row.holiday.name
            row.isPayday -> "Lãnh lương · ${row.lunar.shortLabel()} ÂL"
            else -> "${row.lunar.shortLabel()} ÂL"
          }
        Text(
          text = subText,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = if (isHoliday) sem.holidayText else if (row.isPayday) sem.paydayText else sem.subtleText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Text(
        text = Formatters.shortWeekdayVi(row.date),
        modifier = Modifier.weight(0.65f),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        fontWeight = if (isSunday || isHoliday) FontWeight.Bold else FontWeight.Medium,
        color = if (isSunday || isHoliday) sem.holidayText else sem.subtleText,
        textAlign = TextAlign.Center,
      )

      Box(modifier = Modifier.weight(0.95f), contentAlignment = Alignment.CenterEnd) {
        if (leave != null) {
          val badgeBg =
            if (leave.isPaid) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            else sem.warningSurface
          val badgeFg =
            if (leave.isPaid) MaterialTheme.colorScheme.primary
            else sem.warningText
          Box(
            modifier =
              Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(badgeBg)
                .padding(horizontal = 6.dp, vertical = 2.dp),
          ) {
            Text(
              text = leave.code,
              style = MonoTabularStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
              color = badgeFg,
            )
          }
        } else {
          val workVal = rec?.workUnits ?: 0.0
          Text(
            text = Formatters.formatHoursOrUnits(workVal),
            style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (workVal > 0) FontWeight.Bold else FontWeight.Normal),
            color = if (workVal > 0) (if (isNight) sem.rowNightAccent else MaterialTheme.colorScheme.onSurface) else sem.subtleText,
            textAlign = TextAlign.End,
          )
        }
      }

      val otVal = rec?.otHours ?: 0.0
      Text(
        text = Formatters.formatHoursOrUnits(otVal),
        modifier = Modifier.weight(0.85f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (otVal > 0) FontWeight.SemiBold else FontWeight.Normal),
        color = if (otVal > 0) MaterialTheme.colorScheme.primary else sem.subtleText,
        textAlign = TextAlign.End,
      )

      val sunVal = rec?.sundayHours ?: 0.0
      Text(
        text = Formatters.formatHoursOrUnits(sunVal),
        modifier = Modifier.weight(0.85f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (sunVal > 0) FontWeight.SemiBold else FontWeight.Normal),
        color = if (sunVal > 0) sem.paydayText else sem.subtleText,
        textAlign = TextAlign.End,
      )

      val holVal = rec?.holidayHours ?: 0.0
      Text(
        text = Formatters.formatHoursOrUnits(holVal),
        modifier = Modifier.weight(0.85f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (holVal > 0) FontWeight.SemiBold else FontWeight.Normal),
        color = if (holVal > 0) sem.holidayText else sem.subtleText,
        textAlign = TextAlign.End,
      )
    }
  }
}

@Composable
private fun TimesheetStickyTotalBar(
  totals: TimesheetTotals,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  GlassCard(
    modifier = modifier.testTag("timesheet_total_bar"),
    shape = RoundedCornerShape(16.dp),
    elevated = true,
    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(2.05f)) {
        Text(
          text = "TỔNG THÁNG",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Ngày ${Formatters.formatHoursAlways(totals.dayUnits)} · Đêm ${Formatters.formatHoursAlways(totals.nightUnits)}",
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = sem.subtleText,
        )
      }
      Text(
        text = Formatters.formatHoursAlways(totals.totalUnits),
        modifier = Modifier.weight(0.95f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
      )
      Text(
        text = Formatters.formatHoursAlways(totals.totalOtHours),
        modifier = Modifier.weight(0.85f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.End,
      )
      Text(
        text = Formatters.formatHoursAlways(totals.totalSundayHours),
        modifier = Modifier.weight(0.85f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = sem.paydayText,
        textAlign = TextAlign.End,
      )
      Text(
        text = Formatters.formatHoursAlways(totals.totalHolidayHours),
        modifier = Modifier.weight(0.85f),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = sem.holidayText,
        textAlign = TextAlign.End,
      )
    }
  }
}
