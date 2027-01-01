package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.payroll.LaborRightCategory
import com.example.congluong.domain.payroll.LaborRights2026
import com.example.congluong.domain.rust.CalculationBackend
import com.example.congluong.ui.CongLuongUiState
import com.example.congluong.ui.components.GlassTokens
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaborRights2026Sheet(
  uiState: CongLuongUiState,
  onDismiss: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = 15 quyền, 1 = Tính trợ cấp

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
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        ) {
          Icon(
            imageVector = Icons.Rounded.Gavel,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(10.dp).size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = "Quyền lợi Người lao động 2026",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Đối chiếu trực tiếp theo lương & bảng công của bạn",
            style = MaterialTheme.typography.labelMedium,
            color = sem.subtleText,
          )
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          modifier = Modifier.testTag("labor_rights_tab_summary"),
        ) {
          Text("15 Quyền lợi", maxLines = 1)
        }
        SegmentedButton(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          modifier = Modifier.testTag("labor_rights_tab_calc"),
        ) {
          Text("Tính trợ cấp", maxLines = 1)
        }
      }

      if (selectedTab == 0) {
        LaborRightsOverviewContent(uiState = uiState)
      } else {
        LaborRightsCalculatorsContent(uiState = uiState)
      }
    }
  }
}

@Composable
private fun LaborRightsOverviewContent(uiState: CongLuongUiState) {
  val sem = LocalSemanticColors.current
  val salary = uiState.salaryConfig
  val stats = uiState.stats
  val payslip = uiState.payslip
  val insBreakdown =
    CalculationBackend.active.calculateInsuranceBreakdown(
      insuredSalary = salary.baseSalary,
      employeeRate = salary.socialInsuranceRate,
      employerRate = salary.employerInsuranceRate,
    )
  val minProbationPay = CalculationBackend.active.calculateProbationSalary(salary.baseSalary)
  val isOverMonthOt = stats.otHoursInMonth > stats.monthlyOtCapHours
  val isOverYearOt = stats.otHoursYtd > stats.annualOtCapHours
  val isHoursOver = salary.hoursPerDay > LaborRights2026.MAX_NORMAL_HOURS_PER_DAY

  // Live compliance status banner
  val hasWarning = isOverMonthOt || isOverYearOt || isHoursOver
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(GlassTokens.RowRadius),
    color = if (hasWarning) sem.warningSurface else sem.todaySurface,
    border =
      BorderStroke(
        1.dp,
        if (hasWarning) sem.warningText.copy(alpha = 0.45f) else sem.todayBorder.copy(alpha = 0.45f),
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (hasWarning) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = if (hasWarning) sem.warningText else sem.todayText,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (hasWarning) "Lưu ý tuân thủ giờ làm / tăng ca" else "Hồ sơ công lương đang đúng chuẩn",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = if (hasWarning) sem.warningText else sem.todayText,
        )
        Text(
          text =
            buildList {
              if (isHoursOver) add("Ngày công ${Formatters.formatHoursAlways(salary.hoursPerDay)}h > 8h/ngày")
              if (isOverMonthOt) add("OT tháng ${Formatters.formatHoursAlways(stats.otHoursInMonth)}h > 40h")
              if (isOverYearOt) add("OT năm ${Formatters.formatHoursAlways(stats.otHoursYtd)}h > ${salary.annualOtCapHours}h")
              if (isEmpty()) {
                add(
                  "OT tháng: ${Formatters.formatHoursAlways(stats.otHoursInMonth)}/40h · " +
                    "OT năm: ${Formatters.formatHoursAlways(stats.otHoursYtd)}/${salary.annualOtCapHours}h"
                )
              }
            }.joinToString(" · "),
          style = MaterialTheme.typography.labelSmall,
          color = if (hasWarning) sem.warningText else sem.todayText,
        )
      }
    }
  }

  // Group all 15 rights
  LaborRightCategory.entries.forEach { category ->
    val items = LaborRights2026.summaryItems.filter { it.category == category }
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(GlassTokens.CardRadius),
      color = sem.rowDaySurface,
      border = BorderStroke(1.dp, sem.glassBorder),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(
          text = category.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
        items.forEachIndexed { idx, item ->
          if (idx > 0) {
            HorizontalDivider(
              color = sem.dividerLine,
              modifier = Modifier.padding(horizontal = 14.dp),
            )
          }
          val liveLine =
            when (item.id) {
              "probation_salary" -> "Của bạn (≥85%): ${Formatters.formatVnd(minProbationPay)}/tháng"
              "overtime_pay" ->
                "150%: ${Formatters.formatVnd((payslip.otHourlyRate * 1.5).roundToLong())}/h · " +
                  "200%: ${Formatters.formatVnd((payslip.otHourlyRate * 2.0).roundToLong())}/h · " +
                  "300%: ${Formatters.formatVnd((payslip.otHourlyRate * 3.0).roundToLong())}/h"
              "night_work" ->
                "Phụ cấp đêm 30%: +${Formatters.formatVnd((payslip.otHourlyRate * 0.3).roundToLong())}/h"
              "ot_limit" ->
                "Hiện tại: ${Formatters.formatHoursAlways(stats.otHoursInMonth)}/40h tháng · " +
                  "${Formatters.formatHoursAlways(stats.otHoursYtd)}/${salary.annualOtCapHours}h năm"
              "annual_leave" ->
                "Của bạn: còn ${Formatters.formatHoursAlways(stats.annualLeaveRemaining)}/" +
                  "${Formatters.formatHoursAlways(uiState.generalConfig.annualLeaveQuota)} ngày"
              "public_holidays" ->
                "Năm ${uiState.selectedMonth.year}: ${uiState.holidaysInSelectedYear.count { !it.isCompensatory }} ngày lễ chính thức (+ nghỉ bù nếu trùng CN)"
              "social_insurance" ->
                "NLĐ: ${Formatters.formatVnd(insBreakdown.employeeAmount)} · " +
                  "Công ty: ${Formatters.formatVnd(insBreakdown.employerAmount)} · " +
                  "Tổng: ${Formatters.formatVnd(insBreakdown.totalAmount)}/tháng"
              else -> null
            }

          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = item.title,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = item.highlightValue,
              style = MonoTabularStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
            if (liveLine != null) {
              Text(
                text = liveLine,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = sem.todayText,
              )
            }
            Text(
              text = item.detailNote,
              style = MaterialTheme.typography.labelSmall,
              color = sem.subtleText,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LaborRightsCalculatorsContent(uiState: CongLuongUiState) {
  val sem = LocalSemanticColors.current
  val defaultSalaryStr = uiState.salaryConfig.baseSalary.toString()

  var avgSalaryDigits by remember { mutableStateOf(defaultSalaryStr) }
  var yearsNoBhtnText by remember { mutableStateOf("2") }
  var bhtnMonthsText by remember { mutableStateOf("24") }
  var refLevelDigits by remember { mutableStateOf(LaborRights2026.DEFAULT_REFERENCE_LEVEL.toString()) }

  val avgSalary = avgSalaryDigits.toLongOrNull() ?: 0L
  val yearsNoBhtn = yearsNoBhtnText.replace(',', '.').toDoubleOrNull() ?: 0.0
  val bhtnMonths = bhtnMonthsText.toIntOrNull() ?: 0
  val refLevel = refLevelDigits.toLongOrNull() ?: LaborRights2026.DEFAULT_REFERENCE_LEVEL

  val probationMin = CalculationBackend.active.calculateProbationSalary(avgSalary)
  val ins = CalculationBackend.active.calculateInsuranceBreakdown(avgSalary)
  val severance = CalculationBackend.active.calculateSeveranceAllowance(avgSalary, yearsNoBhtn)
  val unemployment = CalculationBackend.active.calculateUnemploymentBenefit(avgSalary, bhtnMonths)
  val maternity = CalculationBackend.active.calculateMaternityBenefit(avgSalary, refLevel)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(GlassTokens.CardRadius),
    color = sem.rowDaySurface,
    border = BorderStroke(1.dp, sem.glassBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Mức lương bình quân tính quyền lợi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      }
      OutlinedTextField(
        value = avgSalaryDigits,
        onValueChange = { s -> avgSalaryDigits = s.filter { it.isDigit() }.take(12) },
        label = { Text("Lương bình quân / đóng BH (VND)") },
        supportingText = { Text("Đang tính theo: ${Formatters.formatVnd(avgSalary)}/tháng") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag("rights_avg_salary_input"),
      )

      CalcHighlightBox("Lương thử việc tối thiểu (85%)", Formatters.formatVnd(probationMin))
      CalcHighlightBox(
        "BH, BHYT, BHTN (NLĐ 10,5% | Cty 21,5%)",
        "NLĐ: ${Formatters.formatVnd(ins.employeeAmount)} · Cty: ${Formatters.formatVnd(ins.employerAmount)}",
      )
    }
  }

  // Severance Allowance Calculator
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(GlassTokens.CardRadius),
    color = sem.rowDaySurface,
    border = BorderStroke(1.dp, sem.glassBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Trợ cấp thôi việc (1/2 tháng lương / năm)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("1", "2", "3", "5", "10").forEach { y ->
          FilterChip(
            selected = yearsNoBhtnText == y,
            onClick = { yearsNoBhtnText = y },
            label = { Text("$y năm") },
          )
        }
      }
      OutlinedTextField(
        value = yearsNoBhtnText,
        onValueChange = { yearsNoBhtnText = it },
        label = { Text("Số năm làm việc không đóng BHTN") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("rights_severance_years_input"),
      )
      CalcHighlightBox("Dự tính trợ cấp thôi việc", Formatters.formatVnd(severance))
    }
  }

  // Unemployment Benefit Calculator
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(GlassTokens.CardRadius),
    color = sem.rowDaySurface,
    border = BorderStroke(1.dp, sem.glassBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Trợ cấp thất nghiệp (60% · tối đa 12 tháng)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("12", "24", "36", "48", "60", "144").forEach { m ->
          FilterChip(
            selected = bhtnMonthsText == m,
            onClick = { bhtnMonthsText = m },
            label = { Text("$m tháng") },
          )
        }
      }
      OutlinedTextField(
        value = bhtnMonthsText,
        onValueChange = { s -> bhtnMonthsText = s.filter { it.isDigit() }.take(3) },
        label = { Text("Tổng số tháng đã đóng BHTN") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag("rights_bhtn_months_input"),
      )
      CalcHighlightBox(
        label =
          if (unemployment.eligible) "Hưởng ${unemployment.eligibleMonths} tháng (${Formatters.formatVnd(unemployment.monthlyBenefit)}/tháng)"
          else "Cần đóng đủ từ 12 tháng BHTN trở lên",
        value = Formatters.formatVnd(unemployment.totalEstimatedBenefit),
      )
    }
  }

  // Maternity Benefit Calculator
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(GlassTokens.CardRadius),
    color = sem.rowDaySurface,
    border = BorderStroke(1.dp, sem.glassBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Chế độ thai sản (Nữ 6 tháng | Nam 5–14 ngày)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      OutlinedTextField(
        value = refLevelDigits,
        onValueChange = { s -> refLevelDigits = s.filter { it.isDigit() }.take(10) },
        label = { Text("Mức tham chiếu (mặc định 2.340.000 ₫)") },
        supportingText = { Text("Trợ cấp 1 lần = 2 × mức tham chiếu = ${Formatters.formatVnd(maternity.lumpSumAllowance)}") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().testTag("rights_ref_level_input"),
      )
      CalcHighlightBox(
        label = "Nữ (6 tháng lương + trợ cấp 1 lần)",
        value = Formatters.formatVnd(maternity.totalFemaleBenefit),
      )
      Text(
        text = "Lao động nam có vợ sinh con được nghỉ hưởng chế độ: ${maternity.maleLeaveDaysRange} (tùy sinh thường/mổ/song thai).",
        style = MaterialTheme.typography.labelSmall,
        color = sem.subtleText,
      )
    }
  }

  Text(
    text = "* Số liệu mang tính ước tính tham khảo theo BLLĐ & quy định BHXH 2026 (chưa áp trần lương vùng tối đa nếu có).",
    style = MaterialTheme.typography.labelSmall,
    color = sem.subtleText,
  )
}

@Composable
private fun CalcHighlightBox(
  label: String,
  value: String,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(GlassTokens.RowRadius))
        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = LocalSemanticColors.current.subtleText,
    )
    Text(
      text = value,
      style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.primary,
    )
  }
}
