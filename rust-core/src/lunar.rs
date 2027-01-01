//! Stage 2: Vietnamese Solar <-> Lunar calendar converter (GMT+7 / UTC+7)
//! based on Ho Ngoc Duc & Jean Meeus astronomical New Moon and Solar Term algorithms.

use std::f64::consts::PI;

use crate::models::{RsDateKey, RsLunarDate};

pub const DEFAULT_TIME_ZONE: f64 = 7.0;

fn new_moon(k: i32) -> f64 {
    let kf = k as f64;
    let t = kf / 1236.85;
    let t2 = t * t;
    let t3 = t2 * t;
    let dr = PI / 180.0;
    let mut jd1 = 2415020.75933 + 29.53058868 * kf + 0.0001178 * t2 - 0.000000155 * t3;
    jd1 += 0.00033 * ((166.56 + 132.87 * t - 0.009173 * t2) * dr).sin();
    let m = 359.2242 + 29.10535608 * kf - 0.0000333 * t2 - 0.00000347 * t3;
    let mpr = 306.0253 + 385.81691806 * kf + 0.0107306 * t2 + 0.00001236 * t3;
    let f = 21.2964 + 390.67050646 * kf - 0.0016528 * t2 - 0.00000239 * t3;
    let mut c1 = (0.1734 - 0.000393 * t) * (m * dr).sin() + 0.0021 * (2.0 * dr * m).sin();
    c1 = c1 - 0.4068 * (mpr * dr).sin() + 0.0161 * (dr * 2.0 * mpr).sin();
    c1 -= 0.0004 * (dr * 3.0 * mpr).sin();
    c1 = c1 + 0.0104 * (dr * 2.0 * f).sin() - 0.0051 * (dr * (m + mpr)).sin();
    c1 = c1 - 0.0074 * (dr * (m - mpr)).sin() + 0.0004 * (dr * (2.0 * f + m)).sin();
    c1 = c1 - 0.0004 * (dr * (2.0 * f - m)).sin() - 0.0006 * (dr * (2.0 * f + mpr)).sin();
    c1 = c1 + 0.0010 * (dr * (2.0 * f - mpr)).sin() + 0.0005 * (dr * (2.0 * mpr + m)).sin();
    let deltat = if t < -11.0 {
        0.001 + 0.000839 * t + 0.0002261 * t2 - 0.00000845 * t3 - 0.000000081 * t * t3
    } else {
        -0.000278 + 0.000265 * t + 0.000262 * t2
    };
    jd1 + c1 - deltat
}

fn sun_longitude(jdn: f64) -> f64 {
    let t = (jdn - 2451545.0) / 36525.0;
    let t2 = t * t;
    let dr = PI / 180.0;
    let m = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2;
    let l0 = 280.46645 + 36000.76983 * t + 0.0003032 * t2;
    let mut dl = (1.914600 - 0.004817 * t - 0.000014 * t2) * (dr * m).sin();
    dl += (0.019993 - 0.000101 * t) * (dr * 2.0 * m).sin() + 0.000290 * (dr * 3.0 * m).sin();
    let mut l = (l0 + dl) * dr;
    l -= PI * 2.0 * (l / (PI * 2.0)).floor();
    l
}

fn get_sun_longitude_index(day_number: i32, time_zone: f64) -> i32 {
    (sun_longitude(day_number as f64 - 0.5 - time_zone / 24.0) / PI * 6.0).floor() as i32
}

fn get_new_moon_day(k: i32, time_zone: f64) -> i32 {
    (new_moon(k) + 0.5 + time_zone / 24.0).floor() as i32
}

fn get_lunar_month_11(yy: i32, time_zone: f64) -> i32 {
    let off = RsDateKey {
        year: yy,
        month: 12,
        day: 31,
    }
    .to_julian_day()
        - 2415021;
    let k = (off as f64 / 29.530588853).floor() as i32;
    let mut nm = get_new_moon_day(k, time_zone);
    let sun_long = get_sun_longitude_index(nm, time_zone);
    if sun_long >= 9 {
        nm = get_new_moon_day(k - 1, time_zone);
    }
    nm
}

fn get_leap_month_offset(a11: i32, time_zone: f64) -> i32 {
    let k = ((a11 as f64 - 2415021.076998695) / 29.530588853 + 0.5).floor() as i32;
    let mut i = 1;
    let mut arc = get_sun_longitude_index(get_new_moon_day(k + i, time_zone), time_zone);
    loop {
        let last = arc;
        i += 1;
        arc = get_sun_longitude_index(get_new_moon_day(k + i, time_zone), time_zone);
        if arc == last || i >= 14 {
            break;
        }
    }
    i - 1
}

pub fn convert_solar_to_lunar(date: RsDateKey, time_zone: f64) -> RsLunarDate {
    let day_number = date.to_julian_day();
    let k = ((day_number as f64 - 2415021.076998695) / 29.530588853).floor() as i32;
    let mut month_start = get_new_moon_day(k + 1, time_zone);
    if month_start > day_number {
        month_start = get_new_moon_day(k, time_zone);
    }
    let mut a11 = get_lunar_month_11(date.year, time_zone);
    let mut b11 = a11;
    let lunar_year;
    if a11 >= month_start {
        lunar_year = date.year;
        a11 = get_lunar_month_11(date.year - 1, time_zone);
    } else {
        lunar_year = date.year + 1;
        b11 = get_lunar_month_11(date.year + 1, time_zone);
    }
    let lunar_day = day_number - month_start + 1;
    let diff = ((month_start - a11) as f64 / 29.0).floor() as i32;
    let mut lunar_leap = false;
    let mut lunar_month = diff + 11;
    if b11 - a11 > 365 {
        let leap_month_diff = get_leap_month_offset(a11, time_zone);
        if diff >= leap_month_diff {
            lunar_month = diff + 10;
            if diff == leap_month_diff {
                lunar_leap = true;
            }
        }
    }
    if lunar_month > 12 {
        lunar_month -= 12;
    }
    let adjusted_year = if lunar_month >= 11 && diff < 4 {
        lunar_year - 1
    } else {
        lunar_year
    };
    RsLunarDate {
        day: lunar_day,
        month: lunar_month,
        year: adjusted_year,
        is_leap: lunar_leap,
    }
}

pub fn convert_lunar_to_solar(
    lunar_day: i32,
    lunar_month: i32,
    lunar_year: i32,
    lunar_leap: bool,
    time_zone: f64,
) -> Option<RsDateKey> {
    let (a11, b11) = if lunar_month < 11 {
        (
            get_lunar_month_11(lunar_year - 1, time_zone),
            get_lunar_month_11(lunar_year, time_zone),
        )
    } else {
        (
            get_lunar_month_11(lunar_year, time_zone),
            get_lunar_month_11(lunar_year + 1, time_zone),
        )
    };
    let mut off = lunar_month - 11;
    if off < 0 {
        off += 12;
    }
    if b11 - a11 > 365 {
        let leap_off = get_leap_month_offset(a11, time_zone);
        let mut leap_month = leap_off - 2;
        if leap_month < 0 {
            leap_month += 12;
        }
        if lunar_leap && lunar_month != leap_month {
            return None;
        } else if lunar_leap || off >= leap_off {
            off += 1;
        }
    }
    let k = (0.5 + (a11 as f64 - 2415021.076998695) / 29.530588853).floor() as i32;
    let month_start = get_new_moon_day(k + off, time_zone);
    Some(RsDateKey::from_julian_day(month_start + lunar_day - 1))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_known_tet_dates_accurately() {
        let tet_2024 = convert_lunar_to_solar(1, 1, 2024, false, DEFAULT_TIME_ZONE);
        assert_eq!(tet_2024, Some(RsDateKey { year: 2024, month: 2, day: 10 }));
        let lunar_2024 = convert_solar_to_lunar(
            RsDateKey { year: 2024, month: 2, day: 10 },
            DEFAULT_TIME_ZONE,
        );
        assert_eq!(lunar_2024.day, 1);
        assert_eq!(lunar_2024.month, 1);
        assert_eq!(lunar_2024.year, 2024);

        assert_eq!(
            convert_lunar_to_solar(1, 1, 2025, false, DEFAULT_TIME_ZONE),
            Some(RsDateKey { year: 2025, month: 1, day: 29 })
        );
        assert_eq!(
            convert_lunar_to_solar(1, 1, 2026, false, DEFAULT_TIME_ZONE),
            Some(RsDateKey { year: 2026, month: 2, day: 17 })
        );
    }
}
