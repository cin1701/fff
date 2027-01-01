//! Stage 2: Vietnamese paid public holidays & Sunday compensatory day-off engine.

use std::collections::{BTreeMap, HashMap};

use crate::lunar::{convert_lunar_to_solar, DEFAULT_TIME_ZONE};
use crate::models::{RsDateKey, RsHolidayItem, RsHolidayOverride};

fn compute_base_holidays(year: i32) -> Vec<RsHolidayItem> {
    let mut raw: Vec<RsHolidayItem> = Vec::new();

    let push_solar = |list: &mut Vec<RsHolidayItem>, month: i32, day: i32, name: &str| {
        list.push(RsHolidayItem {
            date: RsDateKey { year, month, day },
            name: name.to_string(),
            is_lunar: false,
            is_compensatory: false,
            is_custom: false,
        });
    };

    // 1. Fixed solar holidays
    push_solar(&mut raw, 1, 1, "Tết Dương lịch");
    push_solar(&mut raw, 4, 30, "Giải phóng miền Nam");
    push_solar(&mut raw, 5, 1, "Quốc tế Lao động");

    // 2. National Day (2/9 + 3/9)
    push_solar(&mut raw, 9, 2, "Quốc khánh 2/9");
    push_solar(&mut raw, 9, 3, "Nghỉ lễ Quốc khánh");

    // 3. Vietnamese Culture Day (24/11) effective from 2026
    if year >= 2026 {
        push_solar(&mut raw, 11, 24, "Ngày Văn hóa Việt Nam");
    }

    // 4. National Gratitude / Martyrs' Day (27/7) effective from 2027
    if year >= 2027 {
        push_solar(&mut raw, 7, 27, "Ngày Tổ quốc tri ân");
    }

    // 5. Hung Kings' Commemoration Day (10/3 Lunar)
    if let Some(date) = convert_lunar_to_solar(10, 3, year, false, DEFAULT_TIME_ZONE) {
        if date.year == year {
            raw.push(RsHolidayItem {
                date,
                name: "Giỗ Tổ Hùng Vương (10/3 ÂL)".to_string(),
                is_lunar: true,
                is_compensatory: false,
                is_custom: false,
            });
        }
    }

    // 6. Tet Nguyen Dan (5 days: eve + Mùng 1..4 Tết)
    if let Some(tet_day_1) = convert_lunar_to_solar(1, 1, year, false, DEFAULT_TIME_ZONE) {
        let all_tet = [
            (tet_day_1.plus_days(-1), "Tất niên (Giao thừa)"),
            (tet_day_1, "Mùng 1 Tết Nguyên Đán"),
            (tet_day_1.plus_days(1), "Mùng 2 Tết Nguyên Đán"),
            (tet_day_1.plus_days(2), "Mùng 3 Tết Nguyên Đán"),
            (tet_day_1.plus_days(3), "Mùng 4 Tết Nguyên Đán"),
        ];
        for (date, label) in all_tet {
            if date.year == year {
                raw.push(RsHolidayItem {
                    date,
                    name: label.to_string(),
                    is_lunar: true,
                    is_compensatory: false,
                    is_custom: false,
                });
            }
        }
    }

    // Check if next year's Tet eve falls in late December of `year`
    if let Some(next_tet) = convert_lunar_to_solar(1, 1, year + 1, false, DEFAULT_TIME_ZONE) {
        let eve = next_tet.plus_days(-1);
        if eve.year == year {
            raw.push(RsHolidayItem {
                date: eve,
                name: "Tất niên (Giao thừa)".to_string(),
                is_lunar: true,
                is_compensatory: false,
                is_custom: false,
            });
        }
    }

    // Deduplicate by date preserving sorted priority order
    raw.sort_by_key(|item| item.date);
    let mut unique_by_date: BTreeMap<RsDateKey, RsHolidayItem> = BTreeMap::new();
    for item in raw {
        unique_by_date.entry(item.date).or_insert(item);
    }

    // 7. Automatic compensatory day-off when a holiday falls on Sunday
    let snapshot: Vec<RsHolidayItem> = unique_by_date.values().cloned().collect();
    for holiday in snapshot {
        if holiday.date.is_sunday() {
            let mut candidate = holiday.date.plus_days(1);
            while candidate.is_sunday() || unique_by_date.contains_key(&candidate) {
                candidate = candidate.plus_days(1);
            }
            if candidate.year == year {
                unique_by_date.insert(
                    candidate,
                    RsHolidayItem {
                        date: candidate,
                        name: format!("Nghỉ bù {}", holiday.name),
                        is_lunar: holiday.is_lunar,
                        is_compensatory: true,
                        is_custom: false,
                    },
                );
            }
        }
    }

    unique_by_date.into_values().collect()
}

pub fn get_holidays_for_year(year: i32, overrides: Vec<RsHolidayOverride>) -> Vec<RsHolidayItem> {
    let base = compute_base_holidays(year);
    if overrides.is_empty() {
        return base;
    }

    let override_map: HashMap<&str, &RsHolidayOverride> =
        overrides.iter().map(|ov| (ov.date.as_str(), ov)).collect();

    let mut filtered: Vec<RsHolidayItem> = base
        .into_iter()
        .filter(|item| {
            let iso = item.date.to_iso_string();
            !matches!(override_map.get(iso.as_str()), Some(ov) if ov.is_removed)
        })
        .collect();

    for ov in &overrides {
        if !ov.is_removed {
            if let Some(parsed) = RsDateKey::parse(&ov.date) {
                if parsed.year == year {
                    filtered.retain(|item| item.date != parsed);
                    filtered.push(RsHolidayItem {
                        date: parsed,
                        name: ov.name.clone(),
                        is_lunar: false,
                        is_compensatory: false,
                        is_custom: true,
                    });
                }
            }
        }
    }

    filtered.sort_by_key(|item| item.date);
    filtered
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn enforces_2026_and_2027_effective_dates_and_compensatory_off() {
        let hol_2025 = get_holidays_for_year(2025, vec![]);
        assert!(!hol_2025.iter().any(|h| h.date == RsDateKey { year: 2025, month: 11, day: 24 }));
        assert!(!hol_2025.iter().any(|h| h.date == RsDateKey { year: 2025, month: 7, day: 27 }));

        let hol_2026 = get_holidays_for_year(2026, vec![]);
        assert!(hol_2026.iter().any(|h| h.date == RsDateKey { year: 2026, month: 11, day: 24 }));
        assert!(!hol_2026.iter().any(|h| h.date == RsDateKey { year: 2026, month: 7, day: 27 }));
        // Hung Kings 2026 falls on Sunday 26/04/2026 -> compensatory Monday 27/04/2026
        assert!(hol_2026.iter().any(|h| h.date == RsDateKey { year: 2026, month: 4, day: 27 } && h.is_compensatory));

        let hol_2027 = get_holidays_for_year(2027, vec![]);
        assert!(hol_2027.iter().any(|h| h.date == RsDateKey { year: 2027, month: 7, day: 27 }));
    }
}
