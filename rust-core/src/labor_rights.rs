//! Stage 3: Vietnam 2026 Labor Rights calculation formulas.

use crate::formatters::round_to_i64;

pub const MIN_PROBATION_RATE: f64 = 0.85;
pub const MONTHLY_OT_CAP_HOURS: f64 = 40.0;
pub const EMPLOYEE_INSURANCE_RATE: f64 = 0.105;
pub const EMPLOYER_INSURANCE_RATE: f64 = 0.215;
pub const DEFAULT_REFERENCE_LEVEL: i64 = 2_340_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct RsInsuranceBreakdown {
    pub employee_amount: i64,
    pub employer_amount: i64,
    pub total_amount: i64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct RsUnemploymentBenefitResult {
    pub eligible: bool,
    pub monthly_benefit: i64,
    pub eligible_months: i32,
    pub total_estimated_benefit: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RsMaternityBenefitResult {
    pub female_leave_months: i32,
    pub monthly_benefit: i64,
    pub lump_sum_allowance: i64,
    pub total_female_benefit: i64,
    pub male_leave_days_range: String,
}

pub fn calculate_probation_salary(official_salary: i64, rate: f64) -> i64 {
    let safe_rate = rate.clamp(MIN_PROBATION_RATE, 1.0);
    round_to_i64(official_salary.max(0) as f64 * safe_rate)
}

pub fn calculate_insurance_breakdown(
    insured_salary: i64,
    employee_rate: f64,
    employer_rate: f64,
) -> RsInsuranceBreakdown {
    let base = insured_salary.max(0) as f64;
    let emp = round_to_i64(base * employee_rate.max(0.0));
    let comp = round_to_i64(base * employer_rate.max(0.0));
    RsInsuranceBreakdown {
        employee_amount: emp,
        employer_amount: comp,
        total_amount: emp + comp,
    }
}

pub fn calculate_annual_leave_quota(base_days: i32, seniority_years: i32) -> i32 {
    let safe_base = base_days.clamp(0, 30);
    let bonus = seniority_years.max(0) / 5;
    safe_base + bonus
}

pub fn calculate_severance_allowance(avg_monthly_salary: i64, years_without_bhtn: f64) -> i64 {
    let salary = avg_monthly_salary.max(0) as f64;
    let years = years_without_bhtn.max(0.0);
    round_to_i64(salary * 0.5 * years)
}

pub fn calculate_unemployment_benefit(
    avg_monthly_salary: i64,
    bhtn_contribution_months: i32,
    regional_max_monthly_cap: Option<i64>,
) -> RsUnemploymentBenefitResult {
    let months = bhtn_contribution_months.max(0);
    if months < 12 {
        return RsUnemploymentBenefitResult {
            eligible: false,
            monthly_benefit: 0,
            eligible_months: 0,
            total_estimated_benefit: 0,
        };
    }
    let raw_monthly = round_to_i64(avg_monthly_salary.max(0) as f64 * 0.60);
    let monthly = match regional_max_monthly_cap {
        Some(cap) if cap > 0 => raw_monthly.min(cap),
        _ => raw_monthly,
    };
    let eligible_months = if months <= 36 {
        3
    } else {
        let extra_years = ((months - 36) as f64 / 12.0).floor() as i32;
        (3 + extra_years).min(12)
    };
    RsUnemploymentBenefitResult {
        eligible: true,
        monthly_benefit: monthly,
        eligible_months,
        total_estimated_benefit: monthly * eligible_months as i64,
    }
}

pub fn calculate_maternity_benefit(
    avg_6_month_salary: i64,
    reference_level: i64,
) -> RsMaternityBenefitResult {
    let monthly = avg_6_month_salary.max(0);
    let ref_lvl = reference_level.max(0);
    let lump_sum = ref_lvl * 2;
    RsMaternityBenefitResult {
        female_leave_months: 6,
        monthly_benefit: monthly,
        lump_sum_allowance: lump_sum,
        total_female_benefit: monthly * 6 + lump_sum,
        male_leave_days_range: "5–14 ngày làm việc".to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn enforces_minimum_85_percent_probation() {
        assert_eq!(calculate_probation_salary(10_000_000, 0.70), 8_500_000);
        assert_eq!(calculate_probation_salary(10_000_000, 0.90), 9_000_000);
    }

    #[test]
    fn computes_employee_and_employer_insurance() {
        let ins = calculate_insurance_breakdown(
            10_000_000,
            EMPLOYEE_INSURANCE_RATE,
            EMPLOYER_INSURANCE_RATE,
        );
        assert_eq!(ins.employee_amount, 1_050_000);
        assert_eq!(ins.employer_amount, 2_150_000);
        assert_eq!(ins.total_amount, 3_200_000);
    }

    #[test]
    fn computes_leave_severance_unemployment_and_maternity() {
        assert_eq!(calculate_annual_leave_quota(12, 10), 14);
        assert_eq!(calculate_severance_allowance(10_000_000, 3.0), 15_000_000);

        let ineligible = calculate_unemployment_benefit(10_000_000, 11, None);
        assert!(!ineligible.eligible);

        let eligible = calculate_unemployment_benefit(10_000_000, 48, None);
        assert!(eligible.eligible);
        assert_eq!(eligible.eligible_months, 4);
        assert_eq!(eligible.monthly_benefit, 6_000_000);

        let mat = calculate_maternity_benefit(8_000_000, DEFAULT_REFERENCE_LEVEL);
        assert_eq!(mat.lump_sum_allowance, 4_680_000);
        assert_eq!(mat.total_female_benefit, 52_680_000);
    }
}
