package com.example.congluong.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.rust.CalculationBackend
import com.example.congluong.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidayLookupSheet(
  initialYear: Int,
  getHolidaysForYear: (Int) -> List<HolidayItem>,
  onSelectHoliday: (DateKey) -> Unit,
  onAddCustomHoliday: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sem = LocalSemanticColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var lookupYear by remember { mutableIntStateOf(initialYear) }
  var showAddCustom by remember { mutableStateOf(false) }
  var customDateText by remember { mutableStateOf("$lookupYear-01-02") }
  var customNameText by remember { mutableStateOf("") }
  val holidays = remember(lookupYear, getHolidaysForYear) { getHolidaysForYear(lookupYear) }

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
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Tra cứu ngày lễ Việt Nam",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        TextButton(
          onClick = {
            customDateText = "$lookupYear-01-02"
            showAddCustom = !showAddCustom
          },
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null)
          Spacer(modifier = Modifier.width(4.dp))
          Text("Thêm lễ")
        }
      }

      // Year Switcher
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { lookupYear -= 1 },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("holiday_prev_year"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Năm trước")
        }
        Text(
          text = "Năm $lookupYear",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
        IconButton(
          onClick = { lookupYear += 1 },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("holiday_next_year"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Năm sau")
        }
      }

      if (showAddCustom) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = sem.glassSurface,
          border = BorderStroke(1.dp, sem.glassBorder),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text("Thêm ngày nghỉ lễ / hoán đổi riêng", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
              value = customDateText,
              onValueChange = { customDateText = it },
              label = { Text("Ngày (YYYY-MM-DD)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = customNameText,
              onValueChange = { customNameText = it },
              label = { Text("Tên ngày lễ / nghỉ bù") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Button(
              onClick = {
                val parsed = DateKey.parse(customDateText)
                if (parsed != null && customNameText.isNotBlank()) {
                  onAddCustomHoliday(parsed.toIsoString(), customNameText.trim())
                  lookupYear = parsed.year
                  customNameText = ""
                  showAddCustom = false
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Lưu ngày lễ")
            }
          }
        }
      }

      val officialCount = holidays.count { !it.isCompensatory && !it.isCustom }
      val compCount = holidays.count { it.isCompensatory }
      Text(
        text =
          "Quy định: tối thiểu 11 ngày lễ, Tết/năm hưởng nguyên lương. " +
            "Năm $lookupYear có $officialCount ngày chính thức" +
            (if (compCount > 0) " + $compCount ngày nghỉ bù." else ".") +
            " Chạm vào một ngày để chuyển tới bảng công.",
        style = MaterialTheme.typography.bodyMedium,
        color = sem.subtleText,
      )

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(holidays, key = { it.date.toIsoString() }) { item ->
          val lunar = CalculationBackend.active.convertSolarToLunar(item.date)
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  onSelectHoliday(item.date)
                  onDismiss()
                }
                .testTag("holiday_item_${item.date.toIsoString()}"),
            shape = RoundedCornerShape(14.dp),
            color = sem.holidaySurface.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, sem.holidayText.copy(alpha = 0.25f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.name,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  color = sem.holidayText,
                )
                Text(
                  text =
                    "${Formatters.shortWeekdayVi(item.date)}, %02d/%02d/%04d · Âm lịch %d/%d".format(
                      item.date.day,
                      item.date.month,
                      item.date.year,
                      lunar.day,
                      lunar.month,
                    ),
                  style = MonoTabularStyle.copy(fontSize = 12.sp),
                  color = sem.subtleText,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              if (item.isCompensatory) {
                StatusBadge(
                  text = "Nghỉ bù",
                  backgroundColor = sem.warningSurface,
                  contentColor = sem.warningText,
                )
              } else if (item.isLunar) {
                StatusBadge(
                  text = "Âm lịch",
                  backgroundColor = sem.holidaySurface,
                  contentColor = sem.holidayText,
                )
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
