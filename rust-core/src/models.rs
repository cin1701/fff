//! Pure data models shared across the Rust core and Kotlin (via UniFFI).

use std::cmp::Ordering;

/// Mirrors Kotlin `DateKey`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Record)]
pub struct RsDateKey {
    pub year: i32,
    pub month: i32,
    pub day: i32,
}

impl Ord for RsDateKey {
    fn cmp(&self, other: &Self) -> Ordering {
        (self.year, self.month, self.day).cmp(&(other.year, other.month, other.day))
    }
}

impl PartialOrd for RsDateKey {
    fn partial_cmp(&self, other: &Self) -> Option<Ordering> {
        Some(self.cmp(other))
    }
}

impl RsDateKey {
    pub fn to_iso_string(self) -> String {
        format!("{:04}-{:02}-{:02}", self.year, self.month, self.day)
    }

    pub fn to_month_key(self) -> RsMonthKey {
        RsMonthKey {
            year: self.year,
            month: self.month,
        }
    }

    pub fn to_julian_day(self) -> i32 {
        let a = (14 - self.month) / 12;
        let y = self.year + 4800 - a;
        let m = self.month + 12 * a - 3;
        self.day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
    }

    /// 1 = Monday .. 7 = Sunday
    pub fn day_of_week(self) -> i32 {
        let jd = self.to_julian_day();
        (jd % 7) + 1
    }

    pub fn is_sunday(self) -> bool {
        self.day_of_week() == 7
    }

    pub fn plus_days(self, days: i32) -> Self {
        Self::from_julian_day(self.to_julian_day() + days)
    }

    pub fn from_julian_day(jd: i32) -> Self {
        let a = jd + 32044;
        let b = (4 * a + 3) / 146097;
        let c = a - (b * 146097) / 4;
        let d = (4 * c + 3) / 1461;
        let e = c - (1461 * d) / 4;
        let m = (5 * e + 2) / 153;
        let day = e - (153 * m + 2) / 5 + 1;
        let month = m + 3 - 12 * (m / 10);
        let year = b * 100 + d - 4800 + m / 10;
        Self { year, month, day }
    }

    pub fn is_leap_year(year: i32) -> bool {
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }

    pub fn days_in_month(year: i32, month: i32) -> i32 {
        match month {
            1 | 3 | 5 | 7 | 8 | 10 | 12 => 31,
            4 | 6 | 9 | 11 => 30,
            2 => {
                if Self::is_leap_year(year) {
                    29
                } else {
                    28
                }
            }
            _ => 30,
        }
    }

    pub fn parse(iso: &str) -> Option<Self> {
        let mut parts = iso.trim().split('-');
        let y: i32 = parts.next()?.parse().ok()?;
        let m: i32 = parts.next()?.parse().ok()?;
        let d: i32 = parts.next()?.parse().ok()?;
        if parts.next().is_some() {
            return None;
        }
        if !(1..=12).contains(&m) || d < 1 || d > Self::days_in_month(y, m) {
            return None;
        }
        Some(Self {
            year: y,
            month: m,
            day: d,
        })
    }
}

/// Mirrors Kotlin `MonthKey`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, uniffi::Record)]
pub struct RsMonthKey {
    pub year: i32,
    pub month: i32,
}

impl RsMonthKey {
    pub fn previous(self) -> Self {
        if self.month == 1 {
            Self {
                year: self.year - 1,
                month: 12,
            }
        } else {
            Self {
                year: self.year,
                month: self.month - 1,
            }
        }
    }

    pub fn next(self) -> Self {
        if self.month == 12 {
            Self {
                year: self.year + 1,
                month: 1,
            }
        } else {
            Self {
                year: self.year,
                month: self.month + 1,
            }
        }
    }
}

/// Mirrors Kotlin `LunarDate`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct RsLunarDate {
    pub day: i32,
    pub month: i32,
    pub year: i32,
    pub is_leap: bool,
}

/// Mirrors Kotlin `HolidayOverride`.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RsHolidayOverride {
    pub date: String,
    pub name: String,
    pub is_removed: bool,
}

/// Mirrors Kotlin `HolidayItem`.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RsHolidayItem {
    pub date: RsDateKey,
    pub name: String,
    pub is_lunar: bool,
    pub is_compensatory: bool,
    pub is_custom: bool,
}

/// Mirrors Kotlin `ShiftType`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum RsShiftType {
    Day,
    Night,
}

/// Mirrors Kotlin `StandardWorkDaysMode`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum RsStandardWorkDaysMode {
    Fixed,
    CalendarMinusSunday,
}

/// Mirrors Kotlin `LeaveCode` metadata.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RsLeaveCode {
    Pn,
    Pl,
    Nk,
    Nt,
    Nc,
    Vr,
    Pb,
    Kp,
}

impl RsLeaveCode {
    pub fn from_code(code: Option<&str>) -> Option<Self> {
        match code {
            Some("PN") => Some(Self::Pn),
            Some("PL") => Some(Self::Pl),
            Some("NK") => Some(Self::Nk),
            Some("NT") => Some(Self::Nt),
            Some("NC") => Some(Self::Nc),
            Some("VR") => Some(Self::Vr),
            Some("PB") => Some(Self::Pb),
            Some("KP") => Some(Self::Kp),
            _ => None,
        }
    }

    pub fn is_paid(self) -> bool {
        matches!(self, Self::Pn | Self::Pl | Self::Nk | Self::Nt | Self::Nc)
    }

    pub fn affects_attendance_bonus(self) -> bool {
        matches!(self, Self::Vr | Self::Pb | Self::Kp)
    }
}

/// Mirrors Kotlin `DayRecord`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsDayRecord {
    pub date: String,
    pub shift: RsShiftType,
    pub work_units: f64,
    pub ot_hours: f64,
    pub sunday_hours: f64,
    pub holiday_hours: f64,
    pub leave_code: Option<String>,
    pub note: String,
}

/// Mirrors Kotlin `AllowanceItem`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsAllowanceItem {
    pub id: String,
    pub name: String,
    pub amount: i64,
    pub taxable: bool,
    pub category_label: String,
    pub prorate_by_work: bool,
    pub include_in_overtime_base: bool,
}

/// Mirrors Kotlin `LineOverride`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsLineOverride {
    pub line_id: String,
    pub extra_hours: f64,
    pub custom_amount: Option<i64>,
}

/// Mirrors Kotlin `SalaryConfig`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsSalaryConfig {
    pub base_salary: i64,
    pub skill_allowance: i64,
    pub attendance_bonus: i64,
    pub meal_allowance: i64,
    pub lunch_meal_per_day: i64,
    pub overtime_meal_per_day: i64,
    pub overtime_meal_min_hours: f64,
    pub overtime_meal_strict_greater: bool,
    pub transport_allowance: i64,
    pub other_allowance: i64,
    pub custom_allowances: Vec<RsAllowanceItem>,
    pub standard_work_days_mode: RsStandardWorkDaysMode,
    pub fixed_work_days: i32,
    pub hours_per_day: f64,
    pub night_allowance_rate: f64,
    pub ot_weekday_day_rate: f64,
    pub ot_weekday_night_rate: f64,
    pub ot_sunday_day_rate: f64,
    pub ot_sunday_night_rate: f64,
    pub ot_holiday_day_rate: f64,
    pub ot_holiday_night_rate: f64,
    pub social_insurance_rate: f64,
    pub employer_insurance_rate: f64,
    pub health_insurance_backpay_rate: f64,
    pub health_insurance_backpay_enabled: bool,
    pub union_fee: i64,
    pub dependents_count: i32,
    pub apply_pit_2026: bool,
    pub probation_enabled: bool,
    pub probation_rate: f64,
    pub annual_ot_cap_hours: i32,
}

/// Mirrors Kotlin `PayslipGroup`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum RsPayslipGroup {
    BaseAndAllowance,
    OvertimeAndNight,
    OtherEarnings,
    Deductions,
}

/// Mirrors Kotlin `PayslipLineItem`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsPayslipLineItem {
    pub id: String,
    pub group: RsPayslipGroup,
    pub title: String,
    pub subtitle: String,
    pub computed_quantity: f64,
    pub quantity_unit: String,
    pub computed_amount: i64,
    pub extra_hours: f64,
    pub custom_amount: Option<i64>,
    pub is_deduction: bool,
    pub is_editable: bool,
    pub supports_extra_hours: bool,
}

impl RsPayslipLineItem {
    pub fn final_amount(&self) -> i64 {
        self.custom_amount.unwrap_or(self.computed_amount)
    }

    pub fn is_overridden(&self) -> bool {
        self.custom_amount.is_some() || self.extra_hours != 0.0
    }
}

/// Mirrors Kotlin `PayslipResult`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsPayslipResult {
    pub month_key: RsMonthKey,
    pub standard_work_days: i32,
    pub hourly_rate: f64,
    pub ot_hourly_rate: f64,
    pub daily_rate: f64,
    pub lines: Vec<RsPayslipLineItem>,
    pub total_base_and_allowance: i64,
    pub total_overtime_and_night: i64,
    pub total_other_earnings: i64,
    pub gross_income: i64,
    pub tax_exempt_income: i64,
    pub taxable_income: i64,
    pub total_deductions: i64,
    pub net_pay: i64,
    pub pit_tax_amount: i64,
    pub lost_attendance_bonus: bool,
    pub employer_insurance_amount: i64,
    pub is_probation_active: bool,
    pub effective_base_salary: i64,
}

/// Mirrors Kotlin `FullMonthProjection`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct RsFullMonthProjection {
    pub standard_work_days: i32,
    pub gross_income: i64,
    pub pit_tax_amount: i64,
    pub total_deductions: i64,
    pub net_pay: i64,
}

/// Mirrors Kotlin `MonthlyStats`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsMonthlyStats {
    pub month_key: RsMonthKey,
    pub day_shift_work_units: f64,
    pub night_shift_work_units: f64,
    pub day_shift_ot_hours: f64,
    pub night_shift_ot_hours: f64,
    pub day_shift_sunday_hours: f64,
    pub night_shift_sunday_hours: f64,
    pub day_shift_holiday_hours: f64,
    pub night_shift_holiday_hours: f64,
    pub paid_leave_days: f64,
    pub unpaid_leave_days: f64,
    pub annual_leave_used_in_month: f64,
    pub annual_leave_used_ytd: f64,
    pub annual_leave_remaining: f64,
    pub attendance_penalty_days: i32,
    pub gross_income: i64,
    pub total_deductions: i64,
    pub net_pay: i64,
    pub standard_work_days: i32,
    pub full_month_gross_without_ot: i64,
    pub full_month_deductions_without_ot: i64,
    pub full_month_net_without_ot: i64,
    pub ot_hours_in_month: f64,
    pub ot_hours_ytd: f64,
    pub monthly_ot_cap_hours: f64,
    pub annual_ot_cap_hours: f64,
    pub employer_insurance_amount: i64,
}

/// Mirrors Kotlin `PayslipTableSummaryRow`.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct RsPayslipTableSummaryRow {
    pub label: String,
    pub value: String,
}

/// Mirrors Kotlin `PayslipTableMoneyRow`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsPayslipTableMoneyRow {
    pub label: String,
    pub amount: i64,
    pub source_line: RsPayslipLineItem,
    pub full_amount: Option<i64>,
    pub is_overridden: bool,
    pub is_deduction: bool,
}

/// Mirrors Kotlin `PayslipTableModel`.
#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct RsPayslipTableModel {
    pub standard_work_days: i32,
    pub summary_rows: Vec<RsPayslipTableSummaryRow>,
    pub salary_rows: Vec<RsPayslipTableMoneyRow>,
    pub total_salary_base: i64,
    pub full_total_salary_base: i64,
    pub other_rows: Vec<RsPayslipTableMoneyRow>,
    pub gross_income: i64,
    pub full_gross_income: i64,
    pub deduction_rows: Vec<RsPayslipTableMoneyRow>,
    pub total_deductions: i64,
    pub full_total_deductions: i64,
    pub net_pay: i64,
    pub full_net_pay: i64,
    pub employer_insurance_amount: i64,
}
