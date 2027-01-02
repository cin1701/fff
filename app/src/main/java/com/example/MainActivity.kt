package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.congluong.domain.calendar.HolidayEngine
import com.example.congluong.domain.calendar.LunarCalendar
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.HolidayItem
import com.example.congluong.domain.payroll.Formatters
import com.example.congluong.domain.rust.CalculationBackend
import com.example.congluong.notifications.DebtReminderScheduler
import com.example.congluong.notifications.NotificationCheckParser
import com.example.congluong.notifications.ReminderKind
import com.example.congluong.notifications.ReminderScheduler
import com.example.congluong.platform.ExportService
import com.example.congluong.ui.CongLuongViewModel
import com.example.congluong.ui.TimesheetRowModel
import com.example.congluong.ui.components.AppTab
import com.example.congluong.ui.components.FloatingGlassBottomNav
import com.example.congluong.ui.components.GlassAtmosphereBackground
import com.example.congluong.ui.components.GlassNavigationRail
import com.example.congluong.ui.screens.DebtDetailBottomSheet
import com.example.congluong.ui.screens.DebtFormBottomSheet
import com.example.congluong.ui.screens.DebtLedgerScreen
import com.example.congluong.ui.screens.EntryFocusField
import com.example.congluong.ui.screens.HolidayLookupSheet
import com.example.congluong.ui.screens.LaborRights2026Sheet
import com.example.congluong.ui.screens.NotificationQuickCheckSheet
import com.example.congluong.ui.screens.PayslipScreen
import com.example.congluong.ui.screens.QuickEntryBottomSheet
import com.example.congluong.ui.screens.SettingsScreen
import com.example.congluong.ui.screens.StatsScreen
import com.example.congluong.ui.screens.TimesheetScreen
import com.example.ui.theme.CongLuongTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val viewModel: CongLuongViewModel by viewModels()
  private val pendingQuickCheckPayload = mutableStateOf<Pair<String, ReminderKind>?>(null)
  private val pendingDebtDeepLinkId = mutableStateOf<String?>(null)
  private val pendingOpenDebtTab = mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleQuickCheckIntent(intent)
    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      CongLuongTheme(themeMode = uiState.generalConfig.themeMode) {
        CongLuongAppRoot(
          viewModel = viewModel,
          pendingQuickCheckPayload = pendingQuickCheckPayload.value,
          onConsumeQuickCheck = { pendingQuickCheckPayload.value = null },
          pendingOpenDebtTab = pendingOpenDebtTab.value,
          pendingDebtDeepLinkId = pendingDebtDeepLinkId.value,
          onConsumeDebtDeepLink = {
            pendingOpenDebtTab.value = false
            pendingDebtDeepLinkId.value = null
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleQuickCheckIntent(intent)
  }

  private fun handleQuickCheckIntent(intent: Intent?) {
    if (intent?.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_QUICK_CHECK, false) == true) {
      val targetIso =
        intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_DATE_ISO) ?: DateKey.today().toIsoString()
      val kindName = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_KIND)
      val kind = kindName?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() } ?: ReminderKind.COMBINED
      pendingQuickCheckPayload.value = targetIso to kind
      intent.removeExtra(ReminderScheduler.EXTRA_OPEN_QUICK_CHECK)
    }
    if (intent?.getBooleanExtra(DebtReminderScheduler.EXTRA_OPEN_DEBT_TAB, false) == true) {
      pendingOpenDebtTab.value = true
      pendingDebtDeepLinkId.value = intent.getStringExtra(DebtReminderScheduler.EXTRA_TARGET_DEBT_ID)
      intent.removeExtra(DebtReminderScheduler.EXTRA_OPEN_DEBT_TAB)
    }
  }
}

@Composable
private fun CongLuongAppRoot(
  viewModel: CongLuongViewModel,
  pendingQuickCheckPayload: Pair<String, ReminderKind>?,
  onConsumeQuickCheck: () -> Unit,
  pendingOpenDebtTab: Boolean,
  pendingDebtDeepLinkId: String?,
  onConsumeDebtDeepLink: () -> Unit,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val lifecycleOwner = LocalLifecycleOwner.current
  val timesheetListState = rememberLazyListState()

  var selectedTab by rememberSaveable { mutableStateOf(AppTab.TIMESHEET) }
  var lastActiveDateIso by rememberSaveable { mutableStateOf(DateKey.today().toIsoString()) }
  var editingTarget by remember { mutableStateOf<Pair<TimesheetRowModel, EntryFocusField>?>(null) }
  var quickCheckTargetIso by rememberSaveable { mutableStateOf<String?>(null) }
  var quickCheckKindName by rememberSaveable { mutableStateOf(ReminderKind.COMBINED.name) }
  var showHolidayModal by remember { mutableStateOf(false) }
  var showLaborRightsSheet by remember { mutableStateOf(false) }
  var debtFormTarget by remember { mutableStateOf<Pair<DebtDirection, DebtRecord?>?>(null) }
  var selectedDebtId by rememberSaveable { mutableStateOf<String?>(null) }

  LaunchedEffect(pendingQuickCheckPayload) {
    val (iso, kind) = pendingQuickCheckPayload ?: return@LaunchedEffect
    selectedTab = AppTab.TIMESHEET
    val parsed = DateKey.parse(iso)
    if (parsed != null) {
      viewModel.jumpToHoliday(parsed)
    } else {
      viewModel.jumpToToday()
    }
    quickCheckTargetIso = iso
    quickCheckKindName = kind.name
    onConsumeQuickCheck()
  }

  LaunchedEffect(pendingOpenDebtTab, pendingDebtDeepLinkId) {
    if (pendingOpenDebtTab) {
      selectedTab = AppTab.DEBT
      if (!pendingDebtDeepLinkId.isNullOrBlank()) {
        selectedDebtId = pendingDebtDeepLinkId
      }
      onConsumeDebtDeepLink()
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer =
      LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_START) {
          val currentDateIso = DateKey.today().toIsoString()
          if (currentDateIso != lastActiveDateIso) {
            lastActiveDateIso = currentDateIso
            selectedTab = AppTab.TIMESHEET
            viewModel.jumpToToday()
          }
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(Unit) {
    viewModel.toastMessages.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  BackHandler(enabled = selectedTab != AppTab.TIMESHEET) {
    selectedTab = AppTab.TIMESHEET
  }

  Box(modifier = Modifier.fillMaxSize()) {
    GlassAtmosphereBackground {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          snackbarHost = {
            SnackbarHost(
              hostState = snackbarHostState,
              modifier =
                Modifier
                  .navigationBarsPadding()
                  .padding(horizontal = 16.dp, vertical = 8.dp),
            )
          },
          bottomBar = {
            if (!useRail) {
              FloatingGlassBottomNav(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
              )
            }
          },
        ) { innerPadding ->
          val bottomReserve = innerPadding.calculateBottomPadding()

          Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
              GlassNavigationRail(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                modifier = Modifier.fillMaxHeight(),
              )
            }

            Box(
              modifier = Modifier.weight(1f).fillMaxHeight(),
              contentAlignment = Alignment.TopCenter,
            ) {
              Crossfade(
                targetState = selectedTab,
                modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                label = "tabCrossfade",
              ) { tab ->
                when (tab) {
                  AppTab.TIMESHEET ->
                    TimesheetScreen(
                      uiState = uiState,
                      onPreviousMonth = viewModel::previousMonth,
                      onNextMonth = viewModel::nextMonth,
                      onJumpToToday = { viewModel.jumpToToday() },
                      onOpenHolidayModal = { showHolidayModal = true },
                      onExportCsv = {
                        val cycleDates =
                          Formatters.getDatesForCycle(
                            uiState.selectedMonth,
                            uiState.generalConfig.cycleStartDay,
                          )
                        val holMap = mutableMapOf<DateKey, HolidayItem>()
                        cycleDates.map { it.year }.distinct().forEach { yr ->
                          val ov = uiState.holidayOverrides.filter { it.date.startsWith("%04d-".format(yr)) }
                          CalculationBackend.active.getHolidaysForYear(yr, ov).forEach { holMap[it.date] = it }
                        }
                        ExportService.shareCsvTimesheet(
                          context = context,
                          monthKey = uiState.selectedMonth,
                          cycleDates = cycleDates,
                          attendanceMap = uiState.attendanceMap,
                          holidayMap = holMap,
                        )
                      },
                      onRowClick = { row, focusField -> editingTarget = row to focusField },
                      onPendingScrollHandled = viewModel::clearPendingScrollDate,
                      bottomContentPadding = bottomReserve,
                      listState = timesheetListState,
                    )

                  AppTab.PAYSLIP ->
                    PayslipScreen(
                      uiState = uiState,
                      onPreviousMonth = viewModel::previousMonth,
                      onNextMonth = viewModel::nextMonth,
                      onSaveLineOverride = viewModel::savePayslipLineOverride,
                      onResetLineOverride = viewModel::resetPayslipLineOverride,
                      onChangeViewMode = { mode ->
                        viewModel.saveGeneralConfig(uiState.generalConfig.copy(payslipViewMode = mode))
                      },
                      onExportPdf = {
                        val mode = uiState.generalConfig.payslipViewMode
                        val table =
                          CalculationBackend.active.buildPayslipTable(
                            uiState.payslip,
                            uiState.generalConfig,
                            uiState.salaryConfig,
                            uiState.attendanceMap,
                          )
                        ExportService.sharePayslipPdf(context, uiState.payslip, mode, table)
                      },
                      onExportPng = {
                        val mode = uiState.generalConfig.payslipViewMode
                        val table =
                          CalculationBackend.active.buildPayslipTable(
                            uiState.payslip,
                            uiState.generalConfig,
                            uiState.salaryConfig,
                            uiState.attendanceMap,
                          )
                        ExportService.sharePayslipPng(context, uiState.payslip, mode, table)
                      },
                      onPrint = {
                        val mode = uiState.generalConfig.payslipViewMode
                        val table =
                          CalculationBackend.active.buildPayslipTable(
                            uiState.payslip,
                            uiState.generalConfig,
                            uiState.salaryConfig,
                            uiState.attendanceMap,
                          )
                        ExportService.printPayslip(context, uiState.payslip, mode, table)
                      },
                      bottomContentPadding = bottomReserve,
                    )

                  AppTab.STATS ->
                    StatsScreen(
                      uiState = uiState,
                      onPreviousMonth = viewModel::previousMonth,
                      onNextMonth = viewModel::nextMonth,
                      onSaveGeneralConfig = viewModel::saveGeneralConfig,
                      onNotifyToast = viewModel::notifyMessage,
                      onOpenLaborRights = { showLaborRightsSheet = true },
                      bottomContentPadding = bottomReserve,
                    )

                  AppTab.DEBT ->
                    DebtLedgerScreen(
                      uiState = uiState,
                      onAddDebtClick = { direction -> debtFormTarget = direction to null },
                      onItemClick = { item -> selectedDebtId = item.record.id },
                      onQuickSettle = viewModel::settleDebtFull,
                      bottomContentPadding = bottomReserve,
                    )

                  AppTab.SETTINGS ->
                    SettingsScreen(
                      uiState = uiState,
                      onSaveGeneralConfig = viewModel::saveGeneralConfig,
                      onSaveSalaryConfig = viewModel::saveSalaryConfig,
                      onExportJson = {
                        scope.launch {
                          val (json, tag) = viewModel.buildBackupJson()
                          ExportService.shareJsonBackup(context, json, tag)
                        }
                      },
                      onInspectImportJson = viewModel::inspectImportedJson,
                      onConfirmRestore = viewModel::confirmRestoreBackup,
                      onDismissBackupPreview = viewModel::dismissBackupPreview,
                      onNotifyToast = viewModel::notifyMessage,
                      onOpenLaborRights = { showLaborRightsSheet = true },
                      bottomContentPadding = bottomReserve,
                    )
                }
              }
            }
          }
        }
      }
    }

    editingTarget?.let { (row, focusField) ->
      androidx.compose.runtime.key(row.date.toIsoString()) {
        QuickEntryBottomSheet(
          row = row,
          initialFocus = focusField,
          onDismiss = { editingTarget = null },
          onSave = { record ->
            viewModel.saveDayRecord(record)
          },
          onClear = { dateIso ->
            viewModel.clearDayRecord(dateIso)
          },
        )
      }
    }

    quickCheckTargetIso?.let { targetIso ->
      val parsedDate = DateKey.parse(targetIso) ?: DateKey.today()
      val matchedRow =
        uiState.timesheetRows.firstOrNull { it.date.toIsoString() == targetIso }
          ?: TimesheetRowModel(
            date = parsedDate,
            lunar = CalculationBackend.active.convertSolarToLunar(parsedDate),
            holiday =
              viewModel.getHolidaysForLookupYear(parsedDate.year).firstOrNull { it.date == parsedDate },
            record = uiState.attendanceMap[targetIso],
            isToday = parsedDate == DateKey.today(),
            isPayday = parsedDate.day == uiState.generalConfig.payday,
          )
      val resolvedKind =
        runCatching { ReminderKind.valueOf(quickCheckKindName) }.getOrDefault(ReminderKind.COMBINED)
      androidx.compose.runtime.key("quick_check_${targetIso}_$resolvedKind") {
        NotificationQuickCheckSheet(
          row = matchedRow,
          hoursPerDay = uiState.salaryConfig.hoursPerDay,
          initialKind = resolvedKind,
          otPresets = uiState.generalConfig.reminderQuickOtPresets,
          defaultWorkUnits = uiState.generalConfig.reminderDefaultWorkUnits,
          onDismiss = { quickCheckTargetIso = null },
          onSave = { record ->
            viewModel.saveDayRecord(record)
            viewModel.notifyMessage("Đã lưu: ${NotificationCheckParser.formatSummary(record)}")
          },
          onOpenFullEditor = {
            editingTarget = matchedRow to EntryFocusField.WORK
          },
        )
      }
    }

    if (showHolidayModal) {
      HolidayLookupSheet(
        initialYear = uiState.selectedMonth.year,
        getHolidaysForYear = viewModel::getHolidaysForLookupYear,
        onSelectHoliday = { date ->
          selectedTab = AppTab.TIMESHEET
          viewModel.jumpToHoliday(date)
        },
        onAddCustomHoliday = viewModel::saveCustomHoliday,
        onDismiss = { showHolidayModal = false },
      )
    }

    if (showLaborRightsSheet) {
      LaborRights2026Sheet(
        uiState = uiState,
        onDismiss = { showLaborRightsSheet = false },
      )
    }

    selectedDebtId?.let { debtId ->
      val liveItem = uiState.debtItems.firstOrNull { it.record.id == debtId }
      if (liveItem != null) {
        androidx.compose.runtime.key("debt_detail_$debtId") {
          DebtDetailBottomSheet(
            item = liveItem,
            onDismiss = { selectedDebtId = null },
            onEditClick = {
              selectedDebtId = null
              debtFormTarget = liveItem.record.direction to liveItem.record
            },
            onAddPayment = viewModel::addDebtPayment,
            onDeletePayment = viewModel::deleteDebtPayment,
            onSettleFull = viewModel::settleDebtFull,
            onReopen = viewModel::reopenDebt,
            onDeleteDebt = viewModel::deleteDebt,
          )
        }
      }
    }

    debtFormTarget?.let { (initialDirection, editingRecord) ->
      val knownNames =
        remember(uiState.debtItems) {
          uiState.debtItems
            .map { it.record.counterpartyName.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        }
      androidx.compose.runtime.key("debt_form_${editingRecord?.id ?: initialDirection.name}") {
        DebtFormBottomSheet(
          initialDirection = initialDirection,
          initialRecord = editingRecord,
          knownCounterparties = knownNames,
          onDismiss = { debtFormTarget = null },
          onSave = viewModel::saveDebt,
          onDelete = editingRecord?.let { rec -> { viewModel.deleteDebt(rec.id) } },
        )
      }
    }
  }
}
