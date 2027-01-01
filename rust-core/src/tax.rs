//! Stage 1: Vietnam Personal Income Tax (Thuế TNCN) 2026 progressive 5-bracket calculator.
//! (Personal deduction 15.5M VND, Dependent deduction 6.2M VND/person).

use crate::formatters::round_to_i64;

pub const PERSONAL_DEDUCTION_2026: i64 = 15_500_000;
pub const DEPENDENT_DEDUCTION_2026: i64 = 6_200_000;

struct Bracket {
    limit: i64,
    rate: f64,
}

const BRACKETS_2026: [Bracket; 5] = [
    Bracket {
        limit: 10_000_000,
        rate: 0.05,
    },
    Bracket {
        limit: 30_000_000,
        rate: 0.10,
    },
    Bracket {
        limit: 60_000_000,
        rate: 0.20,
    },
    Bracket {
        limit: 100_000_000,
        rate: 0.30,
    },
    Bracket {
        limit: i64::MAX,
        rate: 0.35,
    },
];

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct RsPitBreakdown {
    pub assessable_income: i64,
    pub family_deduction: i64,
    pub taxable_income: i64,
    pub tax_amount: i64,
}

pub fn calculate_pit_2026(
    taxable_gross_income: i64,
    insurance_deductions: i64,
    dependents_count: i32,
) -> RsPitBreakdown {
    let family_deduction =
        PERSONAL_DEDUCTION_2026 + (dependents_count.max(0) as i64 * DEPENDENT_DEDUCTION_2026);
    let assessable_income = (taxable_gross_income - insurance_deductions).max(0);
    let taxable_base = (assessable_income - family_deduction).max(0);

    if taxable_base <= 0 {
        return RsPitBreakdown {
            assessable_income,
            family_deduction,
            taxable_income: 0,
            tax_amount: 0,
        };
    }

    let mut remaining = taxable_base;
    let mut prev_limit: i64 = 0;
    let mut total_tax = 0.0_f64;

    for bracket in &BRACKETS_2026 {
        if remaining <= 0 {
            break;
        }
        let span = if bracket.limit == i64::MAX {
            remaining
        } else {
            remaining.min(bracket.limit - prev_limit)
        };
        total_tax += span as f64 * bracket.rate;
        remaining -= span;
        prev_limit = bracket.limit;
    }

    RsPitBreakdown {
        assessable_income,
        family_deduction,
        taxable_income: taxable_base,
        tax_amount: round_to_i64(total_tax),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pit_below_threshold_is_zero() {
        let res = calculate_pit_2026(16_000_000, 1_050_000, 0);
        assert_eq!(res.taxable_income, 0);
        assert_eq!(res.tax_amount, 0);
    }

    #[test]
    fn pit_progressive_5_brackets_with_dependents() {
        // 40M gross - 2M ins = 38M assessable; 15.5M + 6.2M = 21.7M deduction -> 16.3M taxable
        // First 10M @ 5% = 500k; next 6.3M @ 10% = 630k -> 1,130,000 VND
        let res = calculate_pit_2026(40_000_000, 2_000_000, 1);
        assert_eq!(res.assessable_income, 38_000_000);
        assert_eq!(res.family_deduction, 21_700_000);
        assert_eq!(res.taxable_income, 16_300_000);
        assert_eq!(res.tax_amount, 1_130_000);
    }

    #[test]
    fn pit_hits_top_bracket() {
        // Taxable = 120M: 10M*5% + 20M*10% + 30M*20% + 40M*30% + 20M*35% = 27.5M
        let res = calculate_pit_2026(135_500_000, 0, 0);
        assert_eq!(res.taxable_income, 120_000_000);
        assert_eq!(res.tax_amount, 27_500_000);
    }
}
