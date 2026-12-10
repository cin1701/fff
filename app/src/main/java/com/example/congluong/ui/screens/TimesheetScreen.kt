package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.VerticalDivider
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

enum class EntryFocusField(val label: String) {
  WORK("Ngày công"),
  OT("Tăng ca"),
  SUNDAY("Chủ nhật"),
  HOLIDAY("Làm lễ"),
}

private const val COL_DATE_WEIGHT = 1.6f
private const val COL_WORK_WEIGHT = 1.0f
private const val COL_OT_WEIGHT = 0.78f
private const val COL_SUNDAY_WEIGHT = 0.78f
private const val COL_HOLIDAY_WEIGHT = 0.78f

@Composable
fun TimesheetScreen(
  uiState: CongLuongUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onOpenHolidayModal: () -> Unit,
  onExportCsv: () -> Unit,
  onRowClick: (TimesheetRowModel, EntryFocusField) -> Unit,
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
      subtitle = "Chạm từng ô Công, T.Ca, CN hoặc Lễ để nhập riêng",
      monthLabel = uiState.selectedMonth.displayLabel(),
      onPreviousMonth = onPreviousMonth,
      onNextMonth = onNextMonth,
      metricLabel = "Thực lãnh: ${Formatters.formatVnd(uiState.payslip.netPay)}",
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

    // Legend Row
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LegendChip(icon = Icons.Rounded.WbSunny, label = "Ca ngày", tint = sem.paydayText)
      LegendChip(icon = Icons.Rounded.NightsStay, label = "Ca đêm", tint = sem.rowNightAccent)
      LegendDot(color = sem.todayBorder, label = "Hôm nay")
      LegendDot(color = sem.holidayText, label = "Lễ/Bù")
      LegendDot(color = sem.paydayText, label = "Lương ${uiState.generalConfig.payday}")
    }

    // 5-Column Vertical Grid Header (Ngày · Thứ | Công | T.Ca | CN | Lễ)
    TimesheetColumnHeader(
      modifier = Modifier.padding(horizontal = GlassTokens.ScreenHorizontalPadding, vertical = 3.dp),
    )

    // Separated Day Cards with Vertical Column Dividers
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
          onCellClick = { field -> onRowClick(row, field) },
        )
      }
    }

    // Sticky Real-Time Total Row aligned to the exact same 5 columns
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
      modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .width(4.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.primary),
      )
      Text(
        text = "Ngày · Thứ",
        modifier = Modifier.weight(COL_DATE_WEIGHT).padding(horizontal = 8.dp, vertical = 9.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = sem.subtleText,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = "Công",
        modifier = Modifier.weight(COL_WORK_WEIGHT).padding(horizontal = 4.dp, vertical = 9.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = "T.Ca",
        modifier = Modifier.weight(COL_OT_WEIGHT).padding(horizontal = 4.dp, vertical = 9.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = "CN",
        modifier = Modifier.weight(COL_SUNDAY_WEIGHT).padding(horizontal = 4.dp, vertical = 9.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = sem.paydayText,
        textAlign = TextAlign.Center,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = "Lễ",
        modifier = Modifier.weight(COL_HOLIDAY_WEIGHT).padding(horizontal = 4.dp, vertical = 9.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = sem.holidayText,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun TimesheetDayRow(
  row: TimesheetRowModel,
  onCellClick: (EntryFocusField) -> Unit,
) {
  val sem = LocalSemanticColors.current
  val rec = row.record
  val hasData = rec != null && rec.hasAnyData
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
      isNight -> BorderStroke(1.dp, sem.rowNightAccent.copy(alpha = 0.45f))
      isHoliday -> BorderStroke(1.dp, sem.holidayText.copy(alpha = 0.35f))
      row.isPayday -> BorderStroke(1.dp, sem.paydayText.copy(alpha = 0.40f))
      else -> BorderStroke(1.dp, sem.glassBorder)
    }

  val colDividerColor =
    when {
      row.isToday -> sem.todayBorder.copy(alpha = 0.30f)
      isNight -> sem.rowNightAccent.copy(alpha = 0.25f)
      isHoliday -> sem.holidayText.copy(alpha = 0.22f)
      else -> sem.dividerLine
    }

  val accentStripColor =
    when {
      row.isToday -> sem.todayBorder
      isHoliday -> sem.holidayText
      isNight -> sem.rowNightAccent
      row.isPayday -> sem.paydayText
      hasData -> MaterialTheme.colorScheme.primary
      isSunday -> sem.holidayText.copy(alpha = 0.35f)
      else -> sem.glassBorder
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
        .testTag("day_row_${row.date.toIsoString()}"),
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    color = rowBg,
    border = border,
    shadowElevation = if (hasData || row.isToday) 1.dp else 0.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.width(4.dp).fillMaxHeight().background(accentStripColor),
      )

      // Column 1: Merged Ngày · Thứ
      Column(
        modifier =
          Modifier
            .weight(COL_DATE_WEIGHT)
            .fillMaxHeight()
            .clickable { onCellClick(EntryFocusField.WORK) }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.Center,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "${Formatters.shortWeekdayVi(row.date)} · %02d/%02d".format(row.date.day, row.date.month),
            style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
            color = dateTextColor,
            maxLines = 1,
          )
          if (row.isPayday) {
            Spacer(modifier = Modifier.width(4.dp))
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
            row.isToday -> "Hôm nay · ${row.lunar.shortLabel()} ÂL"
            row.isPayday -> "Lãnh lương · ${row.lunar.shortLabel()} ÂL"
            else -> "${row.lunar.shortLabel()} ÂL"
          }
        Text(
          text = subText,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color =
            when {
              isHoliday -> sem.holidayText
              row.isToday -> sem.todayText
              row.isPayday -> sem.paydayText
              else -> sem.subtleText
            },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      VerticalDivider(thickness = 1.dp, color = colDividerColor, modifier = Modifier.fillMaxHeight())

      // Column 2: Công + Biểu tượng Ca ngày / Ca đêm ngay bên dưới
      val workVal = rec?.workUnits ?: 0.0
      val workCellTint =
        when {
          leave != null && !leave.isPaid -> sem.warningSurface.copy(alpha = 0.55f)
          workVal > 0.0 || leave != null ->
            if (isNight) sem.rowNightAccent.copy(alpha = 0.08f)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
          else -> Color.Transparent
        }
      Column(
        modifier =
          Modifier
            .weight(COL_WORK_WEIGHT)
            .fillMaxHeight()
            .background(workCellTint)
            .clickable { onCellClick(EntryFocusField.WORK) }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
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
                .padding(horizontal = 7.dp, vertical = 2.dp),
          ) {
            Text(
              text = leave.code,
              style = MonoTabularStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
              color = badgeFg,
            )
          }
        } else {
          Text(
            text = Formatters.formatHoursOrUnits(workVal),
            style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (workVal > 0) FontWeight.Bold else FontWeight.Normal),
            color = if (workVal > 0) (if (isNight) sem.rowNightAccent else MaterialTheme.colorScheme.onSurface) else sem.subtleText,
            textAlign = TextAlign.Center,
          )
        }

        if (hasData && leave == null) {
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = if (isNight) Icons.Rounded.NightsStay else Icons.Rounded.WbSunny,
              contentDescription = if (isNight) "Ca đêm" else "Ca ngày",
              tint = if (isNight) sem.rowNightAccent else sem.paydayText,
              modifier = Modifier.size(11.dp),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
              text = if (isNight) "Đêm" else "Ngày",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
              fontWeight = FontWeight.SemiBold,
              color = if (isNight) sem.rowNightAccent else sem.paydayText,
              maxLines = 1,
            )
          }
        } else if (leave != null) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = if (leave.isPaid) "Hưởng L" else "Trừ CC",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (leave.isPaid) MaterialTheme.colorScheme.primary else sem.warningText,
            maxLines = 1,
          )
        }
      }

      VerticalDivider(thickness = 1.dp, color = colDividerColor, modifier = Modifier.fillMaxHeight())

      // Column 3: Tăng ca
      val otVal = rec?.otHours ?: 0.0
      Box(
        modifier =
          Modifier
            .weight(COL_OT_WEIGHT)
            .fillMaxHeight()
            .background(if (otVal > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent)
            .clickable { onCellClick(EntryFocusField.OT) }
            .padding(horizontal = 4.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = Formatters.formatHoursOrUnits(otVal),
          style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (otVal > 0) FontWeight.Bold else FontWeight.Normal),
          color = if (otVal > 0) MaterialTheme.colorScheme.primary else sem.subtleText,
          textAlign = TextAlign.Center,
        )
      }

      VerticalDivider(thickness = 1.dp, color = colDividerColor, modifier = Modifier.fillMaxHeight())

      // Column 4: Chủ nhật
      val sunVal = rec?.sundayHours ?: 0.0
      Box(
        modifier =
          Modifier
            .weight(COL_SUNDAY_WEIGHT)
            .fillMaxHeight()
            .background(if (sunVal > 0) sem.paydayText.copy(alpha = 0.10f) else Color.Transparent)
            .clickable { onCellClick(EntryFocusField.SUNDAY) }
            .padding(horizontal = 4.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = Formatters.formatHoursOrUnits(sunVal),
          style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (sunVal > 0) FontWeight.Bold else FontWeight.Normal),
          color = if (sunVal > 0) sem.paydayText else sem.subtleText,
          textAlign = TextAlign.Center,
        )
      }

      VerticalDivider(thickness = 1.dp, color = colDividerColor, modifier = Modifier.fillMaxHeight())

      // Column 5: Làm lễ
      val holVal = rec?.holidayHours ?: 0.0
      Box(
        modifier =
          Modifier
            .weight(COL_HOLIDAY_WEIGHT)
            .fillMaxHeight()
            .background(if (holVal > 0) sem.holidayText.copy(alpha = 0.10f) else Color.Transparent)
            .clickable { onCellClick(EntryFocusField.HOLIDAY) }
            .padding(horizontal = 4.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = Formatters.formatHoursOrUnits(holVal),
          style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = if (holVal > 0) FontWeight.Bold else FontWeight.Normal),
          color = if (holVal > 0) sem.holidayText else sem.subtleText,
          textAlign = TextAlign.Center,
        )
      }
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
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    elevated = true,
    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .width(4.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.primary),
      )
      Column(
        modifier = Modifier.weight(COL_DATE_WEIGHT).padding(horizontal = 8.dp, vertical = 10.dp),
      ) {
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
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = Formatters.formatHoursAlways(totals.totalUnits),
        modifier = Modifier.weight(COL_WORK_WEIGHT).padding(horizontal = 4.dp, vertical = 10.dp),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = Formatters.formatHoursAlways(totals.totalOtHours),
        modifier = Modifier.weight(COL_OT_WEIGHT).padding(horizontal = 4.dp, vertical = 10.dp),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = Formatters.formatHoursAlways(totals.totalSundayHours),
        modifier = Modifier.weight(COL_SUNDAY_WEIGHT).padding(horizontal = 4.dp, vertical = 10.dp),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = sem.paydayText,
        textAlign = TextAlign.Center,
      )
      VerticalDivider(thickness = 1.dp, color = sem.dividerLine, modifier = Modifier.fillMaxHeight())
      Text(
        text = Formatters.formatHoursAlways(totals.totalHolidayHours),
        modifier = Modifier.weight(COL_HOLIDAY_WEIGHT).padding(horizontal = 4.dp, vertical = 10.dp),
        style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        color = sem.holidayText,
        textAlign = TextAlign.Center,
      )
    }
  }
}
