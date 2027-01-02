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
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.congluong.data.local.AttendanceEntity
import com.example.congluong.data.local.ConfigPreferencesStore
import com.example.congluong.data.local.CongLuongDatabase
import com.example.congluong.domain.calendar.HolidayEngine
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.HolidayOverride
import com.example.congluong.domain.model.ReminderMode
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ReminderKind {
  COMBINED,
  WORK_ONLY,
  OVERTIME_ONLY,
}

object ReminderScheduler {
  const val CHANNEL_ID = "congluong_daily_reminder"
  private const val REQUEST_CODE_MAIN = 1001
  private const val REQUEST_CODE_OT = 1002
  private const val NOTIFICATION_ID_MAIN = 2001
  private const val NOTIFICATION_ID_OT = 2002

  const val ACTION_QUICK_LOG = "com.example.congluong.ACTION_QUICK_LOG"
  const val ACTION_REMOTE_INPUT_CHECK = "com.example.congluong.ACTION_REMOTE_INPUT_CHECK"
  const val KEY_QUICK_CHECK_INPUT = "key_quick_check_input"

  const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
  const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
  const val EXTRA_DATE_ISO = "extra_date_iso"
  const val EXTRA_WORK_UNITS = "extra_work_units"
  const val EXTRA_OT_HOURS = "extra_ot_hours"
  const val EXTRA_SUNDAY_HOURS = "extra_sunday_hours"
  const val EXTRA_HOLIDAY_HOURS = "extra_holiday_hours"

  const val EXTRA_OPEN_QUICK_CHECK = "extra_open_quick_check"
  const val EXTRA_TARGET_DATE_ISO = "extra_target_date_iso"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          context.getString(R.string.reminder_channel_name),
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = context.getString(R.string.reminder_channel_desc)
        }
      manager.createNotificationChannel(channel)
    }
  }

  fun scheduleFromConfig(context: Context, config: GeneralConfig) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    val mainPending = buildAlarmPendingIntent(context, REQUEST_CODE_MAIN, ReminderKind.COMBINED)
    val otPending = buildAlarmPendingIntent(context, REQUEST_CODE_OT, ReminderKind.OVERTIME_ONLY)
    alarmManager.cancel(mainPending)
    alarmManager.cancel(otPending)

    if (!config.reminderEnabled) return
    ensureChannel(context)

    if (config.reminderMode == ReminderMode.COMBINED) {
      scheduleAlarmAt(
        alarmManager = alarmManager,
        pendingIntent = buildAlarmPendingIntent(context, REQUEST_CODE_MAIN, ReminderKind.COMBINED),
        hour = config.reminderHour,
        minute = config.reminderMinute,
      )
    } else {
      scheduleAlarmAt(
        alarmManager = alarmManager,
        pendingIntent = buildAlarmPendingIntent(context, REQUEST_CODE_MAIN, ReminderKind.WORK_ONLY),
        hour = config.reminderHour,
        minute = config.reminderMinute,
      )
      if (config.otReminderEnabled) {
        scheduleAlarmAt(
          alarmManager = alarmManager,
          pendingIntent = buildAlarmPendingIntent(context, REQUEST_CODE_OT, ReminderKind.OVERTIME_ONLY),
          hour = config.otReminderHour,
          minute = config.otReminderMinute,
        )
      }
    }
  }

  fun scheduleDaily(context: Context, enabled: Boolean, hour: Int, minute: Int) {
    val appCtx = context.applicationContext
    CoroutineScope(Dispatchers.IO).launch {
      val cfg = ConfigPreferencesStore(appCtx).generalConfigFlow.first()
      scheduleFromConfig(
        appCtx,
        cfg.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute),
      )
    }
  }

  private fun buildAlarmPendingIntent(
    context: Context,
    requestCode: Int,
    kind: ReminderKind,
  ): PendingIntent {
    val intent =
      Intent(context, ReminderReceiver::class.java).apply {
        putExtra(EXTRA_REMINDER_KIND, kind.name)
      }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun scheduleAlarmAt(
    alarmManager: AlarmManager,
    pendingIntent: PendingIntent,
    hour: Int,
    minute: Int,
  ) {
    val cal =
      Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) {
          add(Calendar.DAY_OF_YEAR, 1)
        }
      }

    alarmManager.setInexactRepeating(
      AlarmManager.RTC_WAKEUP,
      cal.timeInMillis,
      AlarmManager.INTERVAL_DAY,
      pendingIntent,
    )
  }

  fun showReminderNow(context: Context, kindOverride: ReminderKind? = null) {
    val appCtx = context.applicationContext
    CoroutineScope(Dispatchers.IO).launch {
      showReminderNowSuspend(appCtx, kindOverride)
    }
  }

  suspend fun showReminderNowSuspend(
    context: Context,
    kindOverride: ReminderKind? = null,
  ) {
    ensureChannel(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val config = ConfigPreferencesStore(context).generalConfigFlow.first()
    val effectiveKind =
      kindOverride
        ?: if (config.reminderMode == ReminderMode.SEPARATE) ReminderKind.WORK_ONLY else ReminderKind.COMBINED

    val today = DateKey.today()
    val todayIso = today.toIsoString()
    val db = CongLuongDatabase.getInstance(context)
    val existingRecord = db.attendanceDao().getByDateOnce(todayIso)?.toDayRecord()
    val holidayOverrides =
      db.holidayOverrideDao().getAllOnce().map {
        HolidayOverride(date = it.date, name = it.name, isRemoved = it.isRemoved)
      }
    val todayHoliday =
      HolidayEngine()
        .getHolidaysForYear(today.year, holidayOverrides.filter { it.date.startsWith("%04d-".format(today.year)) })
        .firstOrNull { it.date == today }

    val isSunday = today.isSunday()
    val isHoliday = todayHoliday != null
    val dateHeader = "${Formatters.shortWeekdayVi(today)}, %02d/%02d".format(today.day, today.month)
    val defaultWork = config.reminderDefaultWorkUnits.coerceIn(0.5, 1.0)
    val defaultWorkLabel = Formatters.formatHoursAlways(defaultWork)
    val otPresets =
      config.reminderQuickOtPresets
        .filter { it > 0.0 }
        .distinct()
        .sorted()
        .ifEmpty { listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0) }

    val notificationId =
      if (effectiveKind == ReminderKind.OVERTIME_ONLY) NOTIFICATION_ID_OT else NOTIFICATION_ID_MAIN

    val defaultTitle =
      when (effectiveKind) {
        ReminderKind.WORK_ONLY ->
          when {
            isHoliday -> "Chốt công ngày lễ (${todayHoliday!!.name})"
            isSunday -> "Chốt công Chủ nhật ($dateHeader)"
            else -> "Hết ca làm ($dateHeader) · Chốt ngày công hôm nay"
          }
        ReminderKind.OVERTIME_ONLY ->
          when {
            isHoliday -> "Tăng ca ngày lễ (${todayHoliday!!.name})?"
            isSunday -> "Làm thêm Chủ nhật ($dateHeader)?"
            else -> "Thông báo tăng ca ($dateHeader) · Có tăng ca không?"
          }
        ReminderKind.COMBINED ->
          when {
            isHoliday -> "Hết ngày lễ (${todayHoliday!!.name}) · Có làm lễ không?"
            isSunday -> "Cuối ngày Chủ nhật ($dateHeader) · Có làm thêm không?"
            else -> "Hết ngày công hôm nay ($dateHeader) · Có tăng ca không?"
          }
      }

    val customTitle =
      if (effectiveKind == ReminderKind.OVERTIME_ONLY) config.otReminderCustomTitle.trim()
      else config.reminderCustomTitle.trim()
    val title = customTitle.ifBlank { defaultTitle }

    val customBody =
      if (effectiveKind == ReminderKind.OVERTIME_ONLY) config.otReminderCustomBody.trim()
      else config.reminderCustomBody.trim()

    val defaultBody =
      if (existingRecord != null && existingRecord.hasAnyData) {
        "Hiện tại: ${NotificationCheckParser.formatSummary(existingRecord)}. Chọn lại hoặc bổ sung bên dưới."
      } else {
        when (effectiveKind) {
          ReminderKind.WORK_ONLY ->
            when {
              isHoliday -> "Tích nhanh 1 công lễ hoặc chọn số giờ làm lễ hôm nay."
              isSunday -> "Hôm nay là Chủ nhật, chạm để tích công hoặc giờ làm CN."
              else -> "Hôm nay bạn đi làm đủ $defaultWorkLabel công, 0.5 công hay nghỉ phép? Tích nhanh bên dưới."
            }
          ReminderKind.OVERTIME_ONLY ->
            when {
              isSunday -> "Tích nhanh số giờ làm Chủ nhật hôm nay hoặc chọn Không làm thêm."
              isHoliday -> "Tích nhanh số giờ làm Ngày lễ hôm nay."
              else -> "Chọn nhanh số giờ tăng ca hôm nay (từ ${otPresets.joinToString(", ") { "${Formatters.formatHoursAlways(it)}h" }})."
            }
          ReminderKind.COMBINED ->
            when {
              isHoliday -> "Chọn nhanh bên dưới để tích công lễ hoặc nhập số giờ làm lễ hôm nay."
              isSunday -> "Chọn nhanh bên dưới để tích giờ làm Chủ nhật hoặc mở bảng tích công & giờ."
              else -> "Bạn có tăng ca không? Tích nhanh $defaultWorkLabel công, chọn giờ OT hoặc mở bảng tích chi tiết."
            }
        }
      }
    val body =
      if (customBody.isNotBlank()) {
        if (existingRecord != null && existingRecord.hasAnyData) {
          "$customBody (Hiện tại: ${NotificationCheckParser.formatSummary(existingRecord)})"
        } else {
          customBody
        }
      } else {
        defaultBody
      }

    val openReqCode = if (effectiveKind == ReminderKind.OVERTIME_ONLY) 2200 else 2100
    val openQuickCheckPending =
      buildOpenQuickCheckPendingIntent(
        context = context,
        dateIso = todayIso,
        kind = effectiveKind,
        requestCode = openReqCode,
      )

    val builder =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_clock)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setAutoCancel(true)
        .setContentIntent(openQuickCheckPending)

    when (effectiveKind) {
      ReminderKind.WORK_ONLY -> {
        val action1Req = 2111
        val workActionPending =
          buildQuickLogPendingIntent(
            context = context,
            dateIso = todayIso,
            kind = ReminderKind.WORK_ONLY,
            notificationId = notificationId,
            workUnits = defaultWork,
            otHours = null, // preserve existing OT
            sundayHours = null,
            holidayHours = null,
            requestCode = action1Req,
          )
        builder.addAction(0, "✓ $defaultWorkLabel công", workActionPending)

        val workChoices =
          if (isSunday) {
            arrayOf("CN 8h", "CN 4h", "1 công", "0.5 công", "0 công")
          } else {
            arrayOf("1 công", "0.5 công", "0 công", "Nghỉ phép PN", "Nghỉ phép PL")
          }
        val workRemoteInput =
          RemoteInput.Builder(KEY_QUICK_CHECK_INPUT)
            .setLabel("Chọn hoặc nhập số công (vd: 1 công, 0.5 công, PN)")
            .setChoices(workChoices)
            .build()
        val workRemotePending =
          buildRemoteInputPendingIntent(
            context = context,
            dateIso = todayIso,
            kind = ReminderKind.WORK_ONLY,
            notificationId = notificationId,
            requestCode = 2112,
          )
        builder.addAction(
          NotificationCompat.Action.Builder(0, "0.5 công / Khác", workRemotePending)
            .addRemoteInput(workRemoteInput)
            .setAllowGeneratedReplies(false)
            .build()
        )
        builder.addAction(0, "Tích ngày công", openQuickCheckPending)
      }

      ReminderKind.OVERTIME_ONLY -> {
        val noOtPending =
          buildQuickLogPendingIntent(
            context = context,
            dateIso = todayIso,
            kind = ReminderKind.OVERTIME_ONLY,
            notificationId = notificationId,
            workUnits = existingRecord?.workUnits ?: if (isSunday) 0.0 else defaultWork,
            otHours = 0.0,
            sundayHours = if (isSunday) 0.0 else null,
            holidayHours = null,
            requestCode = 2211,
          )
        builder.addAction(0, if (isSunday) "✓ Nghỉ CN (0h)" else "✓ Không OT (0h)", noOtPending)

        val otChoices =
          when {
            isSunday -> arrayOf("CN 4h", "CN 8h", "CN 10h", "CN 12h", "0h")
            isHoliday -> arrayOf("Lễ 4h", "Lễ 8h", "Lễ 10h", "Lễ 12h", "0h")
            else ->
              (otPresets.map { "${Formatters.formatHoursAlways(it)}h OT" } +
                listOf("0.5 công + 2h OT", "0h")).toTypedArray()
          }
        val otRemoteInput =
          RemoteInput.Builder(KEY_QUICK_CHECK_INPUT)
            .setLabel(if (isSunday) "Chọn giờ CN (vd: 8, 10)" else "Chọn hoặc nhập giờ tăng ca (vd: 2, 1.5)")
            .setChoices(otChoices)
            .build()
        val otRemotePending =
          buildRemoteInputPendingIntent(
            context = context,
            dateIso = todayIso,
            kind = ReminderKind.OVERTIME_ONLY,
            notificationId = notificationId,
            requestCode = 2212,
          )
        builder.addAction(
          NotificationCompat.Action.Builder(
            0,
            if (isSunday) "Chọn giờ CN" else "Có OT · Chọn giờ",
            otRemotePending,
          )
            .addRemoteInput(otRemoteInput)
            .setAllowGeneratedReplies(false)
            .build()
        )
        builder.addAction(0, "Tích giờ OT", openQuickCheckPending)
      }

      ReminderKind.COMBINED -> {
        val presetPending =
          when {
            isSunday ->
              buildQuickLogPendingIntent(
                context = context,
                dateIso = todayIso,
                kind = ReminderKind.COMBINED,
                notificationId = notificationId,
                workUnits = existingRecord?.workUnits ?: 0.0,
                otHours = existingRecord?.otHours ?: 0.0,
                sundayHours = 8.0,
                holidayHours = existingRecord?.holidayHours ?: 0.0,
                requestCode = 2101,
              )
            isHoliday ->
              buildQuickLogPendingIntent(
                context = context,
                dateIso = todayIso,
                kind = ReminderKind.COMBINED,
                notificationId = notificationId,
                workUnits = 1.0,
                otHours = 0.0,
                sundayHours = 0.0,
                holidayHours = existingRecord?.holidayHours ?: 0.0,
                requestCode = 2101,
              )
            else ->
              buildQuickLogPendingIntent(
                context = context,
                dateIso = todayIso,
                kind = ReminderKind.COMBINED,
                notificationId = notificationId,
                workUnits = defaultWork,
                otHours = 0.0,
                sundayHours = existingRecord?.sundayHours ?: 0.0,
                holidayHours = existingRecord?.holidayHours ?: 0.0,
                requestCode = 2101,
              )
          }
        val presetLabel =
          when {
            isSunday -> "✓ Làm CN 8h"
            isHoliday -> "✓ 1 công Lễ (0h)"
            else -> "✓ $defaultWorkLabel công · 0h OT"
          }
        builder.addAction(0, presetLabel, presetPending)

        val choices =
          when {
            isSunday -> arrayOf("CN 4h", "CN 8h", "CN 10h", "CN 12h", "1 công + 0h OT", "1 công + 2h OT")
            isHoliday -> arrayOf("Lễ 4h", "Lễ 8h", "Lễ 10h", "Lễ 12h", "1 công + 0h OT")
            else ->
              (otPresets.map { "$defaultWorkLabel công + ${Formatters.formatHoursAlways(it)}h OT" } +
                listOf("0.5 công + 0h OT", "0.5 công + 2h OT")).toTypedArray()
          }
        val remoteInputLabel =
          when {
            isSunday -> "Chọn giờ CN hoặc nhập (vd: 8, 10)"
            isHoliday -> "Chọn giờ Lễ hoặc nhập (vd: 8, 10)"
            else -> "Chọn hoặc nhập công & giờ OT (vd: 2, 0.5c 2h)"
          }
        val remoteInput =
          RemoteInput.Builder(KEY_QUICK_CHECK_INPUT)
            .setLabel(remoteInputLabel)
            .setChoices(choices)
            .build()
        val remotePending =
          buildRemoteInputPendingIntent(
            context = context,
            dateIso = todayIso,
            kind = ReminderKind.COMBINED,
            notificationId = notificationId,
            requestCode = 2102,
          )
        val remoteActionLabel =
          when {
            isSunday -> "Chọn giờ CN"
            isHoliday -> "Chọn giờ Lễ"
            else -> "Có OT · Chọn giờ"
          }
        builder.addAction(
          NotificationCompat.Action.Builder(0, remoteActionLabel, remotePending)
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()
        )
        builder.addAction(0, "Tích công & giờ", openQuickCheckPending)
      }
    }

    NotificationManagerCompat.from(context).notify(notificationId, builder.build())
  }

  internal fun showSavedConfirmationNotification(
    context: Context,
    record: DayRecord,
    kind: ReminderKind,
    notificationId: Int,
    otPresets: List<Double>,
    defaultWorkUnits: Double,
  ) {
    ensureChannel(context)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val date = DateKey.parse(record.date) ?: DateKey.today()
    val dateLabel = "${Formatters.shortWeekdayVi(date)}, %02d/%02d".format(date.day, date.month)
    val summary = NotificationCheckParser.formatSummary(record)

    val openQuickCheckPending =
      buildOpenQuickCheckPendingIntent(
        context = context,
        dateIso = record.date,
        kind = kind,
        requestCode = if (notificationId == NOTIFICATION_ID_OT) 2205 else 2105,
      )
    val openAppPending =
      PendingIntent.getActivity(
        context,
        if (notificationId == NOTIFICATION_ID_OT) 2206 else 2106,
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val defaultWorkLabel = Formatters.formatHoursAlways(defaultWorkUnits)
    val cleanPresets = otPresets.filter { it > 0.0 }.distinct().sorted().ifEmpty { listOf(1.0, 2.0, 3.0) }
    val choices =
      when {
        date.isSunday() -> arrayOf("CN 4h", "CN 8h", "CN 10h", "CN 12h", "0h")
        kind == ReminderKind.WORK_ONLY -> arrayOf("1 công", "0.5 công", "0 công", "Nghỉ phép PN")
        kind == ReminderKind.OVERTIME_ONLY -> (listOf("0h") + cleanPresets.map { "${Formatters.formatHoursAlways(it)}h OT" }).toTypedArray()
        else ->
          (listOf("$defaultWorkLabel công + 0h OT") +
            cleanPresets.take(4).map { "$defaultWorkLabel công + ${Formatters.formatHoursAlways(it)}h OT" } +
            listOf("0.5 công + 0h OT")).toTypedArray()
      }
    val remoteInput =
      RemoteInput.Builder(KEY_QUICK_CHECK_INPUT)
        .setLabel("Đổi lại công hoặc giờ tăng ca")
        .setChoices(choices)
        .build()
    val remotePending =
      buildRemoteInputPendingIntent(
        context = context,
        dateIso = record.date,
        kind = kind,
        notificationId = notificationId,
        requestCode = if (notificationId == NOTIFICATION_ID_OT) 2207 else 2107,
      )
    val adjustAction =
      NotificationCompat.Action.Builder(0, if (kind == ReminderKind.WORK_ONLY) "Đổi công" else "Đổi giờ", remotePending)
        .addRemoteInput(remoteInput)
        .setAllowGeneratedReplies(false)
        .build()

    val confirmTitle =
      when (kind) {
        ReminderKind.WORK_ONLY -> "Đã chốt ngày công ($dateLabel)"
        ReminderKind.OVERTIME_ONLY -> "Đã cập nhật tăng ca ($dateLabel)"
        ReminderKind.COMBINED -> "Đã chấm công hôm nay ($dateLabel)"
      }

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification_clock)
        .setContentTitle(confirmTitle)
        .setContentText(summary)
        .setStyle(NotificationCompat.BigTextStyle().bigText("Đã lưu: $summary"))
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .setContentIntent(openAppPending)
        .addAction(adjustAction)
        .addAction(0, "Tích chi tiết", openQuickCheckPending)
        .build()

    NotificationManagerCompat.from(context).notify(notificationId, notification)
  }

  private fun buildOpenQuickCheckPendingIntent(
    context: Context,
    dateIso: String,
    kind: ReminderKind,
    requestCode: Int,
  ): PendingIntent {
    val openIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_OPEN_QUICK_CHECK, true)
        putExtra(EXTRA_TARGET_DATE_ISO, dateIso)
        putExtra(EXTRA_REMINDER_KIND, kind.name)
      }
    return PendingIntent.getActivity(
      context,
      requestCode,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildQuickLogPendingIntent(
    context: Context,
    dateIso: String,
    kind: ReminderKind,
    notificationId: Int,
    workUnits: Double?,
    otHours: Double?,
    sundayHours: Double?,
    holidayHours: Double?,
    requestCode: Int,
  ): PendingIntent {
    val intent =
      Intent(context, NotificationActionReceiver::class.java).apply {
        action = ACTION_QUICK_LOG
        putExtra(EXTRA_DATE_ISO, dateIso)
        putExtra(EXTRA_REMINDER_KIND, kind.name)
        putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        workUnits?.let { putExtra(EXTRA_WORK_UNITS, it) }
        otHours?.let { putExtra(EXTRA_OT_HOURS, it) }
        sundayHours?.let { putExtra(EXTRA_SUNDAY_HOURS, it) }
        holidayHours?.let { putExtra(EXTRA_HOLIDAY_HOURS, it) }
      }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun buildRemoteInputPendingIntent(
    context: Context,
    dateIso: String,
    kind: ReminderKind,
    notificationId: Int,
    requestCode: Int,
  ): PendingIntent {
    val intent =
      Intent(context, NotificationActionReceiver::class.java).apply {
        action = ACTION_REMOTE_INPUT_CHECK
        putExtra(EXTRA_DATE_ISO, dateIso)
        putExtra(EXTRA_REMINDER_KIND, kind.name)
        putExtra(EXTRA_NOTIFICATION_ID, notificationId)
      }
    val mutabilityFlag =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_MUTABLE
      } else {
        0
      }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or mutabilityFlag,
    )
  }
}

private fun AttendanceEntity.toDayRecord(): DayRecord =
  DayRecord(
    date = date,
    shift = if (shift == "NIGHT") ShiftType.NIGHT else ShiftType.DAY,
    workUnits = workUnits,
    otHours = otHours,
    sundayHours = sundayHours,
    holidayHours = holidayHours,
    leaveCode = leaveCode,
    note = note,
  )

class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val kindName = intent?.getStringExtra(ReminderScheduler.EXTRA_REMINDER_KIND)
    val kind = kindName?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        ReminderScheduler.showReminderNowSuspend(context.applicationContext, kind)
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class NotificationActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val action = intent?.action ?: return
    val dateIso = intent.getStringExtra(ReminderScheduler.EXTRA_DATE_ISO) ?: DateKey.today().toIsoString()
    val kindName = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_KIND)
    val kind = kindName?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() } ?: ReminderKind.COMBINED
    val notificationId =
      intent.getIntExtra(
        ReminderScheduler.EXTRA_NOTIFICATION_ID,
        if (kind == ReminderKind.OVERTIME_ONLY) 2002 else 2001,
      )
    val appCtx = context.applicationContext
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        val config = ConfigPreferencesStore(appCtx).generalConfigFlow.first()
        val db = CongLuongDatabase.getInstance(appCtx)
        val existingRecord = db.attendanceDao().getByDateOnce(dateIso)?.toDayRecord()
        val parsedDate = DateKey.parse(dateIso) ?: DateKey.today()
        val isSunday = parsedDate.isSunday()

        val holidayOverrides =
          db.holidayOverrideDao().getAllOnce().map {
            HolidayOverride(date = it.date, name = it.name, isRemoved = it.isRemoved)
          }
        val isHoliday =
          HolidayEngine()
            .getHolidaysForYear(
              parsedDate.year,
              holidayOverrides.filter { it.date.startsWith("%04d-".format(parsedDate.year)) },
            )
            .any { it.date == parsedDate }

        val updatedRecord: DayRecord? =
          when (action) {
            ReminderScheduler.ACTION_QUICK_LOG -> {
              val base = existingRecord ?: DayRecord(date = dateIso)
              base.copy(
                date = dateIso,
                workUnits =
                  if (intent.hasExtra(ReminderScheduler.EXTRA_WORK_UNITS)) {
                    intent.getDoubleExtra(ReminderScheduler.EXTRA_WORK_UNITS, base.workUnits)
                  } else {
                    base.workUnits
                  },
                otHours =
                  if (intent.hasExtra(ReminderScheduler.EXTRA_OT_HOURS)) {
                    intent.getDoubleExtra(ReminderScheduler.EXTRA_OT_HOURS, base.otHours)
                  } else {
                    base.otHours
                  },
                sundayHours =
                  if (intent.hasExtra(ReminderScheduler.EXTRA_SUNDAY_HOURS)) {
                    intent.getDoubleExtra(ReminderScheduler.EXTRA_SUNDAY_HOURS, base.sundayHours)
                  } else {
                    base.sundayHours
                  },
                holidayHours =
                  if (intent.hasExtra(ReminderScheduler.EXTRA_HOLIDAY_HOURS)) {
                    intent.getDoubleExtra(ReminderScheduler.EXTRA_HOLIDAY_HOURS, base.holidayHours)
                  } else {
                    base.holidayHours
                  },
                leaveCode = null,
              )
            }

            ReminderScheduler.ACTION_REMOTE_INPUT_CHECK -> {
              val rawText =
                RemoteInput.getResultsFromIntent(intent)
                  ?.getCharSequence(ReminderScheduler.KEY_QUICK_CHECK_INPUT)
                  ?.toString()
                  .orEmpty()
              val defaultWork =
                if (existingRecord != null && existingRecord.workUnits > 0.0) {
                  existingRecord.workUnits
                } else {
                  config.reminderDefaultWorkUnits.coerceIn(0.5, 1.0)
                }
              val selection =
                NotificationCheckParser.parse(
                  rawInput = rawText,
                  defaultWorkUnits = defaultWork,
                  isSunday = isSunday,
                  isHoliday = isHoliday,
                  preserveExistingHoursOnWorkOnly = (kind == ReminderKind.WORK_ONLY),
                )
              selection?.let { NotificationCheckParser.applyToRecord(dateIso, existingRecord, it) }
            }

            else -> null
          }

        if (updatedRecord != null) {
          if (!updatedRecord.hasAnyData) {
            db.attendanceDao().deleteByDate(dateIso)
          } else {
            db.attendanceDao().upsert(
              AttendanceEntity(
                date = updatedRecord.date,
                shift = updatedRecord.shift.name,
                workUnits = updatedRecord.workUnits,
                otHours = updatedRecord.otHours,
                sundayHours = updatedRecord.sundayHours,
                holidayHours = updatedRecord.holidayHours,
                leaveCode = updatedRecord.leaveCode,
                note = updatedRecord.note,
              )
            )
          }
          ReminderScheduler.showSavedConfirmationNotification(
            context = appCtx,
            record = updatedRecord,
            kind = kind,
            notificationId = notificationId,
            otPresets = config.reminderQuickOtPresets,
            defaultWorkUnits = config.reminderDefaultWorkUnits,
          )
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val appCtx = context.applicationContext
        val cfg = ConfigPreferencesStore(appCtx).generalConfigFlow.first()
        ReminderScheduler.scheduleFromConfig(appCtx, cfg)
        DebtReminderScheduler.rescheduleAll(appCtx)
      } finally {
        pendingResult.finish()
      }
    }
  }
}
