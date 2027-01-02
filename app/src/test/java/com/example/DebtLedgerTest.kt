package com.example

import com.example.congluong.data.backup.AppBackupPayload
import com.example.congluong.data.backup.BackupManager
import com.example.congluong.data.backup.BackupValidationResult
import com.example.congluong.domain.debt.DebtCalculator
import com.example.congluong.domain.debt.DebtDirection
import com.example.congluong.domain.debt.DebtPayment
import com.example.congluong.domain.debt.DebtRecord
import com.example.congluong.domain.debt.DebtStatus
import com.example.congluong.domain.model.DateKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtLedgerTest {

  @Test
  fun partialPayments_reduceRemainingAndTransitionStatus() {
    val today = DateKey(2026, 6, 10)
    val record =
      DebtRecord(
        id = "d1",
        direction = DebtDirection.LEND,
        counterpartyName = "Nguyễn Văn A",
        principalAmount = 2_000_000L,
        createdDate = "2026-06-01",
        dueDate = "2026-06-20",
        reminderEnabled = true,
      )
    val payments =
      listOf(
        DebtPayment(id = "p1", debtId = "d1", amount = 500_000L, paidDate = "2026-06-05"),
        DebtPayment(id = "p2", debtId = "d1", amount = 750_000L, paidDate = "2026-06-09"),
      )

    val items = DebtCalculator.buildDebtItems(listOf(record), payments, today)
    assertEquals(1, items.size)
    val item = items.first()
    assertEquals(1_250_000L, item.paidAmount)
    assertEquals(750_000L, item.remainingAmount)
    assertEquals(DebtStatus.PARTIAL, item.status)
    assertFalse(item.isSettled)

    // Full payoff clamps remaining to 0 and marks SETTLED
    val finalPayments =
      payments + DebtPayment(id = "p3", debtId = "d1", amount = 900_000L, paidDate = "2026-06-10")
    val settledItem = DebtCalculator.buildDebtItems(listOf(record), finalPayments, today).first()
    assertEquals(0L, settledItem.remainingAmount)
    assertEquals(2_000_000L, settledItem.paidAmount)
    assertEquals(DebtStatus.SETTLED, settledItem.status)
    assertTrue(settledItem.isSettled)
  }

  @Test
  fun summaryAndStatus_detectDueSoonOverdueAndNetBalance() {
    val today = DateKey(2026, 6, 10)
    val records =
      listOf(
        DebtRecord(
          id = "lend_overdue",
          direction = DebtDirection.LEND,
          counterpartyName = "Trần B",
          principalAmount = 3_000_000L,
          createdDate = "2026-05-01",
          dueDate = "2026-06-08", // -2 days -> OVERDUE
        ),
        DebtRecord(
          id = "borrow_due_soon",
          direction = DebtDirection.BORROW,
          counterpartyName = "Lê C",
          principalAmount = 1_500_000L,
          createdDate = "2026-06-01",
          dueDate = "2026-06-12", // +2 days -> DUE_SOON
        ),
        DebtRecord(
          id = "borrow_next_month",
          direction = DebtDirection.BORROW,
          counterpartyName = "Lê C",
          principalAmount = 1_000_000L,
          createdDate = "2026-06-02",
          dueDate = "2026-07-15",
        ),
      )
    val payments =
      listOf(
        DebtPayment(id = "p1", debtId = "borrow_due_soon", amount = 500_000L, paidDate = "2026-06-09"),
      )

    val items = DebtCalculator.buildDebtItems(records, payments, today)
    assertEquals(DebtStatus.OVERDUE, items.first { it.record.id == "lend_overdue" }.status)
    assertEquals(DebtStatus.DUE_SOON, items.first { it.record.id == "borrow_due_soon" }.status)
    assertEquals(DebtStatus.OPEN, items.first { it.record.id == "borrow_next_month" }.status)

    val summary = DebtCalculator.computeSummary(items, today)
    assertEquals(3_000_000L, summary.totalLendRemaining)
    assertEquals(2_000_000L, summary.totalBorrowRemaining)
    assertEquals(1_000_000L, summary.netBalance)
    assertEquals(1, summary.overdueCount)
    assertEquals(1, summary.dueSoonCount)
    assertEquals(1_000_000L, summary.borrowDueCurrentMonthRemaining)
  }

  @Test
  fun groupByPerson_aggregatesMultipleRecordsCaseInsensitively() {
    val today = DateKey(2026, 6, 10)
    val records =
      listOf(
        DebtRecord(
          id = "1",
          direction = DebtDirection.LEND,
          counterpartyName = "Anh Minh",
          principalAmount = 1_000_000L,
          createdDate = "2026-06-01",
        ),
        DebtRecord(
          id = "2",
          direction = DebtDirection.BORROW,
          counterpartyName = "  anh   minh ",
          principalAmount = 400_000L,
          createdDate = "2026-06-03",
        ),
      )
    val items = DebtCalculator.buildDebtItems(records, emptyList(), today)
    val groups = DebtCalculator.groupByPerson(items)
    assertEquals(1, groups.size)
    assertEquals(1_000_000L, groups.first().lendRemaining)
    assertEquals(400_000L, groups.first().borrowRemaining)
    assertEquals(600_000L, groups.first().netRemaining)
  }

  @Test
  fun reminderTriggerAndReconciliationText_workCorrectly() {
    assertEquals(DateKey(2026, 6, 17), DebtCalculator.computeReminderTriggerDate("2026-06-20", 3))
    assertEquals(DateKey(2026, 6, 20), DebtCalculator.computeReminderTriggerDate("2026-06-20", 0))

    val item =
      DebtCalculator.buildDebtItems(
        records =
          listOf(
            DebtRecord(
              id = "r1",
              direction = DebtDirection.LEND,
              counterpartyName = "Chị Hoa",
              principalAmount = 1_000_000L,
              createdDate = "2026-06-01",
              dueDate = "2026-06-30",
            )
          ),
        payments =
          listOf(
            DebtPayment(id = "p1", debtId = "r1", amount = 300_000L, paidDate = "2026-06-05", note = "CK")
          ),
        today = DateKey(2026, 6, 10),
      ).first()

    val text = DebtCalculator.buildReconciliationText(item)
    assertTrue(text.contains("Chị Hoa"))
    assertTrue(text.contains("700.000"))
    assertTrue(text.contains("CK"))
  }

  @Test
  fun backupManager_roundtripsV3WithDebtsAndAcceptsV2WithoutDebts() {
    val payload =
      AppBackupPayload(
        schemaVersion = 3,
        exportedAt = "2026-06-10 12:00",
        debts =
          listOf(
            DebtRecord(
              id = "d100",
              direction = DebtDirection.BORROW,
              counterpartyName = "Quân",
              principalAmount = 2_500_000L,
              createdDate = "2026-06-01",
              dueDate = "2026-06-25",
              reminderEnabled = true,
              reminderHour = 19,
              reminderDaysBefore = 1,
              note = "Tiền nhà",
            )
          ),
        debtPayments =
          listOf(
            DebtPayment(
              id = "p100",
              debtId = "d100",
              amount = 1_000_000L,
              paidDate = "2026-06-08",
              note = "Đợt 1",
            )
          ),
      )

    val json = BackupManager.encodeBackup(payload)
    val result = BackupManager.validateAndMigrate(json)
    assertTrue(result is BackupValidationResult.Valid)
    val preview = (result as BackupValidationResult.Valid).preview
    assertEquals(1, preview.debtRecordsCount)
    assertEquals(1, preview.debtPaymentsCount)
    assertEquals(1_000_000L, preview.payload.debtPayments.first().amount)

    // Backward-compatible v2 payload without debts/debtPayments keys
    val legacyV2Json =
      """
      {
        "schemaVersion": 2,
        "exportedAt": "2026-05-01 08:00",
        "attendance": {},
        "payrollOverrides": {},
        "holidayOverrides": []
      }
      """.trimIndent()
    val v2Result = BackupManager.validateAndMigrate(legacyV2Json)
    assertTrue(v2Result is BackupValidationResult.Valid)
    val v2Preview = (v2Result as BackupValidationResult.Valid).preview
    assertEquals(0, v2Preview.debtRecordsCount)
    assertEquals(0, v2Preview.debtPaymentsCount)
  }
}
