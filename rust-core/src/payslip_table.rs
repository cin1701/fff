//! Stage 4: 3-column payslip spreadsheet table builder mirroring Kotlin `PayslipTableBuilder`.

use std::collections::HashMap;

use crate::formatters::{format_hours_always, get_dates_for_cycle, round_to_i64};
use crate::labor_rights::calculate_probation_salary;
use crate::models::{
    RsDayRecord, RsLeaveCode, RsPayslipLineItem, RsPayslipResult, RsPayslipTableModel,
    RsPayslipTableMoneyRow, RsPayslipTableSummaryRow, RsSalaryConfig,
};
use crate::payroll::calculate_full_month_without_overtime;

fn format_rate_multiplier(rate: f64) -> String {
    let rounded = round_to_i64(rate * 10.0) as f64 / 10.0;
    if rounded == (rounded as i64) as f64 {
        format!("{}.0", rounded as i64)
    } else {
        format!("{rounded:.1}")
    }
}

fn push_money_row(
    rows: &mut Vec<RsPayslipTableMoneyRow>,
    label: String,
    line: &RsPayslipLineItem,
    full_amount: Option<i64>,
) {
    rows.push(RsPayslipTableMoneyRow {
        label,
        amount: line.final_amount(),
        source_line: line.clone(),
        full_amount,
        is_overridden: line.is_overridden(),
        is_deduction: line.is_deduction,
    });
}

pub fn build_payslip_table(
    payslip: &RsPayslipResult,
    cycle_start_day: i32,
    salary_config: &RsSalaryConfig,
    attendance_records: &[RsDayRecord],
) -> RsPayslipTableModel {
    let cycle_dates = get_dates_for_cycle(payslip.month_key, cycle_start_day);
    let full_proj = calculate_full_month_without_overtime(payslip.month_key, salary_config);
    let standard_days = full_proj.standard_work_days;
    let effective_full_base = if salary_config.probation_enabled {
        calculate_probation_salary(salary_config.base_salary, salary_config.probation_rate)
    } else {
        salary_config.base_salary
    };

    let attendance_map: HashMap<&str, &RsDayRecord> = attendance_records
        .iter()
        .map(|r| (r.date.as_str(), r))
        .collect();

    let mut worked_days = 0.0_f64;
    let mut wedding_funeral_days = 0.0_f64;
    let mut annual_holiday_days = 0.0_f64;
    let mut unexcused_days = 0.0_f64;
    let mut other_penalty_days = 0.0_f64;

    for date in cycle_dates {
        let iso = date.to_iso_string();
        let Some(rec) = attendance_map.get(iso.as_str()) else {
            continue;
        };
        match RsLeaveCode::from_code(rec.leave_code.as_deref()) {
            Some(RsLeaveCode::Nk | RsLeaveCode::Nt | RsLeaveCode::Nc) => {
                wedding_funeral_days += if rec.work_units > 0.0 {
                    rec.work_units
                } else {
                    1.0
                };
            }
            Some(RsLeaveCode::Pn | RsLeaveCode::Pl) => {
                annual_holiday_days += if rec.work_units > 0.0 {
                    rec.work_units
                } else {
                    1.0
                };
            }
            Some(RsLeaveCode::Kp) => {
                unexcused_days += 1.0;
            }
            Some(RsLeaveCode::Vr | RsLeaveCode::Pb) => {
                other_penalty_days += 1.0;
            }
            None => {
                if rec.work_units > 0.0 {
                    worked_days += rec.work_units;
                }
            }
        }
    }

    let work_label = if payslip.is_probation_active {
        "Ngày công thử việc"
    } else {
        "Ngày công chính thức"
    };
    let mut summary_rows = vec![RsPayslipTableSummaryRow {
        label: work_label.to_string(),
        value: format!("{} / {} ngày", format_hours_always(worked_days), standard_days),
    }];
    if wedding_funeral_days > 0.0 {
        summary_rows.push(RsPayslipTableSummaryRow {
            label: "Phép cưới / Phép tang".to_string(),
            value: format!("{} ngày", format_hours_always(wedding_funeral_days)),
        });
    }
    if annual_holiday_days > 0.0 {
        summary_rows.push(RsPayslipTableSummaryRow {
            label: "Phép năm / Phép lễ".to_string(),
            value: format!("{} ngày", format_hours_always(annual_holiday_days)),
        });
    }
    if unexcused_days > 0.0 {
        summary_rows.push(RsPayslipTableSummaryRow {
            label: "Không phép".to_string(),
            value: format!("{} ngày", format_hours_always(unexcused_days)),
        });
    }
    if other_penalty_days > 0.0 {
        summary_rows.push(RsPayslipTableSummaryRow {
            label: "Nghỉ việc riêng / bệnh".to_string(),
            value: format!("{} ngày", format_hours_always(other_penalty_days)),
        });
    }

    let line_by_id: HashMap<&str, &RsPayslipLineItem> =
        payslip.lines.iter().map(|l| (l.id.as_str(), l)).collect();

    // Section 1: MỨC LƯƠNG
    let mut salary_rows: Vec<RsPayslipTableMoneyRow> = Vec::new();
    if let Some(line) = line_by_id.get("base_work") {
        let label = if payslip.is_probation_active {
            format!(
                "Lương cơ bản (TV {}%)",
                round_to_i64(salary_config.probation_rate.clamp(0.85, 1.0) * 100.0)
            )
        } else {
            "Lương cơ bản".to_string()
        };
        push_money_row(&mut salary_rows, label, line, Some(effective_full_base));
    }
    if let Some(line) = line_by_id.get("skill_allowance") {
        if salary_config.skill_allowance > 0 || line.final_amount() > 0 || line.is_overridden() {
            push_money_row(
                &mut salary_rows,
                "Phụ cấp kỹ năng / tay nghề".to_string(),
                line,
                Some(salary_config.skill_allowance),
            );
        }
    }
    if let Some(line) = line_by_id.get("transport_allowance") {
        if salary_config.transport_allowance > 0 || line.final_amount() > 0 || line.is_overridden()
        {
            push_money_row(
                &mut salary_rows,
                "Hỗ trợ đi lại / Nhà ở".to_string(),
                line,
                Some(salary_config.transport_allowance),
            );
        }
    }
    for custom in &salary_config.custom_allowances {
        let key = format!("custom_allowance_{}", custom.id);
        if let Some(line) = line_by_id.get(key.as_str()) {
            if custom.amount > 0 || line.final_amount() > 0 || line.is_overridden() {
                push_money_row(&mut salary_rows, custom.name.clone(), line, Some(custom.amount));
            }
        }
    }
    if let Some(line) = line_by_id.get("other_allowance") {
        if salary_config.other_allowance > 0 || line.final_amount() > 0 || line.is_overridden() {
            push_money_row(
                &mut salary_rows,
                "Phụ cấp khác".to_string(),
                line,
                Some(salary_config.other_allowance),
            );
        }
    }
    if let Some(line) = line_by_id.get("attendance_bonus") {
        if salary_config.attendance_bonus > 0 || line.final_amount() > 0 || line.is_overridden() {
            let label = if payslip.lost_attendance_bonus && !line.is_overridden() {
                "Chuyên cần (bị trừ)"
            } else {
                "Chuyên cần"
            };
            push_money_row(
                &mut salary_rows,
                label.to_string(),
                line,
                Some(salary_config.attendance_bonus),
            );
        }
    }

    let total_salary_base: i64 = salary_rows.iter().map(|r| r.amount).sum();
    let full_total_salary_base: i64 = salary_rows.iter().map(|r| r.full_amount.unwrap_or(0)).sum();

    // Section 2: KHOẢN KHÁC
    let mut other_rows: Vec<RsPayslipTableMoneyRow> = Vec::new();
    let ot_specs = [
        ("ot_weekday_day", "Tăng ca", salary_config.ot_weekday_day_rate),
        ("ot_sunday_day", "Tăng ca CN", salary_config.ot_sunday_day_rate),
        ("ot_weekday_night", "Tăng ca đêm", salary_config.ot_weekday_night_rate),
        ("ot_night_200", "Tăng ca đêm (không làm ngày)", 2.0),
        ("ot_sunday_night", "Tăng ca CN đêm", salary_config.ot_sunday_night_rate),
        ("ot_holiday_day", "Tăng ca lễ", salary_config.ot_holiday_day_rate),
        ("ot_holiday_night", "Tăng ca lễ đêm", salary_config.ot_holiday_night_rate),
    ];
    for (id, prefix, rate) in ot_specs {
        if let Some(line) = line_by_id.get(id) {
            if line.final_amount() > 0 || line.computed_quantity > 0.0 || line.is_overridden() {
                let hrs = if line.computed_quantity > 0.0 {
                    format!(" ({}h)", format_hours_always(line.computed_quantity))
                } else {
                    String::new()
                };
                push_money_row(
                    &mut other_rows,
                    format!("{prefix} x {}{hrs}", format_rate_multiplier(rate)),
                    line,
                    None,
                );
            }
        }
    }
    if let Some(line) = line_by_id.get("night_allowance") {
        if line.final_amount() > 0 || line.computed_quantity > 0.0 || line.is_overridden() {
            let pct = round_to_i64(salary_config.night_allowance_rate * 100.0);
            let hrs = if line.computed_quantity > 0.0 {
                format!(" ({}h)", format_hours_always(line.computed_quantity))
            } else {
                String::new()
            };
            push_money_row(&mut other_rows, format!("Phụ cấp ca đêm {pct}%{hrs}"), line, None);
        }
    }
    if let Some(line) = line_by_id.get("meal_allowance") {
        if salary_config.meal_allowance > 0 || line.final_amount() > 0 || line.is_overridden() {
            push_money_row(
                &mut other_rows,
                "Tiền cơm cố định".to_string(),
                line,
                Some(salary_config.meal_allowance),
            );
        }
    }
    if let Some(line) = line_by_id.get("lunch_meal_allowance") {
        if salary_config.lunch_meal_per_day > 0 || line.final_amount() > 0 || line.is_overridden()
        {
            let days = if line.computed_quantity > 0.0 {
                format!(" ({} ngày)", format_hours_always(line.computed_quantity))
            } else {
                String::new()
            };
            push_money_row(
                &mut other_rows,
                format!("Tiền cơm trưa{days}"),
                line,
                Some(salary_config.lunch_meal_per_day * standard_days as i64),
            );
        }
    }
    if let Some(line) = line_by_id.get("ot_meal_allowance") {
        if salary_config.overtime_meal_per_day > 0
            || line.final_amount() > 0
            || line.is_overridden()
        {
            let days = if line.computed_quantity > 0.0 {
                format!(" ({} ngày)", format_hours_always(line.computed_quantity))
            } else {
                String::new()
            };
            push_money_row(&mut other_rows, format!("Tiền cơm tăng ca{days}"), line, None);
        }
    }
    if let Some(line) = line_by_id.get("other_earnings") {
        if line.final_amount() > 0 || line.is_overridden() {
            push_money_row(&mut other_rows, "Tiền thưởng / Bù khác".to_string(), line, None);
        }
    }

    let total_other: i64 = other_rows.iter().map(|r| r.amount).sum();
    let reconciled_gross = if total_salary_base + total_other == payslip.gross_income {
        payslip.gross_income
    } else {
        total_salary_base + total_other
    };

    let full_social_ins =
        round_to_i64(salary_config.base_salary as f64 * salary_config.social_insurance_rate);
    let full_backpay_rate = if salary_config.health_insurance_backpay_enabled {
        if salary_config.health_insurance_backpay_rate > 0.0 {
            salary_config.health_insurance_backpay_rate
        } else {
            0.045
        }
    } else {
        0.0
    };
    let full_backpay = round_to_i64(salary_config.base_salary as f64 * full_backpay_rate);

    // Section 3: Deductions
    let mut deduction_rows: Vec<RsPayslipTableMoneyRow> = Vec::new();
    if let Some(line) = line_by_id.get("social_insurance") {
        if salary_config.social_insurance_rate > 0.0
            || line.final_amount() > 0
            || line.is_overridden()
        {
            let pct = format_hours_always(salary_config.social_insurance_rate * 100.0);
            push_money_row(
                &mut deduction_rows,
                format!("Trừ BHXH, YT, TN ({pct}%)"),
                line,
                Some(full_social_ins),
            );
        }
    }
    if let Some(line) = line_by_id.get("health_backpay") {
        if salary_config.health_insurance_backpay_enabled
            || line.final_amount() > 0
            || line.is_overridden()
        {
            push_money_row(
                &mut deduction_rows,
                "Truy thu BHYT (4,5%)".to_string(),
                line,
                Some(full_backpay),
            );
        }
    }
    if let Some(line) = line_by_id.get("union_fee") {
        if salary_config.union_fee > 0 || line.final_amount() > 0 || line.is_overridden() {
            push_money_row(
                &mut deduction_rows,
                "Công đoàn".to_string(),
                line,
                Some(salary_config.union_fee),
            );
        }
    }
    if let Some(line) = line_by_id.get("pit_tax") {
        if line.final_amount() > 0 || full_proj.pit_tax_amount > 0 || line.is_overridden() {
            push_money_row(
                &mut deduction_rows,
                "Tổng thuế TNCN".to_string(),
                line,
                Some(full_proj.pit_tax_amount),
            );
        }
    }
    if let Some(line) = line_by_id.get("other_deduction") {
        if line.final_amount() > 0 || line.is_overridden() {
            push_money_row(&mut deduction_rows, "Khấu trừ khác".to_string(), line, None);
        }
    }

    RsPayslipTableModel {
        standard_work_days: standard_days,
        summary_rows,
        salary_rows,
        total_salary_base,
        full_total_salary_base,
        other_rows,
        gross_income: reconciled_gross,
        full_gross_income: full_proj.gross_income,
        deduction_rows,
        total_deductions: payslip.total_deductions,
        full_total_deductions: full_proj.total_deductions,
        net_pay: payslip.net_pay,
        full_net_pay: full_proj.net_pay,
        employer_insurance_amount: payslip.employer_insurance_amount,
    }
}
