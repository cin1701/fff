package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.PayslipLineItem
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.payroll.PayslipTableModel
import com.example.congluong.domain.payroll.PayslipTableMoneyRow
import com.example.congluong.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle

private const val LABEL_COL_WEIGHT = 0.44f
private const val FULL_COL_WEIGHT = 0.28f
private const val ACTUAL_COL_WEIGHT = 0.28f
private const val SUMMARY_RIGHT_WEIGHT = FULL_COL_WEIGHT + ACTUAL_COL_WEIGHT

@Composable
fun PayslipSpreadsheetTable(
  table: PayslipTableModel,
  onLineClick: (PayslipLineItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val borderColor = sem.tableBorder
  val fullColHeader = "ĐỦ ${table.standardWorkDays} CÔNG"

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().testTag("payslip_table_view"),
      shape = RoundedCornerShape(8.dp),
      color = sem.glassSurface,
      border = BorderStroke(1.2.dp, borderColor),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Top Attendance & Leave Summary
        table.summaryRows.forEachIndexed { idx, row ->
          if (idx > 0) {
            HorizontalDivider(thickness = 0.75.dp, color = borderColor)
          }
          TableSummaryRow(
            leftText = row.label,
            rightText = row.value,
            borderColor = borderColor,
          )
        }

        // Section 1: MỨC LƯƠNG | ĐỦ 26 CÔNG | THÀNH TIỀN
        HorizontalDivider(thickness = 1.dp, color = borderColor)
        TableSectionHeaderRow(
          leftTitle = "MỨC LƯƠNG",
          middleTitle = fullColHeader,
          rightTitle = "THÀNH TIỀN",
          borderColor = borderColor,
          backgroundColor = sem.tableHeaderSurface,
        )

        table.salaryRows.forEach { row ->
          HorizontalDivider(thickness = 0.75.dp, color = borderColor)
          TableEditableMoneyRow(
            row = row,
            borderColor = borderColor,
            onClick = { onLineClick(row.sourceLine) },
          )
        }

        // Subtotal: TỔNG LƯƠNG
        HorizontalDivider(thickness = 1.dp, color = borderColor)
        TableSubtotalRow(
          label = "TỔNG LƯƠNG",
          fullAmount = table.fullTotalSalaryBase,
          actualAmount = table.totalSalaryBase,
          borderColor = borderColor,
          backgroundColor = sem.tableHeaderSurface,
        )

        // Section 2: KHOẢN KHÁC | ĐỦ 26 CÔNG | THÀNH TIỀN
        if (table.otherRows.isNotEmpty()) {
          HorizontalDivider(thickness = 1.dp, color = borderColor)
          TableSectionHeaderRow(
            leftTitle = "KHOẢN KHÁC",
            middleTitle = fullColHeader,
            rightTitle = "THÀNH TIỀN",
            borderColor = borderColor,
            backgroundColor = sem.tableHeaderSurface,
          )

          table.otherRows.forEach { row ->
            HorizontalDivider(thickness = 0.75.dp, color = borderColor)
            TableEditableMoneyRow(
              row = row,
              borderColor = borderColor,
              onClick = { onLineClick(row.sourceLine) },
            )
          }
        }

        // Subtotal: TỔNG THU NHẬP
        HorizontalDivider(thickness = 1.dp, color = borderColor)
        TableSubtotalRow(
          label = "TỔNG THU NHẬP",
          fullAmount = table.fullGrossIncome,
          actualAmount = table.grossIncome,
          borderColor = borderColor,
          backgroundColor = sem.tableHeaderSurface,
        )

        // Section 3: Deductions
        table.deductionRows.forEach { row ->
          HorizontalDivider(thickness = 0.75.dp, color = borderColor)
          TableEditableMoneyRow(
            row = row,
            borderColor = borderColor,
            onClick = { onLineClick(row.sourceLine) },
          )
        }

        // Highlighted bottom bar: THỰC LÃNH (yellow spreadsheet banner)
        HorizontalDivider(thickness = 1.2.dp, color = borderColor)
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Min)
              .background(sem.tableNetHighlightSurface)
              .heightIn(min = 50.dp)
              .testTag("payslip_table_net_row"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.weight(LABEL_COL_WEIGHT).padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
          ) {
            Text(
              text = "THỰC LÃNH",
              style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
              fontWeight = FontWeight.ExtraBold,
              color = sem.tableNetHighlightText,
              maxLines = 1,
            )
          }
          Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
          Box(
            modifier = Modifier.weight(FULL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterEnd,
          ) {
            Text(
              text = Formatters.formatNumber(table.fullNetPay),
              style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold),
              color = sem.tableNetHighlightText.copy(alpha = 0.85f),
              textAlign = TextAlign.End,
              maxLines = 1,
            )
          }
          Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
          Box(
            modifier = Modifier.weight(ACTUAL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterEnd,
          ) {
            Text(
              text = Formatters.formatNumber(table.netPay),
              style = MonoTabularStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold),
              color = sem.tableNetHighlightText,
              textAlign = TextAlign.End,
              maxLines = 1,
            )
          }
        }
      }
    }

    Text(
      text = "Cột \"ĐỦ ${table.standardWorkDays} CÔNG\" tính lương đủ tháng chuẩn (chưa gồm tăng ca / thưởng đột xuất).",
      style = MaterialTheme.typography.labelSmall,
      color = sem.subtleText,
      modifier = Modifier.padding(horizontal = 4.dp),
    )

    if (table.employerInsuranceAmount > 0L) {
      Text(
        text = "Tham khảo: Công ty đóng BH (21,5%) ≈ ${Formatters.formatVnd(table.employerInsuranceAmount)} (không trừ vào thực lãnh).",
        style = MaterialTheme.typography.labelSmall,
        color = sem.todayText,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    Text(
      text = "Mẹo: Chạm vào từng dòng trong bảng để sửa giờ hoặc số tiền riêng tháng này.",
      style = MaterialTheme.typography.labelSmall,
      color = sem.subtleText,
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}

@Composable
private fun TableSectionHeaderRow(
  leftTitle: String,
  middleTitle: String,
  rightTitle: String,
  borderColor: Color,
  backgroundColor: Color,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
        .background(backgroundColor)
        .heightIn(min = 38.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.weight(LABEL_COL_WEIGHT).padding(horizontal = 8.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = leftTitle,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(FULL_COL_WEIGHT).padding(horizontal = 4.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = middleTitle,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        maxLines = 2,
      )
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(ACTUAL_COL_WEIGHT).padding(horizontal = 4.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = rightTitle,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.5.sp),
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 2,
      )
    }
  }
}

@Composable
private fun TableEditableMoneyRow(
  row: PayslipTableMoneyRow,
  borderColor: Color,
  onClick: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val fullText =
    if (row.fullAmount == null || row.fullAmount == 0L) "-"
    else Formatters.formatNumber(row.fullAmount)
  val actualText = if (row.amount == 0L) "-" else Formatters.formatNumber(row.amount)
  val actualColor =
    when {
      row.amount == 0L -> sem.subtleText
      row.isDeduction -> sem.deductionNegative
      else -> MaterialTheme.colorScheme.onSurface
    }
  val fullColor =
    when {
      row.fullAmount == null || row.fullAmount == 0L -> sem.subtleText
      row.isDeduction -> sem.deductionNegative.copy(alpha = 0.8f)
      else -> sem.subtleText
    }

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
        .heightIn(min = 48.dp)
        .clickable(onClick = onClick)
        .testTag("payslip_table_row_${row.sourceLine.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(LABEL_COL_WEIGHT).padding(horizontal = 8.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = row.label,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
        fontWeight = FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (row.isOverridden) {
        StatusBadge(
          text = "Sửa",
          backgroundColor = sem.paydaySurface,
          contentColor = sem.paydayText,
        )
      }
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(FULL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 9.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text = fullText,
        style = MonoTabularStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
        color = fullColor,
        textAlign = TextAlign.End,
        maxLines = 1,
      )
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(ACTUAL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 9.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text = actualText,
        style = MonoTabularStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
        color = actualColor,
        textAlign = TextAlign.End,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun TableSubtotalRow(
  label: String,
  fullAmount: Long,
  actualAmount: Long,
  borderColor: Color,
  backgroundColor: Color,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
        .background(backgroundColor)
        .heightIn(min = 42.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.weight(LABEL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 9.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(FULL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 9.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text = Formatters.formatNumber(fullAmount),
        style = MonoTabularStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.End,
        maxLines = 1,
      )
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(ACTUAL_COL_WEIGHT).padding(horizontal = 6.dp, vertical = 9.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      Text(
        text = Formatters.formatNumber(actualAmount),
        style = MonoTabularStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.End,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun TableSummaryRow(
  leftText: String,
  rightText: String,
  borderColor: Color,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
        .heightIn(min = 38.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.weight(LABEL_COL_WEIGHT).padding(horizontal = 8.dp, vertical = 8.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Text(
        text = leftText,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Box(modifier = Modifier.fillMaxHeight().width(0.8.dp).background(borderColor))
    Box(
      modifier = Modifier.weight(SUMMARY_RIGHT_WEIGHT).padding(horizontal = 10.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = rightText,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
  }
}
