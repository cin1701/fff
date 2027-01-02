package com.example.congluong.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.congluong.domain.debt.DebtCalculator
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtItemUi
import com.example.congluong.domain.debt.DebtPayment
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoTabularStyle
import java.util.Calendar
import java.util.TimeZone
import java.util.UUID

private enum class DatePickerTarget {
  CREATED,
  DUE,
  PAYMENT,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebtFormBottomSheet(
  initialDirection: DebtDirection,
  initialRecord: DebtRecord?,
  knownCounterparties: List<String>,
  onDismiss: () -> Unit,
  onSave: (DebtRecord) -> Unit,
  onDelete: ((String) -> Unit)? = null,
) {
  val context = LocalContext.current
  val sem = LocalSemanticColors.current

  var direction by remember(initialRecord, initialDirection) {
    mutableStateOf(initialRecord?.direction ?: initialDirection)
  }
  var counterparty by remember(initialRecord) {
    mutableStateOf(initialRecord?.counterpartyName ?: "")
  }
  var amountDigits by remember(initialRecord) {
    mutableStateOf(initialRecord?.principalAmount?.toString() ?: "")
  }
  var createdDate by remember(initialRecord) {
    mutableStateOf(initialRecord?.createdDate ?: DateKey.today().toIsoString())
  }
  var dueDate by remember(initialRecord) {
    mutableStateOf(initialRecord?.dueDate)
  }
  var reminderEnabled by remember(initialRecord) {
    mutableStateOf(initialRecord?.reminderEnabled ?: false)
  }
  var reminderHour by remember(initialRecord) {
    mutableIntStateOf(initialRecord?.reminderHour ?: 9)
  }
  var reminderDaysBefore by remember(initialRecord) {
    mutableIntStateOf(initialRecord?.reminderDaysBefore ?: 0)
  }
  var note by remember(initialRecord) {
    mutableStateOf(initialRecord?.note ?: "")
  }
  var errorText by remember { mutableStateOf<String?>(null) }
  var datePickerTarget by remember { mutableStateOf<DatePickerTarget?>(null) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  val notificationPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        reminderEnabled = true
        if (dueDate.isNullOrBlank()) {
          dueDate = DateKey.today().plusDays(7).toIsoString()
        }
      }
    }

  val parsedAmount = amountDigits.filter { it.isDigit() }.toLongOrNull() ?: 0L

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = if (initialRecord == null) "Thêm khoản sổ nợ" else "Cập nhật khoản nợ",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        DebtDirection.entries.forEachIndexed { idx, dir ->
          SegmentedButton(
            selected = direction == dir,
            onClick = { direction = dir },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = DebtDirection.entries.size),
            modifier = Modifier.testTag("form_dir_${dir.name.lowercase()}"),
          ) {
            Text(
              text = dir.label,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              fontSize = 12.sp,
            )
          }
        }
      }

      OutlinedTextField(
        value = counterparty,
        onValueChange = {
          counterparty = it
          errorText = null
        },
        label = {
          Text(
            if (direction == DebtDirection.LEND) "Tên người vay tiền"
            else "Tên người / nơi cho vay"
          )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("debt_form_name"),
      )

      val suggestions =
        remember(knownCounterparties, counterparty) {
          knownCounterparties
            .filter { !it.equals(counterparty.trim(), ignoreCase = true) }
            .take(6)
        }
      if (suggestions.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          suggestions.forEach { name ->
            FilterChip(
              selected = false,
              onClick = { counterparty = name },
              label = { Text(name) },
            )
          }
        }
      }

      OutlinedTextField(
        value = amountDigits,
        onValueChange = { raw ->
          amountDigits = raw.filter { it.isDigit() }.take(13)
          errorText = null
        },
        label = { Text("Số tiền gốc (VNĐ)") },
        supportingText = {
          if (parsedAmount > 0L) {
            Text(
              text = "= ${Formatters.formatVnd(parsedAmount)}",
              style = MonoTabularStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("debt_form_amount"),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val presets = listOf(
          100_000L to "100k",
          500_000L to "500k",
          1_000_000L to "1 triệu",
          2_000_000L to "2 triệu",
          5_000_000L to "5 triệu",
        )
        presets.forEach { (amt, label) ->
          FilterChip(
            selected = parsedAmount == amt,
            onClick = {
              amountDigits = amt.toString()
              errorText = null
            },
            label = { Text(label) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = { datePickerTarget = DatePickerTarget.CREATED },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Icon(imageVector = Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Ghi: ${DebtCalculator.formatShortDateVi(createdDate)}", fontSize = 12.sp, maxLines = 1)
        }

        OutlinedButton(
          onClick = { datePickerTarget = DatePickerTarget.DUE },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("debt_form_due_btn"),
        ) {
          Icon(imageVector = Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (dueDate == null) "Đặt hạn trả" else "Hạn: ${DebtCalculator.formatShortDateVi(dueDate)}",
            fontSize = 12.sp,
            maxLines = 1,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilterChip(
          selected = dueDate == null,
          onClick = {
            dueDate = null
            reminderEnabled = false
          },
          label = { Text("Không đặt hạn") },
        )
        val today = remember { DateKey.today() }
        listOf(7 to "+7 ngày", 14 to "+14 ngày", 30 to "+30 ngày").forEach { (days, lbl) ->
          val iso = today.plusDays(days).toIsoString()
          FilterChip(
            selected = dueDate == iso,
            onClick = { dueDate = iso },
            label = { Text(lbl) },
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = sem.canvasMiddle,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column {
                Text(
                  text = "Nhắc lịch đến hạn",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "Gửi thông báo vào ngày đến hạn hoặc trước hạn",
                  style = MaterialTheme.typography.labelSmall,
                  color = sem.subtleText,
                )
              }
            }
            Switch(
              checked = reminderEnabled,
              onCheckedChange = { turnOn ->
                if (!turnOn) {
                  reminderEnabled = false
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                  PackageManager.PERMISSION_GRANTED
                ) {
                  notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  reminderEnabled = true
                  if (dueDate.isNullOrBlank()) {
                    dueDate = DateKey.today().plusDays(7).toIsoString()
                  }
                }
              },
              modifier = Modifier.testTag("debt_form_reminder_switch"),
            )
          }

          if (reminderEnabled) {
            Text(
              text = "Thời điểm nhắc:",
              style = MaterialTheme.typography.labelSmall,
              color = sem.subtleText,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(0 to "Đúng ngày hạn", 1 to "Trước 1 ngày", 3 to "Trước 3 ngày").forEach { (days, label) ->
                FilterChip(
                  selected = reminderDaysBefore == days,
                  onClick = { reminderDaysBefore = days },
                  label = { Text(label, fontSize = 12.sp) },
                )
              }
            }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(8, 9, 12, 19, 20).forEach { hr ->
                FilterChip(
                  selected = reminderHour == hr,
                  onClick = { reminderHour = hr },
                  label = { Text("%02d:00".format(hr), fontSize = 12.sp) },
                )
              }
            }
          }
        }
      }

      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("Ghi chú (tùy chọn)") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("debt_form_note"),
      )

      if (errorText != null) {
        Text(
          text = errorText!!,
          style = MaterialTheme.typography.bodySmall,
          color = sem.deductionNegative,
          fontWeight = FontWeight.Medium,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (initialRecord != null && onDelete != null) {
          OutlinedButton(
            onClick = { showDeleteConfirm = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = sem.deductionNegative),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(imageVector = Icons.Outlined.DeleteOutline, contentDescription = "Xóa")
          }
        }

        Button(
          onClick = {
            val cleanName = counterparty.trim()
            if (cleanName.isEmpty()) {
              errorText = "Vui lòng nhập tên người vay hoặc người cho vay."
              return@Button
            }
            if (parsedAmount <= 0L) {
              errorText = "Vui lòng nhập số tiền lớn hơn 0."
              return@Button
            }
            val record =
              DebtRecord(
                id = initialRecord?.id ?: UUID.randomUUID().toString(),
                direction = direction,
                counterpartyName = cleanName,
                principalAmount = parsedAmount,
                createdDate = createdDate,
                dueDate = dueDate,
                reminderEnabled = reminderEnabled && dueDate != null,
                reminderHour = reminderHour,
                reminderMinute = 0,
                reminderDaysBefore = reminderDaysBefore,
                note = note.trim(),
                isSettledOverride = initialRecord?.isSettledOverride ?: false,
                updatedAtMillis = System.currentTimeMillis(),
              )
            onSave(record)
            onDismiss()
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("debt_form_save_btn"),
        ) {
          Text(if (initialRecord == null) "Lưu khoản nợ" else "Cập nhật")
        }
      }
    }
  }

  datePickerTarget?.let { target ->
    val initialIso = if (target == DatePickerTarget.CREATED) createdDate else (dueDate ?: DateKey.today().plusDays(7).toIsoString())
    DebtDatePickerModal(
      initialIso = initialIso,
      onConfirmIso = { pickedIso ->
        if (target == DatePickerTarget.CREATED) {
          createdDate = pickedIso
        } else {
          dueDate = pickedIso
        }
        datePickerTarget = null
      },
      onDismiss = { datePickerTarget = null },
    )
  }

  if (showDeleteConfirm && initialRecord != null && onDelete != null) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Xóa khoản ghi nợ?") },
      text = { Text("Toàn bộ lịch sử trả từng phần của khoản với ${initialRecord.counterpartyName} cũng sẽ bị xóa.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDelete(initialRecord.id)
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = sem.deductionNegative),
        ) {
          Text("Xóa")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Hủy")
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebtDetailBottomSheet(
  item: DebtItemUi,
  onDismiss: () -> Unit,
  onEditClick: () -> Unit,
  onAddPayment: (DebtPayment) -> Unit,
  onDeletePayment: (String, String) -> Unit,
  onSettleFull: (String) -> Unit,
  onReopen: (String) -> Unit,
  onDeleteDebt: (String) -> Unit,
) {
  val context = LocalContext.current
  val sem = LocalSemanticColors.current
  val rec = item.record
  val accentColor =
    if (rec.direction == DebtDirection.LEND) sem.incomePositive else sem.deductionNegative
  val (statusLabel, badgeBg, badgeFg) = rememberStatusBadgeStyle(item)

  var showPartialForm by remember(item.record.id) { mutableStateOf(false) }
  var paymentDigits by remember(item.record.id, item.remainingAmount) {
    mutableStateOf(
      if (item.remainingAmount > 0L) (item.remainingAmount / 2).takeIf { it > 0L }?.toString() ?: item.remainingAmount.toString()
      else ""
    )
  }
  var paymentDate by remember(item.record.id) { mutableStateOf(DateKey.today().toIsoString()) }
  var paymentNote by remember(item.record.id) { mutableStateOf("") }
  var paymentError by remember { mutableStateOf<String?>(null) }
  var showPaymentDatePicker by remember { mutableStateOf(false) }
  var pendingDeletePaymentId by remember { mutableStateOf<String?>(null) }
  var showDeleteDebtConfirm by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = rec.counterpartyName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "${rec.direction.label} · Ghi ${DebtCalculator.formatShortDateVi(rec.createdDate)}",
            style = MaterialTheme.typography.bodySmall,
            color = sem.subtleText,
          )
        }
        StatusBadge(text = statusLabel, backgroundColor = badgeBg, contentColor = badgeFg)
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = sem.canvasMiddle,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
              Text("Còn lại", style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
              Text(
                text = Formatters.formatVnd(item.remainingAmount),
                style = MonoTabularStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = if (item.isSettled) sem.todayText else accentColor,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("Số tiền gốc", style = MaterialTheme.typography.labelSmall, color = sem.subtleText)
              Text(
                text = Formatters.formatVnd(rec.principalAmount),
                style = MonoTabularStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
              )
            }
          }

          LinearProgressIndicator(
            progress = { item.progressFraction },
            color = if (item.isSettled) sem.incomePositive else MaterialTheme.colorScheme.primary,
            trackColor = sem.dividerLine,
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = "Đã ${if (rec.direction == DebtDirection.LEND) "thu" else "trả"}: ${Formatters.formatVnd(item.paidAmount)}",
              style = MaterialTheme.typography.labelSmall,
              color = sem.incomePositive,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text =
                if (rec.dueDate.isNullOrBlank()) "Không đặt hạn"
                else "Hạn: ${DebtCalculator.formatShortDateVi(rec.dueDate)}",
              style = MaterialTheme.typography.labelSmall,
              color = sem.subtleText,
            )
          }

          if (rec.note.isNotBlank()) {
            Text(
              text = "Ghi chú: ${rec.note}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!item.isSettled) {
          Button(
            onClick = { showPartialForm = !showPartialForm },
            modifier = Modifier.heightIn(min = 48.dp).testTag("detail_toggle_partial_btn"),
          ) {
            Icon(imageVector = Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("${rec.direction.actionVerb} từng phần")
          }
          OutlinedButton(
            onClick = {
              onSettleFull(rec.id)
              onDismiss()
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("detail_settle_btn"),
          ) {
            Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tất toán hết")
          }
        } else {
          OutlinedButton(
            onClick = { onReopen(rec.id) },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(imageVector = Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Mở lại khoản")
          }
        }

        OutlinedButton(
          onClick = {
            val text = DebtCalculator.buildReconciliationText(item)
            val shareIntent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
              }
            context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ đối soát sổ nợ"))
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("detail_share_btn"),
        ) {
          Icon(imageVector = Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Đối soát")
        }

        OutlinedButton(
          onClick = onEditClick,
          modifier = Modifier.heightIn(min = 48.dp).testTag("detail_edit_btn"),
        ) {
          Icon(imageVector = Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Sửa")
        }

        TextButton(
          onClick = { showDeleteDebtConfirm = true },
          colors = ButtonDefaults.textButtonColors(contentColor = sem.deductionNegative),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text("Xóa")
        }
      }

      if (showPartialForm && !item.isSettled) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Ghi nhận đợt ${rec.direction.actionVerb.lowercase()} mới",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )

            val payAmt = paymentDigits.filter { it.isDigit() }.toLongOrNull() ?: 0L
            OutlinedTextField(
              value = paymentDigits,
              onValueChange = { raw ->
                paymentDigits = raw.filter { it.isDigit() }.take(13)
                paymentError = null
              },
              label = { Text("Số tiền đợt này (VNĐ)") },
              supportingText = {
                if (payAmt > 0L) {
                  val afterRemaining = (item.remainingAmount - payAmt).coerceAtLeast(0L)
                  Text(
                    text = "Sau đợt này còn lại: ${Formatters.formatVnd(afterRemaining)}",
                    style = MonoTabularStyle.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("partial_amount_input"),
            )

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              listOf(0.25 to "25%", 0.5 to "50%", 1.0 to "100% (Đủ)").forEach { (ratio, lbl) ->
                val preset =
                  if (ratio >= 1.0) item.remainingAmount
                  else ((item.remainingAmount * ratio).toLong() / 1000L * 1000L).coerceAtLeast(1000L)
                FilterChip(
                  selected = payAmt == preset,
                  onClick = {
                    paymentDigits = preset.toString()
                    paymentError = null
                  },
                  label = { Text(lbl) },
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { showPaymentDatePicker = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Text("Ngày: ${DebtCalculator.formatShortDateVi(paymentDate)}", fontSize = 12.sp)
              }
              OutlinedTextField(
                value = paymentNote,
                onValueChange = { paymentNote = it },
                placeholder = { Text("Ghi chú (CK, tiền mặt...)") },
                singleLine = true,
                modifier = Modifier.weight(1.2f),
              )
            }

            if (paymentError != null) {
              Text(
                text = paymentError!!,
                style = MaterialTheme.typography.bodySmall,
                color = sem.deductionNegative,
              )
            }

            Button(
              onClick = {
                val amt = paymentDigits.filter { it.isDigit() }.toLongOrNull() ?: 0L
                if (amt <= 0L) {
                  paymentError = "Số tiền thanh toán phải lớn hơn 0."
                  return@Button
                }
                onAddPayment(
                  DebtPayment(
                    id = UUID.randomUUID().toString(),
                    debtId = rec.id,
                    amount = amt,
                    paidDate = paymentDate,
                    note = paymentNote.trim(),
                    createdAtMillis = System.currentTimeMillis(),
                  )
                )
                showPartialForm = false
                paymentNote = ""
              },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("partial_save_btn"),
            ) {
              Text("Xác nhận trừ lùi dư nợ")
            }
          }
        }
      }

      HorizontalDivider(color = sem.dividerLine)

      Text(
        text = "Lịch sử trả / thu từng phần (${item.payments.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )

      if (item.payments.isEmpty()) {
        Text(
          text = "Chưa có đợt thanh toán từng phần nào được ghi nhận.",
          style = MaterialTheme.typography.bodySmall,
          color = sem.subtleText,
          modifier = Modifier.padding(bottom = 16.dp),
        )
      } else {
        Column(
          modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item.payments.forEach { payment ->
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(sem.canvasMiddle)
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "+${Formatters.formatVnd(payment.amount)}",
                  style = MonoTabularStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                  color = sem.incomePositive,
                )
                Text(
                  text =
                    listOfNotNull(
                      DebtCalculator.formatShortDateVi(payment.paidDate),
                      payment.note.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                  style = MaterialTheme.typography.labelSmall,
                  color = sem.subtleText,
                )
              }
              IconButton(
                onClick = { pendingDeletePaymentId = payment.id },
                modifier = Modifier.testTag("delete_payment_${payment.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = "Xóa đợt này",
                  tint = sem.deductionNegative,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showPaymentDatePicker) {
    DebtDatePickerModal(
      initialIso = paymentDate,
      onConfirmIso = {
        paymentDate = it
        showPaymentDatePicker = false
      },
      onDismiss = { showPaymentDatePicker = false },
    )
  }

  pendingDeletePaymentId?.let { payId ->
    AlertDialog(
      onDismissRequest = { pendingDeletePaymentId = null },
      title = { Text("Xóa đợt thanh toán?") },
      text = { Text("Dư nợ còn lại sẽ được cộng hoàn lại tương ứng.") },
      confirmButton = {
        Button(
          onClick = {
            onDeletePayment(payId, rec.id)
            pendingDeletePaymentId = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = sem.deductionNegative),
        ) {
          Text("Xóa đợt này")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeletePaymentId = null }) {
          Text("Hủy")
        }
      },
    )
  }

  if (showDeleteDebtConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteDebtConfirm = false },
      title = { Text("Xóa khoản ghi nợ?") },
      text = { Text("Toàn bộ khoản nợ với ${rec.counterpartyName} sẽ bị xóa vĩnh viễn.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDebtConfirm = false
            onDeleteDebt(rec.id)
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = sem.deductionNegative),
        ) {
          Text("Xóa")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDebtConfirm = false }) {
          Text("Hủy")
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DebtDatePickerModal(
  initialIso: String,
  onConfirmIso: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val initialMillis =
    remember(initialIso) {
      val parsed = DateKey.parse(initialIso) ?: DateKey.today()
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(parsed.year, parsed.month - 1, parsed.day, 0, 0, 0)
      }.timeInMillis
    }
  val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          val millis = state.selectedDateMillis ?: initialMillis
          val cal =
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
              timeInMillis = millis
            }
          val iso =
            "%04d-%02d-%02d".format(
              cal.get(Calendar.YEAR),
              cal.get(Calendar.MONTH) + 1,
              cal.get(Calendar.DAY_OF_MONTH),
            )
          onConfirmIso(iso)
        },
      ) {
        Text("Chọn")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Hủy")
      }
    },
  ) {
    DatePicker(state = state)
  }
}
