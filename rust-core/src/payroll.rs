//! Stage 4: Core Vietnamese payslip calculation engine mirroring Kotlin `PayrollEngine`.

use std::collections::HashMap;

use crate::formatters::{format_hours_always, format_number, format_vnd, get_dates_for_cycle, round_to_i64};
use crate::labor_rights::calculate_probation_salary;
use crate::models::{
    RsDateKey, RsDayRecord, RsFullMonthProjection, RsLeaveCode, RsLineOverride, RsMonthKey,
    RsPayslipGroup, RsPayslipLineItem, RsPayslipResult, RsSalaryConfig, RsShiftType,
    RsStandardWorkDaysMode,
};
use crate::tax::{calculate_pit_2026, RsPitBreakdown};

pub fn calculate_standard_work_days(month_key: RsMonthKey, salary_config: &RsSalaryConfig) -> i32 {
    match salary_config.standard_work_days_mode {
        RsStandardWorkDaysMode::Fixed => salary_config.fixed_work_days.clamp(1, 31),
        RsStandardWorkDaysMode::CalendarMinusSunday => {
            let total = RsDateKey::days_in_month(month_key.year, month_key.month);
            let non_sundays = (1..=total)
                .filter(|&day| {
                    !RsDateKey {
                        year: month_key.year,
                        month: month_key.month,
                        day,
                    }
                    .is_sunday()
                })
                .count() as i32;
            non_sundays.max(1)
        }
    }
}

pub fn calculate_full_month_without_overtime(
    month_key: RsMonthKey,
    salary_config: &RsSalaryConfig,
) -> RsFullMonthProjection {
    let standard_days = calculate_standard_work_days(month_key, salary_config);
    let effective_base = if salary_config.probation_enabled {
        calculate_probation_salary(salary_config.base_salary, salary_config.probation_rate)
    } else {
        salary_config.base_salary
    };
    let lunch_meal_full = salary_config.lunch_meal_per_day * standard_days as i64;
    let custom_total: i64 = salary_config.custom_allowances.iter().map(|a| a.amount).sum();
    let gross = effective_base
        + salary_config.skill_allowance
        + salary_config.meal_allowance
        + lunch_meal_full
        + salary_config.transport_allowance
        + salary_config.other_allowance
        + custom_total
        + salary_config.attendance_bonus;

    let social = round_to_i64(salary_config.base_salary as f64 * salary_config.social_insurance_rate);
    let backpay_rate = if salary_config.health_insurance_backpay_enabled {
        if salary_config.health_insurance_backpay_rate > 0.0 {
            salary_config.health_insurance_backpay_rate
        } else {
            0.045
        }
    } else {
        0.0
    };
    let backpay = round_to_i64(salary_config.base_salary as f64 * backpay_rate);
    let union = salary_config.union_fee;

    let exempt_meal = (salary_config.meal_allowance + lunch_meal_full).min(730_000);
    let exempt_custom: i64 = salary_config
        .custom_allowances
        .iter()
        .filter(|a| !a.taxable)
        .map(|a| a.amount)
        .sum();
    let taxable_gross = (gross - exempt_meal - exempt_custom).max(0);
    let pit_tax = if salary_config.apply_pit_2026 {
        calculate_pit_2026(taxable_gross, social + backpay, salary_config.dependents_count)
            .tax_amount
    } else {
        0
    };
    let deductions = social + backpay + union + pit_tax;

    RsFullMonthProjection {
        standard_work_days: standard_days,
        gross_income: gross,
        pit_tax_amount: pit_tax,
        total_deductions: deductions,
        net_pay: gross - deductions,
    }
}

pub fn calculate_payslip(
    month_key: RsMonthKey,
    cycle_start_day: i32,
    salary_config: &RsSalaryConfig,
    attendance_records: &[RsDayRecord],
    line_overrides: &[RsLineOverride],
) -> RsPayslipResult {
    let cycle_dates = get_dates_for_cycle(month_key, cycle_start_day);
    let standard_days = calculate_standard_work_days(month_key, salary_config);
    let hours_per_day = salary_config.hours_per_day.max(1.0);
    let effective_base = if salary_config.probation_enabled {
        calculate_probation_salary(salary_config.base_salary, salary_config.probation_rate)
    } else {
        salary_config.base_salary
    };
    let daily_rate = effective_base as f64 / standard_days as f64;
    let hourly_rate = daily_rate / hours_per_day;
    let custom_ot_total: i64 = salary_config
        .custom_allowances
        .iter()
        .filter(|a| a.include_in_overtime_base)
        .map(|a| a.amount)
        .sum();
    let ot_hourly_rate = (effective_base + salary_config.skill_allowance + custom_ot_total) as f64
        / standard_days as f64
        / hours_per_day;

    let attendance_map: HashMap<&str, &RsDayRecord> = attendance_records
        .iter()
        .map(|r| (r.date.as_str(), r))
        .collect();
    let override_map: HashMap<&str, &RsLineOverride> = line_overrides
        .iter()
        .map(|o| (o.line_id.as_str(), o))
        .collect();

    let get_override = |id: &str| -> (f64, Option<i64>) {
        override_map
            .get(id)
            .map(|o| (o.extra_hours, o.custom_amount))
            .unwrap_or((0.0, None))
    };

    let mut day_work_units = 0.0_f64;
    let mut night_work_units = 0.0_f64;
    let mut worked_attendance_days = 0.0_f64;
    let mut qualified_ot_meal_days = 0_i32;
    let mut paid_leave_days = 0.0_f64;
    let mut day_ot_hours = 0.0_f64;
    let mut night_ot_hours = 0.0_f64;
    let mut day_sunday_hours = 0.0_f64;
    let mut night_sunday_hours = 0.0_f64;
    let mut day_holiday_hours = 0.0_f64;
    let mut night_holiday_hours = 0.0_f64;
    let mut penalty_leave_count = 0_i32;

    let ot_meal_min_hours = salary_config.overtime_meal_min_hours.max(0.0);

    for date in cycle_dates {
        let iso = date.to_iso_string();
        let Some(rec) = attendance_map.get(iso.as_str()) else {
            continue;
        };
        if let Some(leave) = RsLeaveCode::from_code(rec.leave_code.as_deref()) {
            if leave.is_paid() {
                paid_leave_days += if rec.work_units > 0.0 {
                    rec.work_units
                } else {
                    1.0
                };
            }
            if leave.affects_attendance_bonus() {
                penalty_leave_count += 1;
            }
        } else {
            if rec.shift == RsShiftType::Night {
                night_work_units += rec.work_units;
            } else {
                day_work_units += rec.work_units;
            }
            if rec.work_units > 0.0 {
                worked_attendance_days += rec.work_units;
            } else if rec.sunday_hours >= 4.0 || rec.holiday_hours >= 4.0 {
                worked_attendance_days += 1.0;
            }
        }

        if rec.shift == RsShiftType::Night {
            night_ot_hours += rec.ot_hours;
            night_sunday_hours += rec.sunday_hours;
            night_holiday_hours += rec.holiday_hours;
        } else {
            day_ot_hours += rec.ot_hours;
            day_sunday_hours += rec.sunday_hours;
            day_holiday_hours += rec.holiday_hours;
        }

        let daily_ot_for_meal = rec.ot_hours
            + (rec.sunday_hours - hours_per_day).max(0.0)
            + (rec.holiday_hours - hours_per_day).max(0.0);
        let qualifies = if salary_config.overtime_meal_strict_greater {
            daily_ot_for_meal > ot_meal_min_hours
        } else {
            daily_ot_for_meal >= ot_meal_min_hours && daily_ot_for_meal > 0.0
        };
        if qualifies {
            qualified_ot_meal_days += 1;
        }
    }

    let total_paid_units = day_work_units + night_work_units + paid_leave_days;
    let work_ratio = if total_paid_units > 0.0 {
        (total_paid_units / standard_days as f64).min(1.0)
    } else {
        0.0
    };

    // --- GROUP 1: BASE & ALLOWANCES ---
    let (ov_base_h, ov_base_a) = get_override("base_work");
    let computed_base_pay =
        round_to_i64((total_paid_units + (ov_base_h / hours_per_day)) * daily_rate);

    let (ov_skill_h, ov_skill_a) = get_override("skill_allowance");
    let computed_skill = round_to_i64(salary_config.skill_allowance as f64 * work_ratio);

    let (ov_meal_h, ov_meal_a) = get_override("meal_allowance");
    let computed_meal = round_to_i64(salary_config.meal_allowance as f64 * work_ratio);

    let (ov_lunch_h, ov_lunch_a) = get_override("lunch_meal_allowance");
    let computed_lunch = round_to_i64(worked_attendance_days * salary_config.lunch_meal_per_day as f64);

    let (ov_ot_meal_h, ov_ot_meal_a) = get_override("ot_meal_allowance");
    let computed_ot_meal = qualified_ot_meal_days as i64 * salary_config.overtime_meal_per_day;

    let ot_meal_op_label = if salary_config.overtime_meal_strict_greater {
        ">"
    } else {
        "≥"
    };
    let ot_meal_threshold_label = format_hours_always(ot_meal_min_hours);

    let (ov_trans_h, ov_trans_a) = get_override("transport_allowance");
    let computed_trans = round_to_i64(salary_config.transport_allowance as f64 * work_ratio);

    let (ov_other_a_h, ov_other_a_a) = get_override("other_allowance");
    let computed_other_allow = round_to_i64(salary_config.other_allowance as f64 * work_ratio);

    let mut base_lines = vec![
        RsPayslipLineItem {
            id: "base_work".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: if salary_config.probation_enabled {
                format!(
                    "Lương ngày công (Thử việc {}%)",
                    round_to_i64(salary_config.probation_rate.clamp(0.85, 1.0) * 100.0)
                )
            } else {
                "Lương ngày công & Phép hưởng lương".to_string()
            },
            subtitle: format!(
                "Công chuẩn {} ngày ({} ₫/ngày)",
                standard_days,
                format_number(round_to_i64(daily_rate))
            ),
            computed_quantity: total_paid_units,
            quantity_unit: "công".to_string(),
            computed_amount: computed_base_pay,
            extra_hours: ov_base_h,
            custom_amount: ov_base_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: true,
        },
        RsPayslipLineItem {
            id: "skill_allowance".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: "Phụ cấp tay nghề".to_string(),
            subtitle: if salary_config.skill_allowance > 0 {
                format!(
                    "Tính vào đơn giá OT ({} ₫/h)",
                    format_number(round_to_i64(ot_hourly_rate))
                )
            } else {
                "Tỷ lệ theo công thực tế · Cộng tính tăng ca".to_string()
            },
            computed_quantity: work_ratio * 100.0,
            quantity_unit: "%".to_string(),
            computed_amount: computed_skill,
            extra_hours: ov_skill_h,
            custom_amount: ov_skill_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
        RsPayslipLineItem {
            id: "meal_allowance".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: "Phụ cấp ăn ca".to_string(),
            subtitle: "Tỷ lệ theo công thực tế".to_string(),
            computed_quantity: work_ratio * 100.0,
            quantity_unit: "%".to_string(),
            computed_amount: computed_meal,
            extra_hours: ov_meal_h,
            custom_amount: ov_meal_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
        RsPayslipLineItem {
            id: "lunch_meal_allowance".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: "Tiền cơm trưa (theo ngày đi làm)".to_string(),
            subtitle: if salary_config.lunch_meal_per_day > 0 {
                format!(
                    "{} ngày × {}/ngày",
                    format_hours_always(worked_attendance_days),
                    format_vnd(salary_config.lunch_meal_per_day)
                )
            } else {
                "Chưa đặt mức/ngày · Cấu hình trong Cài đặt".to_string()
            },
            computed_quantity: worked_attendance_days,
            quantity_unit: "ngày".to_string(),
            computed_amount: computed_lunch,
            extra_hours: ov_lunch_h,
            custom_amount: ov_lunch_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
        RsPayslipLineItem {
            id: "ot_meal_allowance".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: "Tiền cơm tăng ca".to_string(),
            subtitle: if salary_config.overtime_meal_per_day > 0 {
                format!(
                    "{} ngày (OT {} {}h) × {}",
                    qualified_ot_meal_days,
                    ot_meal_op_label,
                    ot_meal_threshold_label,
                    format_vnd(salary_config.overtime_meal_per_day)
                )
            } else {
                format!(
                    "Tính khi tăng ca {} {}h/ngày",
                    ot_meal_op_label, ot_meal_threshold_label
                )
            },
            computed_quantity: qualified_ot_meal_days as f64,
            quantity_unit: "ngày".to_string(),
            computed_amount: computed_ot_meal,
            extra_hours: ov_ot_meal_h,
            custom_amount: ov_ot_meal_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
        RsPayslipLineItem {
            id: "transport_allowance".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: "Phụ cấp đi lại / Nhà ở".to_string(),
            subtitle: "Tỷ lệ theo công thực tế".to_string(),
            computed_quantity: work_ratio * 100.0,
            quantity_unit: "%".to_string(),
            computed_amount: computed_trans,
            extra_hours: ov_trans_h,
            custom_amount: ov_trans_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
    ];

    let include_legacy_other = salary_config.custom_allowances.is_empty()
        || salary_config.other_allowance > 0
        || override_map.contains_key("other_allowance");
    if include_legacy_other {
        base_lines.push(RsPayslipLineItem {
            id: "other_allowance".to_string(),
            group: RsPayslipGroup::BaseAndAllowance,
            title: "Phụ cấp khác".to_string(),
            subtitle: "Chức vụ / Kỹ thuật / Độc hại".to_string(),
            computed_quantity: work_ratio * 100.0,
            quantity_unit: "%".to_string(),
            computed_amount: computed_other_allow,
            extra_hours: ov_other_a_h,
            custom_amount: ov_other_a_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        });
    }

    for item in &salary_config.custom_allowances {
        let line_id = format!("custom_allowance_{}", item.id);
        let (ov_h, ov_a) = get_override(&line_id);
        let computed = if item.prorate_by_work {
            round_to_i64(item.amount as f64 * work_ratio)
        } else if total_paid_units > 0.0 {
            item.amount
        } else {
            0
        };
        let mut parts = vec![
            item.category_label.as_str(),
            if item.prorate_by_work {
                "Theo công"
            } else {
                "Cố định"
            },
        ];
        if !item.taxable {
            parts.push("Miễn thuế");
        }
        if item.include_in_overtime_base {
            parts.push("Cộng OT");
        }
        let qty = if item.prorate_by_work {
            work_ratio * 100.0
        } else if total_paid_units > 0.0 {
            100.0
        } else {
            0.0
        };
        base_lines.push(RsPayslipLineItem {
            id: line_id,
            group: RsPayslipGroup::BaseAndAllowance,
            title: item.name.clone(),
            subtitle: parts.join(" · "),
            computed_quantity: qty,
            quantity_unit: "%".to_string(),
            computed_amount: computed,
            extra_hours: ov_h,
            custom_amount: ov_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        });
    }

    // --- GROUP 2: OVERTIME & NIGHT ---
    let make_ot_line = |id: &str, title: String, subtitle: String, base_qty: f64, rate: f64| {
        let (ov_h, ov_a) = get_override(id);
        let qty = base_qty + ov_h;
        let amount = round_to_i64(qty * ot_hourly_rate * rate);
        RsPayslipLineItem {
            id: id.to_string(),
            group: RsPayslipGroup::OvertimeAndNight,
            title,
            subtitle,
            computed_quantity: qty,
            quantity_unit: "giờ".to_string(),
            computed_amount: amount,
            extra_hours: ov_h,
            custom_amount: ov_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: true,
        }
    };

    let (ov_night_h, _) = get_override("night_allowance");
    let night_qty_preview = (night_work_units * hours_per_day) + ov_night_h;
    let ot_lines = vec![
        make_ot_line(
            "night_allowance",
            format!(
                "Phụ cấp ca đêm ({}%)",
                round_to_i64(salary_config.night_allowance_rate * 100.0)
            ),
            format!(
                "Công ca đêm quy đổi giờ ({}h)",
                format_hours_always(night_qty_preview)
            ),
            night_work_units * hours_per_day,
            salary_config.night_allowance_rate,
        ),
        make_ot_line(
            "ot_weekday_day",
            format!(
                "Tăng ca ngày thường - Ngày ({}%)",
                round_to_i64(salary_config.ot_weekday_day_rate * 100.0)
            ),
            format!(
                "Đơn giá {}%",
                round_to_i64(salary_config.ot_weekday_day_rate * 100.0)
            ),
            day_ot_hours,
            salary_config.ot_weekday_day_rate,
        ),
        make_ot_line(
            "ot_weekday_night",
            format!(
                "Tăng ca ngày thường - Đêm ({}%)",
                round_to_i64(salary_config.ot_weekday_night_rate * 100.0)
            ),
            format!(
                "Đơn giá {}%",
                round_to_i64(salary_config.ot_weekday_night_rate * 100.0)
            ),
            night_ot_hours,
            salary_config.ot_weekday_night_rate,
        ),
        make_ot_line(
            "ot_night_200",
            "Tăng ca đêm không làm ngày (200%)".to_string(),
            "Bổ sung giờ ca đêm đặc thù (200%)".to_string(),
            0.0,
            2.00,
        ),
        make_ot_line(
            "ot_sunday_day",
            format!(
                "Làm Chủ nhật - Ngày ({}%)",
                round_to_i64(salary_config.ot_sunday_day_rate * 100.0)
            ),
            format!(
                "Đơn giá {}%",
                round_to_i64(salary_config.ot_sunday_day_rate * 100.0)
            ),
            day_sunday_hours,
            salary_config.ot_sunday_day_rate,
        ),
        make_ot_line(
            "ot_sunday_night",
            format!(
                "Làm Chủ nhật - Đêm ({}%)",
                round_to_i64(salary_config.ot_sunday_night_rate * 100.0)
            ),
            format!(
                "Đơn giá {}%",
                round_to_i64(salary_config.ot_sunday_night_rate * 100.0)
            ),
            night_sunday_hours,
            salary_config.ot_sunday_night_rate,
        ),
        make_ot_line(
            "ot_holiday_day",
            format!(
                "Làm Ngày lễ - Ngày ({}%)",
                round_to_i64(salary_config.ot_holiday_day_rate * 100.0)
            ),
            format!(
                "Đơn giá {}%",
                round_to_i64(salary_config.ot_holiday_day_rate * 100.0)
            ),
            day_holiday_hours,
            salary_config.ot_holiday_day_rate,
        ),
        make_ot_line(
            "ot_holiday_night",
            format!(
                "Làm Ngày lễ - Đêm ({}%)",
                round_to_i64(salary_config.ot_holiday_night_rate * 100.0)
            ),
            format!(
                "Đơn giá {}%",
                round_to_i64(salary_config.ot_holiday_night_rate * 100.0)
            ),
            night_holiday_hours,
            salary_config.ot_holiday_night_rate,
        ),
    ];

    // --- GROUP 3: OTHER EARNINGS ---
    let lost_attendance_bonus = penalty_leave_count > 0;
    let (ov_att_h, ov_att_a) = get_override("attendance_bonus");
    let computed_att_bonus = if total_paid_units > 0.0 && !lost_attendance_bonus {
        salary_config.attendance_bonus
    } else {
        0
    };
    let (ov_other_e_h, ov_other_e_a) = get_override("other_earnings");

    let other_lines = vec![
        RsPayslipLineItem {
            id: "attendance_bonus".to_string(),
            group: RsPayslipGroup::OtherEarnings,
            title: "Thưởng chuyên cần".to_string(),
            subtitle: if lost_attendance_bonus {
                format!("Mất chuyên cần ({} ngày VR/PB/KP)", penalty_leave_count)
            } else if total_paid_units > 0.0 {
                "Đủ điều kiện chuyên cần".to_string()
            } else {
                "Chưa có dữ liệu công".to_string()
            },
            computed_quantity: if lost_attendance_bonus || total_paid_units == 0.0 {
                0.0
            } else {
                1.0
            },
            quantity_unit: "kỳ".to_string(),
            computed_amount: computed_att_bonus,
            extra_hours: ov_att_h,
            custom_amount: ov_att_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
        RsPayslipLineItem {
            id: "other_earnings".to_string(),
            group: RsPayslipGroup::OtherEarnings,
            title: "Thưởng / Khoản cộng khác".to_string(),
            subtitle: "Thưởng năng suất, lễ, hỗ trợ thêm".to_string(),
            computed_quantity: 0.0,
            quantity_unit: "khoản".to_string(),
            computed_amount: 0,
            extra_hours: ov_other_e_h,
            custom_amount: ov_other_e_a,
            is_deduction: false,
            is_editable: true,
            supports_extra_hours: false,
        },
    ];

    let total_base_and_allowance: i64 = base_lines.iter().map(|l| l.final_amount()).sum();
    let total_overtime_and_night: i64 = ot_lines.iter().map(|l| l.final_amount()).sum();
    let total_other_earnings: i64 = other_lines.iter().map(|l| l.final_amount()).sum();
    let gross_income = total_base_and_allowance + total_overtime_and_night + total_other_earnings;

    // --- GROUP 4: DEDUCTIONS & TAX ---
    let has_activity = total_paid_units > 0.0 || gross_income > 0;

    let (ov_soc_h, ov_soc_a) = get_override("social_insurance");
    let computed_social = if has_activity {
        round_to_i64(salary_config.base_salary as f64 * salary_config.social_insurance_rate)
    } else {
        0
    };
    let social_line = RsPayslipLineItem {
        id: "social_insurance".to_string(),
        group: RsPayslipGroup::Deductions,
        title: format!(
            "BHXH, BHYT, BHTN ({}%)",
            format_hours_always(salary_config.social_insurance_rate * 100.0)
        ),
        subtitle: format!(
            "Trên lương cơ bản {}",
            format_vnd(salary_config.base_salary)
        ),
        computed_quantity: salary_config.social_insurance_rate * 100.0,
        quantity_unit: "%".to_string(),
        computed_amount: computed_social,
        extra_hours: ov_soc_h,
        custom_amount: ov_soc_a,
        is_deduction: true,
        is_editable: true,
        supports_extra_hours: false,
    };

    let (ov_bp_h, ov_bp_a) = get_override("health_backpay");
    let backpay_rate = if salary_config.health_insurance_backpay_enabled {
        if salary_config.health_insurance_backpay_rate > 0.0 {
            salary_config.health_insurance_backpay_rate
        } else {
            0.045
        }
    } else {
        0.0
    };
    let computed_backpay = if has_activity {
        round_to_i64(salary_config.base_salary as f64 * backpay_rate)
    } else {
        0
    };
    let backpay_line = RsPayslipLineItem {
        id: "health_backpay".to_string(),
        group: RsPayslipGroup::Deductions,
        title: "Truy thu BHYT (4,5%)".to_string(),
        subtitle: if salary_config.health_insurance_backpay_enabled {
            "Đang bật truy thu 4,5%".to_string()
        } else {
            "Không áp dụng (bấm để nhập riêng)".to_string()
        },
        computed_quantity: backpay_rate * 100.0,
        quantity_unit: "%".to_string(),
        computed_amount: computed_backpay,
        extra_hours: ov_bp_h,
        custom_amount: ov_bp_a,
        is_deduction: true,
        is_editable: true,
        supports_extra_hours: false,
    };

    let (ov_union_h, ov_union_a) = get_override("union_fee");
    let computed_union = if has_activity {
        salary_config.union_fee
    } else {
        0
    };
    let union_line = RsPayslipLineItem {
        id: "union_fee".to_string(),
        group: RsPayslipGroup::Deductions,
        title: "Đoàn phí Công đoàn".to_string(),
        subtitle: "Mức đóng cố định hàng tháng".to_string(),
        computed_quantity: 1.0,
        quantity_unit: "kỳ".to_string(),
        computed_amount: computed_union,
        extra_hours: ov_union_h,
        custom_amount: ov_union_a,
        is_deduction: true,
        is_editable: true,
        supports_extra_hours: false,
    };

    let find_final = |lines: &[RsPayslipLineItem], id: &str| -> i64 {
        lines
            .iter()
            .find(|l| l.id == id)
            .map(|l| l.final_amount())
            .unwrap_or(0)
    };
    let meal_final = find_final(&base_lines, "meal_allowance");
    let lunch_final = find_final(&base_lines, "lunch_meal_allowance");
    let ot_meal_final = find_final(&base_lines, "ot_meal_allowance");
    let exempt_meal = (meal_final + lunch_final + ot_meal_final).min(730_000);
    let night_allow_final = find_final(&ot_lines, "night_allowance");

    let exempt_ot_diff: i64 = ot_lines
        .iter()
        .map(|line| {
            let rate = match line.id.as_str() {
                "ot_weekday_day" => Some(salary_config.ot_weekday_day_rate),
                "ot_weekday_night" => Some(salary_config.ot_weekday_night_rate),
                "ot_night_200" => Some(2.00),
                "ot_sunday_day" => Some(salary_config.ot_sunday_day_rate),
                "ot_sunday_night" => Some(salary_config.ot_sunday_night_rate),
                "ot_holiday_day" => Some(salary_config.ot_holiday_day_rate),
                "ot_holiday_night" => Some(salary_config.ot_holiday_night_rate),
                _ => None,
            };
            match rate {
                Some(r) if r > 1.0 && line.final_amount() > 0 => {
                    let base_part = round_to_i64(line.final_amount() as f64 / r);
                    (line.final_amount() - base_part).max(0)
                }
                _ => 0,
            }
        })
        .sum();

    let exempt_custom: i64 = salary_config
        .custom_allowances
        .iter()
        .filter(|a| !a.taxable)
        .map(|a| find_final(&base_lines, &format!("custom_allowance_{}", a.id)))
        .sum();

    let tax_exempt_income = exempt_meal + night_allow_final + exempt_ot_diff + exempt_custom;
    let taxable_gross = (gross_income - tax_exempt_income).max(0);
    let insurance_for_tax = social_line.final_amount() + backpay_line.final_amount();
    let pit_breakdown = if salary_config.apply_pit_2026 && has_activity {
        calculate_pit_2026(taxable_gross, insurance_for_tax, salary_config.dependents_count)
    } else {
        RsPitBreakdown {
            assessable_income: 0,
            family_deduction: 0,
            taxable_income: 0,
            tax_amount: 0,
        }
    };

    let (ov_pit_h, ov_pit_a) = get_override("pit_tax");
    let pit_line = RsPayslipLineItem {
        id: "pit_tax".to_string(),
        group: RsPayslipGroup::Deductions,
        title: "Thuế TNCN (Biểu 5 bậc 2026)".to_string(),
        subtitle: if !salary_config.apply_pit_2026 {
            "Đang tắt tính thuế TNCN".to_string()
        } else if pit_breakdown.taxable_income <= 0 {
            format!(
                "Chưa đến mức chịu thuế (Miễn OT: {})",
                format_vnd(exempt_ot_diff + night_allow_final)
            )
        } else {
            format!(
                "TN tính thuế {} ({} NPT)",
                format_vnd(pit_breakdown.taxable_income),
                salary_config.dependents_count
            )
        },
        computed_quantity: if pit_breakdown.taxable_income > 0 {
            1.0
        } else {
            0.0
        },
        quantity_unit: "kỳ".to_string(),
        computed_amount: pit_breakdown.tax_amount,
        extra_hours: ov_pit_h,
        custom_amount: ov_pit_a,
        is_deduction: true,
        is_editable: true,
        supports_extra_hours: false,
    };

    let (ov_od_h, ov_od_a) = get_override("other_deduction");
    let other_ded_line = RsPayslipLineItem {
        id: "other_deduction".to_string(),
        group: RsPayslipGroup::Deductions,
        title: "Tạm ứng / Khấu trừ khác".to_string(),
        subtitle: "Tiền ứng trước, đồng phục, phạt...".to_string(),
        computed_quantity: 0.0,
        quantity_unit: "khoản".to_string(),
        computed_amount: 0,
        extra_hours: ov_od_h,
        custom_amount: ov_od_a,
        is_deduction: true,
        is_editable: true,
        supports_extra_hours: false,
    };

    let deduction_lines = vec![social_line, backpay_line, union_line, pit_line, other_ded_line];
    let total_deductions: i64 = deduction_lines.iter().map(|l| l.final_amount()).sum();
    let pit_tax_amount = find_final(&deduction_lines, "pit_tax");
    let net_pay = gross_income - total_deductions;
    let employer_insurance_amount = if has_activity {
        round_to_i64(salary_config.base_salary as f64 * salary_config.employer_insurance_rate.max(0.0))
    } else {
        0
    };

    let mut all_lines = Vec::with_capacity(base_lines.len() + ot_lines.len() + other_lines.len() + deduction_lines.len());
    all_lines.extend(base_lines);
    all_lines.extend(ot_lines);
    all_lines.extend(other_lines);
    all_lines.extend(deduction_lines);

    RsPayslipResult {
        month_key,
        standard_work_days: standard_days,
        hourly_rate,
        ot_hourly_rate,
        daily_rate,
        lines: all_lines,
        total_base_and_allowance,
        total_overtime_and_night,
        total_other_earnings,
        gross_income,
        tax_exempt_income,
        taxable_income: pit_breakdown.taxable_income,
        total_deductions,
        net_pay,
        pit_tax_amount,
        lost_attendance_bonus,
        employer_insurance_amount,
        is_probation_active: salary_config.probation_enabled,
        effective_base_salary: effective_base,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn default_salary() -> RsSalaryConfig {
        RsSalaryConfig {
            base_salary: 10_000_000,
            skill_allowance: 0,
            attendance_bonus: 500_000,
            meal_allowance: 730_000,
            lunch_meal_per_day: 0,
            overtime_meal_per_day: 0,
            overtime_meal_min_hours: 2.0,
            overtime_meal_strict_greater: true,
            transport_allowance: 300_000,
            other_allowance: 0,
            custom_allowances: vec![],
            standard_work_days_mode: RsStandardWorkDaysMode::Fixed,
            fixed_work_days: 26,
            hours_per_day: 8.0,
            night_allowance_rate: 0.30,
            ot_weekday_day_rate: 1.50,
            ot_weekday_night_rate: 2.10,
            ot_sunday_day_rate: 2.00,
            ot_sunday_night_rate: 2.70,
            ot_holiday_day_rate: 3.00,
            ot_holiday_night_rate: 4.00,
            social_insurance_rate: 0.105,
            employer_insurance_rate: 0.215,
            health_insurance_backpay_rate: 0.0,
            health_insurance_backpay_enabled: false,
            union_fee: 50_000,
            dependents_count: 0,
            apply_pit_2026: true,
            probation_enabled: false,
            probation_rate: 0.85,
            annual_ot_cap_hours: 200,
        }
    }

    #[test]
    fn full_month_projection_reconciles_totals() {
        let proj = calculate_full_month_without_overtime(
            RsMonthKey { year: 2026, month: 5 },
            &default_salary(),
        );
        assert_eq!(proj.standard_work_days, 26);
        assert_eq!(proj.gross_income, 11_530_000);
        assert_eq!(proj.total_deductions, 1_100_000);
        assert_eq!(proj.net_pay, 10_430_000);
    }

    #[test]
    fn paid_personal_leave_keeps_attendance_bonus() {
        let recs = vec![
            RsDayRecord {
                date: "2026-05-04".to_string(),
                shift: RsShiftType::Day,
                work_units: 1.0,
                ot_hours: 0.0,
                sunday_hours: 0.0,
                holiday_hours: 0.0,
                leave_code: None,
                note: String::new(),
            },
            RsDayRecord {
                date: "2026-05-05".to_string(),
                shift: RsShiftType::Day,
                work_units: 1.0,
                ot_hours: 0.0,
                sunday_hours: 0.0,
                holiday_hours: 0.0,
                leave_code: Some("NK".to_string()),
                note: String::new(),
            },
        ];
        let res = calculate_payslip(
            RsMonthKey { year: 2026, month: 5 },
            1,
            &default_salary(),
            &recs,
            &[],
        );
        assert!(!res.lost_attendance_bonus);
        assert_eq!(res.employer_insurance_amount, 2_150_000);
    }
}
