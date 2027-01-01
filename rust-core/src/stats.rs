//! Stage 4: Monthly statistics engine mirroring Kotlin `StatsEngine`.

use std::collections::HashMap;

use crate::formatters::get_dates_for_cycle;
use crate::labor_rights::MONTHLY_OT_CAP_HOURS;
use crate::models::{
    RsDateKey, RsDayRecord, RsLeaveCode, RsMonthKey, RsMonthlyStats, RsPayslipResult,
    RsSalaryConfig, RsShiftType,
};
use crate::payroll::calculate_full_month_without_overtime;

pub fn calculate_monthly_stats(
    month_key: RsMonthKey,
    cycle_start_day: i32,
    annual_leave_quota: f64,
    annual_leave_used_offset: f64,
    attendance_records: &[RsDayRecord],
    payslip: &RsPayslipResult,
    salary_config: &RsSalaryConfig,
) -> RsMonthlyStats {
    let cycle_dates = get_dates_for_cycle(month_key, cycle_start_day);
    let attendance_map: HashMap<&str, &RsDayRecord> = attendance_records
        .iter()
        .map(|r| (r.date.as_str(), r))
        .collect();

    let mut day_work = 0.0_f64;
    let mut night_work = 0.0_f64;
    let mut day_ot = 0.0_f64;
    let mut night_ot = 0.0_f64;
    let mut day_sun = 0.0_f64;
    let mut night_sun = 0.0_f64;
    let mut day_hol = 0.0_f64;
    let mut night_hol = 0.0_f64;
    let mut paid_leave = 0.0_f64;
    let mut unpaid_leave = 0.0_f64;
    let mut pn_in_month = 0.0_f64;
    let mut penalty_days = 0_i32;

    for date in cycle_dates {
        let iso = date.to_iso_string();
        let Some(rec) = attendance_map.get(iso.as_str()) else {
            continue;
        };
        if let Some(leave) = RsLeaveCode::from_code(rec.leave_code.as_deref()) {
            let unit = if rec.work_units > 0.0 {
                rec.work_units
            } else {
                1.0
            };
            if leave.is_paid() {
                paid_leave += unit;
            } else {
                unpaid_leave += unit;
            }
            if leave == RsLeaveCode::Pn {
                pn_in_month += unit;
            }
            if leave.affects_attendance_bonus() {
                penalty_days += 1;
            }
        } else if rec.shift == RsShiftType::Night {
            night_work += rec.work_units;
        } else {
            day_work += rec.work_units;
        }

        if rec.shift == RsShiftType::Night {
            night_ot += rec.ot_hours;
            night_sun += rec.sunday_hours;
            night_hol += rec.holiday_hours;
        } else {
            day_ot += rec.ot_hours;
            day_sun += rec.sunday_hours;
            day_hol += rec.holiday_hours;
        }
    }

    let year_prefix = format!("{:04}-", month_key.year);
    let mut pn_ytd = 0.0_f64;
    let mut ot_ytd = 0.0_f64;
    for rec in attendance_records {
        if rec.date.starts_with(&year_prefix) {
            if let Some(parsed) = RsDateKey::parse(&rec.date) {
                if parsed.month <= month_key.month {
                    if rec.leave_code.as_deref() == Some("PN") {
                        pn_ytd += if rec.work_units > 0.0 {
                            rec.work_units
                        } else {
                            1.0
                        };
                    }
                    ot_ytd += rec.ot_hours;
                }
            }
        }
    }

    let total_pn_used = (pn_ytd + annual_leave_used_offset).max(0.0);
    let remaining_pn = (annual_leave_quota - total_pn_used).max(0.0);
    let full_proj = calculate_full_month_without_overtime(month_key, salary_config);

    RsMonthlyStats {
        month_key,
        day_shift_work_units: day_work,
        night_shift_work_units: night_work,
        day_shift_ot_hours: day_ot,
        night_shift_ot_hours: night_ot,
        day_shift_sunday_hours: day_sun,
        night_shift_sunday_hours: night_sun,
        day_shift_holiday_hours: day_hol,
        night_shift_holiday_hours: night_hol,
        paid_leave_days: paid_leave,
        unpaid_leave_days: unpaid_leave,
        annual_leave_used_in_month: pn_in_month,
        annual_leave_used_ytd: total_pn_used,
        annual_leave_remaining: remaining_pn,
        attendance_penalty_days: penalty_days,
        gross_income: payslip.gross_income,
        total_deductions: payslip.total_deductions,
        net_pay: payslip.net_pay,
        standard_work_days: full_proj.standard_work_days,
        full_month_gross_without_ot: full_proj.gross_income,
        full_month_deductions_without_ot: full_proj.total_deductions,
        full_month_net_without_ot: full_proj.net_pay,
        ot_hours_in_month: day_ot + night_ot,
        ot_hours_ytd: ot_ytd,
        monthly_ot_cap_hours: MONTHLY_OT_CAP_HOURS,
        annual_ot_cap_hours: salary_config.annual_ot_cap_hours.max(1) as f64,
        employer_insurance_amount: payslip.employer_insurance_amount,
    }
}
