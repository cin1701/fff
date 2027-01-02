package com.example.congluong.data.repository

import com.example.congluong.data.backup.AppBackupPayload
import com.example.congluong.data.local.AttendanceEntity
import com.example.congluong.data.local.ConfigPreferencesStore
import com.example.congluong.data.local.CongLuongDatabase
import com.example.congluong.data.local.DebtPaymentEntity
import com.example.congluong.data.local.DebtRecordEntity
import com.example.congluong.data.local.HolidayOverrideEntity
import com.example.congluong.data.local.PayrollOverrideEntity
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtPayment
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.model.DayRecord
import com.example.congluong.domain.model.GeneralConfig
import com.example.congluong.domain.model.HolidayOverride
import com.example.congluong.domain.model.LineOverride
import com.example.congluong.domain.model.MonthlyPayrollOverride
import com.example.congluong.domain.model.SalaryConfig
import com.example.congluong.domain.model.ShiftType
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

class CongLuongRepository(
  private val database: CongLuongDatabase,
  private val configStore: ConfigPreferencesStore,
) {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val overridesMapAdapter =
    moshi.adapter<Map<String, LineOverride>>(
      Types.newParameterizedType(Map::class.java, String::class.java, LineOverride::class.java)
    )

  val generalConfig: Flow<GeneralConfig> = configStore.generalConfigFlow
  val salaryConfig: Flow<SalaryConfig> = configStore.salaryConfigFlow

  val attendanceMap: Flow<Map<String, DayRecord>> =
    database.attendanceDao().observeAll().map { entities ->
      entities.associate { entity ->
        entity.date to
          DayRecord(
            date = entity.date,
            shift = if (entity.shift == "NIGHT") ShiftType.NIGHT else ShiftType.DAY,
            workUnits = entity.workUnits,
            otHours = entity.otHours,
            sundayHours = entity.sundayHours,
            holidayHours = entity.holidayHours,
            leaveCode = entity.leaveCode,
            note = entity.note,
          )
      }
    }

  val payrollOverridesMap: Flow<Map<String, MonthlyPayrollOverride>> =
    database.payrollOverrideDao().observeAll().map { entities ->
      entities.associate { entity ->
        val map =
          runCatching { overridesMapAdapter.fromJson(entity.overridesJson) }.getOrNull()
            ?: emptyMap()
        entity.monthKey to MonthlyPayrollOverride(monthKey = entity.monthKey, overrides = map)
      }
    }

  val holidayOverridesList: Flow<List<HolidayOverride>> =
    database.holidayOverrideDao().observeAll().map { entities ->
      entities.map { HolidayOverride(date = it.date, name = it.name, isRemoved = it.isRemoved) }
    }

  val debtsList: Flow<List<DebtRecord>> =
    database.debtDao().observeAllDebts().map { entities ->
      entities.map { it.toDomain() }
    }

  val debtPaymentsList: Flow<List<DebtPayment>> =
    database.debtDao().observeAllPayments().map { entities ->
      entities.map { it.toDomain() }
    }

  suspend fun saveDayRecord(record: DayRecord) {
    if (!record.hasAnyData) {
      database.attendanceDao().deleteByDate(record.date)
    } else {
      database.attendanceDao().upsert(
        AttendanceEntity(
          date = record.date,
          shift = record.shift.name,
          workUnits = record.workUnits,
          otHours = record.otHours,
          sundayHours = record.sundayHours,
          holidayHours = record.holidayHours,
          leaveCode = record.leaveCode,
          note = record.note,
        )
      )
    }
  }

  suspend fun deleteDayRecord(date: String) {
    database.attendanceDao().deleteByDate(date)
  }

  suspend fun saveGeneralConfig(config: GeneralConfig) {
    configStore.saveGeneralConfig(config)
  }

  suspend fun saveSalaryConfig(config: SalaryConfig) {
    configStore.saveSalaryConfig(config)
  }

  suspend fun savePayrollLineOverride(monthKey: String, lineId: String, override: LineOverride?) {
    val all = database.payrollOverrideDao().getAllOnce().firstOrNull { it.monthKey == monthKey }
    val currentMap =
      if (all != null) {
        runCatching { overridesMapAdapter.fromJson(all.overridesJson) }.getOrNull()?.toMutableMap()
          ?: mutableMapOf()
      } else {
        mutableMapOf()
      }

    if (override == null || (override.customAmount == null && override.extraHours == 0.0)) {
      currentMap.remove(lineId)
    } else {
      currentMap[lineId] = override
    }

    if (currentMap.isEmpty()) {
      database.payrollOverrideDao().deleteByMonth(monthKey)
    } else {
      database.payrollOverrideDao().upsert(
        PayrollOverrideEntity(
          monthKey = monthKey,
          overridesJson = overridesMapAdapter.toJson(currentMap),
        )
      )
    }
  }

  suspend fun saveHolidayOverride(override: HolidayOverride) {
    database.holidayOverrideDao().upsert(
      HolidayOverrideEntity(
        date = override.date,
        name = override.name,
        isRemoved = override.isRemoved,
      )
    )
  }

  suspend fun saveDebt(record: DebtRecord) {
    val now = System.currentTimeMillis()
    val updated =
      record.copy(
        counterpartyName = record.counterpartyName.trim(),
        note = record.note.trim(),
        updatedAtMillis = now,
      )
    database.debtDao().upsertDebt(updated.toEntity())
  }

  suspend fun deleteDebt(debtId: String) {
    database.debtDao().deleteDebtById(debtId)
  }

  suspend fun addDebtPayment(payment: DebtPayment) {
    val now = System.currentTimeMillis()
    val entity =
      payment.copy(
        note = payment.note.trim(),
        createdAtMillis = if (payment.createdAtMillis > 0L) payment.createdAtMillis else now,
      ).toEntity()
    database.debtDao().upsertPayment(entity)
    database.debtDao().getDebtByIdOnce(payment.debtId)?.let { debt ->
      database.debtDao().upsertDebt(debt.copy(updatedAtMillis = now))
    }
  }

  suspend fun deleteDebtPayment(paymentId: String, debtId: String) {
    val now = System.currentTimeMillis()
    database.debtDao().deletePaymentById(paymentId)
    database.debtDao().getDebtByIdOnce(debtId)?.let { debt ->
      database.debtDao().upsertDebt(debt.copy(isSettledOverride = false, updatedAtMillis = now))
    }
  }

  suspend fun settleDebtFull(debtId: String, note: String = "Tất toán phần còn lại") {
    val debt = database.debtDao().getDebtByIdOnce(debtId) ?: return
    val existingPaid = database.debtDao().getPaymentsForDebtOnce(debtId).sumOf { it.amount.coerceAtLeast(0L) }
    val remaining = (debt.principalAmount.coerceAtLeast(0L) - existingPaid).coerceAtLeast(0L)
    val now = System.currentTimeMillis()
    if (remaining > 0L) {
      database.debtDao().upsertPayment(
        DebtPaymentEntity(
          id = UUID.randomUUID().toString(),
          debtId = debtId,
          amount = remaining,
          paidDate = DateKey.today().toIsoString(),
          note = note,
          createdAtMillis = now,
        )
      )
    }
    database.debtDao().upsertDebt(debt.copy(isSettledOverride = false, updatedAtMillis = now))
  }

  suspend fun reopenDebt(debtId: String) {
    val debt = database.debtDao().getDebtByIdOnce(debtId) ?: return
    database.debtDao().upsertDebt(debt.copy(isSettledOverride = false, updatedAtMillis = System.currentTimeMillis()))
  }

  suspend fun exportCurrentBackup(exportedAt: String): AppBackupPayload {
    val gen = generalConfig.first()
    val sal = salaryConfig.first()
    val att =
      database.attendanceDao().getAllOnce().associate { entity ->
        entity.date to
          DayRecord(
            date = entity.date,
            shift = if (entity.shift == "NIGHT") ShiftType.NIGHT else ShiftType.DAY,
            workUnits = entity.workUnits,
            otHours = entity.otHours,
            sundayHours = entity.sundayHours,
            holidayHours = entity.holidayHours,
            leaveCode = entity.leaveCode,
            note = entity.note,
          )
      }
    val ov =
      database.payrollOverrideDao().getAllOnce().associate { entity ->
        val map =
          runCatching { overridesMapAdapter.fromJson(entity.overridesJson) }.getOrNull()
            ?: emptyMap()
        entity.monthKey to MonthlyPayrollOverride(monthKey = entity.monthKey, overrides = map)
      }
    val hol =
      database.holidayOverrideDao().getAllOnce().map {
        HolidayOverride(date = it.date, name = it.name, isRemoved = it.isRemoved)
      }
    val debts = database.debtDao().getAllDebtsOnce().map { it.toDomain() }
    val debtPayments = database.debtDao().getAllPaymentsOnce().map { it.toDomain() }

    return AppBackupPayload(
      schemaVersion = ConfigPreferencesStore.CURRENT_SCHEMA_VERSION,
      exportedAt = exportedAt,
      generalConfig = gen,
      salaryConfig = sal,
      attendance = att,
      payrollOverrides = ov,
      holidayOverrides = hol,
      debts = debts,
      debtPayments = debtPayments,
    )
  }

  suspend fun restoreBackup(payload: AppBackupPayload) {
    configStore.saveGeneralConfig(payload.generalConfig)
    configStore.saveSalaryConfig(payload.salaryConfig)
    val attEntities =
      payload.attendance.values.map { r ->
        AttendanceEntity(
          date = r.date,
          shift = r.shift.name,
          workUnits = r.workUnits,
          otHours = r.otHours,
          sundayHours = r.sundayHours,
          holidayHours = r.holidayHours,
          leaveCode = r.leaveCode,
          note = r.note,
        )
      }
    val ovEntities =
      payload.payrollOverrides.values.map { m ->
        PayrollOverrideEntity(
          monthKey = m.monthKey,
          overridesJson = overridesMapAdapter.toJson(m.overrides),
        )
      }
    val holEntities =
      payload.holidayOverrides.map { h ->
        HolidayOverrideEntity(date = h.date, name = h.name, isRemoved = h.isRemoved)
      }
    val debtEntities = payload.debts.map { it.toEntity() }
    val paymentEntities = payload.debtPayments.map { it.toEntity() }
    database.replaceAllData(attEntities, ovEntities, holEntities, debtEntities, paymentEntities)
  }
}

private fun DebtRecordEntity.toDomain(): DebtRecord =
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

private fun DebtRecord.toEntity(): DebtRecordEntity =
  DebtRecordEntity(
    id = id,
    direction = direction.name,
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

private fun DebtPaymentEntity.toDomain(): DebtPayment =
  DebtPayment(
    id = id,
    debtId = debtId,
    amount = amount,
    paidDate = paidDate,
    note = note,
    createdAtMillis = createdAtMillis,
  )

private fun DebtPayment.toEntity(): DebtPaymentEntity =
  DebtPaymentEntity(
    id = id,
    debtId = debtId,
    amount = amount,
    paidDate = paidDate,
    note = note,
    createdAtMillis = createdAtMillis,
  )
