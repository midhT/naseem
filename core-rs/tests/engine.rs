//! Behaviour tests for the v2 engine: ordering, Hanafi vs standard Asr, elevation, high latitudes, auto method.
use naseem_core::prayer::*;

fn day(lat: f64, lng: f64, tz: f64, method: i32, std_asr: bool, hl: HighLat, elev: f64, y: i32, m: i32, d: i32) -> [f64; 6] {
    compute(y, m, d, &Params { lat, lng, tz_hours: tz, method: method_by_index(method), standard_asr: std_asr, high_lat: hl, elevation_m: elev })
}
fn mins(h: f64) -> i64 { minute_of_day(h).unwrap() as i64 }

#[test]
fn order_is_sane_at_mid_latitudes_all_year() {
    for (lat, lng, tz) in [(34.08, 74.80, 5.5), (21.42, 39.83, 3.0), (51.51, -0.13, 0.0), (-33.87, 151.21, 10.0), (40.71, -74.0, -5.0), (1.35, 103.82, 8.0)] {
        for method in 0..METHOD_COUNT {
            for (m, d) in [(1, 10), (3, 21), (6, 21), (9, 23), (12, 21)] {
                let t = day(lat, lng, tz, method, true, HighLat::auto(lat), 0.0, 2026, m, d);
                assert!(t.iter().all(|x| !x.is_nan()), "NaN at {lat},{lng} method {method} {m}/{d}: {t:?}");
                assert!(t[0] < t[1] && t[1] < t[2] && t[2] < t[3] && t[3] < t[4] && t[4] < t[5], "order {lat},{lng} m{method} {m}/{d}: {t:?}");
            }
        }
    }
}

#[test]
fn makkah_summer_is_astronomically_consistent() {
    // 21 June 2026, Umm al-Qura (UTC+3). Solar noon is about 12:19-12:20 at 39.83E; sunrise and sunset are symmetric around it.
    let t = day(21.4225, 39.8262, 3.0, 3, true, HighLat::None, 0.0, 2026, 6, 21);
    assert!((mins(t[2]) - (12 * 60 + 20)).abs() <= 3, "dhuhr {}", mins(t[2]));
    let (rise, set) = (t[2] - t[1], t[4] - t[2]);
    assert!((rise - set).abs() < 0.02, "sunrise/sunset not symmetric: {rise} vs {set}");
    assert!((rise - 6.67).abs() < 0.1, "half day length at 21.4N on the solstice is about 6h40m, got {rise}");
    assert_eq!(mins(t[5]) - mins(t[4]), 90, "Umm al-Qura Isha is 90 minutes after Maghrib");
}

#[test]
fn hanafi_asr_is_later_than_standard() {
    let std = day(34.08, 74.80, 5.5, 4, true, HighLat::None, 0.0, 2026, 12, 5);
    let han = day(34.08, 74.80, 5.5, 4, false, HighLat::None, 0.0, 2026, 12, 5);
    assert!(han[3] > std[3] + 0.3, "{han:?} {std:?}");
    assert_eq!(std[2], han[2]);
}

#[test]
fn elevation_makes_sunrise_earlier_and_sunset_later() {
    let sea = day(34.08, 74.80, 5.5, 4, true, HighLat::None, 0.0, 2026, 6, 21);
    let high = day(34.08, 74.80, 5.5, 4, true, HighLat::None, 2000.0, 2026, 6, 21);
    assert!(high[1] < sea[1] && high[4] > sea[4]);
    assert_eq!(high[0], sea[0]);
    assert_eq!(high[2], sea[2]);
}

#[test]
fn high_latitude_rules() {
    // Tromso in June: the sun never goes far below the horizon, so a 18-degree Fajr/Isha does not exist.
    let none = day(69.65, 18.96, 2.0, 0, true, HighLat::None, 0.0, 2026, 6, 21);
    assert!(none[0].is_nan() || none[5].is_nan());
    assert!(none[1].is_nan() && none[4].is_nan(), "midnight sun: no sunrise or sunset without a rule");
    for hl in [HighLat::MiddleOfNight, HighLat::SeventhOfNight, HighLat::AngleBased] {
        let t = day(69.65, 18.96, 2.0, 0, true, hl, 0.0, 2026, 6, 21);
        assert!(t.iter().all(|x| !x.is_nan()), "{hl:?} {t:?}");
        assert!(t[0] < t[1] && t[1] < t[2] && t[2] < t[3] && t[3] < t[4] && t[4] < t[5], "{hl:?} {t:?}");
    }
    // Polar night too (Tromso, December).
    let t = day(69.65, 18.96, 1.0, 0, true, HighLat::AngleBased, 0.0, 2026, 12, 21);
    assert!(t.iter().all(|x| !x.is_nan()), "{t:?}");
    // London in December needs no adjustment under any rule.
    let a = day(51.51, -0.13, 0.0, 0, true, HighLat::None, 0.0, 2026, 12, 21);
    let b = day(51.51, -0.13, 0.0, 0, true, HighLat::AngleBased, 0.0, 2026, 12, 21);
    assert_eq!(a, b);
    // Angle-based never gives a longer twilight than the middle of the night.
    let mid = day(60.0, 10.0, 1.0, 0, true, HighLat::MiddleOfNight, 0.0, 2026, 6, 21);
    let ang = day(60.0, 10.0, 1.0, 0, true, HighLat::AngleBased, 0.0, 2026, 6, 21);
    assert!(ang[0] >= mid[0] - 1e-9 && ang[5] <= mid[5] + 1e-9);
}

#[test]
fn auto_method_follows_regional_convention() {
    for (name, lat, lng, want) in [
        ("Srinagar", 34.08, 74.80, 4), ("Karachi", 24.86, 67.0, 4), ("Dhaka", 23.81, 90.41, 4),
        ("Makkah", 21.42, 39.83, 3), ("Riyadh", 24.71, 46.68, 3), ("Dubai", 25.2, 55.27, 7), ("Kuwait City", 29.37, 47.98, 8), ("Doha", 25.29, 51.53, 9),
        ("Tehran", 35.69, 51.39, 5), ("Istanbul", 41.01, 28.98, 11), ("Cairo", 30.04, 31.24, 2), ("Damascus", 33.51, 36.28, 2),
        ("Jakarta", -6.2, 106.85, 10), ("Singapore", 1.35, 103.82, 10), ("New York", 40.71, -74.0, 1), ("Toronto", 43.65, -79.38, 1),
        ("London", 51.51, -0.13, 0), ("Paris", 48.86, 2.35, 0), ("Lagos", 6.52, 3.38, 0), ("Sydney", -33.87, 151.21, 0), ("Moscow", 55.76, 37.62, 0),
        ("Kazan", 55.8, 49.1, 12),
    ] {
        assert_eq!(auto_method(lat, lng), want, "{name}");
    }
}

#[test]
fn every_method_index_is_defined_and_distinct() {
    let mut seen = Vec::new();
    for i in 0..METHOD_COUNT {
        let m = method_by_index(i);
        assert!(m.fajr > 10.0 && (m.isha > 0.0 || m.isha_minutes > 0.0));
        let key = (m.fajr.to_bits(), m.isha.to_bits(), m.isha_minutes.to_bits(), m.maghrib.to_bits());
        // Turkey (Diyanet) uses the same angles as the Muslim World League.
        assert!(i == 11 || !seen.contains(&key), "duplicate method {i}");
        seen.push(key);
    }
}
