package com.example.congluong.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.congluong.data.local.ConfigPreferencesStore
import com.example.congluong.data.local.CongLuongDatabase
import com.example.congluong.data.local.DebtPaymentEntity
import com.example.congluong.data.local.DebtRecordEntity
import com.example.congluong.data.repository.CongLuongRepository
import com.example.congluong.domain.debt.DebtCalculator
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtItemUi
import com.example.congluong.domain.debt.DebtPayment
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.payroll.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

object DebtReminderScheduler {
  const val CHANNEL_ID = "congluong_debt_reminder"
  const val ACTION_MARK_SETTLED = "com.example.congluong.ACTION_MARK_DEBT_SETTLED"

  const val EXTRA_DEBT_ID = "extra_debt_id"
  const val EXTRA_NOTIFICATION_ID = "extra_debt_notification_id"
  const val EXTRA_OPEN_DEBT_TAB = "extra_open_debt_tab"
  const val EXTRA_TARGET_DEBT_ID = "extra_target_debt_id"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          context.getString(R.string.debt_reminder_channel_name),
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = context.getString(R.string.debt_reminder_channel_desc)
        }
      manager.createNotificationChannel(channel)
    }
  }

  private fun requestCodeForDebt(debtId: String): Int =
    3000 + ((debtId.hashCode() and 0x7FFFFFFF) % 40000)

  fun notificationIdForDebt(debtId: String): Int =
    45000 + ((debtId.hashCode() and 0x7FFFFFFF) % 40000)

  fun cancelDebt(context: Context, debtId: String) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmManager.cancel(buildAlarmPendingIntent(context, debtId))
    NotificationManagerCompat.from(context).cancel(notificationIdForDebt(debtId))
  }

  fun scheduleDebt(context: Context, item: DebtItemUi) {
    cancelDebtAlarmOnly(context, item.record.id)
    val rec = item.record
    if (item.isSettled || !rec.reminderEnabled || rec.dueDate.isNullOrBlank()) {
      return
    }
    val triggerDate = DebtCalculator.computeReminderTriggerDate(rec.dueDate, rec.reminderDaysBefore) ?: return
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.YEAR, triggerDate.year)
        set(Calendar.MONTH, triggerDate.month - 1)
        set(Calendar.DAY_OF_MONTH, triggerDate.day)
        set(Calendar.HOUR_OF_DAY, rec.reminderHour.coerceIn(0, 23))
        set(Calendar.MINUTE, rec.reminderMinute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }

    if (cal.timeInMillis <= System.currentTimeMillis()) {
      return
    }

    ensureChannel(context)
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmManager.setAndAllowWhileIdle(
      AlarmManager.RTC_WAKEUP,
      cal.timeInMillis,
      buildAlarmPendingIntent(context, rec.id),
    )
  }

  private fun cancelDebtAlarmOnly(context: Context, debtId: String) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmManager.cancel(buildAlarmPendingIntent(context, debtId))
  }

  suspend fun rescheduleAll(context: Context) {
    val db = CongLuongDatabase.getInstance(context)
    val debts = db.debtDao().getAllDebtsOnce().map { it.toDomainModel() }
    val payments = db.debtDao().getAllPaymentsOnce().map { it.toDomainModel() }
    val items = DebtCalculator.buildDebtItems(debts, payments)
    items.forEach { scheduleDebt(context, it) }
  }

  suspend fun showDebtNotificationSuspend(context: Context, debtId: String) {
    ensureChannel(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val db = CongLuongDatabase.getInstance(context)
    val debtEntity = db.debtDao().getDebtByIdOnce(debtId) ?: return
    val paymentEntities = db.debtDao().getPaymentsForDebtOnce(debtId)
    val item =
      DebtCalculator.buildDebtItems(
        records = listOf(debtEntity.toDomainModel()),
        payments = paymentEntities.map { it.toDomainModel() },
      ).firstOrNull() ?: return

    if (item.isSettled) return

    val rec = item.record
    val notificationId = notificationIdForDebt(rec.id)
    val title =
      if (rec.direction == DebtDirection.LEND) {
        "Nhắc thu nợ · ${rec.counterpartyName}"
      } else {
        "Nhắc trả nợ · ${rec.counterpartyName}"
      }

    val dueLabel =
      when (val d = item.daysUntilDue) {
        null -> "Chưa đặt hạn"
        0 -> "Đến hạn hôm nay (${DebtCalculator.formatShortDateVi(rec.dueDate)})"
        in 1..Int.MAX_VALUE -> "Còn $d ngày (${DebtCalculator.formatShortDateVi(rec.dueDate)})"
        else -> "Quá hạn ${-d} ngày (${DebtCalculator.formatShortDateVi(rec.dueDate)})"
      }

    val body =
      buildString {
        append("$dueLabel · Còn lại ${Formatters.formatVnd(item.remainingAmount)}")
        if (item.paidAmount > 0L) {
          append(" (đã ${if (rec.direction == DebtDirection.LEND) "thu" else "trả"} ${Formatters.formatVnd(item.paidAmount)})")
        }
        if (rec.note.isNotBlank()) {
          append(" · ${rec.note}")
        }
      }

    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_OPEN_DEBT_TAB, true)
        putExtra(EXTRA_TARGET_DEBT_ID, rec.id)
      }
    val openPending =
      PendingIntent.getActivity(
        context,
        notificationId,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val settleIntent =
      Intent(context, DebtActionReceiver::class.java).apply {
        action = ACTION_MARK_SETTLED
        putExtra(EXTRA_DEBT_ID, rec.id)
        putExtra(EXTRA_NOTIFICATION_ID, notificationId)
      }
    val settlePending =
      PendingIntent.getBroadcast(
        context,
        notificationId + 1,
        settleIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val settleLabel =
      if (rec.direction == DebtDirection.LEND) "✓ Đã thu đủ" else "✓ Đã trả đủ"

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_clock)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .setContentIntent(openPending)
        .addAction(0, settleLabel, settlePending)
        .addAction(0, "Mở sổ nợ", openPending)
        .build()

    NotificationManagerCompat.from(context).notify(notificationId, notification)
  }

  private fun buildAlarmPendingIntent(context: Context, debtId: String): PendingIntent {
    val intent =
      Intent(context, DebtReminderReceiver::class.java).apply {
        putExtra(EXTRA_DEBT_ID, debtId)
      }
    return PendingIntent.getBroadcast(
      context,
      requestCodeForDebt(debtId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

class DebtReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val debtId = intent?.getStringExtra(DebtReminderScheduler.EXTRA_DEBT_ID) ?: return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        DebtReminderScheduler.showDebtNotificationSuspend(context.applicationContext, debtId)
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class DebtActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != DebtReminderScheduler.ACTION_MARK_SETTLED) return
    val debtId = intent.getStringExtra(DebtReminderScheduler.EXTRA_DEBT_ID) ?: return
    val notificationId =
      intent.getIntExtra(
        DebtReminderScheduler.EXTRA_NOTIFICATION_ID,
        DebtReminderScheduler.notificationIdForDebt(debtId),
      )
    val appCtx = context.applicationContext
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val db = CongLuongDatabase.getInstance(appCtx)
        val repo = CongLuongRepository(db, ConfigPreferencesStore(appCtx))
        repo.settleDebtFull(debtId, "Tất toán nhanh từ thông báo")
        DebtReminderScheduler.cancelDebt(appCtx, debtId)
        NotificationManagerCompat.from(appCtx).cancel(notificationId)
      } finally {
        pendingResult.finish()
      }
    }
  }
}

private fun DebtRecordEntity.toDomainModel(): DebtRecord =
  DebtRecord(
    id = id,
    direction = runCatching { DebtDirection.valueOf(direction) }.getOrDefault(DebtDirection.LEND),
    counterpartyName = counterpartyName,
    principalAmount = principalAmount,
    createdDate = createdDate,
    dueDate = dueDate,
    reminderEnabled = reminderEnabled,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    reminderDaysBefore = reminderDaysBefore,
    note = note,
    isSettledOverride = isSettledOverride,
    updatedAtMillis = updatedAtMillis,
  )

private fun DebtPaymentEntity.toDomainModel(): DebtPayment =
  DebtPayment(
    id = id,
    debtId = debtId,
    amount = amount,
    paidDate = paidDate,
    note = note,
    createdAtMillis = createdAtMillis,
  )
