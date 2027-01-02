package com.example.congluong.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.congluong.data.backup.BackupManager
import com.example.congluong.data.backup.BackupPreview
import com.example.congluong.data.backup.BackupValidationResult
import com.example.congluong.data.local.ConfigPreferencesStore
import com.example.congluong.data.local.CongLuongDatabase
import com.example.congluong.data.repository.CongLuongRepository
import com.example.congluong.domain.calendar.HolidayEngine
import com.example.congluong.domain.calendar.LunarCalendar
import com.example.congluong.domain.debt.DebtCalculator
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtItemUi
import com.example.congluong.domain.debt.DebtPayment
import com.example.congluong.domain.debt.DebtPersonGroupUi
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.debt.DebtSummary
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.model.HolidayOverride
import com.example.congluong.domain.model.LineOverride
import com.example.congluong.domain.model.LunarDate
import com.example.congluong.domain.model.MonthKey
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.MonthlyStats
import com.example.congluong.domain.model.PayslipResult
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.payroll.PayrollEngine
import com.example.congluong.domain.payroll.StatsEngine
import com.example.congluong.domain.rust.CalculationBackend
import com.example.congluong.notifications.DebtReminderScheduler
import com.example.congluong.notifications.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TimesheetRowModel(
  val date: DateKey,
  val lunar: LunarDate,
  val holiday: HolidayItem?,
  val record: DayRecord?,
  val isToday: Boolean,
  val isPayday: Boolean,
)

data class TimesheetTotals(
  val dayUnits: Double,
  val nightUnits: Double,
  val totalUnits: Double,
  val dayOtHours: Double,
  val nightOtHours: Double,
  val totalOtHours: Double,
  val daySundayHours: Double,
  val nightSundayHours: Double,
  val totalSundayHours: Double,
  val dayHolidayHours: Double,
  val nightHolidayHours: Double,
  val totalHolidayHours: Double,
)

data class CongLuongUiState(
  val selectedMonth: MonthKey = MonthKey.current(),
  val generalConfig: GeneralConfig = GeneralConfig(),
  val salaryConfig: SalaryConfig = SalaryConfig(),
  val attendanceMap: Map<String, DayRecord> = emptyMap(),
  val holidayOverrides: List<HolidayOverride> = emptyList(),
  val timesheetRows: List<TimesheetRowModel> = emptyList(),
  val timesheetTotals: TimesheetTotals = TimesheetTotals(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
  val holidaysInSelectedYear: List<HolidayItem> = emptyList(),
  val payslip: PayslipResult =
    PayrollEngine.calculatePayslip(
      MonthKey.current(),
      GeneralConfig(),
      SalaryConfig(),
      emptyMap(),
      null,
    ),
  val stats: MonthlyStats =
    StatsEngine.calculateMonthlyStats(
      MonthKey.current(),
      GeneralConfig(),
      emptyMap(),
      PayrollEngine.calculatePayslip(
        MonthKey.current(),
        GeneralConfig(),
        SalaryConfig(),
        emptyMap(),
        null,
      ),
    ),
  val pendingScrollDateIso: String? = null,
  val backupPreview: BackupPreview? = null,
  val debtItems: List<DebtItemUi> = emptyList(),
  val debtPersonGroups: List<DebtPersonGroupUi> = emptyList(),
  val debtSummary: DebtSummary = DebtSummary(),
)

class CongLuongViewModel(application: Application) : AndroidViewModel(application) {
  private val db = CongLuongDatabase.getInstance(application)
  private val configStore = ConfigPreferencesStore(application)
  private val repository = CongLuongRepository(db, configStore)
  private val holidayEngine = HolidayEngine()

  private val selectedMonthFlow = MutableStateFlow(MonthKey.current())
  private val pendingScrollDateFlow = MutableStateFlow<String?>(DateKey.today().toIsoString())
  private val backupPreviewFlow = MutableStateFlow<BackupPreview?>(null)

  init {
    viewModelScope.launch {
      val general = repository.generalConfig.first()
      val today = DateKey.today()
      val targetMonth = Formatters.getCycleMonthForDate(today, general.cycleStartDay)
      if (selectedMonthFlow.value != targetMonth) {
        selectedMonthFlow.value = targetMonth
      }
      if (pendingScrollDateFlow.value != today.toIsoString()) {
        pendingScrollDateFlow.value = today.toIsoString()
      }
    }
  }

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  val uiState: StateFlow<CongLuongUiState> =
    combine(
      selectedMonthFlow,
      repository.generalConfig,
      repository.salaryConfig,
      repository.attendanceMap,
      repository.payrollOverridesMap,
      repository.holidayOverridesList,
      pendingScrollDateFlow,
      backupPreviewFlow,
      repository.debtsList,
      repository.debtPaymentsList,
    ) { values ->
      val month = values[0] as MonthKey
      val general = values[1] as GeneralConfig
      val salary = values[2] as SalaryConfig
      @Suppress("UNCHECKED_CAST")
      val attendance = values[3] as Map<String, DayRecord>
      @Suppress("UNCHECKED_CAST")
      val overrides = values[4] as Map<String, MonthlyPayrollOverride>
      @Suppress("UNCHECKED_CAST")
      val holidayOverrides = values[5] as List<HolidayOverride>
      val scrollTarget = values[6] as String?
      val preview = values[7] as BackupPreview?
      @Suppress("UNCHECKED_CAST")
      val debts = values[8] as List<DebtRecord>
      @Suppress("UNCHECKED_CAST")
      val debtPayments = values[9] as List<DebtPayment>

      val today = DateKey.today()
      val cycleDates = Formatters.getDatesForCycle(month, general.cycleStartDay)

      val yearsInCycle = cycleDates.map { it.year }.distinct()
      val holidayMap = mutableMapOf<DateKey, HolidayItem>()
      for (yr in yearsInCycle) {
        val yrOv = holidayOverrides.filter { it.date.startsWith("%04d-".format(yr)) }
        val items =
          if (CalculationBackend.isUsingRust) {
            CalculationBackend.active.getHolidaysForYear(yr, yrOv)
          } else {
            holidayEngine.getHolidaysForYear(yr, yrOv)
          }
        items.forEach { holidayMap[it.date] = it }
      }

      val rows =
        cycleDates.map { d ->
          TimesheetRowModel(
            date = d,
            lunar = CalculationBackend.active.convertSolarToLunar(d),
            holiday = holidayMap[d],
            record = attendance[d.toIsoString()],
            isToday = d == today,
            isPayday = d.day == general.payday,
          )
        }

      var dayUnits = 0.0
      var nightUnits = 0.0
      var dayOt = 0.0
      var nightOt = 0.0
      var daySun = 0.0
      var nightSun = 0.0
      var dayHol = 0.0
      var nightHol = 0.0

      for (row in rows) {
        val rec = row.record ?: continue
        if (rec.shift == ShiftType.NIGHT) {
          nightUnits += rec.workUnits
          nightOt += rec.otHours
          nightSun += rec.sundayHours
          nightHol += rec.holidayHours
        } else {
          dayUnits += rec.workUnits
          dayOt += rec.otHours
          daySun += rec.sundayHours
          dayHol += rec.holidayHours
        }
      }

      val totals =
        TimesheetTotals(
          dayUnits = dayUnits,
          nightUnits = nightUnits,
          totalUnits = dayUnits + nightUnits,
          dayOtHours = dayOt,
          nightOtHours = nightOt,
          totalOtHours = dayOt + nightOt,
          daySundayHours = daySun,
          nightSundayHours = nightSun,
          totalSundayHours = daySun + nightSun,
          dayHolidayHours = dayHol,
          nightHolidayHours = nightHol,
          totalHolidayHours = dayHol + nightHol,
        )

      val yearHolidays =
        if (CalculationBackend.isUsingRust) {
          CalculationBackend.active.getHolidaysForYear(
            month.year,
            holidayOverrides.filter { it.date.startsWith("%04d-".format(month.year)) },
          )
        } else {
          holidayEngine.getHolidaysForYear(
            month.year,
            holidayOverrides.filter { it.date.startsWith("%04d-".format(month.year)) },
          )
        }

      val monthlyOverride = overrides[month.toIsoString()]
      val payslip =
        CalculationBackend.active.calculatePayslip(
          monthKey = month,
          generalConfig = general,
          salaryConfig = salary,
          attendanceMap = attendance,
          monthlyOverride = monthlyOverride,
        )
      val stats =
        CalculationBackend.active.calculateMonthlyStats(
          monthKey = month,
          generalConfig = general,
          attendanceMap = attendance,
          payslipResult = payslip,
          salaryConfig = salary,
        )

      val debtItems = DebtCalculator.buildDebtItems(debts, debtPayments, today)
      val debtPersonGroups = DebtCalculator.groupByPerson(debtItems)
      val debtSummary = DebtCalculator.computeSummary(debtItems, today)

      CongLuongUiState(
        selectedMonth = month,
        generalConfig = general,
        salaryConfig = salary,
        attendanceMap = attendance,
        holidayOverrides = holidayOverrides,
        timesheetRows = rows,
        timesheetTotals = totals,
        holidaysInSelectedYear = yearHolidays,
        payslip = payslip,
        stats = stats,
        pendingScrollDateIso = scrollTarget,
        backupPreview = preview,
        debtItems = debtItems,
        debtPersonGroups = debtPersonGroups,
        debtSummary = debtSummary,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = CongLuongUiState(),
    )

  fun getHolidaysForLookupYear(year: Int): List<HolidayItem> {
    val ov = uiState.value.holidayOverrides.filter { it.date.startsWith("%04d-".format(year)) }
    return if (CalculationBackend.isUsingRust) {
      CalculationBackend.active.getHolidaysForYear(year, ov)
    } else {
      holidayEngine.getHolidaysForYear(year, ov)
    }
  }

  fun selectMonth(month: MonthKey) {
    selectedMonthFlow.value = month
  }

  fun previousMonth() {
    selectedMonthFlow.value = selectedMonthFlow.value.previous()
  }

  fun nextMonth() {
    selectedMonthFlow.value = selectedMonthFlow.value.next()
  }

  fun jumpToToday(cycleStartDay: Int = uiState.value.generalConfig.cycleStartDay) {
    val today = DateKey.today()
    selectedMonthFlow.value = Formatters.getCycleMonthForDate(today, cycleStartDay)
    pendingScrollDateFlow.value = today.toIsoString()
  }

  fun jumpToHoliday(date: DateKey) {
    selectedMonthFlow.value =
      Formatters.getCycleMonthForDate(date, uiState.value.generalConfig.cycleStartDay)
    pendingScrollDateFlow.value = date.toIsoString()
  }

  fun clearPendingScrollDate() {
    pendingScrollDateFlow.value = null
  }

  fun saveDayRecord(record: DayRecord) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.saveDayRecord(record)
        }
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể lưu chấm công: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun clearDayRecord(dateIso: String) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.deleteDayRecord(dateIso)
        }
        _toastMessages.tryEmit("Đã xóa dữ liệu ngày $dateIso")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể xóa dữ liệu: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun saveGeneralConfig(config: GeneralConfig) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.saveGeneralConfig(config)
        }
        ReminderScheduler.scheduleFromConfig(
          context = getApplication(),
          config = config,
        )
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể lưu cài đặt: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun saveSalaryConfig(config: SalaryConfig) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.saveSalaryConfig(config)
        }
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể lưu mức lương: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun savePayslipLineOverride(lineId: String, extraHours: Double, customAmount: Long?) {
    val monthIso = uiState.value.selectedMonth.toIsoString()
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.savePayrollLineOverride(
            monthKey = monthIso,
            lineId = lineId,
            override = LineOverride(extraHours = extraHours, customAmount = customAmount),
          )
        }
        _toastMessages.tryEmit("Đã cập nhật khoản mục cho tháng $monthIso")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể cập nhật phiếu lương: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun resetPayslipLineOverride(lineId: String) {
    val monthIso = uiState.value.selectedMonth.toIsoString()
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.savePayrollLineOverride(monthKey = monthIso, lineId = lineId, override = null)
        }
        _toastMessages.tryEmit("Đã khôi phục tính toán tự động")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể khôi phục phiếu lương: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun saveCustomHoliday(dateIso: String, name: String) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.saveHolidayOverride(HolidayOverride(date = dateIso, name = name, isRemoved = false))
        }
        holidayEngine.clearCache()
        _toastMessages.tryEmit("Đã lưu ngày lễ tùy chỉnh $dateIso")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể lưu ngày lễ: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  suspend fun buildBackupJson(): Pair<String, String> {
    val nowStr = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
    val isoNow = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
    val payload = repository.exportCurrentBackup(isoNow)
    val json = BackupManager.encodeBackup(payload)
    repository.saveGeneralConfig(uiState.value.generalConfig.copy(lastBackupAt = isoNow))
    return json to nowStr
  }

  fun inspectImportedJson(rawJson: String) {
    when (val result = BackupManager.validateAndMigrate(rawJson)) {
      is BackupValidationResult.Valid -> {
        backupPreviewFlow.value = result.preview
      }
      is BackupValidationResult.Invalid -> {
        _toastMessages.tryEmit(result.message)
      }
    }
  }

  fun dismissBackupPreview() {
    backupPreviewFlow.value = null
  }

  fun saveDebt(record: DebtRecord) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.saveDebt(record)
          DebtReminderScheduler.rescheduleAll(getApplication())
        }
        val verb = if (record.direction == DebtDirection.LEND) "cho vay" else "đi vay"
        _toastMessages.tryEmit("Đã lưu khoản $verb của ${record.counterpartyName.trim()}")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể lưu khoản nợ: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun deleteDebt(debtId: String) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          DebtReminderScheduler.cancelDebt(getApplication(), debtId)
          repository.deleteDebt(debtId)
        }
        _toastMessages.tryEmit("Đã xóa khoản ghi nợ")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể xóa khoản nợ: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun addDebtPayment(payment: DebtPayment) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.addDebtPayment(payment)
          DebtReminderScheduler.rescheduleAll(getApplication())
        }
        _toastMessages.tryEmit("Đã ghi nhận ${Formatters.formatVnd(payment.amount)}")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể ghi nhận đợt thanh toán: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun deleteDebtPayment(paymentId: String, debtId: String) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.deleteDebtPayment(paymentId, debtId)
          DebtReminderScheduler.rescheduleAll(getApplication())
        }
        _toastMessages.tryEmit("Đã xóa đợt thanh toán và hoàn lại dư nợ")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể xóa đợt thanh toán: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun settleDebtFull(debtId: String) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.settleDebtFull(debtId)
          DebtReminderScheduler.cancelDebt(getApplication(), debtId)
        }
        _toastMessages.tryEmit("Đã đánh dấu tất toán xong")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể tất toán khoản nợ: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun reopenDebt(debtId: String) {
    viewModelScope.launch {
      try {
        withContext(Dispatchers.IO) {
          repository.reopenDebt(debtId)
          DebtReminderScheduler.rescheduleAll(getApplication())
        }
        _toastMessages.tryEmit("Đã mở lại khoản ghi nợ")
      } catch (e: Exception) {
        _toastMessages.tryEmit("Không thể mở lại khoản nợ: ${e.message ?: "Lỗi lưu trữ"}")
      }
    }
  }

  fun confirmRestoreBackup() {
    val preview = backupPreviewFlow.value ?: return
    viewModelScope.launch {
      repository.restoreBackup(preview.payload)
      holidayEngine.clearCache()
      ReminderScheduler.scheduleFromConfig(
        context = getApplication(),
        config = preview.payload.generalConfig,
      )
      withContext(Dispatchers.IO) {
        DebtReminderScheduler.rescheduleAll(getApplication())
      }
      backupPreviewFlow.value = null
      val debtNote =
        if (preview.debtRecordsCount > 0) " và ${preview.debtRecordsCount} khoản sổ nợ" else ""
      _toastMessages.tryEmit(
        "Đã khôi phục ${preview.attendanceDaysCount} ngày công$debtNote" +
          if (preview.migratedFromLegacy) " (đã chuyển đổi dữ liệu cũ)" else ""
      )
    }
  }

  fun notifyMessage(msg: String) {
    _toastMessages.tryEmit(msg)
  }
}
