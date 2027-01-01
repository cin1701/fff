package com.example.congluong.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.PayslipGroup
import com.example.congluong.domain.model.PayslipLineItem
import com.example.congluong.domain.model.PayslipViewMode
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.rust.CalculationBackend
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.FrostedScreenHeader
import com.example.congluong.ui.components.GlassCard
import com.example.congluong.ui.components.GlassTokens
import com.example.congluong.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayslipScreen(
  uiState: CongLuongUiState,
  onPreviousMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSaveLineOverride: (lineId: String, extraHours: Double, customAmount: Long?) -> Unit,
  onResetLineOverride: (lineId: String) -> Unit,
  onChangeViewMode: (PayslipViewMode) -> Unit = {},
  onExportPdf: () -> Unit,
  onExportPng: () -> Unit,
  onPrint: () -> Unit,
  bottomContentPadding: Dp,
  modifier: Modifier = Modifier,
) {
  val sem = LocalSemanticColors.current
  val payslip = uiState.payslip
  val viewMode = uiState.generalConfig.payslipViewMode
  var editingLine by remember { mutableStateOf<PayslipLineItem?>(null) }
  val tableModel =
    remember(payslip, uiState.generalConfig.cycleStartDay, uiState.salaryConfig, uiState.attendanceMap) {
      CalculationBackend.active.buildPayslipTable(
        payslip = payslip,
        generalConfig = uiState.generalConfig,
        salaryConfig = uiState.salaryConfig,
        attendanceMap = uiState.attendanceMap,
      )
    }

  Column(modifier = modifier.fillMaxSize()) {
    FrostedScreenHeader(
      title = "Phiếu lương",
      subtitle = "Chạm vào từng dòng để thêm giờ hoặc chỉnh riêng tháng này",
      monthLabel = payslip.monthKey.displayLabel(),
      onPreviousMonth = onPreviousMonth,
      onNextMonth = onNextMonth,
      metricLabel =
        if (payslip.otHourlyRate > payslip.hourlyRate) {
          "Chuẩn ${payslip.standardWorkDays} công · OT ${Formatters.formatVnd(payslip.otHourlyRate.roundToLong())}/h"
        } else {
          "Chuẩn ${payslip.standardWorkDays} công · ${Formatters.formatVnd(payslip.hourlyRate.roundToLong())}/h"
        },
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
      // Hero Net Pay Summary
      item {
        GlassCard(
          modifier = Modifier.fillMaxWidth().testTag("payslip_net_card"),
          elevated = true,
          borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "THỰC LÃNH DỰ KIẾN",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
              )
              if (payslip.isProbationActive) {
                StatusBadge(
                  text = "Thử việc ${(uiState.salaryConfig.probationRate.coerceIn(0.85, 1.0) * 100).roundToLong()}%",
                  backgroundColor = sem.warningSurface,
                  contentColor = sem.warningText,
                )
              } else if (payslip.taxExemptIncome > 0L) {
                StatusBadge(
                  text = "Miễn thuế ${Formatters.formatVnd(payslip.taxExemptIncome)}",
                  backgroundColor = sem.todaySurface,
                  contentColor = sem.todayText,
                )
              }
            }

            Text(
              text = Formatters.formatVnd(payslip.netPay),
              style = MonoTabularStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text("Tổng thu nhập", style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
                Text(
                  text = Formatters.formatVnd(payslip.grossIncome),
                  style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                  color = sem.incomePositive,
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Tổng khấu trừ", style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
                Text(
                  text = "-${Formatters.formatVnd(payslip.totalDeductions)}",
                  style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                  color = sem.deductionNegative,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = onExportPdf,
                shape = RoundedCornerShape(GlassTokens.RowRadius),
                modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_item"),
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PDF", style = MaterialTheme.typography.labelLarge)
              }
              OutlinedButton(
                onClick = onExportPng,
                shape = RoundedCornerShape(GlassTokens.RowRadius),
                modifier = Modifier.weight(1f).height(48.dp).testTag("export_png_item"),
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Ảnh", style = MaterialTheme.typography.labelLarge)
              }
              OutlinedButton(
                onClick = onPrint,
                shape = RoundedCornerShape(GlassTokens.RowRadius),
                modifier = Modifier.weight(1f).height(48.dp).testTag("print_payslip_item"),
                contentPadding = PaddingValues(horizontal = 8.dp),
              ) {
                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("In phiếu", style = MaterialTheme.typography.labelLarge)
              }
            }
          }
        }
      }

      // View mode toggle: Thẻ | Bảng
      item(key = "payslip_view_mode_toggle") {
        SingleChoiceSegmentedButtonRow(
          modifier = Modifier.fillMaxWidth().testTag("payslip_view_mode_toggle"),
        ) {
          val modes =
            listOf(
              Triple(PayslipViewMode.CARD, "Thẻ chi tiết", Icons.Rounded.ViewAgenda),
              Triple(PayslipViewMode.TABLE, "Bảng lương", Icons.Rounded.TableRows),
            )
          modes.forEachIndexed { idx, (mode, label, icon) ->
            SegmentedButton(
              selected = viewMode == mode,
              onClick = { onChangeViewMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
              icon = {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              modifier = Modifier.testTag("payslip_mode_${mode.name.lowercase()}_btn"),
            ) {
              Text(label, maxLines = 1, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }

      // Content switched smoothly between CARD and TABLE modes
      item(key = "payslip_content") {
        Crossfade(
          targetState = viewMode,
          animationSpec = tween(durationMillis = 220),
          label = "payslipViewModeCrossfade",
        ) { activeMode ->
          when (activeMode) {
            PayslipViewMode.TABLE -> {
              PayslipSpreadsheetTable(
                table = tableModel,
                onLineClick = { editingLine = it },
              )
            }
            PayslipViewMode.CARD -> {
              Column(verticalArrangement = Arrangement.spacedBy(GlassTokens.SectionGap)) {
                val groups =
                  listOf(
                    Triple(PayslipGroup.BASE_AND_ALLOWANCE, "1. Mức lương & Phụ cấp", payslip.totalBaseAndAllowance),
                    Triple(PayslipGroup.OVERTIME_AND_NIGHT, "2. Tăng ca & Ca đêm (8 mức %)", payslip.totalOvertimeAndNight),
                    Triple(PayslipGroup.OTHER_EARNINGS, "3. Khoản khác", payslip.totalOtherEarnings),
                    Triple(PayslipGroup.DEDUCTIONS, "4. Khấu trừ & Thuế TNCN", payslip.totalDeductions),
                  )

                groups.forEach { (group, title, groupTotal) ->
                  val lines = payslip.lines.filter { it.group == group }
                  val isDed = group == PayslipGroup.DEDUCTIONS
                  GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Text(
                          text = title,
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.Bold,
                          color = if (isDed) sem.deductionNegative else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                          text = (if (isDed && groupTotal > 0) "-" else "") + Formatters.formatVnd(groupTotal),
                          style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                          color = if (isDed) sem.deductionNegative else MaterialTheme.colorScheme.onSurface,
                        )
                      }

                      Spacer(modifier = Modifier.height(4.dp))

                      lines.forEachIndexed { idx, line ->
                        if (idx > 0) {
                          HorizontalDivider(
                            color = sem.dividerLine,
                            modifier = Modifier.padding(horizontal = 16.dp),
                          )
                        }
                        PayslipRowItem(
                          item = line,
                          onClick = { editingLine = line },
                        )
                      }
                      if (isDed && payslip.employerInsuranceAmount > 0L) {
                        HorizontalDivider(
                          color = sem.dividerLine,
                          modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Column(modifier = Modifier.weight(1f)) {
                            Text(
                              text = "Công ty đóng BH (tham khảo 21,5%)",
                              style = MaterialTheme.typography.bodySmall,
                              fontWeight = FontWeight.SemiBold,
                              color = sem.todayText,
                            )
                            Text(
                              text = "Không trừ vào thực lãnh · NLĐ 10,5% + Cty 21,5% = 32%",
                              style = MaterialTheme.typography.labelSmall,
                              color = sem.subtleText,
                            )
                          }
                          Text(
                            text = Formatters.formatVnd(payslip.employerInsuranceAmount),
                            style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = sem.todayText,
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
  }

  editingLine?.let { line ->
    PayslipLineEditSheet(
      line = line,
      onDismiss = { editingLine = null },
      onSave = { extraHours, customAmount ->
        onSaveLineOverride(line.id, extraHours, customAmount)
        editingLine = null
      },
      onReset = {
        onResetLineOverride(line.id)
        editingLine = null
      },
    )
  }
}

@Composable
private fun PayslipRowItem(
  item: PayslipLineItem,
  onClick: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .testTag("payslip_line_${item.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
          fontWeight = FontWeight.Medium,
        )
        if (item.isOverridden) {
          StatusBadge(
            text = "Đã sửa",
            backgroundColor = sem.paydaySurface,
            contentColor = sem.paydayText,
          )
        }
      }
      val qtyInfo =
        if (item.group == PayslipGroup.OVERTIME_AND_NIGHT && item.computedQuantity > 0.0) {
          "${Formatters.formatHoursAlways(item.computedQuantity)} ${item.quantityUnit} · ${item.subtitle}"
        } else {
          item.subtitle
        }
      Text(
        text = qtyInfo,
        style = MaterialTheme.typography.labelSmall,
        color = sem.subtleText,
      )
    }

    Spacer(modifier = Modifier.width(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text =
          (if (item.isDeduction && item.finalAmount > 0L) "-" else "") +
            Formatters.formatVnd(item.finalAmount),
        style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        color =
          when {
            item.isDeduction && item.finalAmount > 0L -> sem.deductionNegative
            item.finalAmount > 0L -> MaterialTheme.colorScheme.onSurface
            else -> sem.subtleText
          },
        textAlign = TextAlign.End,
      )
      Spacer(modifier = Modifier.width(4.dp))
      Icon(
        imageVector = Icons.Rounded.Edit,
        contentDescription = "Chỉnh sửa dòng",
        tint = sem.subtleText.copy(alpha = 0.6f),
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayslipLineEditSheet(
  line: PayslipLineItem,
  onDismiss: () -> Unit,
  onSave: (extraHours: Double, customAmount: Long?) -> Unit,
  onReset: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var extraHoursText by remember(line.id) {
    mutableStateOf(if (line.extraHours == 0.0) "" else line.extraHours.toString())
  }
  var customAmountText by remember(line.id) {
    mutableStateOf(line.customAmount?.toString() ?: "")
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
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(text = line.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text(
        text = "Giá trị tự động từ bảng công: ${Formatters.formatVnd(line.computedAmount)}",
        style = MaterialTheme.typography.bodyMedium,
        color = sem.subtleText,
      )

      if (line.supportsExtraHours) {
        OutlinedTextField(
          value = extraHoursText,
          onValueChange = { extraHoursText = it },
          label = { Text("Nhập thêm giờ bổ sung (giờ)") },
          placeholder = { Text("Ví dụ: 2.5") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("override_extra_hours_input"),
        )
      }

      OutlinedTextField(
        value = customAmountText,
        onValueChange = { input -> customAmountText = input.filter { it.isDigit() } },
        label = { Text("Ghi đè số tiền riêng tháng này (VND)") },
        placeholder = { Text("Để trống nếu tính theo công thức") },
        supportingText = {
          val parsed = customAmountText.toLongOrNull()
          if (parsed != null) {
            Text("Xem trước: ${Formatters.formatVnd(parsed)}")
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag("override_custom_amount_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onReset,
          shape = RoundedCornerShape(GlassTokens.RowRadius),
          border = BorderStroke(1.dp, sem.glassBorder),
          modifier = Modifier.height(48.dp).testTag("reset_override_btn"),
        ) {
          Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Mặc định")
        }
        Button(
          onClick = {
            val extra = extraHoursText.replace(',', '.').toDoubleOrNull() ?: 0.0
            val custom = customAmountText.toLongOrNull()
            onSave(extra, custom)
          },
          shape = RoundedCornerShape(GlassTokens.RowRadius),
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_override_btn"),
        ) {
          Text("Áp dụng cho tháng này", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
