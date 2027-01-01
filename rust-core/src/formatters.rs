//! Formatting and payroll-cycle helpers mirroring Kotlin `Formatters`.

use crate::models::{RsDateKey, RsMonthKey};

/// Matches Kotlin/JVM `Double.roundToLong()` (half toward +infinity).
pub fn round_to_i64(value: f64) -> i64 {
    if value.is_nan() {
        return 0;
    }
    (value + 0.5).floor() as i64
}

/// Formats an integer with '.' thousands separator (vi-VN style).
pub fn format_number(amount: i64) -> String {
    let sign = if amount < 0 { "-" } else { "" };
    let digits = amount.unsigned_abs().to_string();
    let mut out = String::with_capacity(digits.len() + digits.len() / 3 + 1);
    out.push_str(sign);
    for (idx, ch) in digits.chars().enumerate() {
        if idx > 0 && (digits.len() - idx) % 3 == 0 {
            out.push('.');
        }
        out.push(ch);
    }
    out
}

pub fn format_vnd(amount: i64) -> String {
    format!("{} ₫", format_number(amount))
}

/// Formats a decimal with up to 2 fractional digits using ',' decimal separator (vi-VN style).
pub fn format_hours_always(value: f64) -> String {
    let scaled = round_to_i64(value * 100.0);
    let sign = if scaled < 0 { "-" } else { "" };
    let abs_scaled = scaled.unsigned_abs();
    let int_part = abs_scaled / 100;
    let frac_part = abs_scaled % 100;
    let int_str = format_number(int_part as i64);
    if frac_part == 0 {
        format!("{sign}{int_str}")
    } else if frac_part % 10 == 0 {
        format!("{sign}{int_str},{}", frac_part / 10)
    } else {
        format!("{sign}{int_str},{frac_part:02}")
    }
}

pub fn get_dates_for_cycle(month_key: RsMonthKey, cycle_start_day: i32) -> Vec<RsDateKey> {
    let clamped_start = cycle_start_day.clamp(1, 28);
    if clamped_start == 1 {
        let total = RsDateKey::days_in_month(month_key.year, month_key.month);
        return (1..=total)
            .map(|day| RsDateKey {
                year: month_key.year,
                month: month_key.month,
                day,
            })
            .collect();
    }

    let prev = month_key.previous();
    let prev_total = RsDateKey::days_in_month(prev.year, prev.month);
    let start_from = clamped_start.min(prev_total);
    let mut dates: Vec<RsDateKey> = (start_from..=prev_total)
        .map(|day| RsDateKey {
            year: prev.year,
            month: prev.month,
            day,
        })
        .collect();

    let second_end = (clamped_start - 1).min(RsDateKey::days_in_month(month_key.year, month_key.month));
    dates.extend((1..=second_end).map(|day| RsDateKey {
        year: month_key.year,
        month: month_key.month,
        day,
    }));
    dates
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats_vietnamese_numbers_and_hours() {
        assert_eq!(format_number(10_500_000), "10.500.000");
        assert_eq!(format_vnd(-730_000), "-730.000 ₫");
        assert_eq!(format_hours_always(26.0), "26");
        assert_eq!(format_hours_always(2.5), "2,5");
        assert_eq!(format_hours_always(10.5), "10,5");
        assert_eq!(format_hours_always(1.25), "1,25");
    }

    #[test]
    fn builds_custom_cycle_dates() {
        let dates = get_dates_for_cycle(RsMonthKey { year: 2026, month: 3 }, 26);
        assert_eq!(dates.first(), Some(&RsDateKey { year: 2026, month: 2, day: 26 }));
        assert_eq!(dates.last(), Some(&RsDateKey { year: 2026, month: 3, day: 25 }));
        assert_eq!(dates.len(), 28);
    }
}
