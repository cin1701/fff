package com.example.congluong.domain.payroll

import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Vietnam Personal Income Tax (Thuế TNCN) 2026 progressive 5-bracket calculator
 * (Personal deduction 15.5M VND, Dependent deduction 6.2M VND/person).
 */
object TaxCalculator {
  const val PERSONAL_DEDUCTION_2026: Long = 15_500_000L
  const val DEPENDENT_DEDUCTION_2026: Long = 6_200_000L

  private data class Bracket(val limit: Long, val rate: Double)

  private val brackets2026 =
    listOf(
      Bracket(10_000_000L, 0.05),
      Bracket(30_000_000L, 0.10),
      Bracket(60_000_000L, 0.20),
      Bracket(100_000_000L, 0.30),
      Bracket(Long.MAX_VALUE, 0.35),
    )

  data class PitBreakdown(
    val assessableIncome: Long,
    val familyDeduction: Long,
    val taxableIncome: Long,
    val taxAmount: Long,
  )

  fun calculatePit2026(
    taxableGrossIncome: Long,
    insuranceDeductions: Long,
    dependentsCount: Int,
  ): PitBreakdown {
    val familyDeduction =
      PERSONAL_DEDUCTION_2026 + (dependentsCount.coerceAtLeast(0) * DEPENDENT_DEDUCTION_2026)
    val assessableIncome = max(0L, taxableGrossIncome - insuranceDeductions)
    val taxableBase = max(0L, assessableIncome - familyDeduction)

    if (taxableBase <= 0L) {
      return PitBreakdown(
        assessableIncome = assessableIncome,
        familyDeduction = familyDeduction,
        taxableIncome = 0L,
        taxAmount = 0L,
      )
    }

    var remaining = taxableBase
    var prevLimit = 0L
    var totalTax = 0.0

    for (bracket in brackets2026) {
      if (remaining <= 0L) break
      val span =
        if (bracket.limit == Long.MAX_VALUE) {
          remaining
        } else {
          minOf(remaining, bracket.limit - prevLimit)
        }
      totalTax += span * bracket.rate
      remaining -= span
      prevLimit = bracket.limit
    }

    return PitBreakdown(
      assessableIncome = assessableIncome,
      familyDeduction = familyDeduction,
      taxableIncome = taxableBase,
      taxAmount = totalTax.roundToLong(),
    )
  }
}
