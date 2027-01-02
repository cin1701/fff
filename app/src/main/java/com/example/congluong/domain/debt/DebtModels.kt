package com.example.congluong.domain.debt

import com.example.congluong.domain.model.DateKey
import com.example.congluong.domain.payroll.Formatters
import com.squareup.moshi.JsonClass
import kotlin.math.max

enum class DebtDirection(
  val label: String,
  val shortLabel: String,
  val actionVerb: String,
) {
  LEND(
    label = "Cho vay (Phải thu)",
    shortLabel = "Cho vay",
    actionVerb = "Thu nợ",
  ),
  BORROW(
    label = "Đi vay (Phải trả)",
    shortLabel = "Đi vay",
    actionVerb = "Trả nợ",
  ),
}

enum class DebtStatus(val label: String) {
  OPEN("Đang mở"),
  PARTIAL("Trả từng phần"),
  DUE_SOON("Sắp đến hạn"),
  OVERDUE("Quá hạn"),
  SETTLED("Đã tất toán"),
}

enum class DebtFilter(val label: String) {
  ALL("Tất cả"),
  ACTIVE("Còn nợ"),
  DUE_OR_OVERDUE("Sắp / Quá hạn"),
  SETTLED("Đã xong"),
}

enum class DebtGroupingMode(val label: String) {
  BY_ITEM("Từng khoản"),
  BY_PERSON("Theo người"),
}

@JsonClass(generateAdapter = true)
data class DebtRecord(
  val id: String,
  val direction: DebtDirection,
  val counterpartyName: String,
  val principalAmount: Long,
  val createdDate: String, // YYYY-MM-DD
  val dueDate: String? = null, // YYYY-MM-DD
  val reminderEnabled: Boolean = false,
  val reminderHour: Int = 9,
  val reminderMinute: Int = 0,
  val reminderDaysBefore: Int = 0,
  val note: String = "",
  val isSettledOverride: Boolean = false,
  val updatedAtMillis: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DebtPayment(
  val id: String,
  val debtId: String,
  val amount: Long,
  val paidDate: String, // YYYY-MM-DD
  val note: String = "",
  val createdAtMillis: Long = 0L,
)

data class DebtItemUi(
  val record: DebtRecord,
  val payments: List<DebtPayment>,
  val paidAmount: Long,
  val remainingAmount: Long,
  val progressFraction: Float,
  val status: DebtStatus,
  val daysUntilDue: Int?,
) {
  val isSettled: Boolean
    get() = status == DebtStatus.SETTLED
}

data class DebtPersonGroupUi(
  val displayName: String,
  val normalizedKey: String,
  val lendRemaining: Long,
  val borrowRemaining: Long,
  val netRemaining: Long,
  val totalItemsCount: Int,
  val activeItemsCount: Int,
  val overdueCount: Int,
  val items: List<DebtItemUi>,
)

data class DebtSummary(
  val totalLendOriginal: Long = 0L,
  val totalLendPaid: Long = 0L,
  val totalLendRemaining: Long = 0L,
  val totalBorrowOriginal: Long = 0L,
  val totalBorrowPaid: Long = 0L,
  val totalBorrowRemaining: Long = 0L,
  val netBalance: Long = 0L,
  val lendActiveCount: Int = 0,
  val borrowActiveCount: Int = 0,
  val dueSoonCount: Int = 0,
  val overdueCount: Int = 0,
  val borrowDueCurrentMonthRemaining: Long = 0L,
)

object DebtCalculator {
  const val DUE_SOON_DAYS_THRESHOLD = 3

  fun buildDebtItems(
    records: List<DebtRecord>,
    payments: List<DebtPayment>,
    today: DateKey = DateKey.today(),
  ): List<DebtItemUi> {
    val paymentsByDebt = payments.groupBy { it.debtId }
    val todayJd = today.toJulianDay()

    return records
      .map { record ->
        val itemPayments =
          (paymentsByDebt[record.id] ?: emptyList())
            .sortedWith(compareByDescending<DebtPayment> { it.paidDate }.thenByDescending { it.createdAtMillis })
        val rawPaid = itemPayments.sumOf { it.amount.coerceAtLeast(0L) }
        val principal = record.principalAmount.coerceAtLeast(0L)
        val remaining =
          if (record.isSettledOverride) 0L
          else max(0L, principal - rawPaid)
        val effectivePaid =
          if (record.isSettledOverride) principal
          else rawPaid.coerceAtMost(principal)
        val progress =
          if (principal <= 0L) 1f
          else (effectivePaid.toDouble() / principal.toDouble()).toFloat().coerceIn(0f, 1f)

        val dueKey = record.dueDate?.let { DateKey.parse(it) }
        val daysUntilDue = dueKey?.let { it.toJulianDay() - todayJd }

        val status =
          when {
            remaining == 0L -> DebtStatus.SETTLED
            daysUntilDue != null && daysUntilDue < 0 -> DebtStatus.OVERDUE
            daysUntilDue != null && daysUntilDue in 0..DUE_SOON_DAYS_THRESHOLD -> DebtStatus.DUE_SOON
            effectivePaid > 0L -> DebtStatus.PARTIAL
            else -> DebtStatus.OPEN
          }

        DebtItemUi(
          record = record,
          payments = itemPayments,
          paidAmount = effectivePaid,
          remainingAmount = remaining,
          progressFraction = progress,
          status = status,
          daysUntilDue = daysUntilDue,
        )
      }
      .sortedWith(
        compareBy<DebtItemUi> { statusSortOrder(it.status) }
          .thenBy { it.daysUntilDue ?: Int.MAX_VALUE }
          .thenByDescending { it.record.updatedAtMillis }
          .thenByDescending { it.record.createdDate }
      )
  }

  private fun statusSortOrder(status: DebtStatus): Int =
    when (status) {
      DebtStatus.OVERDUE -> 0
      DebtStatus.DUE_SOON -> 1
      DebtStatus.PARTIAL -> 2
      DebtStatus.OPEN -> 3
      DebtStatus.SETTLED -> 4
    }

  fun computeSummary(
    items: List<DebtItemUi>,
    today: DateKey = DateKey.today(),
  ): DebtSummary {
    var lendOriginal = 0L
    var lendPaid = 0L
    var lendRemaining = 0L
    var borrowOriginal = 0L
    var borrowPaid = 0L
    var borrowRemaining = 0L
    var lendActiveCount = 0
    var borrowActiveCount = 0
    var dueSoonCount = 0
    var overdueCount = 0
    var borrowDueThisMonth = 0L

    for (item in items) {
      when (item.record.direction) {
        DebtDirection.LEND -> {
          lendOriginal += item.record.principalAmount.coerceAtLeast(0L)
          lendPaid += item.paidAmount
          lendRemaining += item.remainingAmount
          if (!item.isSettled) lendActiveCount++
        }
        DebtDirection.BORROW -> {
          borrowOriginal += item.record.principalAmount.coerceAtLeast(0L)
          borrowPaid += item.paidAmount
          borrowRemaining += item.remainingAmount
          if (!item.isSettled) {
            borrowActiveCount++
            val dueKey = item.record.dueDate?.let { DateKey.parse(it) }
            if (dueKey != null &&
              (dueKey.year < today.year || (dueKey.year == today.year && dueKey.month <= today.month))
            ) {
              borrowDueThisMonth += item.remainingAmount
            }
          }
        }
      }
      if (!item.isSettled) {
        when (item.status) {
          DebtStatus.OVERDUE -> overdueCount++
          DebtStatus.DUE_SOON -> dueSoonCount++
          else -> Unit
        }
      }
    }

    return DebtSummary(
      totalLendOriginal = lendOriginal,
      totalLendPaid = lendPaid,
      totalLendRemaining = lendRemaining,
      totalBorrowOriginal = borrowOriginal,
      totalBorrowPaid = borrowPaid,
      totalBorrowRemaining = borrowRemaining,
      netBalance = lendRemaining - borrowRemaining,
      lendActiveCount = lendActiveCount,
      borrowActiveCount = borrowActiveCount,
      dueSoonCount = dueSoonCount,
      overdueCount = overdueCount,
      borrowDueCurrentMonthRemaining = borrowDueThisMonth,
    )
  }

  fun groupByPerson(items: List<DebtItemUi>): List<DebtPersonGroupUi> {
    return items
      .groupBy { normalizePersonKey(it.record.counterpartyName) }
      .map { (key, groupItems) ->
        val displayName =
          groupItems.firstOrNull { it.record.counterpartyName.isNotBlank() }
            ?.record
            ?.counterpartyName
            ?.trim()
            ?: "Không tên"
        val lendRem =
          groupItems
            .filter { it.record.direction == DebtDirection.LEND }
            .sumOf { it.remainingAmount }
        val borrowRem =
          groupItems
            .filter { it.record.direction == DebtDirection.BORROW }
            .sumOf { it.remainingAmount }
        DebtPersonGroupUi(
          displayName = displayName,
          normalizedKey = key,
          lendRemaining = lendRem,
          borrowRemaining = borrowRem,
          netRemaining = lendRem - borrowRem,
          totalItemsCount = groupItems.size,
          activeItemsCount = groupItems.count { !it.isSettled },
          overdueCount = groupItems.count { it.status == DebtStatus.OVERDUE },
          items = groupItems,
        )
      }
      .sortedWith(
        compareByDescending<DebtPersonGroupUi> { it.overdueCount > 0 }
          .thenByDescending { it.activeItemsCount > 0 }
          .thenByDescending { max(it.lendRemaining, it.borrowRemaining) }
          .thenBy { it.displayName.lowercase() }
      )
  }

  fun normalizePersonKey(name: String): String =
    name.trim().lowercase().replace(Regex("\\s+"), " ")

  fun computeReminderTriggerDate(dueDateIso: String, daysBefore: Int): DateKey? {
    val due = DateKey.parse(dueDateIso) ?: return null
    val offset = daysBefore.coerceIn(0, 30)
    return due.plusDays(-offset)
  }

  fun formatShortDateVi(iso: String?): String {
    val key = iso?.let { DateKey.parse(it) } ?: return "Không đặt hạn"
    return "%02d/%02d/%04d".format(key.day, key.month, key.year)
  }

  fun buildReconciliationText(item: DebtItemUi): String {
    val rec = item.record
    val dirText =
      if (rec.direction == DebtDirection.LEND) {
        "Khoản cho ${rec.counterpartyName} vay (Phải thu)"
      } else {
        "Khoản vay của ${rec.counterpartyName} (Phải trả)"
      }
    return buildString {
      appendLine("📒 ĐỐI SOÁT SỔ GHI NỢ")
      appendLine(dirText)
      appendLine("• Ngày ghi: ${formatShortDateVi(rec.createdDate)}")
      if (!rec.dueDate.isNullOrBlank()) {
        appendLine("• Hạn thanh toán: ${formatShortDateVi(rec.dueDate)}")
      }
      appendLine("• Số tiền gốc: ${Formatters.formatVnd(rec.principalAmount)}")
      appendLine("• Đã ${if (rec.direction == DebtDirection.LEND) "thu" else "trả"}: ${Formatters.formatVnd(item.paidAmount)}")
      appendLine("• Còn lại: ${Formatters.formatVnd(item.remainingAmount)}")
      if (rec.note.isNotBlank()) {
        appendLine("• Ghi chú: ${rec.note}")
      }
      if (item.payments.isNotEmpty()) {
        appendLine("• Chi tiết các đợt:")
        item.payments.asReversed().forEachIndexed { idx, p ->
          val notePart = if (p.note.isNotBlank()) " (${p.note})" else ""
          appendLine("  ${idx + 1}. ${formatShortDateVi(p.paidDate)}: ${Formatters.formatVnd(p.amount)}$notePart")
        }
      }
      append("Trạng thái: ${item.status.label}")
    }
  }
}
