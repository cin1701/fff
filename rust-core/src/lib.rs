//! Entry point for `congluong_core` exposed to Kotlin via UniFFI 0.33.0.

pub mod formatters;
pub mod holidays;
pub mod labor_rights;
pub mod lunar;
pub mod models;
pub mod payroll;
pub mod payslip_table;
pub mod stats;
pub mod tax;

use holidays::get_holidays_for_year;
use labor_rights::{
    RsInsuranceBreakdown, RsMaternityBenefitResult, RsUnemploymentBenefitResult,
};
use lunar::{convert_lunar_to_solar, convert_solar_to_lunar, DEFAULT_TIME_ZONE};
use models::{
    RsDateKey, RsDayRecord, RsFullMonthProjection, RsHolidayItem, RsHolidayOverride,
    RsLineOverride, RsLunarDate, RsMonthKey, RsMonthlyStats, RsPayslipResult,
    RsPayslipTableModel, RsSalaryConfig,
};
use tax::{calculate_pit_2026, RsPitBreakdown};

/// Returns the Rust core library version for diagnostics in Settings.
#[uniffi::export]
pub fn rust_core_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

/// Stage 1: Vietnam 2026 5-bracket PIT calculator.
#[uniffi::export]
pub fn rs_calculate_pit_2026(
    taxable_gross_income: i64,
    insurance_deductions: i64,
    dependents_count: i32,
) -> RsPitBreakdown {
    calculate_pit_2026(taxable_gross_income, insurance_deductions, dependents_count)
}

/// Stage 2: Solar -> Lunar conversion (default UTC+7).
#[uniffi::export]
pub fn rs_convert_solar_to_lunar(date: RsDateKey, time_zone: Option<f64>) -> RsLunarDate {
    convert_solar_to_lunar(date, time_zone.unwrap_or(DEFAULT_TIME_ZONE))
}

/// Stage 2: Lunar -> Solar conversion (default UTC+7).
#[uniffi::export]
pub fn rs_convert_lunar_to_solar(
    lunar_day: i32,
    lunar_month: i32,
    lunar_year: i32,
    lunar_leap: bool,
    time_zone: Option<f64>,
) -> Option<RsDateKey> {
    convert_lunar_to_solar(
        lunar_day,
        lunar_month,
        lunar_year,
        lunar_leap,
        time_zone.unwrap_or(DEFAULT_TIME_ZONE),
    )
}

/// Stage 2: Vietnamese holidays with Sunday compensatory off & overrides.
#[uniffi::export]
pub fn rs_get_holidays_for_year(
    year: i32,
    overrides: Vec<RsHolidayOverride>,
) -> Vec<RsHolidayItem> {
    get_holidays_for_year(year, overrides)
}

/// Stage 3: 2026 Labor rights calculation helpers.
#[uniffi::export]
pub fn rs_calculate_probation_salary(official_salary: i64, rate: f64) -> i64 {
    labor_rights::calculate_probation_salary(official_salary, rate)
}

#[uniffi::export]
pub fn rs_calculate_insurance_breakdown(
    insured_salary: i64,
    employee_rate: f64,
    employer_rate: f64,
) -> RsInsuranceBreakdown {
    labor_rights::calculate_insurance_breakdown(insured_salary, employee_rate, employer_rate)
}

#[uniffi::export]
pub fn rs_calculate_annual_leave_quota(base_days: i32, seniority_years: i32) -> i32 {
    labor_rights::calculate_annual_leave_quota(base_days, seniority_years)
}

#[uniffi::export]
pub fn rs_calculate_severance_allowance(avg_monthly_salary: i64, years_without_bhtn: f64) -> i64 {
    labor_rights::calculate_severance_allowance(avg_monthly_salary, years_without_bhtn)
}

#[uniffi::export]
pub fn rs_calculate_unemployment_benefit(
    avg_monthly_salary: i64,
    bhtn_contribution_months: i32,
    regional_max_monthly_cap: Option<i64>,
) -> RsUnemploymentBenefitResult {
    labor_rights::calculate_unemployment_benefit(
        avg_monthly_salary,
        bhtn_contribution_months,
        regional_max_monthly_cap,
    )
}

#[uniffi::export]
pub fn rs_calculate_maternity_benefit(
    avg_6_month_salary: i64,
    reference_level: i64,
) -> RsMaternityBenefitResult {
    labor_rights::calculate_maternity_benefit(avg_6_month_salary, reference_level)
}

/// Stage 4: Payroll, monthly stats & 3-column payslip spreadsheet table.
#[uniffi::export]
pub fn rs_calculate_full_month_without_overtime(
    month_key: RsMonthKey,
    salary_config: RsSalaryConfig,
) -> RsFullMonthProjection {
    payroll::calculate_full_month_without_overtime(month_key, &salary_config)
}

#[uniffi::export]
pub fn rs_calculate_payslip(
    month_key: RsMonthKey,
    cycle_start_day: i32,
    salary_config: RsSalaryConfig,
    attendance_records: Vec<RsDayRecord>,
    line_overrides: Vec<RsLineOverride>,
) -> RsPayslipResult {
    payroll::calculate_payslip(
        month_key,
        cycle_start_day,
        &salary_config,
        &attendance_records,
        &line_overrides,
    )
}

#[uniffi::export]
pub fn rs_calculate_monthly_stats(
    month_key: RsMonthKey,
    cycle_start_day: i32,
    annual_leave_quota: f64,
    annual_leave_used_offset: f64,
    attendance_records: Vec<RsDayRecord>,
    payslip: RsPayslipResult,
    salary_config: RsSalaryConfig,
) -> RsMonthlyStats {
    stats::calculate_monthly_stats(
        month_key,
        cycle_start_day,
        annual_leave_quota,
        annual_leave_used_offset,
        &attendance_records,
        &payslip,
        &salary_config,
    )
}

#[uniffi::export]
pub fn rs_build_payslip_table(
    payslip: RsPayslipResult,
    cycle_start_day: i32,
    salary_config: RsSalaryConfig,
    attendance_records: Vec<RsDayRecord>,
) -> RsPayslipTableModel {
    payslip_table::build_payslip_table(
        &payslip,
        cycle_start_day,
        &salary_config,
        &attendance_records,
    )
}

uniffi::setup_scaffolding!();
